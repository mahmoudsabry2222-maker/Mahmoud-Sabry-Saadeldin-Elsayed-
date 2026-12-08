package com.example.core.diagnostics

import com.example.BuildConfig
import com.example.core.logging.VetoLogger
import com.example.data.auth.AuthProviderDetail
import com.example.data.auth.DefaultFirebaseAuthClient
import com.example.data.auth.FirebaseAuthClient
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreDatabaseProvider
import com.example.data.user.FirestoreUserRepository
import com.example.models.AuthState
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

enum class AuthSessionStateKind(val label: String) {
    SIGNED_IN("SIGNED_IN"),
    SIGNED_OUT("SIGNED_OUT"),
    AUTH_SDK_UNAVAILABLE("AUTH_SDK_UNAVAILABLE")
}

enum class FirestoreReadAccessStatus(val label: String) {
    PERMITTED_DOCUMENT_EXISTS("PERMITTED (Document Exists)"),
    PERMITTED_DOCUMENT_MISSING("PERMITTED (Document Not Created Yet)"),
    DENIED_BY_SECURITY_RULES("DENIED (PERMISSION_DENIED)"),
    DENIED_UNAUTHENTICATED("DENIED (UNAUTHENTICATED)"),
    UNAVAILABLE_NETWORK("UNAVAILABLE (Network / Timeout)"),
    SKIPPED_UNAUTHENTICATED("SKIPPED (No Active Auth UID)"),
    FIRESTORE_UNAVAILABLE("UNAVAILABLE (Firestore Not Initialized)"),
    ERROR_OTHER("ERROR")
}

sealed interface FirestoreReadProbeOutcome {
    data class Success(
        val documentExists: Boolean,
        val fromCache: Boolean = false,
        val documentIdMatchesUid: Boolean? = null,
        val presentRuleFields: List<String> = emptyList(),
        val schemaStatus: String? = null
    ) : FirestoreReadProbeOutcome

    data class Failure(
        val errorCodeName: String?,
        val message: String,
        val isPermissionDenied: Boolean = false,
        val isUnauthenticated: Boolean = false,
        val isNetworkUnavailable: Boolean = false
    ) : FirestoreReadProbeOutcome

    data object FirestoreUnavailable : FirestoreReadProbeOutcome
}

sealed interface AppCheckProbeOutcome {
    data class Obtained(val expiresInMillis: Long?) : AppCheckProbeOutcome
    data class Failed(val errorCode: String?, val message: String) : AppCheckProbeOutcome
    data object Unavailable : AppCheckProbeOutcome
}

enum class CallableBackendReadinessStatus(val label: String) {
    READY("READY"),
    AUTH_REQUIRED("BLOCKED (Auth Required)"),
    APP_CHECK_NOT_READY("DEGRADED (App Check Token Unavailable)"),
    PARTIALLY_CONFIGURED("DEGRADED (Partial Endpoints)"),
    UNCONFIGURED_ENDPOINTS("NOT CONFIGURED (Missing Endpoints)")
}

data class CallableBackendEndpointSnapshot(
    val functionsRegion: String = "us-central1",
    val configuredEndpoints: List<String> = emptyList(),
    val totalExpectedEndpoints: Int = 4,
    val isMockMode: Boolean = false
)

data class CallableBackendDiagnosticResult(
    val functionsRegion: String,
    val status: CallableBackendReadinessStatus,
    val configuredEndpointsCount: Int,
    val totalExpectedEndpoints: Int,
    val configuredEndpoints: List<String>,
    val authSessionReady: Boolean,
    val appCheckReady: Boolean,
    val isReady: Boolean,
    val diagnosticSummary: String,
    val checkedAtMillis: Long
) {
    fun formatBlock(): String = buildString {
        appendLine("[Custom Callable Backend Readiness]")
        appendLine("  Functions Region   : $functionsRegion")
        appendLine("  Readiness Status   : ${status.label}")
        appendLine("  Endpoints Ready    : $configuredEndpointsCount/$totalExpectedEndpoints")
        if (configuredEndpoints.isNotEmpty()) {
            appendLine("  Active Callables   : ${configuredEndpoints.joinToString(", ")}")
        }
        appendLine("  Auth Prerequisite  : $authSessionReady")
        appendLine("  App Check Prereq   : $appCheckReady")
        append("  Diagnosis          : $diagnosticSummary")
    }
}

