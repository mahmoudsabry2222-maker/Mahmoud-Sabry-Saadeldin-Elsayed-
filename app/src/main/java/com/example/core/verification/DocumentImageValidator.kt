package com.example.core.verification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.example.models.ImageQualityAssessment
import com.example.models.ImageQualityRating
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure and Android-backed validator for verification document photos.
 *
 * Security & Quality guarantees:
 * - Enforces magic-byte MIME validation (JPEG, PNG, WEBP only) and <= 8 MB upload ceiling.
 * - Enforces minimum readable resolution (>= 320x200) and evaluates blur, darkness, glare, and contrast.
 * - Re-encodes sanitized JPEG output (max 1600px) which automatically strips EXIF GPS/device PII.
 * - Computes SHA-256 digest for anti-tampering and duplicate/rejected submission checks.
 */
object DocumentImageValidator {

    const val MAX_FILE_SIZE_BYTES = 8 * 1024 * 1024 // 8 MB
    const val MIN_WIDTH_PX = 320
    const val MIN_HEIGHT_PX = 200
    const val MAX_DIMENSION_PX = 1600

    data class SanitizedDocumentImage(
        val jpegBytes: ByteArray,
        val bitmap: Bitmap,
        val sha256Hex: String,
        val assessment: ImageQualityAssessment
    )

