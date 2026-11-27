package dev.juniorz.buscore.core.data.photos

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream

/**
 * Prepares a gallery photo for analysis: decoded with ImageDecoder (applies the EXIF rotation),
 * scaled so the long side is ≤ 2048 px and re-encoded as JPEG. Re-encoding writes no EXIF, so
 * location and device data never leave the phone (the server strips metadata again anyway).
 */
class PhotoEncoder(
    private val resolver: ContentResolver,
) {
    fun encode(uri: Uri): ByteArray {
        val bitmap =
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                val long = maxOf(info.size.width, info.size.height)
                if (long > MAX_SIDE) {
                    val scale = MAX_SIDE.toFloat() / long
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1),
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        try {
            var quality = START_QUALITY
            while (true) {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (out.size() <= MAX_BYTES || quality <= MIN_QUALITY) return out.toByteArray()
                quality -= QUALITY_STEP
            }
        } finally {
            bitmap.recycle()
        }
    }

    private companion object {
        const val MAX_SIDE = 2048
        const val MAX_BYTES = 4_500_000
        const val START_QUALITY = 85
        const val MIN_QUALITY = 45
        const val QUALITY_STEP = 10
    }
}
