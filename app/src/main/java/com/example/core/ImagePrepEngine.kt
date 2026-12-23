package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Enforces SmartView Pro's generation-pipeline constraint:
 * - Maximum width: 300 px
 * - Maximum height: 300 px
 * - Preserved aspect ratio
 * - Compressed payload <= 180 KB (184,320 bytes), configurable
 * Original photographs are never modified or overwritten.
 */
object ImagePrepEngine {
    const val MAX_DIMENSION_PX = 300
    const val DEFAULT_MAX_BYTES = 180 * 1024 // 184,320 bytes (180 KB)

    data class PreparedImage(
        val originalBitmap: Bitmap,
        val generationBitmap: Bitmap,
        val jpegBytes: ByteArray,
        val origWidth: Int,
        val origHeight: Int,
        val prepWidth: Int,
        val prepHeight: Int,
        val jpegQuality: Int,
        val durationMs: Long
    ) {
        val payloadBytes: Int get() = jpegBytes.size
        val payloadKb: Double get() = payloadBytes / 1024.0
        val withinLimit: Boolean
            get() = prepWidth <= MAX_DIMENSION_PX &&
                prepHeight <= MAX_DIMENSION_PX &&
                payloadBytes <= DEFAULT_MAX_BYTES
    }

    fun prepareFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_DIMENSION_PX,
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): PreparedImage {
        val start = System.currentTimeMillis()
        val original = decodeBitmapFromUri(context, uri)
            ?: throw IllegalArgumentException("Unable to decode selected image format.")
        return prepareFromBitmap(original, maxDimension, maxBytes, start)
    }

    fun prepareFromDrawable(
        context: Context,
        drawableResId: Int,
        maxDimension: Int = MAX_DIMENSION_PX,
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): PreparedImage {
        val start = System.currentTimeMillis()
        val original = BitmapFactory.decodeResource(context.resources, drawableResId)
            ?: throw IllegalArgumentException("Unable to load building reference image.")
        return prepareFromBitmap(original, maxDimension, maxBytes, start)
    }

    fun prepareFromBitmap(
        original: Bitmap,
        maxDimension: Int = MAX_DIMENSION_PX,
        maxBytes: Int = DEFAULT_MAX_BYTES,
        startMillis: Long = System.currentTimeMillis()
    ): PreparedImage {
        val origW = original.width.coerceAtLeast(1)
        val origH = original.height.coerceAtLeast(1)

        val scale = min(
            1.0,
            min(maxDimension.toDouble() / origW, maxDimension.toDouble() / origH)
        )
        val targetW = (origW * scale).roundToInt().coerceIn(1, maxDimension)
        val targetH = (origH * scale).roundToInt().coerceIn(1, maxDimension)

        val resized = if (targetW == origW && targetH == origH) {
            original
        } else {
            Bitmap.createScaledBitmap(original, targetW, targetH, true)
        }

        // Iteratively compress JPEG until <= maxBytes (default 180 KB)
        var quality = 88
        var outputBytes: ByteArray
        val stream = ByteArrayOutputStream()
        do {
            stream.reset()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            outputBytes = stream.toByteArray()
            if (outputBytes.size <= maxBytes || quality <= 30) break
            quality -= 8
        } while (true)

        val duration = (System.currentTimeMillis() - startMillis).coerceAtLeast(1L)
        return PreparedImage(
            originalBitmap = original,
            generationBitmap = resized,
            jpegBytes = outputBytes,
            origWidth = origW,
            origHeight = origH,
            prepWidth = resized.width,
            prepHeight = resized.height,
            jpegQuality = quality,
            durationMs = duration
        )
    }

    private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    // Keep original safe for preview while avoiding OOM on huge 50MP photos
                    val maxPreview = 1600
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxPreview || h > maxPreview) {
                        val s = min(maxPreview.toDouble() / w, maxPreview.toDouble() / h)
                        decoder.setTargetSize((w * s).roundToInt(), (h * s).roundToInt())
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
