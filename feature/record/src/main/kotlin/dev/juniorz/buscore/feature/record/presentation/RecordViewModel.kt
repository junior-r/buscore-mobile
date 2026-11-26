package dev.juniorz.buscore.feature.record.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.ImportAudioUseCase
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.domain.RecorderController
import dev.juniorz.buscore.core.domain.RecordingRepository
import dev.juniorz.buscore.core.domain.StartRecordingUseCase
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.RecorderState
import dev.juniorz.buscore.core.model.Recording
import dev.juniorz.buscore.core.model.Topic
import dev.juniorz.buscore.core.model.UploadState
import dev.juniorz.buscore.feature.record.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecordUiState(
    val topics: List<Topic> = emptyList(),
    val topicId: String? = null,
    val title: String = "",
    val recorder: RecorderState = RecorderState.Idle,
    val recordings: List<Recording> = emptyList(),
)

sealed interface RecordIntent {
    data class SelectTopic(
        val topicId: String,
    ) : RecordIntent

    data class TitleChanged(
        val value: String,
    ) : RecordIntent

    data object Start : RecordIntent

    data object Stop : RecordIntent

    /** A document picked with SAF or shared to the app (content URI). */
    data class Import(
        val uri: String,
    ) : RecordIntent

    data class Retry(
        val clientUploadId: String,
    ) : RecordIntent
}

/**
 * Record or import a class and follow its upload. While the screen is visible, recordings being
 * processed on the server are polled every 10 s (mobile CLAUDE.md §4).
 */
class RecordViewModel(
    private val recorder: RecorderController,
    private val startRecording: StartRecordingUseCase,
    private val importAudio: ImportAudioUseCase,
    private val recordings: RecordingRepository,
    library: LibraryRepository,
    private val messages: UserMessages,
) : ViewModel() {
    private val form = MutableStateFlow(Pair<String?, String>(null, "")) // topicId, title

    private val serverPoll =
        flow {
            while (true) {
                recordings.refreshServerStatus()
                emit(Unit)
                delay(POLL_MS)
            }
        }.onStart { emit(Unit) }

    val state: StateFlow<RecordUiState> =
        combine(library.allTopics(), form, recorder.state, recordings.recordings(), serverPoll) { topics, f, rec, list, _ ->
            RecordUiState(topics, f.first ?: topics.firstOrNull()?.id, f.second, rec, list)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordUiState())

    fun onIntent(intent: RecordIntent) {
        val (topic, title) = form.value
        val topicId = topic ?: state.value.topicId
        when (intent) {
            is RecordIntent.SelectTopic -> form.value = form.value.copy(first = intent.topicId)
            is RecordIntent.TitleChanged -> form.value = form.value.copy(second = intent.value)
            RecordIntent.Start -> startRecording(title, topicId).onFailure { show(it) }
            RecordIntent.Stop -> recorder.stop()
            is RecordIntent.Import ->
                viewModelScope.launch {
                    importAudio(intent.uri, topicId, title.ifBlank { null })
                        .onSuccess {
                            form.value = form.value.copy(second = "")
                            messages.success(UiText.Res(R.string.record_imported))
                        }.onFailure { show(it) }
                }
            is RecordIntent.Retry -> viewModelScope.launch { recordings.resetForRetry(intent.clientUploadId) }
        }
    }

    private fun show(error: Throwable) {
        messages.error(recordErrorText((error as? AppException)?.code))
    }

    private companion object {
        const val POLL_MS = 10_000L
    }
}

internal fun recordErrorText(code: String?): UiText =
    when (code) {
        "TOPIC_REQUIRED" -> UiText.Res(R.string.record_error_topic_required)
        else -> errorText(code)
    }

/** Short label for a recording's upload + server state. */
fun uploadText(r: Recording): UiText =
    when (r.uploadState) {
        UploadState.PENDING_UPLOAD ->
            r.lastError?.let { UiText.Res(R.string.upload_queued_retrying, listOf(it)) } ?: UiText.Res(R.string.upload_queued)
        UploadState.HASHING -> UiText.Res(R.string.upload_preparing)
        UploadState.CREATING -> UiText.Res(R.string.upload_starting)
        UploadState.UPLOADING -> {
            val pct = if (r.sizeBytes > 0) (r.bytesUploaded * 100 / r.sizeBytes).toInt() else 0
            UiText.Res(if (r.lastError != null) R.string.upload_progress_offline else R.string.upload_progress, listOf(pct))
        }
        UploadState.UPLOADED, UploadState.SERVER_PROCESSING ->
            UiText.Res(
                if (r.serverState ==
                    "WAITING_TRANSCRIPTION_API"
                ) {
                    R.string.upload_waiting_transcription
                } else {
                    R.string.upload_transcribing
                },
            )
        UploadState.SYNCED -> UiText.Res(R.string.upload_synced)
        UploadState.FAILED ->
            when (r.lastError) {
                "DUPLICATE_CONTENT" -> UiText.Res(R.string.upload_failed_duplicate)
                "FORBIDDEN" -> UiText.Res(R.string.upload_failed_forbidden)
                "FILE_MISSING" -> UiText.Res(R.string.upload_failed_missing)
                else -> UiText.Res(R.string.upload_failed, listOf(r.lastError ?: r.serverState ?: "error"))
            }
    }
