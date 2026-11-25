package dev.juniorz.buscore.core.audio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dev.juniorz.buscore.core.domain.AudioImporter
import dev.juniorz.buscore.core.domain.RecordingRepository
import dev.juniorz.buscore.core.model.AppException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Imports a document picked with the Storage Access Framework or shared to the app: copies it into
 * app-private storage first (the source may disappear), then registers it for upload.
 */
class ContentAudioImporter(
    private val context: Context,
    private val recordings: RecordingRepository,
    private val io: CoroutineDispatcher,
) : AudioImporter {
    override suspend fun import(
        uri: String,
        topicId: String,
        title: String?,
    ): Result<String> =
        withContext(io) {
            runCatching {
                val source = Uri.parse(uri)
                val name = displayName(source) ?: "audio"
                val ext = name.substringAfterLast('.', "m4a").lowercase().take(5)
                val target = File(RecordingFiles.finishedRoot(context), "${UUID.randomUUID()}.$ext")
                val input = context.contentResolver.openInputStream(source) ?: throw AppException("IMPORT_UNREADABLE")
                input.use { it.copyTo(target.outputStream()) }
                if (target.length() == 0L) {
                    target.delete()
                    throw AppException("EMPTY_FILE")
                }
                recordings.register(
                    target.absolutePath,
                    title?.ifBlank { null } ?: name.substringBeforeLast('.'),
                    topicId,
                    null,
                    imported = true,
                )
            }
        }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
}
