package dev.juniorz.buscore.feature.knowledge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.domain.AskRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.GroundedAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AskUiState(
    val question: String = "",
    val asking: Boolean = false,
    val answer: GroundedAnswer? = null,
    val error: String? = null,
    /** What to read aloud: server audio URL, or text for the device TTS when there is none. */
    val speech: Speech? = null,
)

data class Speech(
    val text: String,
    val audioUrl: String?,
)

sealed interface AskIntent {
    data class Edit(
        val question: String,
    ) : AskIntent

    /** Text from the keyboard or from the system speech recognizer. */
    data object Submit : AskIntent

    data object Listen : AskIntent

    data object SpeechDone : AskIntent
}

/** Ask BusCore: grounded answer with citations; spoken with the server voice or the device TTS. */
class AskViewModel(
    private val ask: AskRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AskUiState())
    val state: StateFlow<AskUiState> = _state.asStateFlow()

    fun onIntent(intent: AskIntent) {
        when (intent) {
            is AskIntent.Edit -> _state.update { it.copy(question = intent.question) }
            AskIntent.Submit -> submit()
            AskIntent.Listen -> listen()
            AskIntent.SpeechDone -> _state.update { it.copy(speech = null) }
        }
    }

    private fun submit() {
        val q = _state.value.question.trim()
        if (q.length < 3) return _state.update { it.copy(error = "Escribe o di una pregunta un poco más larga.") }
        viewModelScope.launch {
            _state.update { it.copy(asking = true, error = null) }
            ask
                .ask(q)
                .onSuccess { a -> _state.update { it.copy(asking = false, answer = a) } }
                .onFailure { e ->
                    val msg =
                        if ((e as? AppException)?.code ==
                            "NETWORK"
                        ) {
                            "Sin conexión: las respuestas necesitan el servidor."
                        } else {
                            "No se pudo responder."
                        }
                    _state.update { it.copy(asking = false, error = msg) }
                }
        }
    }

    private fun listen() {
        val text = spokenText(_state.value.answer ?: return) ?: return
        viewModelScope.launch {
            _state.update { it.copy(speech = Speech(text, ask.speech(text))) }
        }
    }
}

/** Short answer; "not covered" message; or the best excerpt when there is no answer. */
internal fun spokenText(a: GroundedAnswer): String? =
    when {
        a.short != null -> a.short
        a.mode == "NOT_COVERED" -> "Eso no aparece en tus clases."
        else -> a.excerpts.firstOrNull()?.snippet
    }