data class AppCheckDiagnosticResult(
    val providerKind: String,
    val sdkAvailable: Boolean,
    val tokenObtained: Boolean,
    val expiresInMillis: Long?,
    val errorCode: String?,
    val diagnosticSummary: String,
    val checkedAtMillis: Long
) {
    fun formatBlock(): String = buildString {
        appendLine("[Firebase App Check]")
        appendLine("  Provider Config    : $providerKind")
        appendLine("  SDK Initialized    : $sdkAvailable")
        appendLine("  Token Acquired     : $tokenObtained")
        if (expiresInMillis != null) {
            appendLine("  Token TTL (ms)     : $expiresInMillis (${expiresInMillis / 1000L}s)")
        } else {
            appendLine("  Token TTL (ms)     : <unavailable>")
        }
        if (!errorCode.isNullOrBlank()) {
            appendLine("  App Check Status   : $errorCode")
        }
        append("  Diagnosis          : $diagnosticSummary")
    }
}

data class AuthSessionDiagnosticSnapshot(
    val sessionState: AuthSessionStateKind,
    val repositoryAuthState: String,
    val isFirebaseAppInitialized: Boolean,
    val isFirebaseAuthInitialized: Boolean = sessionState != AuthSessionStateKind.AUTH_SDK_UNAVAILABLE,
    val firebaseProjectId: String?,
    val applicationId: String,
    val uid: String?,
    val primaryProviderId: String?,
    val providerDetails: List<AuthProviderDetail>,
    val isEmailVerified: Boolean,
    val isAnonymous: Boolean,
    val tenantId: String?,
    val creationTimestampMillis: Long?,
    val lastSignInTimestampMillis: Long?,
    val capturedAtMillis: Long,
    val maskedEmail: String? = null
) {
    fun formatBlock(): String {
        val sb = StringBuilder()
        sb.appendLine("[Firebase Auth Session]")
        sb.appendLine("  Session State      : ${sessionState.label}")
        sb.appendLine("  Repo AuthState     : $repositoryAuthState")
        sb.appendLine("  FirebaseApp Ready  : $isFirebaseAppInitialized")
        sb.appendLine("  FirebaseAuth Ready : $isFirebaseAuthInitialized")
        sb.appendLine("  Firebase Project   : ${firebaseProjectId ?: "<unavailable>"}")
        sb.appendLine("  Android Package    : $applicationId")
        sb.appendLine("  UID                : ${uid ?: "<none>"}")
        sb.appendLine("  Primary Provider   : ${primaryProviderId ?: "<none>"}")
        if (!maskedEmail.isNullOrBlank()) {
            sb.appendLine("  Email (masked)     : $maskedEmail")
        }
        sb.appendLine("  Email Verified     : $isEmailVerified")
        sb.appendLine("  Anonymous Session  : $isAnonymous")
        if (!tenantId.isNullOrBlank()) {
            sb.appendLine("  Tenant ID          : $tenantId")
        }
        if (creationTimestampMillis != null) {
            sb.appendLine("  Created At (ms)    : $creationTimestampMillis")
        }
        if (lastSignInTimestampMillis != null) {
            sb.appendLine("  Last Sign-In (ms)  : $lastSignInTimestampMillis")
        }
        sb.appendLine("  Providers (${providerDetails.size}):")
        if (providerDetails.isEmpty()) {
            sb.appendLine("    - <none>")
        } else {
            providerDetails.forEachIndexed { index, detail ->
                val maskedProviderUid = detail.providerUid?.let(::maskSensitiveIdentifier) ?: "<none>"
                val scopeTag = if (detail.isPrimaryFirebaseProvider) "primary" else "linked"
                sb.appendLine("    ${index + 1}. providerId=${detail.providerId} ($scopeTag), providerUid=$maskedProviderUid")
            }
        }
        return sb.toString().trimEnd()
    }
}

