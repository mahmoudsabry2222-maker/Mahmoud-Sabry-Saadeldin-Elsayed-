package com.example.data.verification

import com.example.core.logging.VetoLogger
import com.example.data.remote.firebase.FirestoreAuthGuard
import com.example.data.remote.firebase.FirestoreCollections
import com.example.data.remote.firebase.FirestoreErrorMapper
import com.example.models.AppRole
import com.example.models.DocumentVerificationStatus
import com.example.models.RegistrationCategory
import com.example.models.SupportedDocumentType
import com.example.models.VerificationStatus
import com.example.models.VerificationSubmission
import com.example.models.VerificationType
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Production Firebase Firestore + Private Storage + Cloud Functions implementation of [VerificationRepository].
 *
 * Security invariants:
 * - Never permits AI or client writes to self-approve (`APPROVED`/`VERIFIED`).
 * - Blocks duplicate active PENDING submissions and reuse of previously rejected image SHA-256 hashes.
 * - Uploads ID photos exclusively to private path `/verificationDocuments/{userId}/{requestId}/document.jpg`.
 */
class FirestoreVerificationRepository(
    initialSubmissions: List<VerificationSubmission> = emptyList(),
    private val firestoreProvider: () -> FirebaseFirestore? = {
        com.example.data.remote.firebase.FirestoreDatabaseProvider.getInstanceOrNull()
    },
    private val documentStorage: VerificationDocumentStorage = StorageDocumentUploader(),
    private val functionsProvider: () -> FirebaseFunctions? = {
        try {
            FirebaseFunctions.getInstance("us-central1")
        } catch (_: Throwable) {
            null
        }
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : VerificationRepository {

    private val tag = "VETO_FirestoreVerifRepo"
    private val scope = CoroutineScope(ioDispatcher)

    private val _submissions = MutableStateFlow(initialSubmissions)
    override val submissions: StateFlow<List<VerificationSubmission>> = _submissions.asStateFlow()

    private val _repositoryError = MutableStateFlow<String?>(null)
    val repositoryError: StateFlow<String?> = _repositoryError.asStateFlow()

    private var activeUserId: String = ""
    private var verificationListener: ListenerRegistration? = null

    fun setActiveUserId(userId: String) {
        if (activeUserId == userId && verificationListener != null) return
        activeUserId = userId
        _repositoryError.value = null
        cleanup()
        if (userId.isBlank() || !FirestoreAuthGuard.hasActiveSessionFor(userId)) {
            _submissions.value = emptyList()
            return
        }
        val firestore = firestoreProvider() ?: return
        try {
            verificationListener = firestore.collection(FirestoreCollections.VERIFICATION_REQUESTS)
                .whereEqualTo("userId", userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        val msg = FirestoreAuthGuard.handleListenerError(tag, "VerificationRequests", error, userId) {
                            verificationListener?.remove()
                            verificationListener = null
                        }
                        _repositoryError.value = msg
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val items = snapshot.documents
                            .mapNotNull { parseSubmission(it) }
                            .sortedByDescending { it.submittedAtMillis }
                        _submissions.value = items
                    }
                }
        } catch (e: Throwable) {
            VetoLogger.w(tag, "Failed to attach verification listener: ${e.message}")
        }
    }

    fun cleanup() {
        verificationListener?.remove()
        verificationListener = null
    }

    override suspend fun submitVerification(submission: VerificationSubmission): Result<VerificationSubmission> {
        return submitVerifiedDocument(submission, sanitizedJpegBytes = null)
    }

    override suspend fun submitVerifiedDocument(
        submission: VerificationSubmission,
        sanitizedJpegBytes: ByteArray?
    ): Result<VerificationSubmission> = withContext(ioDispatcher) {
        if (submission.userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Authenticated user session is required."))
        }
        if (submission.documentType == SupportedDocumentType.UNKNOWN && sanitizedJpegBytes != null) {
            return@withContext Result.failure(
                IllegalArgumentException("Unsupported document cannot be submitted for verification.")
            )
        }

        // Anti-spam check: prevent duplicate active PENDING request
        val currentSubmissions = _submissions.value.filter { it.userId == submission.userId }
        if (currentSubmissions.any { it.documentVerificationStatus == DocumentVerificationStatus.PENDING }) {
            return@withContext Result.failure(
                IllegalStateException("You already have an active verification request pending review.")
            )
        }

        // Duplicate rejected image SHA-256 guard
        val incomingHash = submission.imageSha256
        if (!incomingHash.isNullOrBlank() &&
            currentSubmissions.any {
                (it.documentVerificationStatus == DocumentVerificationStatus.REJECTED ||
                    it.documentVerificationStatus == DocumentVerificationStatus.NEEDS_RESUBMISSION) &&
                    it.imageSha256 == incomingHash
            }
        ) {
            return@withContext Result.failure(
                IllegalArgumentException("This photo matches a previously rejected submission. Please capture a clearer new photo.")
            )
        }

        // Security invariant: submission status may NEVER be APPROVED on creation
        var safeSubmission = submission.copy(
            status = VerificationStatus.PENDING,
            documentVerificationStatus = DocumentVerificationStatus.PENDING,
            reviewedByUid = null,
            reviewedAtMillis = null,
            submittedAtMillis = submission.submittedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        )

        // Upload private image to Firebase Storage if bytes provided
        if (sanitizedJpegBytes != null) {
            val uploadRes = documentStorage.uploadPrivateDocument(
                userId = safeSubmission.userId,
                requestId = safeSubmission.id,
                jpegBytes = sanitizedJpegBytes,
                sha256Hex = safeSubmission.imageSha256.orEmpty(),
                documentType = safeSubmission.documentType.name
            )
            if (uploadRes.isFailure) {
                val err = uploadRes.exceptionOrNull()
                val msg = err?.message ?: "Failed to upload document image securely."
                _repositoryError.value = msg
                return@withContext Result.failure(Exception(msg, err))
            }
            safeSubmission = safeSubmission.copy(storagePath = uploadRes.getOrNull())
        }

        val previous = _submissions.value
        _submissions.value = listOf(safeSubmission) + previous.filterNot { it.id == safeSubmission.id }

        val payload = buildFirestorePayload(safeSubmission)

        // Strictly fail closed: verification submissions must execute via trusted backend Cloud Function
        val functions = functionsProvider()
        if (functions == null) {
            _submissions.value = previous
            val msg = "Verification backend service is unavailable. Please try again when connected."
            _repositoryError.value = msg
            return@withContext Result.failure(IllegalStateException(msg))
        }

        return@withContext try {
            functions.getHttpsCallable("submitVerificationRequest")
                .call(payload)
                .await()
            VetoLogger.i(tag, "Submitted verification via trusted backend: ${safeSubmission.id}")
            Result.success(safeSubmission)
        } catch (e: FirebaseFunctionsException) {
            _submissions.value = previous
            val msg = e.message ?: "Verification submission failed (${e.code.name})."
            VetoLogger.e(tag, "submitVerificationRequest callable failed: $msg", e)
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        } catch (e: Throwable) {
            _submissions.value = previous
            val msg = e.message ?: "Verification submission failed."
            VetoLogger.e(tag, "submitVerificationRequest call failed: $msg", e)
            _repositoryError.value = msg
            Result.failure(Exception(msg, e))
        }
    }

    override fun getSubmissionForUser(userId: String): VerificationSubmission? {
        return _submissions.value.firstOrNull { it.userId == userId }
    }

    override fun updateSubmissionStatus(submissionId: String, newStatus: VerificationStatus) {
        val msg = "Direct client verification status changes are disabled; use trusted reviewVerificationRequest."
        VetoLogger.w(tag, "Blocked direct client updateSubmissionStatus for $submissionId ($newStatus)")
        _repositoryError.value = msg
    }

    companion object {
        fun buildFirestorePayload(submission: VerificationSubmission): Map<String, Any?> = mapOf(
            "id" to submission.id,
            "userId" to submission.userId,
            "type" to submission.type.name,
            "fullNameOrEntity" to submission.fullNameOrEntity,
            "licenseOrRegistrationNumber" to submission.licenseOrRegistrationNumber,
            "issuingAuthorityOrCountry" to submission.issuingAuthorityOrCountry,
            "graduationOrEstablishmentYear" to submission.graduationOrEstablishmentYear,
            "notes" to submission.notes,
            "status" to submission.status.name,
            "documentVerificationStatus" to submission.documentVerificationStatus.name,
            "documentType" to submission.documentType.name,
            "suggestedRole" to (submission.suggestedRole?.name ?: ""),
            "confidenceScore" to submission.confidenceScore,
            "imageQuality" to submission.imageQuality,
            "detectedIssues" to submission.detectedIssues,
            "storagePath" to (submission.storagePath ?: ""),
            "imageSha256" to (submission.imageSha256 ?: ""),
            "submittedTimestamp" to submission.submittedTimestamp,
            "submittedAtMillis" to submission.submittedAtMillis,
            "applicantEmail" to submission.applicantEmail,
            "registrationCategory" to submission.registrationCategory.name
        )

        fun parseSubmission(doc: DocumentSnapshot): VerificationSubmission? {
            val id = doc.getString("id") ?: doc.id
            val uId = doc.getString("userId") ?: return null
            val type = try {
                VerificationType.valueOf(doc.getString("type") ?: VerificationType.VETERINARIAN.name)
            } catch (_: Exception) {
                VerificationType.VETERINARIAN
            }
            val docStatus = try {
                val rawDocStatus = doc.getString("documentVerificationStatus")
                if (!rawDocStatus.isNullOrBlank()) {
                    DocumentVerificationStatus.valueOf(rawDocStatus)
                } else {
                    when (doc.getString("status")) {
                        "VERIFIED", "APPROVED" -> DocumentVerificationStatus.APPROVED
                        "REJECTED" -> DocumentVerificationStatus.REJECTED
                        "NEEDS_RESUBMISSION" -> DocumentVerificationStatus.NEEDS_RESUBMISSION
                        "UNVERIFIED", "NOT_SUBMITTED" -> DocumentVerificationStatus.NOT_SUBMITTED
                        else -> DocumentVerificationStatus.PENDING
                    }
                }
            } catch (_: Exception) {
                DocumentVerificationStatus.PENDING
            }
            val status = when (docStatus) {
                DocumentVerificationStatus.APPROVED -> VerificationStatus.VERIFIED
                DocumentVerificationStatus.PENDING -> VerificationStatus.PENDING
                DocumentVerificationStatus.REJECTED,
                DocumentVerificationStatus.NEEDS_RESUBMISSION -> VerificationStatus.REJECTED
                DocumentVerificationStatus.NOT_SUBMITTED -> VerificationStatus.UNVERIFIED
            }
            val docType = try {
                SupportedDocumentType.valueOf(doc.getString("documentType") ?: SupportedDocumentType.UNKNOWN.name)
            } catch (_: Exception) {
                SupportedDocumentType.UNKNOWN
            }
            val suggestedRole = doc.getString("suggestedRole")?.takeIf { it.isNotBlank() }?.let {
                try {
                    AppRole.valueOf(it)
                } catch (_: Exception) {
                    null
                }
            }
            @Suppress("UNCHECKED_CAST")
            val issues = (doc.get("detectedIssues") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

            val regCategory = doc.getString("registrationCategory")?.let { raw ->
                try {
                    RegistrationCategory.valueOf(raw)
                } catch (_: Exception) {
                    null
                }
            } ?: if (docType == SupportedDocumentType.VETERINARY_STUDENT_ID) {
                RegistrationCategory.STUDENT_REGISTRATION
            } else {
                RegistrationCategory.SYNDICATE_LICENSE
            }

            return VerificationSubmission(
                id = id,
                userId = uId,
                type = type,
                fullNameOrEntity = doc.getString("fullNameOrEntity") ?: "",
                licenseOrRegistrationNumber = doc.getString("licenseOrRegistrationNumber") ?: "",
                issuingAuthorityOrCountry = doc.getString("issuingAuthorityOrCountry") ?: "",
                graduationOrEstablishmentYear = doc.getString("graduationOrEstablishmentYear") ?: "",
                notes = doc.getString("notes") ?: "",
                status = status,
                submittedTimestamp = doc.getString("submittedTimestamp") ?: "Just now",
                documentType = docType,
                suggestedRole = suggestedRole,
                confidenceScore = doc.getDouble("confidenceScore") ?: 0.0,
                imageQuality = doc.getString("imageQuality") ?: "UNSPECIFIED",
                detectedIssues = issues,
                documentVerificationStatus = docStatus,
                storagePath = doc.getString("storagePath")?.takeIf { it.isNotBlank() },
                imageSha256 = doc.getString("imageSha256")?.takeIf { it.isNotBlank() },
                rejectionReason = doc.getString("rejectionReason")?.takeIf { it.isNotBlank() },
                reviewedByUid = doc.getString("reviewedByUid")?.takeIf { it.isNotBlank() },
                reviewedAtMillis = doc.getLong("reviewedAtMillis"),
                submittedAtMillis = doc.getLong("submittedAtMillis") ?: 0L,
                applicantEmail = doc.getString("applicantEmail") ?: "",
                registrationCategory = regCategory
            )
        }
    }
}
