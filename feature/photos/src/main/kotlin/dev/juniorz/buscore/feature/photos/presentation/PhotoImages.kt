package dev.juniorz.buscore.feature.photos.presentation

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Gallery thumbnail (MediaStore cache); null while loading or when the image was deleted. */
@Composable
fun rememberThumbnail(
    contentUri: String,
    sizePx: Int = 360,
): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, contentUri) {
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver
                        .loadThumbnail(
                            Uri.parse(contentUri),
                            Size(sizePx, sizePx),
                            null,
                        ).asImageBitmap()
                }.getOrNull()
            }
    }
}

/** Screen-sized preview (EXIF rotation applied by ImageDecoder). */
@Composable
fun rememberPreview(contentUri: String): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, contentUri) {
        value = withContext(Dispatchers.IO) { runCatching { decodeScaled(context, Uri.parse(contentUri), 1600) }.getOrNull() }
    }
}

private fun decodeScaled(
    context: Context,
    uri: Uri,
    maxSide: Int,
): ImageBitmap =
    ImageDecoder
        .decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val long = maxOf(info.size.width, info.size.height)
            if (long > maxSide) {
                val f = maxSide.toFloat() / long
                decoder.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
            }
        }.asImageBitmap()
