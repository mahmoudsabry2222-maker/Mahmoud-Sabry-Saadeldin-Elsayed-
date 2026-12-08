package com.example.data.verification

import com.example.models.VerificationStatus
import com.example.models.VerificationSubmission
import kotlinx.coroutines.flow.StateFlow

interface VerificationRepository {
    val submissions: StateFlow<List<VerificationSubmission>>
    suspend fun submitVerification(submission: VerificationSubmission): Result<VerificationSubmission>

    suspend fun submitVerifiedDocument(
        submission: VerificationSubmission,
        sanitizedJpegBytes: ByteArray?
    ): Result<VerificationSubmission> = submitVerification(submission)

    fun getSubmissionForUser(userId: String): VerificationSubmission?
    fun updateSubmissionStatus(submissionId: String, newStatus: VerificationStatus)
}
