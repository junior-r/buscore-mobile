package dev.juniorz.buscore.core.upload

import dev.juniorz.buscore.core.database.RecordingDao
import dev.juniorz.buscore.core.database.RecordingWithTask
import dev.juniorz.buscore.core.model.UploadState
import dev.juniorz.buscore.core.network.TusClient
import dev.juniorz.buscore.core.network.TusException
import dev.juniorz.buscore.core.network.TusUploadGone
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/** What the worker should do after one run. */
enum class UploadOutcome { DONE, RETRY, FAILED }

/**
 * The client upload state machine (mobile CLAUDE.md §4), independent of WorkManager so it can be
 * unit-tested: PENDING_UPLOAD → HASHING → CREATING → UPLOADING → SERVER_PROCESSING (or FAILED on a
 * permanent 4xx). The tus URL is persisted before the first PATCH; a crash resumes from the server
 * offset (HEAD); a purged upload (404) goes back to CREATING.
 */
class UploadEngine(
    private val dao: RecordingDao,
    private val tus: TusClient,
    private val chunkBytes: Int = 8 * 1024 * 1024,
) {
    suspend fun run(
        clientUploadId: String,
        onProgress: suspend (Long, Long) -> Unit = { _, _ -> },
    ): UploadOutcome {
        var row = dao.find(clientUploadId) ?: return UploadOutcome.DONE
        if (row.state in FINISHED) return UploadOutcome.DONE
        val file = File(row.filePath)
        if (!file.exists()) {
            dao.setState(clientUploadId, UploadState.FAILED.name, "FILE_MISSING")
            return UploadOutcome.FAILED
        }
        return try {
            if (row.sha256 == null) {
                dao.setState(clientUploadId, UploadState.HASHING.name)
                dao.setSha256(clientUploadId, sha256(file))
                row = dao.find(clientUploadId)!!
            }
            upload(row, file, onProgress)
        } catch (e: TusException) {
            if (!e.permanent) return UploadOutcome.RETRY
            dao.setState(clientUploadId, UploadState.FAILED.name, e.code ?: "HTTP_${e.status}")
            UploadOutcome.FAILED
        } catch (e: java.io.IOException) {
            dao.setState(clientUploadId, row.state, "NETWORK")
            UploadOutcome.RETRY
        }
    }

    private suspend fun upload(
        start: RecordingWithTask,
        file: File,
        onProgress: suspend (Long, Long) -> Unit,
    ): UploadOutcome {
        var row = start
        repeat(2) {
            val url = row.tusUploadUrl ?: create(row, file) ?: return UploadOutcome.DONE
            var offset =
                try {
                    tus.offset(url)
                } catch (gone: TusUploadGone) {
                    dao.resetUpload(row.clientUploadId) // purged on the server: start a new upload
                    row = dao.find(row.clientUploadId)!!
                    return@repeat
                }
            dao.setState(row.clientUploadId, UploadState.UPLOADING.name)
            val size = file.length()
            RandomAccessFile(file, "r").use { raf ->
                val buffer = ByteArray(chunkBytes)
                while (offset < size) {
                    raf.seek(offset)
                    val n = raf.read(buffer, 0, minOf(chunkBytes.toLong(), size - offset).toInt())
                    offset = tus.patch(url, offset, buffer, n)
                    dao.setOffset(row.clientUploadId, offset)
                    onProgress(offset, size)
                }
            }
            // The tus upload id is the server AudioJob id.
            dao.markUploaded(row.clientUploadId, url.trimEnd('/').substringAfterLast('/'), UploadState.SERVER_PROCESSING.name)
            return UploadOutcome.DONE
        }
        return UploadOutcome.RETRY
    }

    /** Creates the upload and persists its URL before any byte is sent. Null when already finished. */
    private suspend fun create(
        row: RecordingWithTask,
        file: File,
    ): String? {
        dao.setState(row.clientUploadId, UploadState.CREATING.name)
        val metadata =
            buildMap {
                put("clientUploadId", row.clientUploadId)
                put("topicId", row.topicId)
                put("filename", file.name)
                put("filetype", row.mimeType)
                put("title", row.title)
                put("source", row.source)
                row.sha256?.let { put("sha256", it) }
            }
        val url =
            try {
                tus.create(file.length(), metadata)
            } catch (e: TusException) {
                when (e.code) {
                    // Same clientUploadId already on the server (lost response): resume that upload.
                    "UPLOAD_EXISTS" -> e.uploadUrl ?: throw e
                    "ALREADY_UPLOADED" -> {
                        dao.markUploaded(row.clientUploadId, e.audioJobId ?: "", UploadState.SERVER_PROCESSING.name)
                        return null
                    }
                    else -> throw e
                }
            }
        dao.setUploadUrl(row.clientUploadId, url)
        return url
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        val FINISHED =
            setOf(UploadState.SERVER_PROCESSING.name, UploadState.SYNCED.name, UploadState.FAILED.name, UploadState.UPLOADED.name)
    }
}
