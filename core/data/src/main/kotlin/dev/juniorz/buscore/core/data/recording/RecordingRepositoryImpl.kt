package dev.juniorz.buscore.core.data.recording

import dev.juniorz.buscore.core.database.LocalRecordingEntity
import dev.juniorz.buscore.core.database.RecordingDao
import dev.juniorz.buscore.core.database.RecordingWithTask
import dev.juniorz.buscore.core.database.UploadTaskEntity
import dev.juniorz.buscore.core.domain.RecordingRepository
import dev.juniorz.buscore.core.domain.UploadScheduler
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.Recording
import dev.juniorz.buscore.core.model.UploadState
import dev.juniorz.buscore.core.network.AudioJobsApi
import dev.juniorz.buscore.core.network.problemCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class RecordingRepositoryImpl(
    private val dao: RecordingDao,
    private val jobsApi: AudioJobsApi,
    private val scheduler: UploadScheduler,
    private val io: CoroutineDispatcher,
    private val now: () -> Long = System::currentTimeMillis,
) : RecordingRepository {
    override fun recordings(): Flow<List<Recording>> = dao.all().map { rows -> rows.map { it.toModel() } }

    override suspend fun register(
        filePath: String,
        title: String,
        topicId: String,
        durationMs: Long?,
        imported: Boolean,
    ): String =
        withContext(io) {
            val id = Uuid7.next(now())
            val file = File(filePath)
            dao.insertWithTask(
                LocalRecordingEntity(
                    id,
                    topicId,
                    title,
                    filePath,
                    file.length(),
                    durationMs,
                    mimeTypeOf(file.name),
                    now(),
                    if (imported) "MOBILE_IMPORT" else "MOBILE_RECORDING",
                ),
                UploadTaskEntity(id, UploadState.PENDING_UPLOAD.name, null, 0, 0, null, null, null, null, null),
            )
            scheduler.enqueue(id)
            id
        }

    override suspend fun refreshServerStatus(): Result<Unit> =
        withContext(io) {
            try {
                for (row in dao.inState(UploadState.SERVER_PROCESSING.name)) {
                    val jobId = row.serverAudioJobId ?: continue
                    val job = jobsApi.job(jobId)
                    val next =
                        when (job.state.value) {
                            "TRANSCRIPT_RECEIVED", "INDEXING", "ENRICHING", "COMPLETED", "COMPLETED_PARTIAL" -> UploadState.SYNCED
                            "FAILED_PERMANENT", "CANCELLED" -> UploadState.FAILED
                            else -> UploadState.SERVER_PROCESSING
                        }
                    dao.setServerStatus(row.clientUploadId, job.state.value, job.sessionId, next.name)
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }

    override suspend fun resetForRetry(clientUploadId: String) =
        withContext(io) {
            dao.setState(clientUploadId, UploadState.PENDING_UPLOAD.name)
            scheduler.enqueue(clientUploadId)
        }
}

internal fun RecordingWithTask.toModel() =
    Recording(
        clientUploadId = clientUploadId,
        title = title,
        topicId = topicId,
        filePath = filePath,
        sizeBytes = sizeBytes,
        durationMs = durationMs,
        createdAtMs = createdAtMs,
        uploadState = runCatching { UploadState.valueOf(state) }.getOrDefault(UploadState.PENDING_UPLOAD),
        bytesUploaded = offset,
        lastError = lastError,
        serverAudioJobId = serverAudioJobId,
        serverState = serverState,
        sessionId = sessionId,
    )

internal fun mimeTypeOf(name: String): String =
    when (name.substringAfterLast('.', "").lowercase()) {
        "aac" -> "audio/aac"
        "m4a", "mp4" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        "ogg", "oga", "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "flac" -> "audio/flac"
        "webm" -> "audio/webm"
        "amr" -> "audio/amr"
        else -> "audio/mpeg"
    }
