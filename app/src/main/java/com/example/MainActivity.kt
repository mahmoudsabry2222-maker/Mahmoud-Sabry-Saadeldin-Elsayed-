package com.example

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.backend.BackendConfig
import com.example.core.backend.BackendEnvironment
import com.example.core.backend.FeatureFlagState
import com.example.core.backend.FeatureFlags
import com.example.core.network.FirebaseConnectivityMonitor
import com.example.core.network.FirebaseConnectivityState
import com.example.core.preferences.AppTheme
import com.example.core.preferences.AppearanceMode
import com.example.core.preferences.AppearancePreferencesStore
import com.example.core.preferences.resolveIsDarkTheme
import com.example.core.security.configureAppCheck
import com.example.data.VetoRepository
import com.example.data.VetoRepositoryFactory
import com.example.models.PostType
import com.example.models.ProfessionalBadge
import com.example.models.User
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.ui.screens.admin.OwnerDashboardScreen
import com.example.ui.screens.verification.BadgeApplicationScreen
import com.example.ui.screens.verification.ProfessionalVerificationScreen
import com.example.ui.screens.verification.VerificationCenterScreen
import com.example.ui.theme.*
import com.example.ui.viewmodel.VetoTab
import com.example.ui.viewmodel.VetoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    internal val connectivityMonitor: FirebaseConnectivityMonitor by lazy {
        FirebaseConnectivityMonitor()
    }
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val appearanceStore = remember(context) { AppearancePreferencesStore(context.applicationContext) }
            val appearanceMode by appearanceStore.appearanceModeFlow.collectAsStateWithLifecycle(
                initialValue = AppearanceMode.SYSTEM
            )
            val appTheme by appearanceStore.appThemeFlow.collectAsStateWithLifecycle(
                initialValue = AppTheme.BLUE
            )
            val isDarkTheme = resolveIsDarkTheme(appearanceMode, isSystemInDarkTheme())
            val scope = rememberCoroutineScope()

            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
                onDispose {}
            }

            VetoTheme(darkTheme = isDarkTheme, appTheme = appTheme) {
                VetoApp(
                    appearanceMode = appearanceMode,
                    onAppearanceModeSelected = { selectedMode ->
                        scope.launch {
                            appearanceStore.setAppearanceMode(selectedMode)
                        }
                    },
                    appTheme = appTheme,
                    onAppThemeSelected = { selectedTheme ->
                        scope.launch {
                            appearanceStore.setAppTheme(selectedTheme)
                        }
                    },
                    connectivityMonitor = connectivityMonitor
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        registerConnectivityListener()
    }

    override fun onStop() {
        unregisterConnectivityListener()
        super.onStop()
    }

    override fun onDestroy() {
        unregisterConnectivityListener()
        connectivityMonitor.close()
        super.onDestroy()
    }

    private fun registerConnectivityListener() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val activeCaps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
        updateMonitorFromCapabilities(activeCaps)

        if (networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val caps = runCatching { cm.getNetworkCapabilities(network) }.getOrNull()
                updateMonitorFromCapabilities(caps ?: runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                updateMonitorFromCapabilities(networkCapabilities)
            }

            override fun onLost(network: Network) {
                val remaining = runCatching { cm.activeNetwork }.getOrNull()
                val remainingCaps = if (remaining != null && remaining != network) {
                    runCatching { cm.getNetworkCapabilities(remaining) }.getOrNull()
                } else {
                    null
                }
                if (remainingCaps != null) {
                    updateMonitorFromCapabilities(remainingCaps)
                } else {
                    connectivityMonitor.onSystemNetworkChanged(
                        isDeviceOnline = false,
                        hasValidatedInternet = false
                    )
                }
            }

            override fun onUnavailable() {
                connectivityMonitor.onSystemNetworkChanged(
                    isDeviceOnline = false,
                    hasValidatedInternet = false
                )
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    private fun unregisterConnectivityListener() {
        val callback = networkCallback ?: return
        networkCallback = null
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        runCatching { cm.unregisterNetworkCallback(callback) }
    }

    private fun updateMonitorFromCapabilities(caps: NetworkCapabilities?) {
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val isCaptivePortal = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        connectivityMonitor.onSystemNetworkChanged(
            isDeviceOnline = hasInternet,
            hasValidatedInternet = hasInternet && !isCaptivePortal
        )
    }
}

@Composable
fun VetoApp(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    onAppearanceModeSelected: (AppearanceMode) -> Unit = {},
    appTheme: AppTheme = AppTheme.BLUE,
    onAppThemeSelected: (AppTheme) -> Unit = {},
    connectivityMonitor: FirebaseConnectivityMonitor = remember { FirebaseConnectivityMonitor() },
    viewModel: VetoViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repo = VetoRepositoryFactory.create(
                    backendConfig = BackendConfig(environment = BackendEnvironment.PRODUCTION),
                    featureFlags = FeatureFlags(initialState = FeatureFlagState(useRemoteBackend = true)),
                    useFirestore = true
                )
                return VetoViewModel(repository = repo) as T
            }
        }
    )
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val clinicalCases by viewModel.clinicalCases.collectAsStateWithLifecycle()
    val trainings by viewModel.trainings.collectAsStateWithLifecycle()
    val listings by viewModel.marketplaceListings.collectAsStateWithLifecycle()
    val mentors by viewModel.mentors.collectAsStateWithLifecycle()
    val caseOfTheWeek by viewModel.caseOfTheWeek.collectAsStateWithLifecycle()
    val chats by viewModel.chats.collectAsStateWithLifecycle()
    val generalChats by viewModel.generalChats.collectAsStateWithLifecycle()
    val drugReferences by viewModel.drugReferences.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val verificationSubmissions by viewModel.verificationSubmissions.collectAsStateWithLifecycle()
    val unreadNotifs by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val unreadChats by viewModel.unreadChatsCount.collectAsStateWithLifecycle()
    val draftPost by viewModel.draftPost.collectAsStateWithLifecycle()
    val emergencyCases by viewModel.emergencyCases.collectAsStateWithLifecycle()
    val draftEmergencyCase by viewModel.draftEmergencyCase.collectAsStateWithLifecycle()
    val enrolledTrainingIds by viewModel.enrolledTrainingIds.collectAsStateWithLifecycle()
    val savedTrainingIds by viewModel.savedTrainingIds.collectAsStateWithLifecycle()
    val cmeProgress by viewModel.cmeProgress.collectAsStateWithLifecycle()
    val mentorshipRequests by viewModel.mentorshipRequests.collectAsStateWithLifecycle()
    val learningCases by viewModel.learningCases.collectAsStateWithLifecycle()
    val learningCaseProgress by viewModel.learningCaseProgress.collectAsStateWithLifecycle()
    val knowledgeArticles by viewModel.knowledgeArticles.collectAsStateWithLifecycle()
    val bookmarkedKnowledgeArticleIds by viewModel.bookmarkedKnowledgeArticleIds.collectAsStateWithLifecycle()
    val filteredClinics by viewModel.filteredClinics.collectAsStateWithLifecycle()
    val verificationPipelineState by viewModel.verificationPipelineState.collectAsStateWithLifecycle()
    val profilePhotoState by viewModel.profilePhotoState.collectAsStateWithLifecycle()
    val adminStats by viewModel.adminStats.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminVerificationQueue by viewModel.adminVerificationQueue.collectAsStateWithLifecycle()
    val adminModerationReports by viewModel.adminModerationReports.collectAsStateWithLifecycle()
    val adminAuditLogs by viewModel.adminAuditLogs.collectAsStateWithLifecycle()
    val adminAppSettings by viewModel.adminAppSettings.collectAsStateWithLifecycle()
    val isAdminLoading by viewModel.isAdminLoading.collectAsStateWithLifecycle()
    val badgeApplications by viewModel.badgeApplications.collectAsStateWithLifecycle()
    val badgeAuditLogs by viewModel.badgeAuditLogs.collectAsStateWithLifecycle()
    val publicBadgeProfiles by viewModel.publicBadgeProfiles.collectAsStateWithLifecycle()
    val isBadgeCenterLoading by viewModel.isBadgeCenterLoading.collectAsStateWithLifecycle()
    val postsSyncState by viewModel.postsSyncState.collectAsStateWithLifecycle()
    val clinicalCasesSyncState by viewModel.clinicalCasesSyncState.collectAsStateWithLifecycle()
    val followingUserIds by viewModel.followingUserIds.collectAsStateWithLifecycle()
    val blockedUserIds by viewModel.blockedUserIds.collectAsStateWithLifecycle()
    val mutedUserIds by viewModel.mutedUserIds.collectAsStateWithLifecycle()
    val reportedPostIds by viewModel.reportedPostIds.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val connectivityStatus by connectivityMonitor.status.collectAsStateWithLifecycle()

    val publicBadgeDirectoryList = remember(publicBadgeProfiles) {
        publicBadgeProfiles.values.toList()
    }
    val resolveUserBadges: (User) -> List<ProfessionalBadge> = { user ->
        viewModel.resolvePublicBadgesForUser(user)
    }
    val handleBadgeClick: (User, ProfessionalBadge) -> Unit = { owner, badge ->
        viewModel.openBadgeDetails(owner, badge)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var isConnectivityBannerDismissed by remember { mutableStateOf(false) }
    var previousConnectivityState by remember { mutableStateOf(connectivityStatus.state) }

    val offlineSnackbarText = stringResource(R.string.connectivity_snackbar_offline)
    val latencySnackbarText = stringResource(R.string.connectivity_snackbar_latency)
    val restoredSnackbarText = stringResource(R.string.connectivity_snackbar_restored)
    val retryLabelText = stringResource(R.string.connectivity_retry)

    val onRetryConnectivity: () -> Unit = {
        isConnectivityBannerDismissed = false
        coroutineScope.launch {
            connectivityMonitor.checkFirebaseConnectivity()
        }
        when (authState) {
            is com.example.models.AuthState.ProfileLoadError -> viewModel.retryProfileLoad()
            is com.example.models.AuthState.Authenticated -> viewModel.retryCloudSync()
            else -> Unit
        }
    }

    LaunchedEffect(connectivityStatus.isDeviceOnline) {
        viewModel.setNetworkOnline(connectivityStatus.isDeviceOnline)
    }

    LaunchedEffect(authState, postsSyncState, clinicalCasesSyncState, syncStatus) {
        connectivityMonitor.onAuthAndSyncSignals(
            authState = authState,
            syncStates = listOf(postsSyncState, clinicalCasesSyncState),
            syncStatus = syncStatus
        )
    }

    LaunchedEffect(connectivityMonitor, authState, connectivityStatus.isDeviceOnline) {
        if (!connectivityStatus.isDeviceOnline) return@LaunchedEffect
        while (isActive) {
            connectivityMonitor.checkFirebaseConnectivity()
            delay(connectivityMonitor.probeIntervalMs)
        }
    }

    LaunchedEffect(connectivityStatus.state) {
        val current = connectivityStatus.state
        val previous = previousConnectivityState
        previousConnectivityState = current
        isConnectivityBannerDismissed = false

        when (current) {
            FirebaseConnectivityState.OFFLINE -> {
                val res = snackbarHostState.showSnackbar(
                    message = offlineSnackbarText,
                    actionLabel = retryLabelText,
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    onRetryConnectivity()
                }
            }

            FirebaseConnectivityState.HIGH_LATENCY -> {
                val res = snackbarHostState.showSnackbar(
                    message = latencySnackbarText,
                    actionLabel = retryLabelText,
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    onRetryConnectivity()
                }
            }

            FirebaseConnectivityState.ONLINE -> {
                if (previous != FirebaseConnectivityState.ONLINE) {
                    snackbarHostState.showSnackbar(
                        message = restoredSnackbarText,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    // Status message snackbar trigger
    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Authentication Screen Gate
    if (authState !is com.example.models.AuthState.Authenticated) {
        val currentAuthState = authState
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                FirebaseConnectivityBanner(
                    status = connectivityStatus,
                    visible = !isConnectivityBannerDismissed,
                    onRetry = onRetryConnectivity,
                    onDismiss = { isConnectivityBannerDismissed = true },
                    modifier = Modifier.statusBarsPadding()
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (currentAuthState is com.example.models.AuthState.ProfileLoadError) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = VetoCardBackground,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VetoCardBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .testTag("profile_load_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.profile_load_error_title),
                            style = VetoTypography.sectionHeading,
                            color = VetoTextHeading,
                            textAlign = TextAlign.Center
                        )
                        currentAuthState.email?.takeIf { it.isNotBlank() }?.let { signedEmail ->
                            Text(
                                text = signedEmail,
                                style = VetoTypography.label,
                                color = VetoPrimary,
                                textAlign = TextAlign.Center
                            )
                        }
                        Text(
                            text = currentAuthState.message,
                            style = VetoTypography.body,
                            color = VetoTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.signOut() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_sign_out_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.profile_load_sign_out),
                                    style = VetoTypography.button
                                )
                            }
                            Button(
                                onClick = { viewModel.retryProfileLoad() },
                                enabled = !uiState.isAuthLoading && currentAuthState.canRetry,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VetoPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_retry_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.profile_load_retry),
                                    style = VetoTypography.button,
                                    color = Color.White
                                )
                            }
                        }
                        TextButton(
                            onClick = { viewModel.openSessionDiagnostics() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_load_diagnostics_btn")
                        ) {
                            Text(
                                text = stringResource(R.string.diagnostics_button_title),
                                style = VetoTypography.compactButton,
                                color = VetoPrimary
                            )
                        }
                    }
                }
            }
                        if (uiState.isDiagnosticsDialogOpen) {
                            val copiedMessage = stringResource(R.string.diagnostics_copied_msg)
                            SessionDiagnosticsDialog(
                                report = uiState.diagnosticReport,
                                isRunning = uiState.isRunningDiagnostics,
                                onRefresh = { viewModel.refreshSessionDiagnostics() },
                                onDismiss = { viewModel.closeSessionDiagnostics() },
                                onReportCopied = {
                                    viewModel.setStatusMessage(copiedMessage)
                                }
                            )
                        }
                    } else if (currentAuthState is com.example.models.AuthState.Authenticating &&
                        uiState.authScreenMode == com.example.ui.viewmodel.AuthScreenMode.LOGIN &&
                        !uiState.isAuthLoading
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = 360.dp)
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                color = VetoCardBackground,
                                border = androidx.compose.foundation.BorderStroke(1.dp, VetoCardBorder),
                                shadowElevation = 2.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(color = VetoPrimary)
                                    Text(
                                        text = "Restoring your VETO session...",
                                        style = VetoTypography.body,
                                        fontWeight = FontWeight.Medium,
                                        color = VetoTextHeading,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        when (uiState.authScreenMode) {
                            com.example.ui.viewmodel.AuthScreenMode.LOGIN -> {
                                com.example.ui.screens.auth.LoginScreen(
                                    isLoading = uiState.isAuthLoading,
                                    errorMessage = uiState.authErrorMessage,
                                    onLoginSubmit = { email, pass -> viewModel.signIn(email, pass) },
                                    onNavigateToRegister = { viewModel.setAuthScreenMode(com.example.ui.viewmodel.AuthScreenMode.REGISTER) },
                                    onNavigateToForgotPassword = { viewModel.setAuthScreenMode(com.example.ui.viewmodel.AuthScreenMode.FORGOT_PASSWORD) },
                                    onQuickDemoLogin = { email -> viewModel.quickDemoLogin(email) },
                                    showDemoAccounts = false
                                )
                            }
                            com.example.ui.viewmodel.AuthScreenMode.REGISTER -> {
                                BackHandler { viewModel.setAuthScreenMode(com.example.ui.viewmodel.AuthScreenMode.LOGIN) }
                                com.example.ui.screens.auth.RegisterScreen(
                                    isLoading = uiState.isAuthLoading,
                                    errorMessage = uiState.authErrorMessage,
                                    onRegisterSubmit = { params -> viewModel.signUp(params) },
                                    onNavigateToLogin = { viewModel.setAuthScreenMode(com.example.ui.viewmodel.AuthScreenMode.LOGIN) }
                                )
                            }
                            com.example.ui.viewmodel.AuthScreenMode.FORGOT_PASSWORD -> {
                                BackHandler { viewModel.setAuthScreenMode(com.example.ui.viewmodel.AuthScreenMode.LOGIN) }
                                com.example.ui.screens.auth.ForgotPasswordScreen(
                                    isLoading = uiState.isAuthLoading,
                                    errorMessage = uiState.authErrorMessage,
                                    onResetSubmit = { email -> viewModel.sendPasswordReset(email) },
                                    onNavigateBack = { viewModel.setAuthScreenMode(com.example.ui.viewmodel.AuthScreenMode.LOGIN) }
                                )
                            }
                        }
                    }
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
            )
        }
        return
    }

    val isConnectivityBannerShowing = !isConnectivityBannerDismissed &&
        connectivityStatus.state != FirebaseConnectivityState.ONLINE

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (uiState.currentTab != VetoTab.HOME) {
                VetoTopBar(
                    title = "Veto",
                    userInitials = currentUser.avatarInitials,
                    userName = currentUser.name,
                    userAvatarUrl = currentUser.avatarUrl,
                    unreadNotifs = unreadNotifs,
                    unreadChats = unreadChats,
                    onNotificationsClick = { viewModel.setNotificationsOpen(true) },
                    onChatClick = { viewModel.setChatListOpen(true) },
                    onAiAssistantClick = { viewModel.setAiAssistantOpen(true) },
                    onProfileClick = { viewModel.selectTab(VetoTab.PROFILE) }
                )
            }
        },
        bottomBar = {
            VetoBottomNavigation(
                currentTab = uiState.currentTab,
                onTabSelected = { viewModel.selectTab(it) },
                onAiAssistantClick = { viewModel.setAiAssistantOpen(true) },
                isAiOpen = uiState.isAiAssistantOpen
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            FirebaseConnectivityBanner(
                status = connectivityStatus,
                visible = !isConnectivityBannerDismissed,
                onRetry = onRetryConnectivity,
                onDismiss = { isConnectivityBannerDismissed = true },
                modifier = if (uiState.currentTab == VetoTab.HOME) Modifier.statusBarsPadding() else Modifier
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Crossfade(
                    targetState = uiState.currentTab,
                    label = "VetoTabCrossfade"
                ) { tab ->
                when (tab) {
                    VetoTab.HOME -> {
                        HomeScreen(
                            currentUser = currentUser,
                            posts = posts,
                            clinicalCases = clinicalCases,
                            caseOfTheWeek = caseOfTheWeek,
                            searchQuery = uiState.searchQuery,
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            onTabSelected = { viewModel.selectTab(it) },
                            onCreatePostClick = { viewModel.setCreatePostOpen(true) },
                            onCreateCaseClick = { viewModel.setCreateCaseOpen(true) },
                            onCalculatorsClick = { viewModel.setCalculatorsOpen(true) },
                            onMentorshipClick = { viewModel.setMentorshipOpen(true) },
                            onCaseOfTheWeekClick = { viewModel.setCaseOfTheWeekOpen(true) },
                            onVerificationClick = { viewModel.setVerificationStatusOpen(true) },
                            onCaseClick = { viewModel.openCaseDetails(it) },
                            onLikePost = { viewModel.toggleLikePost(it) },
                            onSavePost = { viewModel.toggleSavePost(it) },
                            onVotePoll = { postId, optId -> viewModel.votePollOption(postId, optId) },
                            onCommentPost = { id, text -> viewModel.addCommentToPost(id, text) },
                            onLikeCase = { viewModel.toggleLikeCase(it) },
                            onSaveCase = { viewModel.toggleSaveCase(it) },
                            onEmergencyClick = { viewModel.openEmergencyHub() },
                            onClinicsDirectoryClick = { viewModel.setClinicDirectoryOpen(true) },
                            onSharedCasesFeedClick = { viewModel.openSharedClinicalCasesFeed() },
                            publicBadgeDirectory = publicBadgeDirectoryList,
                            badgeResolver = resolveUserBadges,
                            onBadgeClick = handleBadgeClick,
                            onNominateColleagueClick = { viewModel.openDistinguishedNomination(it) },
                            trainings = trainings,
                            marketplaceListings = listings,
                            selectedFilter = uiState.homeFeedFilter,
                            onFilterSelected = { viewModel.setHomeFeedFilter(it) },
                            followingUserIds = followingUserIds,
                            blockedUserIds = blockedUserIds,
                            mutedUserIds = mutedUserIds,
                            reportedPostIds = reportedPostIds,
                            postsSyncState = postsSyncState,
                            clinicalCasesSyncState = clinicalCasesSyncState,
                            unreadNotifs = unreadNotifs,
                            unreadChats = unreadChats,
                            applyStatusBarPadding = !isConnectivityBannerShowing,
                            onNotificationsClick = { viewModel.setNotificationsOpen(true) },
                            onMessagesClick = { viewModel.setChatListOpen(true) },
                            onAiAssistantClick = { viewModel.setAiAssistantOpen(true) },
                            onProfileClick = { viewModel.selectTab(VetoTab.PROFILE) },
                            onPostClick = { viewModel.openPostDetails(it) },
                            onTrainingClick = { viewModel.openTrainingDetails(it) },
                            onListingClick = { viewModel.openListingDetails(it) },
                            onRefreshFeed = { viewModel.refreshHomeFeed() },
                            onReportPost = { viewModel.openReportDialog(it) },
                            onBlockUser = { viewModel.promptBlockUser(it) },
                            onMuteUser = { viewModel.muteUser(it) },
                            onDeletePost = { viewModel.promptDeletePost(it) }
                        )
                    }

                    VetoTab.COMMUNITY -> {
                        CommunityScreen(
                            subTab = uiState.communitySubTab,
                            onSubTabSelected = { viewModel.selectCommunitySubTab(it) },
                            selectedSpecies = uiState.selectedSpeciesFilter,
                            onSpeciesSelected = { viewModel.setSpeciesFilter(it) },
                            selectedHashtag = uiState.selectedHashtagFilter,
                            onHashtagSelected = { viewModel.setHashtagFilter(it) },
                            selectedCategory = uiState.selectedCategoryFilter,
                            onCategorySelected = { viewModel.setCategoryFilter(it) },
                            posts = posts,
                            clinicalCases = clinicalCases,
                            searchQuery = uiState.searchQuery,
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            onClearFilters = { viewModel.clearAllCommunityFilters() },
                            onCreatePostClick = { viewModel.setCreatePostOpen(true) },
                            onCreateCaseClick = { viewModel.setCreateCaseOpen(true) },
                            onCalculatorsClick = { viewModel.setCalculatorsOpen(true) },
                            onMentorshipClick = { viewModel.setMentorshipOpen(true) },
                            onCaseOfTheWeekClick = { viewModel.setCaseOfTheWeekOpen(true) },
                            onPostClick = { viewModel.openPostDetails(it) },
                            onCaseClick = { viewModel.openCaseDetails(it) },
                            onLikePost = { viewModel.toggleLikePost(it) },
                            onSavePost = { viewModel.toggleSavePost(it) },
                            onVotePoll = { postId, optId -> viewModel.votePollOption(postId, optId) },
                            onCommentPost = { id, text -> viewModel.addCommentToPost(id, text) },
                            onReportPost = { post -> viewModel.openReportDialog(post) },
                            onPromptBlockUser = { user -> viewModel.promptBlockUser(user) },
                            onMuteUser = { authorId -> viewModel.muteUser(authorId) },
                            onPromptDeletePost = { postId -> viewModel.promptDeletePost(postId) },
                            onLikeCase = { viewModel.toggleLikeCase(it) },
                            onSaveCase = { viewModel.toggleSaveCase(it) },
                            onCaseChatClick = { c ->
                                viewModel.openCaseChat(c)
                            },
                            currentUserId = currentUser.id,
                            onSharedCasesFeedClick = { viewModel.openSharedClinicalCasesFeed() },
                            badgeResolver = resolveUserBadges,
                            onBadgeClick = handleBadgeClick
                        )
                    }

                    VetoTab.TRAINING -> {
                        TrainingScreen(
                            trainings = trainings,
                            enrolledTrainingIds = enrolledTrainingIds,
                            savedTrainingIds = savedTrainingIds,
                            cmeProgress = cmeProgress,
                            mentors = mentors,
                            mentorshipRequests = mentorshipRequests,
                            learningCases = learningCases,
                            learningCaseProgress = learningCaseProgress,
                            knowledgeArticles = knowledgeArticles,
                            bookmarkedKnowledgeArticleIds = bookmarkedKnowledgeArticleIds,
                            selectedSubTab = uiState.learningHubSubTab,
                            onSubTabSelected = { viewModel.setLearningHubSubTab(it) },
                            selectedCategory = uiState.selectedTrainingCategory,
                            onCategorySelected = { viewModel.setTrainingCategory(it) },
                            selectedKnowledgeCategory = uiState.selectedKnowledgeCategory,
                            onKnowledgeCategorySelected = { viewModel.setKnowledgeCategory(it) },
                            onTrainingClick = { viewModel.openTrainingDetails(it) },
                            onBookTraining = { viewModel.toggleBookTraining(it) },
                            onSaveTraining = { viewModel.toggleSaveTraining(it) },
                            onLearningCaseClick = { viewModel.openLearningCase(it) },
                            onKnowledgeArticleClick = { viewModel.openKnowledgeArticle(it) },
                            onToggleBookmarkArticle = { viewModel.toggleBookmarkKnowledgeArticle(it) },
                            onMentorClick = { viewModel.openMentorDetails(it) },
                            onRequestMentorshipClick = { viewModel.openRequestMentorshipDialog(it) },
                            onCertificateClick = { viewModel.openCertificateViewer(it) },
                            onFindTrainingVenues = { viewModel.setClinicDirectoryOpen(true) },
                            onRegisterTrainingClick = { viewModel.setRegisterTrainingOpen(true) },
                            currentUser = currentUser
                        )
                    }

                    VetoTab.MARKETPLACE -> {
                        MarketplaceScreen(
                            listings = listings,
                            currentUserId = currentUser.id,
                            selectedTab = uiState.marketplaceTab,
                            onTabSelected = { viewModel.setMarketplaceTab(it) },
                            selectedCategory = uiState.selectedMarketplaceCategory,
                            onCategorySelected = { viewModel.setMarketplaceCategory(it) },
                            selectedCondition = uiState.selectedMarketplaceCondition,
                            onConditionSelected = { viewModel.setMarketplaceConditionFilter(it) },
                            selectedSort = uiState.selectedMarketplaceSort,
                            selectedSellerType = uiState.selectedSellerTypeFilter,
                            minPrice = uiState.marketplaceMinPrice,
                            maxPrice = uiState.marketplaceMaxPrice,
                            onOpenFilterSheet = { viewModel.setMarketplaceFilterSheetOpen(true) },
                            onCreateListingClick = { viewModel.setCreateListingOpen(true) },
                            onListingClick = { viewModel.openListingDetails(it) },
                            onSaveListing = { viewModel.toggleSaveListing(it) },
                            onContactSeller = { listing ->
                                viewModel.openInquirySheet(listing)
                            }
                        )
                    }

                    VetoTab.PROFILE -> {
                        ProfileScreen(
                            user = currentUser,
                            cases = clinicalCases,
                            posts = posts,
                            onCaseClick = { viewModel.openCaseDetails(it) },
                            onLikePost = { viewModel.toggleLikePost(it) },
                            onSavePost = { viewModel.toggleSavePost(it) },
                            onLikeCase = { viewModel.toggleLikeCase(it) },
                            onSaveCase = { viewModel.toggleSaveCase(it) },
                            onEditProfileClick = { viewModel.setEditProfileOpen(true) },
                            onEditPhotoClick = { viewModel.openProfilePhotoEditor() },
                            photoFeedbackMessage = profilePhotoState.successMessage,
                            photoErrorMessage = profilePhotoState.errorMessage,
                            isPhotoUpdating = profilePhotoState.isUploading || profilePhotoState.isRemoving,
                            onDismissPhotoFeedback = { viewModel.clearProfilePhotoFeedback() },
                            onSignOutClick = { viewModel.signOut() },
                            onRequestVerificationClick = { viewModel.setVerificationStatusOpen(true) },
                            onCalculatorsClick = { viewModel.setCalculatorsOpen(true) },
                            onMentorshipClick = { viewModel.setMentorshipOpen(true) },
                            onRegisterClinicClick = { viewModel.setRegisterClinicOpen(true) },
                            onOpenOwnerDashboardClick = { viewModel.setOwnerDashboardOpen(true) },
                            onRunDiagnosticsClick = { viewModel.openSessionDiagnostics() },
                            appearanceMode = appearanceMode,
                            onAppearanceModeSelected = onAppearanceModeSelected,
                            appTheme = appTheme,
                            onAppThemeSelected = onAppThemeSelected,
                            resolvedBadges = resolveUserBadges(currentUser),
                            onBadgeClick = { badge -> viewModel.openBadgeDetails(currentUser, badge) },
                            onOpenBadgeApplicationClick = { viewModel.openBadgeApplication() },
                            onOpenVerificationCenterClick = { viewModel.openVerificationCenter() }
                        )
                    }
                }
            }
        }
        }
    }

    // Modal Sheets
    // Edit Profile Sheet
    if (uiState.isEditProfileOpen) {
        EditProfileSheet(
            user = currentUser,
            onDismiss = { viewModel.setEditProfileOpen(false) },
            onSaveProfile = { updatedUser ->
                viewModel.updateProfile(updatedUser)
            },
            onEditPhotoClick = { viewModel.openProfilePhotoEditor() }
        )
    }

    // Profile Photo Upload / Preview / Remove Dialog
    if (profilePhotoState.isDialogOpen) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val updatedSuccessText = androidx.compose.ui.res.stringResource(id = com.example.R.string.profile_photo_updated_success)
        val removedSuccessText = androidx.compose.ui.res.stringResource(id = com.example.R.string.profile_photo_removed_success)
        com.example.ui.screens.ProfilePhotoDialog(
            user = currentUser,
            state = profilePhotoState,
            onImageSelected = { uri -> viewModel.onProfilePhotoSelected(context, uri) },
            onSaveClick = { viewModel.saveSelectedProfilePhoto(updatedSuccessText) },
            onRemoveClick = { viewModel.removeCurrentProfilePhoto(removedSuccessText) },
            onCancelClick = { viewModel.closeProfilePhotoEditor() }
        )
    }

    // Verification Status Full Modal Screen
    if (uiState.isVerificationStatusOpen) {
        VerificationStatusScreen(
            user = currentUser,
            submission = verificationSubmissions.firstOrNull(),
            onNavigateBack = { viewModel.setVerificationStatusOpen(false) },
            onRequestVerificationClick = {
                viewModel.setVerificationStatusOpen(false)
                viewModel.setVerificationRequestOpen(true)
            }
        )
    }

    // Shared Clinical Cases Community Feed Screen (Firestore-backed cases & peer posts)
    if (uiState.isSharedClinicalCasesOpen) {
        SharedClinicalCasesFeedScreen(
            clinicalCases = clinicalCases,
            posts = posts,
            casesSyncState = clinicalCasesSyncState,
            postsSyncState = postsSyncState,
            selectedTab = uiState.sharedCasesFeedTab,
            selectedSpecies = uiState.sharedCasesSpeciesFilter,
            selectedSort = uiState.sharedCasesSort,
            searchQuery = uiState.sharedCasesSearchQuery,
            currentUserId = currentUser.id,
            onBack = { viewModel.closeSharedClinicalCasesFeed() },
            onTabSelected = { viewModel.setSharedCasesFeedTab(it) },
            onSpeciesSelected = { viewModel.setSharedCasesSpeciesFilter(it) },
            onSortSelected = { viewModel.setSharedCasesSort(it) },
            onSearchQueryChange = { viewModel.setSharedCasesSearchQuery(it) },
            onClearFilters = { viewModel.clearSharedCasesFilters() },
            onRefreshFeed = { viewModel.refreshSharedClinicalCasesFeed() },
            onPublishCaseClick = { viewModel.setCreateCaseOpen(true) },
            onPublishPostClick = { viewModel.setCreatePostOpen(true) },
            onCaseClick = { viewModel.openCaseDetails(it) },
            onLikeCase = { viewModel.toggleLikeCase(it) },
            onSaveCase = { viewModel.toggleSaveCase(it) },
            onCaseChatClick = { viewModel.openCaseChat(it) },
            onPostClick = { viewModel.openPostDetails(it) },
            onLikePost = { viewModel.toggleLikePost(it) },
            onSavePost = { viewModel.toggleSavePost(it) },
            onVotePoll = { postId, optId -> viewModel.votePollOption(postId, optId) },
            onCommentPost = { postId, text -> viewModel.addCommentToPost(postId, text) },
            onReportPost = { viewModel.openReportDialog(it) },
            onPromptBlockUser = { viewModel.promptBlockUser(it) },
            onMuteUser = { viewModel.muteUser(it) },
            onPromptDeletePost = { viewModel.promptDeletePost(it) },
            badgeResolver = resolveUserBadges,
            onBadgeClick = handleBadgeClick
        )
    }

    // Clinical Case Detail Record
    uiState.selectedCase?.let { case ->
        val liveCase = clinicalCases.find { it.id == case.id } ?: case
        ClinicalCaseDetailSheet(
            case = liveCase,
            onDismiss = { viewModel.closeCaseDetails() },
            onLikeClick = { viewModel.toggleLikeCase(liveCase.id) },
            onSaveClick = { viewModel.toggleSaveCase(liveCase.id) },
            onAddComment = { text -> viewModel.addCommentToCase(liveCase.id, text) },
            onOpenCaseChat = {
                viewModel.openCaseChat(liveCase)
            },
            badgeResolver = resolveUserBadges,
            onBadgeClick = handleBadgeClick
        )
    }

    // Post Detail Discussion Sheet (Full comment thread + 1-level replies + likes)
    uiState.selectedPostForDetails?.let { detailPost ->
        val livePost = posts.find { it.id == detailPost.id } ?: detailPost
        PostDetailSheet(
            post = livePost,
            currentUserId = currentUser.id,
            replyingToComment = uiState.replyingToComment,
            onDismiss = { viewModel.closePostDetails() },
            onLikePost = { viewModel.toggleLikePost(livePost.id) },
            onSavePost = { viewModel.toggleSavePost(livePost.id) },
            onVotePoll = { optId -> viewModel.votePollOption(livePost.id, optId) },
            onAddComment = { text, parentId, refs -> viewModel.addCommentToPost(livePost.id, text, parentId, refs) },
            onDeleteComment = { commentId -> viewModel.deleteComment(livePost.id, commentId) },
            onToggleLikeComment = { commentId -> viewModel.toggleLikeComment(livePost.id, commentId) },
            onSetReplyingTo = { comment -> viewModel.setReplyingToComment(comment) },
            onHashtagClick = { tag ->
                viewModel.closePostDetails()
                viewModel.setHashtagFilter(tag)
            },
            onFollowToggle = { viewModel.toggleFollowUser(livePost.author.id) },
            onReportPost = {
                viewModel.openReportDialog(livePost)
            },
            onBlockUser = {
                viewModel.promptBlockUser(livePost.author)
            },
            onMuteUser = {
                viewModel.muteUser(livePost.author.id)
            },
            onDeletePost = if (livePost.author.id == currentUser.id) {
                { viewModel.promptDeletePost(livePost.id) }
            } else null,
            badgeResolver = resolveUserBadges,
            onBadgeClick = handleBadgeClick
        )
    }

    // Report Post Dialog
    uiState.reportDialogOpenForPost?.let { postToReport ->
        ReportPostDialog(
            post = postToReport,
            onDismiss = { viewModel.closeReportDialog() },
            onConfirmReport = { reason, details ->
                viewModel.reportPost(postToReport.id, reason, details)
            }
        )
    }

    // Prompt Block User Confirmation Dialog
    uiState.confirmBlockUser?.let { userToBlock ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissBlockUserPrompt() },
            title = { Text("Block Dr. ${userToBlock.name}?", style = VetoTypography.sectionHeading, color = VetoTextHeading) },
            text = { Text("You will no longer see posts, comments, or clinical cases from this practitioner.", style = VetoTypography.body, color = VetoTextSecondary) },
            confirmButton = {
                Button(
                    onClick = { viewModel.blockUser(userToBlock.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Block Colleague", style = VetoTypography.compactButton, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissBlockUserPrompt() },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Cancel", style = VetoTypography.compactButton, color = VetoTextSecondary)
                }
            }
        )
    }

    // Prompt Delete Post Confirmation Dialog
    uiState.confirmDeletePostId?.let { postIdToDelete ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeletePostPrompt() },
            title = { Text("Delete Post?", style = VetoTypography.sectionHeading, color = VetoTextHeading) },
            text = { Text("Are you sure you want to remove this post and all associated peer comments?", style = VetoTypography.body, color = VetoTextSecondary) },
            confirmButton = {
                Button(
                    onClick = { viewModel.deletePost(postIdToDelete) },
                    colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Delete", style = VetoTypography.compactButton, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissDeletePostPrompt() },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Cancel", style = VetoTypography.compactButton, color = VetoTextSecondary)
                }
            }
        )
    }

    // Create Post Sheet (Supports formats, polls, citations, draft preservation)
    if (uiState.isCreatePostOpen) {
        CreatePostSheet(
            draftPost = draftPost,
            onDismiss = { viewModel.setCreatePostOpen(false) },
            onSaveDraft = { title, content, cat, pt, tags, pollOpts ->
                viewModel.saveDraftPost(title, content, cat, pt, tags, pollOpts)
            },
            onSubmit = { title, content, tags, category, postType, pollOpts, refs ->
                viewModel.createPost(title, content, tags, category, postType, pollOpts, refs)
                viewModel.clearDraftPost()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Post published to Veterinary Community")
                }
            }
        )
    }

    // Create Case Sheet
    if (uiState.isCreateCaseOpen) {
        CreateCaseSheet(
            onDismiss = { viewModel.setCreateCaseOpen(false) },
            onSubmit = { title, species, breed, age, sex, chiefComplaint, medicalHistory, signs, physicalExam, labResults, diffs, treatment, question, tags ->
                viewModel.createClinicalCase(
                    title, species, breed, age, sex,
                    chiefComplaint, medicalHistory, signs,
                    physicalExam, labResults, diffs,
                    treatment, question, tags
                )
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Clinical medical case record published")
                }
            }
        )
    }

    // Create or Edit Marketplace Listing Sheet
    if (uiState.isCreateListingOpen || uiState.editListingTarget != null) {
        CreateMarketplaceListingSheet(
            existingListing = uiState.editListingTarget,
            onDismiss = {
                viewModel.setCreateListingOpen(false)
                viewModel.closeEditListing()
            },
            onSubmit = { title, description, price, condition, category, location, brand, model, year, isNeg, isPriceReq, sellerType, brandModel, contactPref ->
                if (uiState.editListingTarget != null) {
                    val updated = uiState.editListingTarget!!.copy(
                        title = title,
                        description = description,
                        price = price,
                        condition = condition,
                        category = category,
                        location = location,
                        brand = brand,
                        model = model,
                        manufacturingYear = year,
                        isNegotiable = isNeg,
                        isPriceOnRequest = isPriceReq,
                        sellerType = sellerType,
                        brandModel = brandModel,
                        contactPreference = contactPref
                    )
                    viewModel.updateListing(updated)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Equipment listing updated")
                    }
                } else {
                    viewModel.createMarketplaceListing(
                        title = title,
                        description = description,
                        price = price,
                        condition = condition,
                        category = category,
                        location = location,
                        brand = brand,
                        model = model,
                        manufacturingYear = year,
                        isNegotiable = isNeg,
                        isPriceOnRequest = isPriceReq,
                        sellerType = sellerType,
                        brandModel = brandModel,
                        contactPreference = contactPref
                    )
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Marketplace equipment listing published")
                    }
                }
            }
        )
    }

    // Marketplace Detail Sheet
    uiState.selectedListingForDetail?.let { detailListing ->
        val liveListing = listings.find { it.id == detailListing.id } ?: detailListing
        MarketplaceDetailSheet(
            listing = liveListing,
            currentUserId = currentUser.id,
            onDismiss = { viewModel.closeListingDetails() },
            onSaveClick = { viewModel.toggleSaveListing(liveListing.id) },
            onContactSeller = {
                viewModel.openInquirySheet(liveListing)
            },
            onReportListing = {
                viewModel.openReportListingDialog(liveListing)
            },
            onBlockSeller = {
                viewModel.promptBlockUser(liveListing.seller)
            },
            onEditListing = {
                viewModel.openEditListing(liveListing)
            },
            onDeleteListing = {
                viewModel.promptDeleteListing(liveListing.id)
            },
            onToggleStatus = { newStatus ->
                viewModel.updateListingStatus(liveListing.id, newStatus)
            }
        )
    }

    // Marketplace Inquiry Sheet
    uiState.inquiryListingTarget?.let { listingToInquire ->
        MarketplaceInquirySheet(
            listing = listingToInquire,
            onDismiss = { viewModel.closeInquirySheet() },
            onSendInquiry = { message, offer, phone, email ->
                viewModel.sendMarketplaceInquiry(listingToInquire.id, message, offer, phone, email)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Inquiry sent to ${listingToInquire.sellerName}")
                }
            }
        )
    }

    // Marketplace Filter Sheet
    if (uiState.isMarketplaceFilterSheetOpen) {
        MarketplaceFilterSheet(
            selectedCategory = uiState.selectedMarketplaceCategory,
            selectedCondition = uiState.selectedMarketplaceCondition,
            selectedSort = uiState.selectedMarketplaceSort,
            selectedSellerType = uiState.selectedSellerTypeFilter,
            minPrice = uiState.marketplaceMinPrice,
            maxPrice = uiState.marketplaceMaxPrice,
            onDismiss = { viewModel.setMarketplaceFilterSheetOpen(false) },
            onApplyFilters = { cat, cond, sort, sType, minP, maxP ->
                viewModel.setMarketplaceCategory(cat)
                viewModel.setMarketplaceConditionFilter(cond)
                viewModel.setMarketplaceSort(sort)
                viewModel.setMarketplaceSellerTypeFilter(sType)
                viewModel.setMarketplacePriceRange(minP, maxP)
            },
            onResetFilters = {
                viewModel.resetMarketplaceFilters()
            }
        )
    }

    // Marketplace Report Listing Dialog
    uiState.reportListingTarget?.let { listingToReport ->
        MarketplaceReportDialog(
            listing = listingToReport,
            onDismiss = { viewModel.closeReportListingDialog() },
            onConfirmReport = { reason, details ->
                viewModel.reportMarketplaceListing(listingToReport.id, reason, details)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Listing reported to trust & safety committee")
                }
            }
        )
    }

    // Prompt Delete Listing Confirmation Dialog
    uiState.confirmDeleteListingId?.let { listingIdToDelete ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeleteListingPrompt() },
            title = { Text("Delete Equipment Listing?", style = VetoTypography.sectionHeading, color = VetoTextHeading) },
            text = { Text("Are you sure you want to remove this equipment listing from the marketplace?", style = VetoTypography.body, color = VetoTextSecondary) },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteListing(listingIdToDelete) },
                    colors = ButtonDefaults.buttonColors(containerColor = VetoError),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Delete", style = VetoTypography.compactButton, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissDeleteListingPrompt() },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Cancel", style = VetoTypography.compactButton, color = VetoTextSecondary)
                }
            }
        )
    }

    // Veterinary Calculators Suite
    if (uiState.isCalculatorsOpen) {
        CalculatorsSheet(
            drugReferences = drugReferences,
            onDismiss = { viewModel.setCalculatorsOpen(false) }
        )
    }

    // Mentorship Hub
    if (uiState.isMentorshipOpen) {
        MentorshipSheet(
            mentors = mentors,
            onDismiss = { viewModel.setMentorshipOpen(false) },
            onRequestMentorship = { mentorId, focusArea, goalNotes ->
                viewModel.requestMentorship(mentorId, focusArea, goalNotes)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Mentorship application submitted to specialist")
                }
            }
        )
    }

    // Case of the Week Diagnostic Challenge
    if (uiState.isCaseOfTheWeekOpen) {
        CaseOfTheWeekSheet(
            challenge = caseOfTheWeek,
            onDismiss = { viewModel.setCaseOfTheWeekOpen(false) },
            onSubmitDiagnosis = { challengeId, diffs, rationale ->
                viewModel.submitCaseOfTheWeekAnswer(challengeId, diffs, rationale)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Diagnostic submission recorded! XP updated.")
                }
            }
        )
    }

    // AI Professional Identity Verification Workflow
    if (uiState.isVerificationRequestOpen) {
        ProfessionalVerificationScreen(
            pipelineState = verificationPipelineState,
            onSelectExpectedDocumentType = { viewModel.setExpectedDocumentType(it) },
            onProcessDocumentBytes = { viewModel.processVerificationDocumentBytes(it) },
            onResetDraft = { viewModel.resetVerificationDraft() },
            onSubmitVerification = { name, inst, regNo, year, notes ->
                viewModel.submitAiVerificationDocument(name, inst, regNo, year, notes)
            },
            onNavigateBack = { viewModel.setVerificationRequestOpen(false) }
        )
    }

    // Owner / Admin / Moderator Governance Console
    if (uiState.isOwnerDashboardOpen) {
        OwnerDashboardScreen(
            currentUser = currentUser,
            stats = adminStats,
            users = adminUsers,
            verificationQueue = adminVerificationQueue,
            moderationReports = adminModerationReports,
            auditLogs = adminAuditLogs,
            appSettings = adminAppSettings,
            isLoading = isAdminLoading,
            onRefresh = { viewModel.refreshAdminDashboard() },
            onLoadPrivateImage = { path -> viewModel.loadPrivateVerificationImage(path) },
            onReviewVerification = { sub, decision, reason ->
                viewModel.reviewVerificationRequest(sub, decision, reason)
            },
            onSuspendUser = { user, reason -> viewModel.suspendUserAccount(user, reason) },
            onReactivateUser = { user -> viewModel.reactivateUserAccount(user) },
            onAssignRole = { user, role -> viewModel.assignUserRole(user, role) },
            onModerateContent = { report, remove, note ->
                viewModel.moderateReportedContent(report, remove, note)
            },
            onUpdateSettings = { settings -> viewModel.updateAdminSettings(settings) },
            onNavigateBack = { viewModel.setOwnerDashboardOpen(false) },
            onOpenVerificationCenterClick = {
                viewModel.setOwnerDashboardOpen(false)
                viewModel.openVerificationCenter()
            }
        )
    }

    // Dedicated Clinical Case Discussion Thread (isolated from general chat list & unread count)
    val activeCaseId = uiState.activeCaseDiscussionCaseId
    val activeCaseChat = uiState.activeCaseDiscussionChat
    if (activeCaseId != null && activeCaseChat != null) {
        val liveCase = clinicalCases.find { it.id == activeCaseId }
        val liveDiscussionChat = chats.find { it.id == activeCaseChat.id } ?: activeCaseChat
        if (liveCase != null) {
            CaseDiscussionSheet(
                clinicalCase = liveCase,
                conversation = liveDiscussionChat,
                currentUser = currentUser,
                onDismiss = { viewModel.closeCaseDiscussion() },
                onSendMessage = { text ->
                    viewModel.sendCaseDiscussionMessage(
                        caseId = liveCase.id,
                        chatId = liveDiscussionChat.id,
                        text = text
                    )
                },
                onUpdateAccess = { mode, allowedIds ->
                    viewModel.updateCaseDiscussionAccess(liveCase.id, mode, allowedIds)
                },
                badgeResolver = resolveUserBadges,
                onBadgeClick = handleBadgeClick
            )
        }
    }

    // Chat Sheet (General Conversations & Active Consultation — excludes case discussions)
    if (uiState.isChatListOpen || uiState.selectedChat != null) {
        val liveSelectedChat = uiState.selectedChat?.let { sel -> generalChats.find { it.id == sel.id } ?: sel }
        ChatSheet(
            chats = generalChats,
            selectedChat = liveSelectedChat,
            selectedTab = uiState.selectedChatTab,
            searchQuery = uiState.chatListSearchQuery,
            currentUserId = currentUser.id,
            replyingToMessage = uiState.replyingToMessage,
            editingMessage = uiState.editingMessage,
            onSelectChat = { viewModel.openChat(it) },
            onTabSelected = { viewModel.setChatListTab(it) },
            onSearchQueryChange = { viewModel.setChatListSearchQuery(it) },
            onBackToList = {
                viewModel.closeChat()
                viewModel.setChatListOpen(true)
            },
            onSendMessage = { chatId, text -> viewModel.sendChatMessage(chatId, text, uiState.replyingToMessage?.id) },
            onEditMessage = { msgId, newContent ->
                liveSelectedChat?.let { conv ->
                    viewModel.editChatMessage(conv.id, msgId, newContent)
                }
            },
            onDeleteMessage = { msgId ->
                liveSelectedChat?.let { conv ->
                    viewModel.deleteChatMessage(conv.id, msgId)
                }
            },
            onReportMessage = { msgId, reason, details ->
                liveSelectedChat?.let { conv ->
                    viewModel.reportChatMessage(msgId, conv.id, reason, details)
                }
            },
            onSetReplyingMessage = { viewModel.setReplyingToMessage(it) },
            onSetEditingMessage = { viewModel.setEditingMessage(it) },
            onSaveDraft = { draft ->
                liveSelectedChat?.let { conv ->
                    viewModel.saveChatDraft(conv.id, draft)
                }
            },
            onMuteToggle = {
                liveSelectedChat?.let { conv ->
                    if (conv.isMuted) viewModel.unmuteConversation(conv.id) else viewModel.muteConversation(conv.id)
                }
            },
            onArchiveToggle = {
                liveSelectedChat?.let { conv ->
                    if (conv.isArchived) viewModel.unarchiveConversation(conv.id) else viewModel.archiveConversation(conv.id)
                }
            },
            onBlockUser = { userId ->
                viewModel.blockUser(userId)
            },
            onDismiss = {
                viewModel.closeChat()
                viewModel.setChatListOpen(false)
            },
            badgeResolver = resolveUserBadges,
            onBadgeClick = handleBadgeClick
        )
    }

    // Notifications Center
    if (uiState.isNotificationsOpen) {
        NotificationsSheet(
            notifications = notifications,
            onMarkRead = { viewModel.markNotificationRead(it) },
            onMarkAllRead = { viewModel.markAllNotificationsRead() },
            onDismiss = { viewModel.setNotificationsOpen(false) }
        )
    }

    // AI Assistant
    if (uiState.isAiAssistantOpen) {
        AIAssistantSheet(
            onDismiss = { viewModel.setAiAssistantOpen(false) },
            currentUserName = currentUser.name
        )
    }

    // Emergency Veterinary Consultation Hub Screen
    if (uiState.isEmergencyHubOpen) {
        EmergencyScreen(
            emergencyCases = emergencyCases,
            selectedTab = uiState.selectedEmergencyTab,
            selectedCategory = uiState.selectedEmergencyCategoryFilter,
            selectedSpecies = uiState.selectedEmergencySpeciesFilter,
            selectedSort = uiState.selectedEmergencySort,
            searchQuery = uiState.emergencySearchQuery,
            currentUserId = currentUser.id,
            onTabSelected = { viewModel.setEmergencyTab(it) },
            onCategorySelected = { viewModel.setEmergencyCategoryFilter(it) },
            onSpeciesSelected = { viewModel.setEmergencySpeciesFilter(it) },
            onSortSelected = { viewModel.setEmergencySort(it) },
            onSearchQueryChange = { viewModel.setEmergencySearchQuery(it) },
            onCaseClick = { viewModel.openEmergencyCaseDetail(it) },
            onSaveToggle = { viewModel.toggleSaveEmergencyCase(it) },
            onCreateEmergencyCase = { viewModel.setCreateEmergencyCaseOpen(true) },
            onBack = { viewModel.closeEmergencyHub() },
            onFindNearbyClinics = { viewModel.openNearbyEmergencyClinics() },
            badgeResolver = resolveUserBadges,
            onBadgeClick = handleBadgeClick
        )
    }

    // Emergency Case Detail Screen
    uiState.selectedEmergencyCaseForDetail?.let { detailEmergencyCase ->
        val liveEmergency = emergencyCases.find { it.id == detailEmergencyCase.id } ?: detailEmergencyCase
        EmergencyCaseDetailScreen(
            emergencyCase = liveEmergency,
            currentUserId = currentUser.id,
            onDismiss = { viewModel.closeEmergencyCaseDetail() },
            onSaveToggle = { viewModel.toggleSaveEmergencyCase(liveEmergency.id) },
            onStatusChange = { newStatus -> viewModel.updateEmergencyStatus(liveEmergency.id, newStatus) },
            onDeleteCase = { viewModel.promptDeleteEmergencyCase(liveEmergency.id) },
            onAddResponse = { content, type -> viewModel.addEmergencyResponse(liveEmergency.id, content, type) },
            onToggleHelpfulResponse = { respId -> viewModel.toggleHelpfulEmergencyResponse(liveEmergency.id, respId) },
            onToggleVoteHelpful = { respId -> viewModel.toggleVoteHelpfulEmergencyResponse(liveEmergency.id, respId) },
            onReportCase = { viewModel.openReportEmergencyCaseDialog(liveEmergency) },
            onBlockAuthor = { authorId -> viewModel.blockEmergencyAuthor(authorId) },
            onOpenEmergencyChat = { viewModel.openEmergencyChat(liveEmergency) },
            onFindNearbyEmergencyFacilities = { viewModel.openNearbyEmergencyClinics() },
            badgeResolver = resolveUserBadges,
            onBadgeClick = handleBadgeClick
        )
    }

    // Create Emergency Case Screen
    if (uiState.isCreateEmergencyCaseOpen) {
        CreateEmergencyCaseScreen(
            initialDraft = draftEmergencyCase,
            onDismiss = { viewModel.setCreateEmergencyCaseOpen(false) },
            onSaveDraft = { draft -> viewModel.saveEmergencyDraft(draft) },
            onPublish = { species, priority, category, chiefEmergency, briefHistory, helpRequested, clinicalSigns, breed, age, weight, sex, meds, allerg, temp, hr, rr, mm, hyd, actions, diag, media, redFlags ->
                viewModel.createEmergencyCase(
                    species = species,
                    priority = priority,
                    category = category,
                    chiefEmergency = chiefEmergency,
                    briefHistory = briefHistory,
                    helpRequested = helpRequested,
                    clinicalSigns = clinicalSigns,
                    breed = breed,
                    age = age,
                    weight = weight,
                    sex = sex,
                    currentMedications = meds,
                    allergies = allerg,
                    temperature = temp,
                    heartRate = hr,
                    respiratoryRate = rr,
                    mucousMembranes = mm,
                    hydrationStatus = hyd,
                    currentActions = actions,
                    diagnosticSummary = diag,
                    media = media,
                    redFlags = redFlags
                )
                viewModel.clearEmergencyDraft()
            }
        )
    }

    // Report Emergency Case Dialog
    uiState.reportEmergencyCaseTarget?.let { caseToReport ->
        ReportEmergencyCaseDialog(
            emergencyCase = caseToReport,
            onDismiss = { viewModel.closeReportEmergencyCaseDialog() },
            onSubmitReport = { reason, details ->
                viewModel.reportEmergencyCase(caseToReport.id, reason, details)
            }
        )
    }

    // Confirm Delete Emergency Case Dialog
    uiState.confirmDeleteEmergencyCaseId?.let { emgCaseId ->
        AlertDialog(
            onDismissRequest = { viewModel.promptDeleteEmergencyCase(null) },
            title = { Text("Delete Emergency Case?", style = VetoTypography.sectionHeading, color = VetoTextHeading) },
            text = { Text("Are you sure you want to remove this emergency case from the consultation feed? This action is permanent.", style = VetoTypography.body, color = VetoTextSecondary) },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteEmergencyCase(emgCaseId) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Delete", style = VetoTypography.compactButton, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.promptDeleteEmergencyCase(null) },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Cancel", style = VetoTypography.compactButton, color = VetoTextSecondary)
                }
            }
        )
    }

    // Phase 4: Training Detail Sheet
    uiState.selectedTrainingForDetail?.let { training ->
        com.example.ui.screens.learning.TrainingDetailSheet(
            training = training,
            isEnrolled = enrolledTrainingIds.contains(training.id) || training.isBooked,
            isSaved = savedTrainingIds.contains(training.id) || training.isSaved,
            onEnrollClick = {
                viewModel.enrollInTrainingSecure(
                    trainingId = training.id,
                    onSuccess = {
                        coroutineScope.launch { snackbarHostState.showSnackbar("Seat reserved via authoritative server!") }
                    },
                    onError = { err ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(err) }
                    }
                )
            },
            onCancelEnrollmentClick = {
                viewModel.cancelTrainingEnrollment(training.id)
                coroutineScope.launch { snackbarHostState.showSnackbar("Enrollment cancelled") }
            },
            onCompleteTrainingClick = {
                viewModel.completeTrainingSecure(
                    trainingId = training.id,
                    onSuccess = { cert ->
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Certificate earned! +${cert.cpdPoints} CPD points added.")
                        }
                    },
                    onError = { err ->
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(err)
                        }
                    }
                )
            },
            onToggleSaveClick = { viewModel.toggleSaveTraining(training.id) },
            onDismiss = { viewModel.closeTrainingDetails() }
        )
    }

    // Phase 4: Interactive Clinical Learning Case Simulator Sheet
    uiState.selectedInteractiveCase?.let { case ->
        val progress = learningCaseProgress[case.id]
        com.example.ui.screens.learning.InteractiveLearningCaseSheet(
            case = case,
            progress = progress,
            onSubmitAnswer = { stepId, optionId ->
                viewModel.submitLearningCaseAnswer(case.id, stepId, optionId)
            },
            onNextStep = { viewModel.progressLearningCaseNextStep(case.id) },
            onCompleteCase = {
                viewModel.completeLearningCase(case.id)
            },
            onResetCase = { viewModel.resetLearningCase(case.id) },
            onDismiss = { viewModel.closeInteractiveCase() }
        )
    }

    // Phase 4: Knowledge Library Article Detail Sheet
    uiState.selectedKnowledgeArticle?.let { article ->
        com.example.ui.screens.learning.KnowledgeArticleDetailSheet(
            article = article,
            isBookmarked = bookmarkedKnowledgeArticleIds.contains(article.id),
            onToggleBookmark = { viewModel.toggleBookmarkKnowledgeArticle(article.id) },
            onDismiss = { viewModel.closeKnowledgeArticle() }
        )
    }

    // Phase 4: Specialist Mentor Profile Detail Sheet
    uiState.selectedMentorForDetail?.let { mentor ->
        com.example.ui.screens.learning.MentorDetailSheet(
            mentor = mentor,
            onRequestMentorshipClick = {
                viewModel.closeMentorDetails()
                viewModel.openRequestMentorshipDialog(mentor)
            },
            onDismiss = { viewModel.closeMentorDetails() }
        )
    }

    // Phase 4: Request Mentorship Dialog
    uiState.requestMentorshipTarget?.let { mentor ->
        if (uiState.isRequestMentorshipDialogOpen) {
            com.example.ui.screens.learning.RequestMentorshipDialog(
                mentor = mentor,
                onSendRequest = { topicArea, message ->
                    viewModel.sendMentorshipRequest(mentor.id, topicArea, message)
                    viewModel.closeRequestMentorshipDialog()
                    coroutineScope.launch { snackbarHostState.showSnackbar("Mentorship request sent to Dr. ${mentor.user.name}") }
                },
                onDismiss = { viewModel.closeRequestMentorshipDialog() }
            )
        }
    }

    // Phase 4: CME Certificate Viewer Sheet
    uiState.selectedCertificateForViewer?.let { cert ->
        com.example.ui.screens.learning.CmeCertificateViewerSheet(
            certificate = cert,
            onDismiss = { viewModel.closeCertificateViewer() }
        )
    }

    // Phase 5B.3: Veterinary Clinic Directory Screen
    if (uiState.isClinicDirectoryOpen) {
        com.example.ui.screens.location.ClinicDirectoryScreen(
            clinics = filteredClinics,
            searchQuery = uiState.clinicSearchQuery,
            onSearchChange = { viewModel.setClinicSearchQuery(it) },
            selectedGovernorateId = uiState.selectedGovernorateId,
            onGovernorateSelected = { viewModel.selectGovernorate(it) },
            selectedCityId = uiState.selectedCityId,
            onCitySelected = { viewModel.selectCity(it) },
            selectedFacilityType = uiState.selectedFacilityTypeFilter,
            onFacilityTypeSelected = { viewModel.setFacilityTypeFilter(it) },
            isEmergencyOnly = uiState.isEmergencyClinicsOnlyFilter,
            onEmergencyOnlyToggle = { viewModel.setEmergencyClinicsOnly(it) },
            isVerifiedOnly = uiState.isVerifiedClinicsOnlyFilter,
            onVerifiedOnlyToggle = { viewModel.setVerifiedClinicsOnly(it) },
            selectedRadiusKm = uiState.selectedNearbyRadiusKm,
            onRadiusSelected = { viewModel.setNearbyRadiusKm(it) },
            userLatitude = uiState.userLatitude,
            userLongitude = uiState.userLongitude,
            onRequestLocation = {
                // Approximate Cairo center coordinates if permission granted or simulated for demonstration
                viewModel.updateUserLocation(30.0444, 31.2357)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Location enabled: Cairo Center (30.04° N, 31.23° E)")
                }
            },
            onClinicClick = { viewModel.setSelectedClinicForDetail(it) },
            onOpenMapClick = { viewModel.setVeterinaryMapOpen(true) },
            onBack = { viewModel.setClinicDirectoryOpen(false) },
            onClearFilters = { viewModel.clearAllClinicFilters() },
            onRegisterClinicClick = { viewModel.setRegisterClinicOpen(true) }
        )
    }

    // Phase 5B.4: Clinic Registration Screen
    if (uiState.isRegisterClinicOpen) {
        com.example.ui.screens.location.RegisterClinicScreen(
            currentUser = currentUser,
            onBack = { viewModel.setRegisterClinicOpen(false) },
            onSubmitClinic = { newClinic ->
                viewModel.registerClinic(newClinic)
            }
        )
    }

    // Phase 5B.5: Training Opportunity Registration Screen
    if (uiState.isRegisterTrainingOpen) {
        com.example.ui.screens.learning.RegisterTrainingScreen(
            currentUser = currentUser,
            onBack = { viewModel.setRegisterTrainingOpen(false) },
            onSubmitTraining = { newTraining ->
                viewModel.registerTraining(newTraining)
            }
        )
    }

    // Phase 5B.3: Veterinary Interactive Map Screen
    if (uiState.isVeterinaryMapOpen) {
        com.example.ui.screens.location.VeterinaryMapScreen(
            clinics = filteredClinics,
            selectedClinic = uiState.selectedClinicForDetail,
            onClinicSelected = { viewModel.setSelectedClinicForDetail(it) },
            onBack = { viewModel.setVeterinaryMapOpen(false) },
            onSwitchToList = {
                viewModel.setVeterinaryMapOpen(false)
                viewModel.setClinicDirectoryOpen(true)
            }
        )
    }

    // Phase 5B.3: Selected Clinic Detail Sheet
    uiState.selectedClinicForDetail?.let { clinicDetail ->
        com.example.ui.screens.location.ClinicDetailSheet(
            clinic = clinicDetail,
            onDismiss = { viewModel.setSelectedClinicForDetail(null) }
        )
    }

    if (uiState.isDiagnosticsDialogOpen) {
        val copiedMessage = stringResource(R.string.diagnostics_copied_msg)
        SessionDiagnosticsDialog(
            report = uiState.diagnosticReport,
            isRunning = uiState.isRunningDiagnostics,
            onRefresh = { viewModel.refreshSessionDiagnostics() },
            onDismiss = { viewModel.closeSessionDiagnostics() },
            onReportCopied = { viewModel.setStatusMessage(copiedMessage) }
        )
    }

    // Phase 5 Extension: Professional Badge Application & Peer Distinction Nomination Screen
    if (uiState.isBadgeApplicationOpen) {
        val colleagueCandidates = remember(posts, clinicalCases, emergencyCases, publicBadgeDirectoryList, adminUsers, currentUser.id) {
            buildList {
                addAll(adminUsers)
                posts.forEach { add(it.author) }
                clinicalCases.forEach { add(it.author) }
                emergencyCases.forEach { add(it.author) }
                publicBadgeDirectoryList.forEach { profile ->
                    add(
                        User(
                            id = profile.uid,
                            name = profile.displayName,
                            title = profile.title,
                            avatarInitials = profile.avatarInitials,
                            avatarUrl = profile.avatarUrl,
                            verifiedSpecialties = profile.verifiedSpecialties,
                            professionalBadges = profile.badges
                        )
                    )
                }
            }
                .filter { it.id.isNotBlank() && it.id != currentUser.id }
                .distinctBy { it.id }
        }
        BadgeApplicationScreen(
            currentUser = currentUser,
            initialBadgeType = uiState.badgeApplicationInitialType,
            initialNominationTarget = uiState.badgeNominationTargetUser,
            colleagueCandidates = colleagueCandidates,
            pipelineState = verificationPipelineState,
            onSelectExpectedDocumentType = { viewModel.setExpectedDocumentType(it) },
            onProcessDocumentBytes = { viewModel.processVerificationDocumentBytes(it) },
            onResetDraft = { viewModel.resetVerificationDraft() },
            onSubmit = { badgeType, applicationKind, targetUid, targetName, institution, faculty, department, academicPosition, specialty, achievementSummary, nominationRationale, credentialNumberOrCode ->
                viewModel.submitBadgeApplication(
                    badgeType = badgeType,
                    applicationKind = applicationKind,
                    targetUid = targetUid,
                    targetName = targetName,
                    institution = institution,
                    faculty = faculty,
                    department = department,
                    academicPosition = academicPosition,
                    specialty = specialty,
                    achievementSummary = achievementSummary,
                    nominationRationale = nominationRationale,
                    credentialNumberOrCode = credentialNumberOrCode
                )
            },
            onNavigateBack = { viewModel.dismissBadgeApplication() }
        )
    }

    // Phase 5 Extension: Separated Professional Verification Center
    if (uiState.isVerificationCenterOpen) {
        val badgeCenterUsers = remember(adminUsers, posts, clinicalCases, publicBadgeDirectoryList, currentUser) {
            buildList {
                add(currentUser)
                addAll(adminUsers)
                posts.forEach { add(it.author) }
                clinicalCases.forEach { add(it.author) }
                publicBadgeDirectoryList.forEach { profile ->
                    add(
                        User(
                            id = profile.uid,
                            name = profile.displayName,
                            title = profile.title,
                            avatarInitials = profile.avatarInitials,
                            avatarUrl = profile.avatarUrl,
                            verifiedSpecialties = profile.verifiedSpecialties,
                            professionalBadges = profile.badges
                        )
                    )
                }
            }.distinctBy { it.id }
        }
        VerificationCenterScreen(
            actor = currentUser,
            applications = badgeApplications,
            auditLogs = badgeAuditLogs,
            directoryUsers = badgeCenterUsers,
            isLoading = isBadgeCenterLoading,
            onRefresh = { viewModel.refreshBadgeCenterData() },
            onReviewOrManageBadge = { applicationId, targetUid, badgeType, badgeId, operation, reason, overrides, expectedReviewVersion, internalNotes ->
                viewModel.reviewBadgeApplication(
                    applicationId = applicationId,
                    targetUid = targetUid,
                    badgeType = badgeType,
                    badgeId = badgeId,
                    operation = operation,
                    reason = reason,
                    overrides = overrides,
                    expectedReviewVersion = expectedReviewVersion,
                    internalReviewerNotes = internalNotes
                )
            },
            onManageGovernanceRole = { targetUid, badgeReviewer, distinguishedCommittee ->
                viewModel.manageBadgeGovernanceRole(
                    targetUid = targetUid,
                    badgeReviewer = badgeReviewer,
                    distinguishedCommittee = distinguishedCommittee
                )
            },
            onLoadPrivateEvidenceMeta = { appId -> viewModel.getPrivateBadgeEvidenceForApplication(appId) },
            onLoadPrivateEvidenceImage = { storagePath -> viewModel.loadPrivateBadgeEvidenceImage(storagePath) },
            onNavigateBack = { viewModel.dismissVerificationCenter() }
        )
    }

    // Phase 5 Extension: Public Professional Badge Details Sheet
    uiState.selectedBadgeForDetails?.let { (owner, badge) ->
        BadgeDetailsSheet(
            owner = owner,
            badge = badge,
            onDismiss = { viewModel.dismissBadgeDetails() },
            onNominateColleague = if (owner.id != currentUser.id) {
                { target ->
                    viewModel.dismissBadgeDetails()
                    viewModel.openDistinguishedNomination(target)
                }
            } else null
        )
    }

    val hasAnyOverlayOpen = uiState.isDiagnosticsDialogOpen ||
        uiState.selectedBadgeForDetails != null ||
        uiState.isVerificationCenterOpen ||
        uiState.isBadgeApplicationOpen ||
        uiState.isOwnerDashboardOpen ||
        uiState.selectedClinicForDetail != null ||
        uiState.isVeterinaryMapOpen ||
        uiState.isRegisterTrainingOpen ||
        uiState.isRegisterClinicOpen ||
        uiState.isClinicDirectoryOpen ||
        uiState.selectedCertificateForViewer != null ||
        uiState.isRequestMentorshipDialogOpen ||
        uiState.selectedMentorForDetail != null ||
        uiState.selectedKnowledgeArticle != null ||
        uiState.selectedInteractiveCase != null ||
        uiState.selectedTrainingForDetail != null ||
        uiState.isCreateEmergencyCaseOpen ||
        uiState.selectedEmergencyCaseForDetail != null ||
        uiState.isEmergencyHubOpen ||
        uiState.isAiAssistantOpen ||
        uiState.isNotificationsOpen ||
        uiState.activeCaseDiscussionChat != null ||
        uiState.selectedChat != null ||
        uiState.isChatListOpen ||
        uiState.isVerificationRequestOpen ||
        uiState.isVerificationStatusOpen ||
        uiState.isEditProfileOpen ||
        uiState.isCaseOfTheWeekOpen ||
        uiState.isMentorshipOpen ||
        uiState.isCalculatorsOpen ||
        uiState.isCreateListingOpen ||
        uiState.editListingTarget != null ||
        uiState.selectedListingForDetail != null ||
        uiState.isCreateCaseOpen ||
        uiState.selectedCase != null ||
        uiState.isCreatePostOpen ||
        uiState.selectedPostForDetails != null ||
        uiState.isSharedClinicalCasesOpen

    BackHandler(enabled = hasAnyOverlayOpen) {
        when {
            uiState.selectedBadgeForDetails != null -> viewModel.dismissBadgeDetails()
            uiState.isVerificationCenterOpen -> viewModel.dismissVerificationCenter()
            uiState.isBadgeApplicationOpen -> viewModel.dismissBadgeApplication()
            uiState.isDiagnosticsDialogOpen -> viewModel.closeSessionDiagnostics()
            uiState.isOwnerDashboardOpen -> viewModel.setOwnerDashboardOpen(false)
            uiState.selectedClinicForDetail != null -> viewModel.setSelectedClinicForDetail(null)
            uiState.isVeterinaryMapOpen -> viewModel.setVeterinaryMapOpen(false)
            uiState.isRegisterTrainingOpen -> viewModel.setRegisterTrainingOpen(false)
            uiState.isRegisterClinicOpen -> viewModel.setRegisterClinicOpen(false)
            uiState.isClinicDirectoryOpen -> viewModel.setClinicDirectoryOpen(false)
            uiState.selectedCertificateForViewer != null -> viewModel.closeCertificateViewer()
            uiState.isRequestMentorshipDialogOpen -> viewModel.closeRequestMentorshipDialog()
            uiState.selectedMentorForDetail != null -> viewModel.closeMentorDetails()
            uiState.selectedKnowledgeArticle != null -> viewModel.closeKnowledgeArticle()
            uiState.selectedInteractiveCase != null -> viewModel.closeInteractiveCase()
            uiState.selectedTrainingForDetail != null -> viewModel.closeTrainingDetails()
            uiState.isCreateEmergencyCaseOpen -> viewModel.setCreateEmergencyCaseOpen(false)
            uiState.selectedEmergencyCaseForDetail != null -> viewModel.closeEmergencyCaseDetail()
            uiState.isEmergencyHubOpen -> viewModel.closeEmergencyHub()
            uiState.isAiAssistantOpen -> viewModel.setAiAssistantOpen(false)
            uiState.isNotificationsOpen -> viewModel.setNotificationsOpen(false)
            uiState.activeCaseDiscussionChat != null -> viewModel.closeCaseDiscussion()
            uiState.selectedChat != null -> viewModel.closeChat()
            uiState.isChatListOpen -> viewModel.setChatListOpen(false)
            uiState.isVerificationRequestOpen -> viewModel.setVerificationRequestOpen(false)
            uiState.isVerificationStatusOpen -> viewModel.setVerificationStatusOpen(false)
            uiState.isEditProfileOpen -> viewModel.setEditProfileOpen(false)
            uiState.isCaseOfTheWeekOpen -> viewModel.setCaseOfTheWeekOpen(false)
            uiState.isMentorshipOpen -> viewModel.setMentorshipOpen(false)
            uiState.isCalculatorsOpen -> viewModel.setCalculatorsOpen(false)
            uiState.editListingTarget != null -> viewModel.closeEditListing()
            uiState.isCreateListingOpen -> viewModel.setCreateListingOpen(false)
            uiState.selectedListingForDetail != null -> viewModel.closeListingDetails()
            uiState.isCreateCaseOpen -> viewModel.setCreateCaseOpen(false)
            uiState.selectedCase != null -> viewModel.closeCaseDetails()
            uiState.isCreatePostOpen -> viewModel.setCreatePostOpen(false)
            uiState.selectedPostForDetails != null -> viewModel.closePostDetails()
            uiState.isSharedClinicalCasesOpen -> viewModel.closeSharedClinicalCasesFeed()
        }
    }
}

