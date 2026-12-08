package com.example.core.diagnostics

import com.example.core.logging.VetoLogger
import com.example.data.auth.DefaultFirebaseAuthClient
import com.example.data.auth.FirebaseAuthClient
import com.example.data.remote.firebase.FirestoreCollections
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

data class FirebaseAuthSessionDetails(
    val isSignedIn: Boolean,
    val uid: String?,
    val primaryProvider: String?,
    val providerIds: List<String>,
    val email: String?,
    val maskedEmail: String?,
    val isEmailVerified: Boolean,
    val isAnonymous: Boolean,
    val capturedAtMillis: Long
) {
    fun formatBlock(): String = buildString {
        appendLine("[FirebaseAuth Session Details]")
        appendLine("  Session State     : ${if (isSignedIn) "SIGNED_IN" else "SIGNED_OUT"}")
        appendLine("  UID               : ${uid ?: "<none>"}")
        appendLine("  Provider          : ${primaryProvider ?: "<none>"}")
        appendLine(
            "  All Providers     : ${
                if (providerIds.isEmpty()) "<none>" else providerIds.joinToString(", ")
            }"
        )
        appendLine("  Email             : ${maskedEmail ?: "<none>"}")
        appendLine("  Email Verified    : $isEmailVerified")
        append("  Anonymous Session : $isAnonymous")
    }
}

data class DiagnosticsCollectionReadResult(
    val collectionName: String,
    val documentPath: String,
    val status: FirestoreReadAccessStatus,
    val rulesPermittingRead: Boolean,
    val documentExists: Boolean?,
    val fromCache: Boolean,
    val errorCode: String?,
    val diagnosticSummary: String,
    val checkedAtMillis: Long
) {
    fun formatBlock(): String = buildString {
        appendLine("[Firestore Diagnostics Collection Read]")
        appendLine("  Collection        : $collectionName")
        appendLine("  Target Document   : $documentPath")
        appendLine("  Rules Permit Read : $rulesPermittingRead")
        appendLine("  Status            : ${status.label}")
        appendLine("  Document Exists   : ${documentExists?.toString() ?: "unknown"}")
        appendLine("  From Cache        : $fromCache")
        if (!errorCode.isNullOrBlank()) {
            appendLine("  Firestore Code    : $errorCode")
        }
        append("  Diagnosis         : $diagnosticSummary")
    }
}

data class FirebaseDiagnosticReport(
    val sessionDetails: FirebaseAuthSessionDetails,
    val diagnosticsReadResult: DiagnosticsCollectionReadResult,
    val generatedAtMillis: Long
) {
    fun formatReport(): String = buildString {
        appendLine("=== FirebaseDiagnosticModule Report ===")
        appendLine(sessionDetails.formatBlock())
        appendLine()
        appendLine(diagnosticsReadResult.formatBlock())
        append("=======================================")
    }
}

/**
 * Diagnostic module that, when triggered, prints current `FirebaseAuth` session details
 * (UID, Provider, Email — with email local-part masked in log output) and performs a
 * live server read against the designated `diagnostics` Firestore collection to verify
 * security rule permissions.
 */
