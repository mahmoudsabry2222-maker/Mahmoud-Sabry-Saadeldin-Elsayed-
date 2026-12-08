package com.example.core.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

enum class SupportedProfileImageMime(val mimeType: String) {
    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp")
}

data class ProcessedProfilePhoto(
    val bitmap: Bitmap,
    val jpegBytes: ByteArray,
    val contentType: String = SupportedProfileImageMime.JPEG.mimeType,
    val width: Int,
    val height: Int
)

/**
 * Validates, EXIF-orients, resizes, and compresses user profile photos before upload.
 *
 * Security & privacy invariants:
 * - Enforces JPEG, PNG, and WebP via both MIME header (when supplied) and binary magic bytes.
 * - Rejects files > 5 MB after compression (and protects memory with a 25 MB raw read cap).
 * - Re-encodes to clean JPEG to strip EXIF metadata (GPS, camera serials) while preserving rotation.
 */
object ProfilePhotoProcessor {
    const val MAX_UPLOAD_SIZE_BYTES = 5L * 1024L * 1024L // 5 MB
    const val MAX_RAW_READ_BYTES = 25 * 1024 * 1024 // 25 MB decoded stream guard
    const val MAX_DIMENSION_PX = 1024

    private val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )

    fun isAllowedMimeType(mimeType: String?): Boolean {
        if (mimeType.isNullOrBlank()) return false
        return mimeType.trim().lowercase() in ALLOWED_MIME_TYPES
    }

    fun detectMimeTypeFromMagicBytes(bytes: ByteArray): SupportedProfileImageMime? {
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return SupportedProfileImageMime.JPEG
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return SupportedProfileImageMime.PNG
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return SupportedProfileImageMime.WEBP
        }
        return null
    }

    fun validateRawImageBytes(
        bytes: ByteArray,
        declaredMimeType: String? = null
    ): Result<SupportedProfileImageMime> {
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Selected image file is empty."))
        }
        if (bytes.size > MAX_RAW_READ_BYTES) {
            return Result.failure(IllegalArgumentException("Image file is too large to process (max 25 MB input)."))
        }
        if (declaredMimeType != null && !isAllowedMimeType(declaredMimeType)) {
            return Result.failure(
                IllegalArgumentException("Unsupported image format ($declaredMimeType). Please select a JPEG, PNG, or WebP image.")
            )
        }
        val detected = detectMimeTypeFromMagicBytes(bytes)
            ?: return Result.failure(
                IllegalArgumentException("Invalid or unsupported image file. Please select a valid JPEG, PNG, or WebP photo.")
            )
        return Result.success(detected)
    }

    fun validateUploadPayload(
        bytes: ByteArray,
        contentType: String = SupportedProfileImageMime.JPEG.mimeType
    ): Result<Unit> {
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Processed profile photo cannot be empty."))
        }
        if (bytes.size.toLong() > MAX_UPLOAD_SIZE_BYTES) {
            return Result.failure(IllegalArgumentException("Profile photo exceeds the 5 MB upload limit."))
        }
        if (!isAllowedMimeType(contentType)) {
            return Result.failure(IllegalArgumentException("Unsupported image content type: $contentType"))
        }
        if (detectMimeTypeFromMagicBytes(bytes) == null) {
            return Result.failure(IllegalArgumentException("Profile photo payload is not a valid image."))
        }
        return Result.success(Unit)
    }

    fun readAndProcessFromUri(context: Context, uri: Uri): Result<ProcessedProfilePhoto> {
        val resolver = context.contentResolver
        val declaredMime = try {
            resolver.getType(uri)
        } catch (_: Throwable) {
            null
        }
        if (declaredMime != null && !isAllowedMimeType(declaredMime)) {
            return Result.failure(
                IllegalArgumentException("Unsupported file type ($declaredMime). Please choose a JPEG, PNG, or WebP photo.")
            )
        }

        val rawBytes = try {
            resolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var totalRead = 0
                while (true) {
                    val read = stream.read(chunk)
                    if (read == -1) break
                    totalRead += read
                    if (totalRead > MAX_RAW_READ_BYTES) {
                        return Result.failure(
                            IllegalArgumentException("Selected image is too large to process. Please choose a smaller photo.")
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return Result.failure(
                IllegalStateException("Unable to open the selected image. Please try another photo.")
            )
        } catch (sec: SecurityException) {
            return Result.failure(
                IllegalStateException("Access to the selected image was denied. Please pick the photo again.", sec)
            )
        } catch (e: Throwable) {
            return Result.failure(
                IllegalStateException("Failed to read the selected image: ${e.message ?: "Unknown error"}", e)
            )
        }

        return processBytes(rawBytes, declaredMime)
    }

    fun processBytes(
        rawBytes: ByteArray,
        declaredMimeType: String? = null
    ): Result<ProcessedProfilePhoto> {
        val mimeValidation = validateRawImageBytes(rawBytes, declaredMimeType)
        if (mimeValidation.isFailure) {
            return Result.failure(mimeValidation.exceptionOrNull()!!)
        }

        val orientation = readExifOrientation(rawBytes)

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return Result.failure(
                IllegalArgumentException("Could not decode the selected image. The file may be corrupted.")
            )
        }

        val sampleSize = calculateInSampleSize(
            rawWidth = boundsOpts.outWidth,
            rawHeight = boundsOpts.outHeight,
            targetMaxDimension = MAX_DIMENSION_PX
        )
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val sampledBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return Result.failure(IllegalArgumentException("Failed to decode image pixels."))

        val orientedBitmap = applyExifOrientation(sampledBitmap, orientation)
        if (orientedBitmap !== sampledBitmap && !sampledBitmap.isRecycled) {
            sampledBitmap.recycle()
        }

        val resizedBitmap = scaleDownIfNeeded(orientedBitmap, MAX_DIMENSION_PX)
        if (resizedBitmap !== orientedBitmap && !orientedBitmap.isRecycled) {
            orientedBitmap.recycle()
        }

        val compressedBytes = compressToJpegUnderLimit(resizedBitmap)
            ?: return Result.failure(
                IllegalArgumentException("Unable to compress photo under the 5 MB limit. Please select a smaller image.")
            )

        val payloadValidation = validateUploadPayload(compressedBytes, SupportedProfileImageMime.JPEG.mimeType)
        if (payloadValidation.isFailure) {
            return Result.failure(payloadValidation.exceptionOrNull()!!)
        }

        return Result.success(
            ProcessedProfilePhoto(
                bitmap = resizedBitmap,
                jpegBytes = compressedBytes,
                contentType = SupportedProfileImageMime.JPEG.mimeType,
                width = resizedBitmap.width,
                height = resizedBitmap.height
            )
        )
    }

    private fun readExifOrientation(rawBytes: ByteArray): Int {
        return try {
            ByteArrayInputStream(rawBytes).use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, targetMaxDimension: Int): Int {
        var inSampleSize = 1
        var longest = max(rawWidth, rawHeight)
        while (longest / (inSampleSize * 2) >= targetMaxDimension) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.preScale(-1f, 1f)
                matrix.postRotate(270f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.preScale(-1f, 1f)
                matrix.postRotate(90f)
            }
            else -> return bitmap
        }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Throwable) {
            bitmap
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / longest.toFloat()
        val targetWidth = min(maxDimension, max(1, (bitmap.width * scale).toInt()))
        val targetHeight = min(maxDimension, max(1, (bitmap.height * scale).toInt()))
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    private fun compressToJpegUnderLimit(bitmap: Bitmap): ByteArray? {
        val qualities = intArrayOf(88, 80, 72, 62, 50)
        for (quality in qualities) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val candidate = out.toByteArray()
            if (candidate.isNotEmpty() && candidate.size.toLong() <= MAX_UPLOAD_SIZE_BYTES) {
                return candidate
            }
        }
        return null
    }
}