data class FirestoreUserReadCheckResult(
    val documentPath: String,
    val status: FirestoreReadAccessStatus,
    val rulesPermittingRead: Boolean,
    val documentExists: Boolean?,
    val fromCache: Boolean,
    val documentIdMatchesUid: Boolean?,
    val presentRuleFields: List<String>,
    val errorCode: String?,
    val diagnosticSummary: String,
    val checkedAtMillis: Long,
    val schemaStatus: String? = null,
    val firestoreDatabaseId: String? = null
) {
    fun formatBlock(): String {
        val sb = StringBuilder()
        sb.appendLine("[Firestore Security Rules Read Check]")
        sb.appendLine("  Named Database ID  : ${firestoreDatabaseId ?: "<unconfigured>"}")
        sb.appendLine("  Target Document    : $documentPath")
        sb.appendLine("  Rules Permit Read  : $rulesPermittingRead")
        sb.appendLine("  Check Status       : ${status.label}")
        sb.appendLine("  Document Exists    : ${documentExists?.toString() ?: "unknown"}")
        sb.appendLine("  From Cache         : $fromCache")
        if (documentIdMatchesUid != null) {
            sb.appendLine("  Doc id == Auth UID : $documentIdMatchesUid")
        }
        if (!schemaStatus.isNullOrBlank()) {
            sb.appendLine("  Schema Check       : $schemaStatus")
        }
        if (presentRuleFields.isNotEmpty()) {
            sb.appendLine("  Rule Fields Found  : ${presentRuleFields.joinToString(", ")}")
        }
        if (!errorCode.isNullOrBlank()) {
            sb.appendLine("  Firestore Code     : $errorCode")
        }
        sb.appendLine("  Diagnosis          : $diagnosticSummary")
        return sb.toString().trimEnd()
    }
}

data class FirebaseSessionDiagnosticReport(
    val authSession: AuthSessionDiagnosticSnapshot,
    val firestoreReadCheck: FirestoreUserReadCheckResult,
    val generatedAtMillis: Long,
    val diagnosticsCollectionReadCheck: DiagnosticsCollectionReadResult? = null,
    val appCheckCheck: AppCheckDiagnosticResult? = null,
    val callableBackendCheck: CallableBackendDiagnosticResult? = null
) {
    val isCoreFirebaseHealthy: Boolean
        get() = authSession.isFirebaseAppInitialized &&
            authSession.isFirebaseAuthInitialized &&
            authSession.sessionState == AuthSessionStateKind.SIGNED_IN &&
            firestoreReadCheck.rulesPermittingRead &&
            (appCheckCheck?.tokenObtained != false)

    fun formatReport(): String {
        return buildString {
            appendLine("=== VETO Firebase Session & Firestore Rules Diagnostic ===")
            appendLine(authSession.formatBlock())
            appendLine()
            appendLine(firestoreReadCheck.formatBlock())
            if (appCheckCheck != null) {
                appendLine()
                appendLine(appCheckCheck.formatBlock())
            }
            if (callableBackendCheck != null) {
                appendLine()
                appendLine(callableBackendCheck.formatBlock())
            }
            if (diagnosticsCollectionReadCheck != null) {
                appendLine()
                appendLine(diagnosticsCollectionReadCheck.formatBlock())
            }
            append("==========================================================")
        }
    }
}

