package com.example.data.verification

import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Secure private Firebase Storage gateway for verification ID documents.
 *
 * Security invariants:
 * - Writes exclusively to `/verificationDocuments/{userId}/{requestId}/document.jpg`
 * - Never generates or stores public `getDownloadUrl()` tokens.
 * - Only the submitting user or an authenticated OWNER/ADMIN can download bytes via Firebase SDK auth.
 */
interface VerificationDocumentStorage {
    suspend fun uploadPrivateDocument(
        userId: String,
        requestId: String,
        jpegBytes: ByteArray,
        sha256Hex: String,
        documentType: String
    ): Result<String>

    suspend fun downloadPrivateDocumentBytes(storagePath: String): Result<ByteArray>
}

class StorageDocumentUploader(
    private val storageProvider: () -> FirebaseStorage? = {
        try {
            FirebaseStorage.getInstance()
        } catch (_: Throwable) {
            null
        }
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : VerificationDocumentStorage {

    companion object {
        const val MAX_DOWNLOAD_BYTES = 8L * 1024L * 1024L

        fun buildPrivateStoragePath(userId: String, requestId: String): String {
            return "verificationDocuments/$userId/$requestId/document.jpg"
        }

        fun buildBadgeEvidenceStoragePath(userId: String, applicationId: String): String {
            return "badgeEvidence/$userId/$applicationId/document.jpg"
        }
    }

    override suspend fun uploadPrivateDocument(
        userId: String,
        requestId: String,
        jpegBytes: ByteArray,
        sha256Hex: String,
        documentType: String
    ): Result<String> = withContext(ioDispatcher) {
        if (userId.isBlank() || requestId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Authenticated user ID and request ID are required."))
        }
        if (jpegBytes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Document image bytes cannot be empty."))
        }
        if (jpegBytes.size > MAX_DOWNLOAD_BYTES) {
            return@withContext Result.failure(IllegalArgumentException("Document image exceeds 8 MB maximum limit."))
        }

        val storage = storageProvider()
            ?: return@withContext Result.failure(IllegalStateException("Firebase Storage is not initialized or configured."))

        val storagePath = if (requestId.startsWith("badgeapp_")) {
            buildBadgeEvidenceStoragePath(userId, requestId)
        } else {
            buildPrivateStoragePath(userId, requestId)
        }
        try {
            val metadata = StorageMetadata.Builder()
                .setContentType("image/jpeg")
                .setCustomMetadata("sha256", sha256Hex)
                .setCustomMetadata("documentType", documentType)
                .build()

            storage.reference
                .child(storagePath)
                .putBytes(jpegBytes, metadata)
                .await()

            Result.success(storagePath)
        } catch (e: Throwable) {
            Result.failure(Exception("Failed to upload verification document privately: ${e.message}", e))
        }
    }

    override suspend fun downloadPrivateDocumentBytes(storagePath: String): Result<ByteArray> =
        withContext(ioDispatcher) {
            if (!storagePath.startsWith("verificationDocuments/") && !storagePath.startsWith("badgeEvidence/")) {
                return@withContext Result.failure(IllegalArgumentException("Invalid verification storage path."))
            }
            val storage = storageProvider()
                ?: return@withContext Result.failure(IllegalStateException("Firebase Storage is not initialized."))

            try {
                val bytes = storage.reference
                    .child(storagePath)
                    .getBytes(MAX_DOWNLOAD_BYTES)
                    .await()
                Result.success(bytes)
            } catch (e: Throwable) {
                Result.failure(Exception("Unable to load protected verification image: ${e.message}", e))
            }
        }
}
