package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.RecorderState
import dev.juniorz.buscore.core.model.Recording
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Local recordings + their upload tasks (Room outbox). */
interface RecordingRepository {
    fun recordings(): Flow<List<Recording>>

    /** Saves the file as a recording and its upload task in one transaction; returns clientUploadId. */
    suspend fun register(
        filePath: String,
        title: String,
        topicId: String,
        durationMs: Long?,
        /** true for SAF/shared files (server `source` MOBILE_IMPORT), false for recordings. */
        imported: Boolean = false,
    ): String

    /** Polls the backend for recordings being processed there. */
    suspend fun refreshServerStatus(): Result<Unit>

    suspend fun resetForRetry(clientUploadId: String)
}

/** Schedules background uploads (WorkManager). */
fun interface UploadScheduler {
    fun enqueue(clientUploadId: String)
}

/** Foreground-service recorder (crash-safe AAC-ADTS segments). */
interface RecorderController {
    val state: StateFlow<RecorderState>

    fun start(
        title: String,
        topicId: String,
    )

    fun stop()
}

/** Copies a picked/shared document (content URI string) into app storage. */
fun interface AudioImporter {
    suspend fun import(
        uri: String,
        topicId: String,
        title: String?,
    ): Result<String>
}
