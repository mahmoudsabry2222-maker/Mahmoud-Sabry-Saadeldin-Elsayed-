package com.example

import com.example.core.diagnostics.FirebaseDiagnosticModule
import com.example.core.diagnostics.FirestoreReadAccessStatus
import com.example.core.diagnostics.FirestoreReadProbeOutcome
import com.example.data.VetoRepository
import com.example.data.auth.AuthProviderDetail
import com.example.data.auth.FirebaseAuthClient
import com.example.data.auth.FirebaseUserWrapper
import com.example.data.auth.MockAuthRepository
import com.example.data.remote.firebase.FirestoreCollections
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseDiagnosticModuleTest {

    private class FakeDiagnosticAuthUser(
        override val uid: String,
        override val email: String? = "dr.salma@veto.eg",
        override val displayName: String? = "Dr. Salma",
        override val isEmailVerified: Boolean = true,
        override val primaryProviderId: String = "google.com",
        override val isAnonymous: Boolean = false,
        override val providerDetails: List<AuthProviderDetail> = listOf(
            AuthProviderDetail(providerId = "firebase", providerUid = uid, isPrimaryFirebaseProvider = true),
            AuthProviderDetail(providerId = "google.com", providerUid = "google-uid-123", isPrimaryFirebaseProvider = false)
        )
    ) : FirebaseUserWrapper {
        override suspend fun getIdToken(forceRefresh: Boolean): String = "secret_token_never_logged"
        override suspend fun sendEmailVerification() {}
        override suspend fun reload() {}
        override suspend fun delete() {}
    }

    private class FakeDiagnosticAuthClient(
        private val user: FirebaseUserWrapper?,
        override val isAvailable: Boolean = true
    ) : FirebaseAuthClient {
        override fun getCurrentUser(): FirebaseUserWrapper? = user
        override suspend fun signInWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            user ?: error("No user")
        override suspend fun createUserWithEmailAndPassword(email: String, password: String): FirebaseUserWrapper =
            user ?: error("No user")
        override suspend fun sendPasswordResetEmail(email: String) {}
        override suspend fun signOut() {}
        override fun addAuthStateListener(listener: (FirebaseUserWrapper?) -> Unit): () -> Unit = {}
    }

    @Test
    fun printAuthSessionDetails_logsUidProviderAndMaskedEmailWithoutLeakingSecrets() {
        val logs = mutableListOf<Pair<Boolean, String>>()
        val module = FirebaseDiagnosticModule(
            authClientProvider = { FakeDiagnosticAuthClient(FakeDiagnosticAuthUser(uid = "uid_diag_101")) },
            logPrinter = { isWarn, msg -> logs += isWarn to msg }
        )

        val details = module.printAuthSessionDetails()

        assertTrue(details.isSignedIn)
        assertEquals("uid_diag_101", details.uid)
        assertEquals("google.com", details.primaryProvider)
        assertEquals("dr.salma@veto.eg", details.email)
        assertEquals("dr***@veto.eg", details.maskedEmail)
        assertEquals(listOf("firebase", "google.com"), details.providerIds)

        assertEquals(1, logs.size)
        assertFalse(logs.single().first)
        val printed = logs.single().second
        assertTrue(printed.contains("UID               : uid_diag_101"))
        assertTrue(printed.contains("Provider          : google.com"))
        assertTrue(printed.contains("Email             : dr***@veto.eg"))
        assertFalse(printed.contains("dr.salma@veto.eg"))
        assertFalse(printed.contains("secret_token_never_logged"))
    }

    @Test
    fun trigger_signedInAndRulesPermitRead_verifiesDiagnosticsCollectionAccess() = runBlocking {
        val logs = mutableListOf<Pair<Boolean, String>>()
        var probedCollection: String? = null
        var probedDocId: String? = null

        val module = FirebaseDiagnosticModule(
            authClientProvider = { FakeDiagnosticAuthClient(FakeDiagnosticAuthUser(uid = "uid_diag_202")) },
            diagnosticsDocumentReadProbe = { collection, docId ->
                probedCollection = collection
                probedDocId = docId
                FirestoreReadProbeOutcome.Success(documentExists = false, fromCache = false)
            },
            logPrinter = { isWarn, msg -> logs += isWarn to msg }
        )

        val report = module.trigger(printToLog = true)

        assertEquals(FirestoreCollections.DIAGNOSTICS, probedCollection)
        assertEquals("uid_diag_202", probedDocId)
        assertEquals("diagnostics/uid_diag_202", report.diagnosticsReadResult.documentPath)
        assertTrue(report.diagnosticsReadResult.rulesPermittingRead)
        assertEquals(FirestoreReadAccessStatus.PERMITTED_DOCUMENT_MISSING, report.diagnosticsReadResult.status)
        assertFalse(logs.single().first)
        assertTrue(logs.single().second.contains("Rules Permit Read : true"))
    }

    @Test
    fun trigger_permissionDeniedOnDiagnosticsCollection_reportsSecurityRulesDenial() = runBlocking {
        val logs = mutableListOf<Pair<Boolean, String>>()
        val module = FirebaseDiagnosticModule(
            authClientProvider = { FakeDiagnosticAuthClient(FakeDiagnosticAuthUser(uid = "uid_diag_denied")) },
            diagnosticsDocumentReadProbe = { _, _ ->
                FirestoreReadProbeOutcome.Failure(
                    errorCodeName = "PERMISSION_DENIED",
                    message = "Missing or insufficient permissions.",
                    isPermissionDenied = true
                )
            },
            logPrinter = { isWarn, msg -> logs += isWarn to msg }
        )

        val report = module.trigger(printToLog = true)

        assertFalse(report.diagnosticsReadResult.rulesPermittingRead)
        assertEquals(FirestoreReadAccessStatus.DENIED_BY_SECURITY_RULES, report.diagnosticsReadResult.status)
        assertEquals("PERMISSION_DENIED", report.diagnosticsReadResult.errorCode)
        assertTrue(logs.single().first)
        assertTrue(report.formatReport().contains("DENIED (PERMISSION_DENIED)"))
    }

    @Test
    fun trigger_signedOut_testsDiagnosticsCollectionAndReportsUnauthenticatedDenial() = runBlocking {
        val logs = mutableListOf<Pair<Boolean, String>>()
        var probedDocId: String? = null
        val module = FirebaseDiagnosticModule(
            authClientProvider = { FakeDiagnosticAuthClient(user = null) },
            diagnosticsDocumentReadProbe = { _, docId ->
                probedDocId = docId
                FirestoreReadProbeOutcome.Failure(
                    errorCodeName = "PERMISSION_DENIED",
                    message = "Missing or insufficient permissions.",
                    isPermissionDenied = true
                )
            },
            logPrinter = { isWarn, msg -> logs += isWarn to msg }
        )

        val report = module.trigger(printToLog = true)

        assertFalse(report.sessionDetails.isSignedIn)
        assertNull(report.sessionDetails.uid)
        assertEquals(FirebaseDiagnosticModule.UNAUTHENTICATED_PROBE_DOC_ID, probedDocId)
        assertFalse(report.diagnosticsReadResult.rulesPermittingRead)
        assertEquals(FirestoreReadAccessStatus.DENIED_BY_SECURITY_RULES, report.diagnosticsReadResult.status)
        assertTrue(logs.single().first)
    }

    @Test
    fun vetoRepository_triggerFirebaseDiagnostics_andRunSessionDiagnostics_includeDiagnosticsRead() = runBlocking {
        val diagModule = FirebaseDiagnosticModule(
            authClientProvider = { FakeDiagnosticAuthClient(FakeDiagnosticAuthUser(uid = "uid_repo_diag")) },
            diagnosticsDocumentReadProbe = { collection, docId ->
                assertEquals(FirestoreCollections.DIAGNOSTICS, collection)
                assertEquals("uid_repo_diag", docId)
                FirestoreReadProbeOutcome.Success(documentExists = true, fromCache = false)
            },
            logPrinter = { _, _ -> }
        )
        val repo = VetoRepository(
            authRepository = MockAuthRepository(),
            diagnosticModule = diagModule
        )

        val directReport = repo.triggerFirebaseDiagnostics(printToLog = true)
        assertEquals("uid_repo_diag", directReport.sessionDetails.uid)
        assertTrue(directReport.diagnosticsReadResult.rulesPermittingRead)
        assertEquals(FirestoreReadAccessStatus.PERMITTED_DOCUMENT_EXISTS, directReport.diagnosticsReadResult.status)

        val combinedReport = repo.runSessionDiagnostics(printToLog = false)
        assertEquals("diagnostics/uid_repo_diag", combinedReport.diagnosticsCollectionReadCheck?.documentPath)
        assertEquals(true, combinedReport.diagnosticsCollectionReadCheck?.rulesPermittingRead)
        repo.closeForTesting()
    }
}