    fun detectImageMimeType(bytes: ByteArray): String? {
        if (bytes.size < 12) return null
        // JPEG: FF D8 FF
        if ((bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xFF) == 0xD8 &&
            (bytes[2].toInt() and 0xFF) == 0xFF
        ) {
            return "image/jpeg"
        }
        // PNG: 89 50 4E 47
        if ((bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) {
            return "image/png"
        }
        // WEBP: RIFF....WEBP
        if (bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        return null
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Pure JVM image quality evaluation on normalized grayscale luminance [0..255].
     * Exposed as pure Kotlin logic so Robolectric & JVM unit tests can test blur,
     * darkness, glare, contrast, size, and MIME rejection deterministically.
     */
    fun assessLuminanceGridQuality(
        luminance: IntArray,
        width: Int,
        height: Int,
        fileSizeBytes: Int,
        mimeType: String?
    ): ImageQualityAssessment {
        val issues = mutableListOf<String>()

        if (mimeType == null || mimeType !in setOf("image/jpeg", "image/png", "image/webp")) {
            issues += "Unsupported file format. Upload a clear JPEG, PNG, or WEBP photo."
        }
        if (fileSizeBytes <= 0) {
            issues += "Selected image file is empty."
        } else if (fileSizeBytes > MAX_FILE_SIZE_BYTES) {
            issues += "Image exceeds maximum 8 MB upload limit."
        }

        if (width < MIN_WIDTH_PX || height < MIN_HEIGHT_PX) {
            issues += "Image resolution (${width}x${height}) is too small. Please capture a higher-resolution photo."
        }

        var sum = 0.0
        var sumSq = 0.0
        var glarePixels = 0
        val pixelCount = min(luminance.size, width * height).coerceAtLeast(1)

        for (i in 0 until pixelCount) {
            val v = luminance[i].coerceIn(0, 255).toDouble()
            sum += v
            sumSq += v * v
            if (v >= 248.0) glarePixels++
        }

        val mean = sum / pixelCount
        val variance = (sumSq / pixelCount) - (mean * mean)
        val stdDev = sqrt(variance.coerceAtLeast(0.0))
        val glareRatio = glarePixels.toDouble() / pixelCount

        // Approximate discrete Laplacian edge sharpness energy across interior pixels
        var lapSum = 0.0
        var lapSumSq = 0.0
        var lapCount = 0
        if (width >= 3 && height >= 3 && luminance.size >= width * height) {
            val step = max(1, min(width, height) / 160)
            var y = 1
            while (y < height - 1) {
                var x = 1
                while (x < width - 1) {
                    val idx = y * width + x
                    val lap = (luminance[idx - width] +
                        luminance[idx + width] +
                        luminance[idx - 1] +
                        luminance[idx + 1] -
                        4 * luminance[idx]).toDouble()
                    lapSum += lap
                    lapSumSq += lap * lap
                    lapCount++
                    x += step
                }
                y += step
            }
        }
        val blurVariance = if (lapCount > 0) {
            val lapMean = lapSum / lapCount
            ((lapSumSq / lapCount) - (lapMean * lapMean)).coerceAtLeast(0.0)
        } else {
            0.0
        }

        if (mean < 42.0) {
            issues += "Photo is too dark. Capture the ID card in bright, even lighting."
        }
        if (mean > 238.0 || glareRatio > 0.35) {
            issues += "Excessive glare or overexposure detected. Avoid flash reflections on the card."
        }
        if (stdDev < 16.0) {
            issues += "Low image contrast. Ensure the document text is sharp against the background."
        }
        if (width >= MIN_WIDTH_PX && height >= MIN_HEIGHT_PX && blurVariance < 18.0) {
            issues += "Image appears blurry. Hold the camera steady and focus clearly on the card."
        }

        val rating = when {
            issues.isNotEmpty() -> ImageQualityRating.POOR
            blurVariance >= 85.0 && stdDev >= 35.0 && mean in 65.0..215.0 -> ImageQualityRating.GOOD
            else -> ImageQualityRating.ACCEPTABLE
        }

        return ImageQualityAssessment(
            isAcceptable = issues.isEmpty(),
            rating = rating,
            widthPx = width,
            heightPx = height,
            fileSizeBytes = fileSizeBytes,
            mimeType = mimeType ?: "unknown",
            blurVariance = blurVariance,
            averageLuminance = mean,
            luminanceStdDev = stdDev,
            issues = issues
        )
    }

    fun readAndSanitizeFromUri(context: Context, uri: Uri): Result<SanitizedDocumentImage> {
        return try {
            val resolver = context.contentResolver
            val rawBytes = resolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_FILE_SIZE_BYTES + 1024) {
                        return Result.failure(IllegalArgumentException("Image exceeds maximum 8 MB upload size limit."))
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return Result.failure(IllegalStateException("Unable to read selected document image."))

            sanitizeBytes(rawBytes)
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun sanitizeBytes(rawBytes: ByteArray): Result<SanitizedDocumentImage> {
        val mime = detectImageMimeType(rawBytes)
            ?: return Result.failure(IllegalArgumentException("Invalid image format. Only JPEG, PNG, and WEBP documents are accepted."))

        if (rawBytes.size > MAX_FILE_SIZE_BYTES) {
            return Result.failure(IllegalArgumentException("Image exceeds maximum 8 MB upload size limit."))
        }

        val orientation = try {
            ExifInterface(ByteArrayInputStream(rawBytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return Result.failure(IllegalArgumentException("Corrupted or unreadable image file."))
        }

        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return Result.failure(IllegalArgumentException("Unable to decode selected document image."))

        val oriented = applyExifOrientation(decoded, orientation)
        val finalBitmap = scaleDownIfNeeded(oriented, MAX_DIMENSION_PX)

        // Downsampled luminance grid for quality evaluation
        val evalWidth = min(finalBitmap.width, 480)
        val evalHeight = max(1, (finalBitmap.height * (evalWidth.toFloat() / finalBitmap.width)).toInt())
        val evalBitmap = if (evalWidth != finalBitmap.width || evalHeight != finalBitmap.height) {
            Bitmap.createScaledBitmap(finalBitmap, evalWidth, evalHeight, true)
        } else {
            finalBitmap
        }
        val pixels = IntArray(evalBitmap.width * evalBitmap.height)
        evalBitmap.getPixels(pixels, 0, evalBitmap.width, 0, 0, evalBitmap.width, evalBitmap.height)
        val luma = IntArray(pixels.size) { idx ->
            val p = pixels[idx]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            ((299 * r + 587 * g + 114 * b) / 1000)
        }
        if (evalBitmap !== finalBitmap) evalBitmap.recycle()

        val assessment = assessLuminanceGridQuality(
            luminance = luma,
            width = finalBitmap.width,
            height = finalBitmap.height,
            fileSizeBytes = rawBytes.size,
            mimeType = mime
        ).copy(
            widthPx = finalBitmap.width,
            heightPx = finalBitmap.height
        )

        // Re-encode to JPEG strips EXIF GPS/device metadata completely
        val sanitizedOut = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, sanitizedOut)
        val sanitizedBytes = sanitizedOut.toByteArray()
        val sha256 = computeSha256Hex(sanitizedBytes)

        return Result.success(
            SanitizedDocumentImage(
                jpegBytes = sanitizedBytes,
                bitmap = finalBitmap,
                sha256Hex = sha256,
                assessment = assessment.copy(fileSizeBytes = sanitizedBytes.size)
            )
        )
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var longest = max(width, height)
        while (longest / inSampleSize > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = max(1, (bitmap.width * ratio).toInt())
        val targetH = max(1, (bitmap.height * ratio).toInt())
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }
}
