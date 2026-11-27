package dev.juniorz.buscore.core.data.photos

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import dev.juniorz.buscore.core.domain.PhotoImporter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Photo picker images are only readable for a while; BusCore keeps its own copy in the shared
 * gallery (Pictures/BusCore, like camera shots), so it survives and stays visible to the user.
 */
class MediaStorePhotoImporter(
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher,
) : PhotoImporter {
    override suspend fun import(uri: String): String? =
        withContext(io) {
            val source = Uri.parse(uri)
            val type = resolver.getType(source)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
            val ext =
                if (type == "image/webp") {
                    "webp"
                } else if (type == "image/png") {
                    "png"
                } else {
                    "jpg"
                }
            val values =
                ContentValues().apply {
                    put(
                        MediaStore.Images.Media.DISPLAY_NAME,
                        "BusCore_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.$ext",
                    )
                    put(MediaStore.Images.Media.MIME_TYPE, type)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BusCore")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            val target = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
            runCatching {
                resolver.openInputStream(source)!!.use { input -> resolver.openOutputStream(target)!!.use { input.copyTo(it) } }
                resolver.update(target, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                target.toString()
            }.getOrElse {
                resolver.delete(target, null, null)
                null
            }
        }
}
