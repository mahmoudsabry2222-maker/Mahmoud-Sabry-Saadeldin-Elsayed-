package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.network.FirebaseConnectivityMonitor
import com.example.core.network.FirebaseConnectivityState
import com.example.core.network.FirebaseProbeOutcome
import com.example.data.VetoRepository
import com.example.data.auth.MockAuthRepository
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.sync.SyncState
import com.example.data.sync.SyncStatus
import com.example.models.AuthState
import com.example.models.User
import com.example.ui.theme.VetoTheme
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseConnectivityMonitorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun systemNetworkLost_marksOfflineWithProfileLoadExplanation_andRestoresOnline() {
        val monitor = FirebaseConnectivityMonitor(
            ioDispatcher = testDispatcher
        )

        assertEquals(FirebaseConnectivityState.ONLINE, monitor.status.value.state)

        monitor.onSystemNetworkChanged(isDeviceOnline = false, hasValidatedInternet = false)
        assertEquals(FirebaseConnectivityState.OFFLINE, monitor.status.value.state)
        assertFalse(monitor.status.value.isDeviceOnline)
        assertFalse(monitor.status.value.isFirebaseReachable)
        assertTrue(monitor.status.value.detailMessage.orEmpty().contains("Profile data", ignoreCase = true))

        monitor.onSystemNetworkChanged(isDeviceOnline = true, hasValidatedInternet = true)
        assertEquals(FirebaseConnectivityState.ONLINE, monitor.status.value.state)
        assertTrue(monitor.status.value.isDeviceOnline)
        monitor.close()
    }

    @Test
    fun firebaseProbe_slowCompletionMarksHighLatency_thenFastProbeRestoresOnline() = runBlocking {
        val returnSlow = AtomicBoolean(true)
        val monitor = FirebaseConnectivityMonitor(
            latencyThresholdMs = 50L,
            probeFn = {
                if (returnSlow.get()) {
                    delay(80L)
                    FirebaseProbeOutcome.Reachable(latencyMs = 2_400L)
                } else {
                    FirebaseProbeOutcome.Reachable(latencyMs = 15L)
                }
            },
            ioDispatcher = Dispatchers.IO
        )

        val slowResult = monitor.checkFirebaseConnectivity()
        assertEquals(FirebaseConnectivityState.HIGH_LATENCY, slowResult.state)
        assertTrue(slowResult.isFirebaseReachable)
        assertEquals(2_400L, slowResult.latencyMs)

        returnSlow.set(false)
        val fastResult = monitor.checkFirebaseConnectivity()
        assertEquals(FirebaseConnectivityState.ONLINE, fastResult.state)
        assertEquals(15L, fastResult.latencyMs)
        monitor.close()
    }

    @Test
    fun firebaseProbe_permissionDeniedResponse_doesNotFalseReportOffline() = runBlocking {
        val monitor = FirebaseConnectivityMonitor(
            probeFn = { FirebaseProbeOutcome.NonNetworkAuthOrRulesResponse },
            ioDispatcher = Dispatchers.IO
        )

        val result = monitor.checkFirebaseConnectivity()
        assertEquals(FirebaseConnectivityState.ONLINE, result.state)
        assertTrue(result.isFirebaseReachable)
        monitor.close()
    }

    @Test
    fun authAndSyncSignals_networkProfileLoadError_andPermissionErrorDistinction() {
        val monitor = FirebaseConnectivityMonitor(ioDispatcher = testDispatcher)

        // PERMISSION_DENIED ProfileLoadError should NOT be flagged as offline/latency
        monitor.onAuthAndSyncSignals(
            authState = AuthState.ProfileLoadError(
                uid = "uid_1",
                email = "vet@veto.eg",
                message = "Permission denied",
                isPermissionDenied = true,
                isNetworkError = false
            )
        )
        assertEquals(FirebaseConnectivityState.ONLINE, monitor.status.value.state)

        // Network-related ProfileLoadError surfaces high latency / unreachable warning
        monitor.onAuthAndSyncSignals(
            authState = AuthState.ProfileLoadError(
                uid = "uid_1",
                email = "vet@veto.eg",
                message = "Unavailable",
                isPermissionDenied = false,
                isNetworkError = true
            )
        )
        assertEquals(FirebaseConnectivityState.HIGH_LATENCY, monitor.status.value.state)

        // Sync offline state surfaces OFFLINE
        monitor.onAuthAndSyncSignals(
            authState = AuthState.Authenticated(User(id = "uid_1")),
            syncStates = listOf(RepositorySyncState.loaded()),
            syncStatus = SyncStatus(state = SyncState.OFFLINE)
        )
        assertEquals(FirebaseConnectivityState.OFFLINE, monitor.status.value.state)
        monitor.close()
    }

    @Test
    fun mainActivity_registersConnectivityManagerListenerAndReactsToOfflineState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val shadowCm = shadowOf(cm)

        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()
        ShadowLooper.idleMainLooper()

        val initialCallbacksCount = shadowCm.networkCallbacks.size
        assertTrue("MainActivity must register ConnectivityManager.NetworkCallback", initialCallbacksCount >= 1)

        // Simulate active network losing internet capability -> triggers onLost / offline state
        val activeNetwork = cm.activeNetwork
        if (activeNetwork != null) {
            val offlineCaps = ShadowNetworkCapabilities.newInstance()
            shadowCm.setNetworkCapabilities(activeNetwork, offlineCaps)
            shadowCm.networkCallbacks.forEach { cb ->
                cb.onCapabilitiesChanged(activeNetwork, offlineCaps)
            }
        } else {
            shadowCm.networkCallbacks.forEach { it.onUnavailable() }
        }
        ShadowLooper.idleMainLooper()

        assertEquals(FirebaseConnectivityState.OFFLINE, activity.connectivityMonitor.status.value.state)
        assertFalse(activity.connectivityMonitor.status.value.isDeviceOnline)

        // Restore internet capability
        if (activeNetwork != null) {
            val onlineCaps = ShadowNetworkCapabilities.newInstance()
            shadowOf(onlineCaps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowOf(onlineCaps).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            shadowCm.setNetworkCapabilities(activeNetwork, onlineCaps)
            shadowCm.networkCallbacks.forEach { cb ->
                cb.onCapabilitiesChanged(activeNetwork, onlineCaps)
            }
        }
        ShadowLooper.idleMainLooper()

        assertTrue(activity.connectivityMonitor.status.value.isDeviceOnline)

        controller.pause().stop().destroy()
        assertTrue(
            "MainActivity must unregister its ConnectivityManager.NetworkCallback on stop/destroy",
            shadowCm.networkCallbacks.size < initialCallbacksCount
        )
    }

    @Test
    fun vetoApp_offlineAndLatency_showsBannerSnackbarAndSupportsRetryAndDismiss() {
        val probeCalls = AtomicInteger(0)
        val slowProbe = AtomicBoolean(false)
        val monitor = FirebaseConnectivityMonitor(
            latencyThresholdMs = 1_500L,
            probeIntervalMs = 60_000L,
            probeFn = {
                probeCalls.incrementAndGet()
                if (slowProbe.get()) {
                    FirebaseProbeOutcome.Reachable(latencyMs = 2_600L)
                } else {
                    FirebaseProbeOutcome.Reachable(latencyMs = 80L)
                }
            },
            ioDispatcher = testDispatcher
        )

        val mockAuth = MockAuthRepository()
        val repo = VetoRepository(authRepository = mockAuth)
        val viewModel = VetoViewModel(repository = repo)

        composeRule.setContent {
            VetoTheme {
                VetoApp(
                    connectivityMonitor = monitor,
                    viewModel = viewModel
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Offline transition on pre-auth / profile loading screen displays banner & snackbar
        monitor.onSystemNetworkChanged(isDeviceOnline = false, hasValidatedInternet = false)
        composeRule.waitUntil(timeoutMillis = 5000) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithText(
                "Offline • Firebase Unreachable",
                substring = true
            ).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("firebase_connectivity_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Profile data and cloud updates cannot load", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Offline: Firebase cannot be reached, so profile data may not load.").assertIsDisplayed()

        // 2. Restore online with high Firebase latency -> banner updates to Slow Firebase Connection
        slowProbe.set(true)
        monitor.onSystemNetworkChanged(isDeviceOnline = true, hasValidatedInternet = true)
        composeRule.onNodeWithTag("connectivity_banner_retry_btn").performClick()

        composeRule.waitUntil(timeoutMillis = 5000) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithText("Slow Firebase Connection", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(probeCalls.get() >= 1)
        composeRule.onNodeWithText("Experiencing high network latency.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Slow Firebase connection detected. Profile data may take longer to load.").assertIsDisplayed()

        // 3. Dismiss hides banner; recovering to fast ONLINE removes warning state
        composeRule.onNodeWithTag("connectivity_banner_dismiss_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("firebase_connectivity_banner").assertDoesNotExist()

        slowProbe.set(false)
        repo.closeForTesting()
        monitor.close()
    }
}