/**
 * Privacy-preserving diagnostic module that inspects and prints the active Firebase Auth
 * session state (UID, provider details, verification & session flags), Firestore named database
 * read access for `/users/{uid}`, App Check provider/token status (never the token string),
 * and custom Cloud Functions callable readiness.
 *
 * Security invariants:
 * - Never prints ID tokens, App Check tokens, debug secrets, passwords, or private profile PII.
 * - Uses `Source.SERVER` in its default Firestore probe so security rules are evaluated live
 *   rather than silently satisfied from local offline persistence.
 */
class FirebaseSessionDiagnosticModule(
    private val authClientProvider: () -> FirebaseAuthClient = { DefaultFirebaseAuthClient() },
    private val repoAuthStateProvider: () -> AuthState = { AuthState.Unauthenticated },
    private val firebaseProjectIdProvider: () -> Pair<Boolean, String?> = { defaultFirebaseProjectInfo() },
    private val userDocumentReadProbe: suspend (uid: String) -> FirestoreReadProbeOutcome = { uid ->
        defaultServerUserDocumentProbe(uid)
    },
    private val applicationIdProvider: () -> String = { BuildConfig.APPLICATION_ID },
    private val clockMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val logPrinter: (isWarning: Boolean, message: String) -> Unit = { isWarning, message ->
        if (isWarning) {
            VetoLogger.w(TAG, message)
        } else {
            VetoLogger.i(TAG, message)
        }
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val appCheckProbe: suspend () -> AppCheckProbeOutcome = { defaultAppCheckProbe() },
    private val firestoreDatabaseIdProvider: () -> String? = {
        FirestoreDatabaseProvider.resolveConfiguredDatabaseIdOrNull()
    },
    private val callableEndpointSnapshotProvider: () -> CallableBackendEndpointSnapshot = {
        defaultCallableEndpointSnapshot()
    }
) {

    fun captureAuthSessionSnapshot(): AuthSessionDiagnosticSnapshot {
        val (appInitialized, projectId) = firebaseProjectIdProvider()
        val authClient = authClientProvider()
        val isAuthInitialized = authClient.isAvailable
        val currentUser = if (isAuthInitialized) authClient.getCurrentUser() else null
        val sessionState = when {
            !isAuthInitialized -> AuthSessionStateKind.AUTH_SDK_UNAVAILABLE
            currentUser == null -> AuthSessionStateKind.SIGNED_OUT
            else -> AuthSessionStateKind.SIGNED_IN
        }
        return AuthSessionDiagnosticSnapshot(
            sessionState = sessionState,
            repositoryAuthState = formatRepoAuthState(repoAuthStateProvider()),
            isFirebaseAppInitialized = appInitialized,
            isFirebaseAuthInitialized = isAuthInitialized,
            firebaseProjectId = projectId,
            applicationId = applicationIdProvider(),
            uid = currentUser?.uid,
            primaryProviderId = currentUser?.primaryProviderId,
            providerDetails = currentUser?.providerDetails.orEmpty(),
            isEmailVerified = currentUser?.isEmailVerified ?: false,
            isAnonymous = currentUser?.isAnonymous ?: false,
            tenantId = currentUser?.tenantId,
            creationTimestampMillis = currentUser?.creationTimestampMillis,
            lastSignInTimestampMillis = currentUser?.lastSignInTimestampMillis,
            capturedAtMillis = clockMillisProvider(),
            maskedEmail = currentUser?.email?.takeIf { it.isNotBlank() }?.let(::maskSensitiveIdentifier)
        )
    }

    fun printAuthSessionState(): AuthSessionDiagnosticSnapshot {
        val snapshot = captureAuthSessionSnapshot()
        val shouldWarn = snapshot.sessionState != AuthSessionStateKind.SIGNED_IN
        logPrinter(shouldWarn, snapshot.formatBlock())
        return snapshot
    }

    suspend fun checkCurrentUserDocumentReadAccess(
        uidOverride: String? = null
    ): FirestoreUserReadCheckResult = withContext(ioDispatcher) {
        val resolvedUid = uidOverride ?: authClientProvider().takeIf { it.isAvailable }?.getCurrentUser()?.uid
        val resolvedDbId = firestoreDatabaseIdProvider()?.trim()?.takeIf { it.isNotBlank() }
        val now = clockMillisProvider()

        if (resolvedUid.isNullOrBlank()) {
            return@withContext FirestoreUserReadCheckResult(
                documentPath = "${FirestoreCollections.USERS}/<none>",
                status = FirestoreReadAccessStatus.SKIPPED_UNAUTHENTICATED,
                rulesPermittingRead = false,
                documentExists = null,
                fromCache = false,
                documentIdMatchesUid = null,
                presentRuleFields = emptyList(),
                errorCode = null,
                diagnosticSummary = "No active Firebase Auth UID; /users/{uid} rules require request.auth.uid == userId or admin claims.",
                checkedAtMillis = now,
                firestoreDatabaseId = resolvedDbId
            )
        }

        val targetPath = "${FirestoreCollections.USERS}/$resolvedUid"
        when (val probe = userDocumentReadProbe(resolvedUid)) {
            is FirestoreReadProbeOutcome.FirestoreUnavailable -> {
                FirestoreUserReadCheckResult(
                    documentPath = targetPath,
                    status = FirestoreReadAccessStatus.FIRESTORE_UNAVAILABLE,
                    rulesPermittingRead = false,
                    documentExists = null,
                    fromCache = false,
                    documentIdMatchesUid = null,
                    presentRuleFields = emptyList(),
                    errorCode = null,
                    diagnosticSummary = "FirebaseFirestore instance is not initialized on this runtime.",
                    checkedAtMillis = now,
                    firestoreDatabaseId = resolvedDbId
                )
            }

            is FirestoreReadProbeOutcome.Success -> {
                val status = if (probe.documentExists) {
                    FirestoreReadAccessStatus.PERMITTED_DOCUMENT_EXISTS
                } else {
                    FirestoreReadAccessStatus.PERMITTED_DOCUMENT_MISSING
                }
                val summary = if (probe.documentExists) {
                    "Firestore security rules permitted read access for $targetPath and the user document exists."
                } else {
                    "Firestore security rules permitted read access for $targetPath; no document exists yet (initial profile creation eligible)."
                }
                FirestoreUserReadCheckResult(
                    documentPath = targetPath,
                    status = status,
                    rulesPermittingRead = true,
                    documentExists = probe.documentExists,
                    fromCache = probe.fromCache,
                    documentIdMatchesUid = probe.documentIdMatchesUid,
                    presentRuleFields = probe.presentRuleFields,
                    errorCode = "OK",
                    diagnosticSummary = summary,
                    checkedAtMillis = now,
                    schemaStatus = probe.schemaStatus,
                    firestoreDatabaseId = resolvedDbId
                )
            }

            is FirestoreReadProbeOutcome.Failure -> {
                val sanitizedProbeMsg = VetoLogger.sanitize(probe.message)
                val status = when {
                    probe.isPermissionDenied -> FirestoreReadAccessStatus.DENIED_BY_SECURITY_RULES
                    probe.isUnauthenticated -> FirestoreReadAccessStatus.DENIED_UNAUTHENTICATED
                    probe.isNetworkUnavailable -> FirestoreReadAccessStatus.UNAVAILABLE_NETWORK
                    else -> FirestoreReadAccessStatus.ERROR_OTHER
                }
                val summary = when (status) {
                    FirestoreReadAccessStatus.DENIED_BY_SECURITY_RULES ->
                        "Firestore denied read access for $targetPath (PERMISSION_DENIED). Verify deployed firestore.rules match /users/{userId}, App Check API & debug/Play Integrity registration, and Auth UID ownership."
                    FirestoreReadAccessStatus.DENIED_UNAUTHENTICATED ->
                        "Firestore rejected credentials as UNAUTHENTICATED for $targetPath. Refresh or re-authenticate the Firebase session."
                    FirestoreReadAccessStatus.UNAVAILABLE_NETWORK ->
                        "Server read check could not reach Firestore (UNAVAILABLE). Check device connectivity and retry."
                    else ->
                        "Firestore read check failed (${probe.errorCodeName ?: "UNKNOWN"}): $sanitizedProbeMsg"
                }
                FirestoreUserReadCheckResult(
                    documentPath = targetPath,
                    status = status,
                    rulesPermittingRead = false,
                    documentExists = null,
                    fromCache = false,
                    documentIdMatchesUid = null,
                    presentRuleFields = emptyList(),
                    errorCode = probe.errorCodeName,
                    diagnosticSummary = summary,
                    checkedAtMillis = now,
                    firestoreDatabaseId = resolvedDbId
                )
            }
        }
    }

    suspend fun checkAppCheckToken(): AppCheckDiagnosticResult = withContext(ioDispatcher) {
        val now = clockMillisProvider()
        val providerKind = if (BuildConfig.DEBUG) {
            "DebugAppCheckProviderFactory (DEBUG)"
        } else {
            "PlayIntegrityAppCheckProviderFactory (RELEASE)"
        }
        when (val probe = appCheckProbe()) {
            is AppCheckProbeOutcome.Obtained -> {
                AppCheckDiagnosticResult(
                    providerKind = providerKind,
                    sdkAvailable = true,
                    tokenObtained = true,
                    expiresInMillis = probe.expiresInMillis,
                    errorCode = "OK",
                    diagnosticSummary = "App Check token acquired cleanly via $providerKind.",
                    checkedAtMillis = now
                )
            }

            is AppCheckProbeOutcome.Failed -> {
                val safeMsg = VetoLogger.sanitize(probe.message)
                val isDebugSetupHint = BuildConfig.DEBUG && (
                    safeMsg.contains("403", ignoreCase = true) ||
                        safeMsg.contains("attestation", ignoreCase = true) ||
                        safeMsg.contains("app check", ignoreCase = true) ||
                        safeMsg.contains("debug", ignoreCase = true)
                    )
                val summary = if (isDebugSetupHint) {
                    "App Check token exchange failed (${probe.errorCode ?: "ERROR"}): register Logcat's DebugAppCheckProvider UUID in Firebase Console -> App Check -> Apps -> Manage debug tokens."
                } else {
                    "App Check token acquisition failed (${probe.errorCode ?: "ERROR"}): $safeMsg"
                }
                AppCheckDiagnosticResult(
                    providerKind = providerKind,
                    sdkAvailable = true,
                    tokenObtained = false,
                    expiresInMillis = null,
                    errorCode = probe.errorCode ?: "FAILED",
                    diagnosticSummary = summary,
                    checkedAtMillis = now
                )
            }

            is AppCheckProbeOutcome.Unavailable -> {
                AppCheckDiagnosticResult(
                    providerKind = providerKind,
                    sdkAvailable = false,
                    tokenObtained = false,
                    expiresInMillis = null,
                    errorCode = "UNAVAILABLE",
                    diagnosticSummary = "FirebaseApp / FirebaseAppCheck is not initialized in this runtime.",
                    checkedAtMillis = now
                )
            }
        }
    }

    fun evaluateCallableBackendReadiness(
        authSession: AuthSessionDiagnosticSnapshot,
        appCheckCheck: AppCheckDiagnosticResult
    ): CallableBackendDiagnosticResult {
        val now = clockMillisProvider()
        val snapshot = callableEndpointSnapshotProvider()
        val expectedCount = snapshot.totalExpectedEndpoints.coerceAtLeast(1)
        val configuredCount = snapshot.configuredEndpoints.size
        val authReady = authSession.sessionState == AuthSessionStateKind.SIGNED_IN
        val appCheckReady = appCheckCheck.tokenObtained

        val status = when {
            configuredCount == 0 -> CallableBackendReadinessStatus.UNCONFIGURED_ENDPOINTS
            configuredCount < expectedCount -> CallableBackendReadinessStatus.PARTIALLY_CONFIGURED
            !authReady -> CallableBackendReadinessStatus.AUTH_REQUIRED
            !appCheckReady -> CallableBackendReadinessStatus.APP_CHECK_NOT_READY
            else -> CallableBackendReadinessStatus.READY
        }

        val summary = when (status) {
            CallableBackendReadinessStatus.READY ->
                "All $configuredCount/$expectedCount custom callable endpoints in ${snapshot.functionsRegion} are ready with Auth + App Check."
            CallableBackendReadinessStatus.UNCONFIGURED_ENDPOINTS ->
                "Custom callable endpoint URLs are not configured for region ${snapshot.functionsRegion}."
            CallableBackendReadinessStatus.PARTIALLY_CONFIGURED ->
                "Only $configuredCount/$expectedCount callable endpoints are configured in ${snapshot.functionsRegion}."
            CallableBackendReadinessStatus.AUTH_REQUIRED ->
                "Endpoints configured in ${snapshot.functionsRegion}, but an active Firebase Auth session is required before invoking callables."
            CallableBackendReadinessStatus.APP_CHECK_NOT_READY ->
                "Endpoints configured in ${snapshot.functionsRegion}, but App Check token acquisition did not succeed yet."
        }

        return CallableBackendDiagnosticResult(
            functionsRegion = snapshot.functionsRegion,
            status = status,
            configuredEndpointsCount = configuredCount,
            totalExpectedEndpoints = expectedCount,
            configuredEndpoints = snapshot.configuredEndpoints,
            authSessionReady = authReady,
            appCheckReady = appCheckReady,
            isReady = status == CallableBackendReadinessStatus.READY,
            diagnosticSummary = summary,
            checkedAtMillis = now
        )
    }

    suspend fun runDiagnostics(printToLog: Boolean = true): FirebaseSessionDiagnosticReport {
        val authSnapshot = captureAuthSessionSnapshot()
        val readCheck = checkCurrentUserDocumentReadAccess(authSnapshot.uid)
        val appCheck = checkAppCheckToken()
        val callableBackend = evaluateCallableBackendReadiness(authSnapshot, appCheck)
        val report = FirebaseSessionDiagnosticReport(
            authSession = authSnapshot,
            firestoreReadCheck = readCheck,
            generatedAtMillis = clockMillisProvider(),
            appCheckCheck = appCheck,
            callableBackendCheck = callableBackend
        )
        if (printToLog) {
            val isWarning = !readCheck.rulesPermittingRead ||
                authSnapshot.sessionState != AuthSessionStateKind.SIGNED_IN ||
                (appCheck.sdkAvailable && !appCheck.tokenObtained) ||
                !callableBackend.isReady
            logPrinter(isWarning, report.formatReport())
        }
        return report
    }

    companion object {
        private const val TAG = "FirebaseDiagnostics"
        const val DEFAULT_FUNCTIONS_REGION = "us-central1"

        private fun defaultCallableEndpointSnapshot(): CallableBackendEndpointSnapshot {
            val endpoints = listOf(
                "enrollInTraining",
                "completeTrainingCourse",
                "updateCmeProgress",
                "notifyCaseDiscussionMessage"
            )
            return CallableBackendEndpointSnapshot(
                functionsRegion = DEFAULT_FUNCTIONS_REGION,
                configuredEndpoints = if (BuildConfig.DEBUG) endpoints else endpoints,
                totalExpectedEndpoints = 4
            )
        }

        private val SAFE_RULE_METADATA_FIELDS = listOf(
            "id",
            "appRole",
            "role",
            "accountStatus",
            "verificationStatus",
            "documentVerificationStatus"
        )

        private fun formatRepoAuthState(state: AuthState): String = when (state) {
            is AuthState.Authenticated -> "Authenticated(uid=${state.user.id}, role=${state.user.appRole.name})"
            is AuthState.ProfileLoadError -> "ProfileLoadError(uid=${state.uid}, permissionDenied=${state.isPermissionDenied}, network=${state.isNetworkError})"
            is AuthState.AuthenticationError -> "AuthenticationError"
            AuthState.Authenticating -> "Authenticating"
            AuthState.Unauthenticated -> "Unauthenticated"
        }

        private fun defaultFirebaseProjectInfo(): Pair<Boolean, String?> {
            return try {
                val app = FirebaseApp.getInstance()
                true to app.options.projectId
            } catch (_: Throwable) {
                false to null
            }
        }

        suspend fun defaultServerUserDocumentProbe(uid: String): FirestoreReadProbeOutcome {
            val firestore = com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
                ?: return FirestoreReadProbeOutcome.FirestoreUnavailable

            return try {
                val snapshot = firestore.collection(FirestoreCollections.USERS)
                    .document(uid)
                    .get(Source.SERVER)
                    .await()
                val presentRuleFields = if (snapshot.exists()) {
                    SAFE_RULE_METADATA_FIELDS.filter { snapshot.contains(it) }
                } else {
                    emptyList()
                }
                val idMatch = if (snapshot.exists() && snapshot.contains("id")) {
                    snapshot.getString("id") == uid
                } else {
                    null
                }
                val schemaStatus = if (snapshot.exists()) {
                    runCatching {
                        val parsed = FirestoreUserRepository.parseUserSnapshotSafely(snapshot)
                        if (parsed.usedFallbackMapper) {
                            "RECOVERED (${parsed.fallbackReason ?: "legacy_schema"})"
                        } else {
                            "OK"
                        }
                    }.getOrElse { err ->
                        "PARSE_ERROR (${err::class.java.simpleName})"
                    }
                } else {
                    null
                }
                FirestoreReadProbeOutcome.Success(
                    documentExists = snapshot.exists(),
                    fromCache = snapshot.metadata.isFromCache,
                    documentIdMatchesUid = idMatch,
                    presentRuleFields = presentRuleFields,
                    schemaStatus = schemaStatus
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val fsEx = t as? FirebaseFirestoreException
                val code = fsEx?.code
                val msg = t.message?.take(180) ?: t::class.java.simpleName
                FirestoreReadProbeOutcome.Failure(
                    errorCodeName = code?.name ?: t::class.java.simpleName,
                    message = msg,
                    isPermissionDenied = code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                        t is SecurityException ||
                        msg.contains("PERMISSION_DENIED", ignoreCase = true),
                    isUnauthenticated = code == FirebaseFirestoreException.Code.UNAUTHENTICATED,
                    isNetworkUnavailable = code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                        code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ||
                        t is IOException
                )
            }
        }

        suspend fun defaultAppCheckProbe(): AppCheckProbeOutcome {
            val appCheck = try {
                FirebaseApp.getInstance()
                FirebaseAppCheck.getInstance()
            } catch (_: Throwable) {
                return AppCheckProbeOutcome.Unavailable
            }
            return try {
                val token = appCheck.getAppCheckToken(false).await()
                val ttl = (token.expireTimeMillis - System.currentTimeMillis()).coerceAtLeast(0L)
                AppCheckProbeOutcome.Obtained(expiresInMillis = ttl)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppCheckProbeOutcome.Failed(
                    errorCode = t::class.java.simpleName,
                    message = t.message?.take(180) ?: t::class.java.simpleName
                )
            }
        }
    }
}

private fun maskSensitiveIdentifier(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return "<none>"
    val atIndex = trimmed.indexOf('@')
    if (atIndex > 0) {
        val local = trimmed.substring(0, atIndex)
        val domain = trimmed.substring(atIndex + 1)
        val prefix = local.take(2)
        return "$prefix***@$domain"
    }
    return trimmed
}
