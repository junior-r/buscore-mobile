package dev.juniorz.buscore.feature.record.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    val message: String? = null,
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

    data object DismissMessage : RecordIntent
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
) : ViewModel() {
    private val form = MutableStateFlow(Triple<String?, String, String?>(null, "", null)) // topicId, title, message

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
            RecordUiState(topics, f.first ?: topics.firstOrNull()?.id, f.second, rec, list, f.third)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordUiState())

    fun onIntent(intent: RecordIntent) {
        val (topic, title, _) = form.value
        val topicId = topic ?: state.value.topicId
        when (intent) {
            is RecordIntent.SelectTopic -> form.value = form.value.copy(first = intent.topicId)
            is RecordIntent.TitleChanged -> form.value = form.value.copy(second = intent.value)
            RecordIntent.Start -> startRecording(title, topicId).onFailure { show(it) }
            RecordIntent.Stop -> recorder.stop()
            is RecordIntent.Import ->
                viewModelScope.launch {
                    importAudio(intent.uri, topicId, title.ifBlank { null })
                        .onSuccess { form.value = form.value.copy(second = "", third = "Archivo importado; se subirá en segundo plano.") }
                        .onFailure { show(it) }
                }
            is RecordIntent.Retry -> viewModelScope.launch { recordings.resetForRetry(intent.clientUploadId) }
            RecordIntent.DismissMessage -> form.value = form.value.copy(third = null)
        }
    }

    private fun show(error: Throwable) {
        val text =
            when ((error as? AppException)?.code) {
                "TOPIC_REQUIRED" -> "Elige un tema primero (Biblioteca → abre una categoría para sincronizar sus temas)."
                "EMPTY_FILE" -> "El archivo está vacío."
                else -> "No se pudo: ${error.message}"
            }
        form.value = form.value.copy(third = text)
    }

    private companion object {
        const val POLL_MS = 10_000L
    }
}

/** Short Spanish label for a recording's upload + server state. */
fun uploadLabel(r: Recording): String =
    when (r.uploadState) {
        UploadState.PENDING_UPLOAD -> "En cola para subir" + (r.lastError?.let { " (reintentando: $it)" } ?: "")
        UploadState.HASHING -> "Preparando…"
        UploadState.CREATING -> "Iniciando subida…"
        UploadState.UPLOADING ->
            "Subiendo ${if (r.sizeBytes > 0) (r.bytesUploaded * 100 / r.sizeBytes) else 0}%" +
                (r.lastError?.let { " (sin conexión, se reanudará)" } ?: "")
        UploadState.UPLOADED, UploadState.SERVER_PROCESSING ->
            if (r.serverState ==
                "WAITING_TRANSCRIPTION_API"
            ) {
                "Subida. Esperando al servicio de transcripción (se reanuda solo)"
            } else {
                "Subida. Transcribiendo en el servidor…"
            }
        UploadState.SYNCED -> "Transcripción lista"
        UploadState.FAILED ->
            when (r.lastError) {
                "DUPLICATE_CONTENT" -> "Este audio ya estaba subido"
                "FORBIDDEN" -> "Sin permiso para subir a este tema"
                "FILE_MISSING" -> "El archivo ya no existe"
                else -> "Falló: ${r.lastError ?: r.serverState ?: "error"}"
            }
    }
