package com.example.data.verification

import com.example.models.DocumentVerificationStatus
import com.example.models.VerificationStatus
import com.example.models.VerificationSubmission
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MockVerificationRepository : VerificationRepository {
    private val _submissions = MutableStateFlow<List<VerificationSubmission>>(emptyList())
    override val submissions: StateFlow<List<VerificationSubmission>> = _submissions.asStateFlow()

    override suspend fun submitVerification(submission: VerificationSubmission): Result<VerificationSubmission> {
        return submitVerifiedDocument(submission, sanitizedJpegBytes = null)
    }

    override suspend fun submitVerifiedDocument(
        submission: VerificationSubmission,
        sanitizedJpegBytes: ByteArray?
    ): Result<VerificationSubmission> {
        delay(250)
        val userSubmissions = _submissions.value.filter { it.userId == submission.userId }
        if (userSubmissions.any { it.documentVerificationStatus == DocumentVerificationStatus.PENDING }) {
            return Result.failure(IllegalStateException("A verification request is already pending review."))
        }
        val sha = submission.imageSha256
        if (!sha.isNullOrBlank() && userSubmissions.any {
                (it.documentVerificationStatus == DocumentVerificationStatus.REJECTED ||
                    it.documentVerificationStatus == DocumentVerificationStatus.NEEDS_RESUBMISSION) &&
                    it.imageSha256 == sha
            }
        ) {
            return Result.failure(IllegalArgumentException("Please capture a new document photo instead of reusing a rejected image."))
        }
        val stored = submission.copy(
            status = VerificationStatus.PENDING,
            documentVerificationStatus = DocumentVerificationStatus.PENDING,
            storagePath = if (sanitizedJpegBytes != null) {
                StorageDocumentUploader.buildPrivateStoragePath(submission.userId, submission.id)
            } else {
                submission.storagePath
            },
            submittedAtMillis = submission.submittedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
        _submissions.value = listOf(stored) + _submissions.value.filterNot { it.id == stored.id }
        return Result.success(stored)
    }

    override fun getSubmissionForUser(userId: String): VerificationSubmission? {
        return _submissions.value.firstOrNull { it.userId == userId }
    }

    override fun updateSubmissionStatus(submissionId: String, newStatus: VerificationStatus) {
        _submissions.value = _submissions.value.map {
            if (it.id == submissionId) {
                it.copy(
                    status = newStatus,
                    documentVerificationStatus = when (newStatus) {
                        VerificationStatus.VERIFIED -> DocumentVerificationStatus.APPROVED
                        VerificationStatus.PENDING -> DocumentVerificationStatus.PENDING
                        VerificationStatus.REJECTED -> DocumentVerificationStatus.REJECTED
                        VerificationStatus.UNVERIFIED -> DocumentVerificationStatus.NOT_SUBMITTED
                    }
                )
            } else {
                it
            }
        }
    }
}
