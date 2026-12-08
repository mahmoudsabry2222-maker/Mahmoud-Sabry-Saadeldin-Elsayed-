package com.example.core.network

import android.os.SystemClock
import com.example.core.logging.VetoLogger
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.RepositorySyncState
import com.example.data.sync.SyncState
import com.example.data.sync.SyncStatus
import com.example.models.AuthState
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

enum class FirebaseConnectivityState {
    ONLINE,
    HIGH_LATENCY,
    OFFLINE
}

data class FirebaseConnectivityStatus(
    val state: FirebaseConnectivityState = FirebaseConnectivityState.ONLINE,
    val isDeviceOnline: Boolean = true,
    val isFirebaseReachable: Boolean = true,
    val latencyMs: Long? = null,
    val lastCheckedAtMillis: Long? = null,
    val detailMessage: String? = null
)

sealed interface FirebaseProbeOutcome {
    data class Reachable(val latencyMs: Long) : FirebaseProbeOutcome
    data class NetworkFailure(
        val latencyMs: Long,
        val reason: String,
        val isTimeout: Boolean = false
    ) : FirebaseProbeOutcome
    data object NonNetworkAuthOrRulesResponse : FirebaseProbeOutcome
    data object SkippedOrUnavailable : FirebaseProbeOutcome
}

/**
 * Monitors system network availability and Firebase/Firestore connectivity & latency.
 *
 * Designed for lifecycle integration inside `MainActivity` so the user is immediately
 * notified via banner/snackbar if offline or experiencing high Firebase latency that
 * could delay or prevent profile data loading.
 */