class FirebaseDiagnosticModule(
    private val authClientProvider: () -> FirebaseAuthClient = { DefaultFirebaseAuthClient() },
    private val diagnosticsCollection: String = FirestoreCollections.DIAGNOSTICS,
    private val diagnosticsDocumentReadProbe: suspend (collection: String, documentId: String) -> FirestoreReadProbeOutcome =
        { collection, docId -> defaultDiagnosticsReadProbe(collection, docId) },
    private val clockMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val logPrinter: (isWarning: Boolean, message: String) -> Unit = { isWarning, message ->
        if (isWarning) {
            VetoLogger.w(TAG, message)
        } else {
            VetoLogger.i(TAG, message)
        }
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    fun captureAuthSessionDetails(): FirebaseAuthSessionDetails {
        val client = authClientProvider()
        val user = if (client.isAvailable) client.getCurrentUser() else null
        val providers = user?.providerDetails.orEmpty()
            .map { it.providerId }
            .filter { it.isNotBlank() }
            .distinct()
        val primaryProvider = user?.primaryProviderId
            ?.takeIf { it.isNotBlank() }
            ?: providers.firstOrNull()
        val rawEmail = user?.email?.takeIf { it.isNotBlank() }
        val masked = rawEmail?.let(::maskEmailForLog)

        return FirebaseAuthSessionDetails(
            isSignedIn = user != null,
            uid = user?.uid,
            primaryProvider = primaryProvider,
            providerIds = providers,
            email = rawEmail,
            maskedEmail = masked,
            isEmailVerified = user?.isEmailVerified ?: false,
            isAnonymous = user?.isAnonymous ?: false,
            capturedAtMillis = clockMillisProvider()
        )
    }

    fun printAuthSessionDetails(): FirebaseAuthSessionDetails {
        val details = captureAuthSessionDetails()
        logPrinter(!details.isSignedIn, details.formatBlock())
        return details
    }

    suspend fun testDiagnosticsCollectionRead(
        documentIdOverride: String? = null
    ): DiagnosticsCollectionReadResult = withContext(ioDispatcher) {
        val client = authClientProvider()
        val activeUid = if (client.isAvailable) client.getCurrentUser()?.uid else null
        val targetDocId = documentIdOverride?.takeIf { it.isNotBlank() }
            ?: activeUid?.takeIf { it.isNotBlank() }
            ?: UNAUTHENTICATED_PROBE_DOC_ID
        val path = "$diagnosticsCollection/$targetDocId"
        val now = clockMillisProvider()

        when (val probe = diagnosticsDocumentReadProbe(diagnosticsCollection, targetDocId)) {
            is FirestoreReadProbeOutcome.FirestoreUnavailable -> {
                DiagnosticsCollectionReadResult(
                    collectionName = diagnosticsCollection,
                    documentPath = path,
                    status = FirestoreReadAccessStatus.FIRESTORE_UNAVAILABLE,
                    rulesPermittingRead = false,
                    documentExists = null,
                    fromCache = false,
                    errorCode = null,
                    diagnosticSummary = "FirebaseFirestore is unavailable in this runtime.",
                    checkedAtMillis = now
                )
            }

            is FirestoreReadProbeOutcome.Success -> {
                val status = if (probe.documentExists) {
                    FirestoreReadAccessStatus.PERMITTED_DOCUMENT_EXISTS
                } else {
                    FirestoreReadAccessStatus.PERMITTED_DOCUMENT_MISSING
                }
                val summary = if (probe.documentExists) {
                    "Security rules permitted read access on optional probe $path and the diagnostics document exists."
                } else {
                    "Optional diagnostics probe $path does not exist yet; rules permitted read access (Firebase Firestore is healthy)."
                }
                DiagnosticsCollectionReadResult(
                    collectionName = diagnosticsCollection,
                    documentPath = path,
                    status = status,
                    rulesPermittingRead = true,
                    documentExists = probe.documentExists,
                    fromCache = probe.fromCache,
                    errorCode = "OK",
                    diagnosticSummary = summary,
                    checkedAtMillis = now
                )
            }

            is FirestoreReadProbeOutcome.Failure -> {
                val status = when {
                    probe.isPermissionDenied -> FirestoreReadAccessStatus.DENIED_BY_SECURITY_RULES
                    probe.isUnauthenticated -> FirestoreReadAccessStatus.DENIED_UNAUTHENTICATED
                    probe.isNetworkUnavailable -> FirestoreReadAccessStatus.UNAVAILABLE_NETWORK
                    else -> FirestoreReadAccessStatus.ERROR_OTHER
                }
                val summary = when (status) {
                    FirestoreReadAccessStatus.DENIED_BY_SECURITY_RULES ->
                        "Security rules denied read access on $path (PERMISSION_DENIED). Confirm Auth UID ownership, App Check, and deployed firestore.rules."
                    FirestoreReadAccessStatus.DENIED_UNAUTHENTICATED ->
                        "Firestore rejected the diagnostic read on $path as UNAUTHENTICATED."
                    FirestoreReadAccessStatus.UNAVAILABLE_NETWORK ->
                        "Network unavailable while testing Firestore read on $path."
                    else ->
                        "Diagnostic Firestore read failed on $path (${probe.errorCodeName ?: "UNKNOWN"}): ${probe.message}"
                }
                DiagnosticsCollectionReadResult(
                    collectionName = diagnosticsCollection,
                    documentPath = path,
                    status = status,
                    rulesPermittingRead = false,
                    documentExists = null,
                    fromCache = false,
                    errorCode = probe.errorCodeName,
                    diagnosticSummary = summary,
                    checkedAtMillis = now
                )
            }
        }
    }

    suspend fun trigger(printToLog: Boolean = true): FirebaseDiagnosticReport {
        val sessionDetails = captureAuthSessionDetails()
        val readResult = testDiagnosticsCollectionRead(documentIdOverride = sessionDetails.uid)
        val report = FirebaseDiagnosticReport(
            sessionDetails = sessionDetails,
            diagnosticsReadResult = readResult,
            generatedAtMillis = clockMillisProvider()
        )
        if (printToLog) {
            val isWarning = !sessionDetails.isSignedIn || !readResult.rulesPermittingRead
            logPrinter(isWarning, report.formatReport())
        }
        return report
    }

    companion object {
        private const val TAG = "FirebaseDiagnosticModule"
        const val UNAUTHENTICATED_PROBE_DOC_ID = "unauthenticated_probe"

        suspend fun defaultDiagnosticsReadProbe(
            collection: String,
            documentId: String
        ): FirestoreReadProbeOutcome {
            val firestore = com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
                ?: return FirestoreReadProbeOutcome.FirestoreUnavailable

            return try {
                val snapshot = firestore.collection(collection)
                    .document(documentId)
                    .get(Source.SERVER)
                    .await()
                FirestoreReadProbeOutcome.Success(
                    documentExists = snapshot.exists(),
                    fromCache = snapshot.metadata.isFromCache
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

        internal fun maskEmailForLog(rawEmail: String): String {
            val trimmed = rawEmail.trim()
            if (trimmed.isBlank()) return "<none>"
            val atIdx = trimmed.indexOf('@')
            if (atIdx <= 0) return "<masked>"
            val local = trimmed.substring(0, atIdx)
            val domain = trimmed.substring(atIdx + 1)
            return "${local.take(2)}***@$domain"
        }
    }
}
