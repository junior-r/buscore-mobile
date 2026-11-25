package dev.juniorz.buscore.core.model

/** Client upload state machine (mobile CLAUDE.md §4). Persisted in Room. */
enum class UploadState {
    PENDING_UPLOAD,
    HASHING,
    CREATING,
    UPLOADING,
    UPLOADED,
    SERVER_PROCESSING,
    SYNCED,
    FAILED,
}

data class Recording(
    /** UUIDv7 made on the device: the server idempotency key. */
    val clientUploadId: String,
    val title: String,
    val topicId: String,
    val filePath: String,
    val sizeBytes: Long,
    val durationMs: Long?,
    val createdAtMs: Long,
    val uploadState: UploadState,
    val bytesUploaded: Long,
    val lastError: String?,
    val serverAudioJobId: String?,
    /** Backend AudioJob state once uploaded (e.g. TRANSCRIBING_REMOTE). */
    val serverState: String?,
    val sessionId: String?,
)

sealed interface RecorderState {
    data object Idle : RecorderState

    data class Recording(
        val startedAtMs: Long,
        val title: String,
    ) : RecorderState

    /** Joining segments and queueing the upload. */
    data object Saving : RecorderState

    data class Failed(
        val reason: String,
    ) : RecorderState
}