class FirebaseConnectivityMonitor(
    val latencyThresholdMs: Long = DEFAULT_LATENCY_THRESHOLD_MS,
    val authTimeoutLatencyMs: Long = DEFAULT_AUTH_LATENCY_THRESHOLD_MS,
    val probeIntervalMs: Long = DEFAULT_PROBE_INTERVAL_MS,
    private val probeFn: suspend () -> FirebaseProbeOutcome = { defaultFirebaseServerProbe() },
    private val clockMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var authLatencyJob: Job? = null
    private var hasNetworkSyncErrorSignal = false
    private var hasAuthNetworkErrorSignal = false

    private val _status = MutableStateFlow(FirebaseConnectivityStatus())
    val status: StateFlow<FirebaseConnectivityStatus> = _status.asStateFlow()

    fun onSystemNetworkChanged(
        isDeviceOnline: Boolean,
        hasValidatedInternet: Boolean = isDeviceOnline
    ) {
        val now = clockMillisProvider()
        if (!isDeviceOnline) {
            VetoLogger.w(TAG, "System network lost; marking Firebase connectivity OFFLINE")
            _status.update { current ->
                current.copy(
                    state = FirebaseConnectivityState.OFFLINE,
                    isDeviceOnline = false,
                    isFirebaseReachable = false,
                    lastCheckedAtMillis = now,
                    detailMessage = "No internet connection. Profile data cannot load while offline."
                )
            }
            return
        }

        if (!hasValidatedInternet) {
            _status.update { current ->
                current.copy(
                    state = FirebaseConnectivityState.HIGH_LATENCY,
                    isDeviceOnline = true,
                    isFirebaseReachable = current.isFirebaseReachable,
                    lastCheckedAtMillis = now,
                    detailMessage = "Network validation pending or unstable. Profile data may be delayed."
                )
            }
            return
        }

        _status.update { current ->
            val recoveredFromDeviceOffline = !current.isDeviceOnline
            val nextState = when {
                hasAuthNetworkErrorSignal || hasNetworkSyncErrorSignal -> current.state
                recoveredFromDeviceOffline -> FirebaseConnectivityState.ONLINE
                current.state == FirebaseConnectivityState.OFFLINE -> FirebaseConnectivityState.ONLINE
                else -> current.state
            }
            current.copy(
                state = nextState,
                isDeviceOnline = true,
                isFirebaseReachable = nextState != FirebaseConnectivityState.OFFLINE,
                lastCheckedAtMillis = now,
                detailMessage = if (nextState == FirebaseConnectivityState.ONLINE) null else current.detailMessage
            )
        }
    }

    fun onAuthAndSyncSignals(
        authState: AuthState,
        syncStates: List<RepositorySyncState> = emptyList(),
        syncStatus: SyncStatus? = null
    ) {
        val now = clockMillisProvider()
        hasAuthNetworkErrorSignal = authState is AuthState.ProfileLoadError && authState.isNetworkError
        hasNetworkSyncErrorSignal = (syncStatus?.state == SyncState.OFFLINE) ||
            syncStates.any { state -> state.isError && state.isNetworkError }

        if (authState is AuthState.Authenticating) {
            if (authLatencyJob?.isActive != true) {
                authLatencyJob = scope.launch {
                    delay(authTimeoutLatencyMs)
                    val current = _status.value
                    if (current.isDeviceOnline && current.state == FirebaseConnectivityState.ONLINE) {
                        _status.update {
                            it.copy(
                                state = FirebaseConnectivityState.HIGH_LATENCY,
                                isFirebaseReachable = true,
                                latencyMs = authTimeoutLatencyMs,
                                lastCheckedAtMillis = clockMillisProvider(),
                                detailMessage = "Firebase session restoration is taking longer than expected. Profile data may load slowly."
                            )
                        }
                    }
                }
            }
        } else {
            authLatencyJob?.cancel()
            authLatencyJob = null
        }

        val current = _status.value
        if (!current.isDeviceOnline || syncStatus?.state == SyncState.OFFLINE) {
            _status.update {
                it.copy(
                    state = FirebaseConnectivityState.OFFLINE,
                    isFirebaseReachable = false,
                    lastCheckedAtMillis = now,
                    detailMessage = "Device is offline or Firebase cannot be reached. Profile data cannot load."
                )
            }
            return
        }

        if (hasAuthNetworkErrorSignal || hasNetworkSyncErrorSignal) {
            _status.update {
                it.copy(
                    state = FirebaseConnectivityState.HIGH_LATENCY,
                    isFirebaseReachable = false,
                    lastCheckedAtMillis = now,
                    detailMessage = "Firebase is slow or temporarily unreachable. Profile data may fail to load."
                )
            }
            return
        }

        // If auth succeeded and no network error remains while we were only flagged for auth latency, clear back to ONLINE
        if (authState is AuthState.Authenticated &&
            current.state == FirebaseConnectivityState.HIGH_LATENCY &&
            (current.latencyMs == null || current.latencyMs < latencyThresholdMs)
        ) {
            _status.update {
                it.copy(
                    state = FirebaseConnectivityState.ONLINE,
                    isFirebaseReachable = true,
                    lastCheckedAtMillis = now,
                    detailMessage = null
                )
            }
        }
    }

    suspend fun checkFirebaseConnectivity(): FirebaseConnectivityStatus = withContext(ioDispatcher) {
        val current = _status.value
        if (!current.isDeviceOnline) {
            val offline = current.copy(
                state = FirebaseConnectivityState.OFFLINE,
                isFirebaseReachable = false,
                lastCheckedAtMillis = clockMillisProvider(),
                detailMessage = "No internet connection. Profile data cannot load while offline."
            )
            _status.value = offline
            return@withContext offline
        }

        val slowWarningJob = launch {
            delay(latencyThresholdMs)
            _status.update { snapshot ->
                if (!snapshot.isDeviceOnline) {
                    snapshot
                } else {
                    snapshot.copy(
                        state = FirebaseConnectivityState.HIGH_LATENCY,
                        isFirebaseReachable = true,
                        latencyMs = latencyThresholdMs,
                        lastCheckedAtMillis = clockMillisProvider(),
                        detailMessage = "Experiencing high Firebase latency. Profile data may take longer to load."
                    )
                }
            }
        }

        val outcome = try {
            val deferred = async { probeFn() }
            deferred.await()
        } catch (ce: CancellationException) {
            slowWarningJob.cancel()
            throw ce
        } finally {
            slowWarningJob.cancel()
        }

        val checkedAt = clockMillisProvider()
        val updated = when (outcome) {
            is FirebaseProbeOutcome.Reachable -> {
                val isSlow = outcome.latencyMs >= latencyThresholdMs
                if (isSlow) {
                    VetoLogger.w(TAG, "Firebase server probe completed with high latency (${outcome.latencyMs}ms)")
                }
                _status.value.let { latest ->
                    if (!latest.isDeviceOnline) {
                        latest
                    } else {
                        latest.copy(
                            state = if (isSlow) FirebaseConnectivityState.HIGH_LATENCY else FirebaseConnectivityState.ONLINE,
                            isFirebaseReachable = true,
                            latencyMs = outcome.latencyMs,
                            lastCheckedAtMillis = checkedAt,
                            detailMessage = if (isSlow) {
                                "Slow Firebase response (${outcome.latencyMs} ms). Profile data may load slowly."
                            } else {
                                null
                            }
                        )
                    }
                }
            }

            is FirebaseProbeOutcome.NetworkFailure -> {
                VetoLogger.w(TAG, "Firebase connectivity probe failed: ${outcome.reason}")
                val nextState = if (!_status.value.isDeviceOnline || !outcome.isTimeout) {
                    FirebaseConnectivityState.OFFLINE
                } else {
                    FirebaseConnectivityState.HIGH_LATENCY
                }
                _status.value.copy(
                    state = nextState,
                    isFirebaseReachable = false,
                    latencyMs = outcome.latencyMs,
                    lastCheckedAtMillis = checkedAt,
                    detailMessage = if (nextState == FirebaseConnectivityState.OFFLINE) {
                        "Unable to reach Firebase servers. Profile data may not load."
                    } else {
                        "Firebase request timed out after ${outcome.latencyMs} ms. Profile data may be delayed."
                    }
                )
            }

            FirebaseProbeOutcome.NonNetworkAuthOrRulesResponse -> {
                // Server responded (e.g. PERMISSION_DENIED/UNAUTHENTICATED): network is reachable.
                _status.value.let { latest ->
                    if (!latest.isDeviceOnline) latest
                    else latest.copy(
                        state = FirebaseConnectivityState.ONLINE,
                        isFirebaseReachable = true,
                        lastCheckedAtMillis = checkedAt,
                        detailMessage = null
                    )
                }
            }

            FirebaseProbeOutcome.SkippedOrUnavailable -> {
                _status.value
            }
        }

        _status.value = updated
        return@withContext updated
    }

    fun close() {
        authLatencyJob?.cancel()
        authLatencyJob = null
    }

    companion object {
        private const val TAG = "FirebaseConnectivity"
        const val DEFAULT_LATENCY_THRESHOLD_MS = 2_000L
        const val DEFAULT_AUTH_LATENCY_THRESHOLD_MS = 2_500L
        const val DEFAULT_PROBE_INTERVAL_MS = 20_000L

        suspend fun defaultFirebaseServerProbe(): FirebaseProbeOutcome {
            val uid = try {
                FirebaseAuth.getInstance().currentUser?.uid
            } catch (_: Throwable) {
                null
            } ?: return FirebaseProbeOutcome.SkippedOrUnavailable

            val firestore = com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
                ?: return FirebaseProbeOutcome.SkippedOrUnavailable

            val startMs = SystemClock.elapsedRealtime()
            return try {
                firestore.collection(FirestoreCollections.USERS)
                    .document(uid)
                    .get(Source.SERVER)
                    .await()
                val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                FirebaseProbeOutcome.Reachable(latencyMs = elapsed)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                val fsEx = t as? FirebaseFirestoreException
                val code = fsEx?.code
                when (code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                        FirebaseProbeOutcome.NonNetworkAuthOrRulesResponse

                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                        FirebaseProbeOutcome.NetworkFailure(
                            latencyMs = elapsed,
                            reason = "DEADLINE_EXCEEDED",
                            isTimeout = true
                        )

                    FirebaseFirestoreException.Code.UNAVAILABLE ->
                        FirebaseProbeOutcome.NetworkFailure(
                            latencyMs = elapsed,
                            reason = "UNAVAILABLE",
                            isTimeout = false
                        )

                    else -> {
                        if (t is IOException) {
                            FirebaseProbeOutcome.NetworkFailure(
                                latencyMs = elapsed,
                                reason = t::class.java.simpleName,
                                isTimeout = t is java.net.SocketTimeoutException
                            )
                        } else {
                            FirebaseProbeOutcome.SkippedOrUnavailable
                        }
                    }
                }
            }
        }
    }
}
