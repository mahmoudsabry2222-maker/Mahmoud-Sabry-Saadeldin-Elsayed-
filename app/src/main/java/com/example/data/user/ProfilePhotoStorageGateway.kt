package com.example.data.user

import com.example.core.logging.VetoLogger
import com.example.core.profile.ProfilePhotoProcessor
import com.example.core.profile.SupportedProfileImageMime
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

data class ProfilePhotoUploadResult(
    val downloadUrl: String,
    val storagePath: String
)

interface ProfilePhotoStorage {
    suspend fun uploadProfilePhoto(
        userId: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit = {}
    ): Result<ProfilePhotoUploadResult>

    suspend fun deleteProfilePhoto(
        storagePath: String,
        expectedUserId: String
    ): Result<Unit>
}

class FirebaseProfilePhotoStorage(
    private val storageProvider: () -> FirebaseStorage? = {
        try {
            FirebaseStorage.getInstance()
        } catch (_: Throwable) {
            null
        }
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ProfilePhotoStorage {

    private val tag = "ProfilePhotoStorage"

    companion object {
        fun buildStoragePath(userId: String, uniqueId: String = UUID.randomUUID().toString().replace("-", "").take(12)): String {
            return "profilePhotos/$userId/profile_$uniqueId.jpg"
        }
    }

    override suspend fun uploadProfilePhoto(
        userId: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<ProfilePhotoUploadResult> = withContext(ioDispatcher) {
        if (userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("You must be signed in to upload a profile photo."))
        }

        val validation = ProfilePhotoProcessor.validateUploadPayload(
            bytes = jpegBytes,
            contentType = SupportedProfileImageMime.JPEG.mimeType
        )
        if (validation.isFailure) {
            return@withContext Result.failure(validation.exceptionOrNull()!!)
        }

        val storage = storageProvider()
            ?: return@withContext Result.failure(IllegalStateException("Firebase Storage is not initialized."))

        val storagePath = buildStoragePath(userId)
        val fileRef = storage.reference.child(storagePath)

        try {
            onProgress(0.05f)
            val metadata = StorageMetadata.Builder()
                .setContentType(SupportedProfileImageMime.JPEG.mimeType)
                .setCacheControl("public, max-age=3600")
                .build()

            val uploadTask = fileRef.putBytes(jpegBytes, metadata)
            uploadTask.addOnProgressListener { snapshot ->
                val total = snapshot.totalByteCount
                if (total > 0L) {
                    val fraction = (snapshot.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0.05f, 0.92f)
                    onProgress(fraction)
                }
            }
            uploadTask.await()
            onProgress(0.95f)

            val downloadUrl = try {
                fileRef.downloadUrl.await().toString()
            } catch (urlError: Throwable) {
                // Best-effort cleanup of uploaded object if downloadUrl retrieval fails
                runCatching { fileRef.delete().await() }
                throw urlError
            }

            onProgress(1f)
            Result.success(
                ProfilePhotoUploadResult(
                    downloadUrl = downloadUrl,
                    storagePath = storagePath
                )
            )
        } catch (e: Throwable) {
            val friendly = mapStorageError(e, "Failed to upload profile photo.")
            VetoLogger.w(tag, "Profile photo upload failed for $userId: ${e.message}", e)
            Result.failure(Exception(friendly, e))
        }
    }

    override suspend fun deleteProfilePhoto(
        storagePath: String,
        expectedUserId: String
    ): Result<Unit> = withContext(ioDispatcher) {
        if (expectedUserId.isBlank() || !storagePath.startsWith("profilePhotos/$expectedUserId/")) {
            return@withContext Result.failure(
                IllegalArgumentException("Refusing to delete profile photo outside the authenticated user's path.")
            )
        }
        val storage = storageProvider()
            ?: return@withContext Result.failure(IllegalStateException("Firebase Storage is not initialized."))

        try {
            storage.reference.child(storagePath).delete().await()
            Result.success(Unit)
        } catch (e: StorageException) {
            if (e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND) {
                // Already deleted or absent — treat cleanup as complete
                Result.success(Unit)
            } else {
                val friendly = mapStorageError(e, "Unable to delete previous profile photo.")
                VetoLogger.w(tag, "Storage delete failed for $storagePath: ${e.message}", e)
                Result.failure(Exception(friendly, e))
            }
        } catch (e: Throwable) {
            val friendly = mapStorageError(e, "Unable to delete previous profile photo.")
            VetoLogger.w(tag, "Storage delete failed for $storagePath: ${e.message}", e)
            Result.failure(Exception(friendly, e))
        }
    }

    private fun mapStorageError(error: Throwable, fallback: String): String {
        if (error is StorageException) {
            return when (error.errorCode) {
                StorageException.ERROR_NOT_AUTHENTICATED,
                StorageException.ERROR_NOT_AUTHORIZED ->
                    "You do not have permission to update this profile photo. Please sign in again."
                StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                    "Network connection timed out while uploading. Please check your internet connection and retry."
                StorageException.ERROR_CANCELED ->
                    "Profile photo upload was cancelled."
                StorageException.ERROR_QUOTA_EXCEEDED ->
                    "Storage limit reached. Please contact support or try again later."
                else -> error.localizedMessage ?: fallback
            }
        }
        val msg = error.message.orEmpty()
        return when {
            msg.contains("network", ignoreCase = true) ||
                msg.contains("offline", ignoreCase = true) ||
                msg.contains("unable to resolve host", ignoreCase = true) ->
                "You appear to be offline. Please connect to the internet and try again."
            msg.isNotBlank() -> msg
            else -> fallback
        }
    }
}

class LocalMockProfilePhotoStorage : ProfilePhotoStorage {
    private val storedPaths = mutableSetOf<String>()

    override suspend fun uploadProfilePhoto(
        userId: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<ProfilePhotoUploadResult> {
        if (userId.isBlank()) {
            return Result.failure(IllegalStateException("Authentication required."))
        }
        val validation = ProfilePhotoProcessor.validateUploadPayload(jpegBytes, SupportedProfileImageMime.JPEG.mimeType)
        if (validation.isFailure) return Result.failure(validation.exceptionOrNull()!!)

        onProgress(0.5f)
        val path = FirebaseProfilePhotoStorage.buildStoragePath(userId)
        storedPaths.add(path)
        onProgress(1f)
        return Result.success(
            ProfilePhotoUploadResult(
                downloadUrl = "https://firebasestorage.googleapis.com/v0/b/veto-c2548.firebasestorage.app/o/$path?alt=media",
                storagePath = path
            )
        )
    }

    override suspend fun deleteProfilePhoto(storagePath: String, expectedUserId: String): Result<Unit> {
        if (!storagePath.startsWith("profilePhotos/$expectedUserId/")) {
            return Result.failure(IllegalArgumentException("Invalid storage path for user."))
        }
        storedPaths.remove(storagePath)
        return Result.success(Unit)
    }
}
