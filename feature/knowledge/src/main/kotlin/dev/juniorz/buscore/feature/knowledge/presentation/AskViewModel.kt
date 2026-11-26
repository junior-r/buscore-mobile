package dev.juniorz.buscore.feature.knowledge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.AskRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.GroundedAnswer
import dev.juniorz.buscore.feature.knowledge.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AskUiState(
    val question: String = "",
    val asking: Boolean = false,
    val answer: GroundedAnswer? = null,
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

    /** Reads [text] aloud (resolved by the UI from [spokenText], so it is in the app language). */
    data class Listen(
        val text: String,
    ) : AskIntent

    data object SpeechDone : AskIntent
}

/** Ask BusCore: grounded answer with citations; spoken with the server voice or the device TTS. */
class AskViewModel(
    private val ask: AskRepository,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(AskUiState())
    val state: StateFlow<AskUiState> = _state.asStateFlow()

    fun onIntent(intent: AskIntent) {
        when (intent) {
            is AskIntent.Edit -> _state.update { it.copy(question = intent.question) }
            AskIntent.Submit -> submit()
            is AskIntent.Listen -> listen(intent.text)
            AskIntent.SpeechDone -> _state.update { it.copy(speech = null) }
        }
    }

    private fun submit() {
        val q = _state.value.question.trim()
        if (q.length < 3) {
            messages.error(errorText("QUESTION_TOO_SHORT"))
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(asking = true) }
            ask
                .ask(q)
                .onSuccess { a -> _state.update { it.copy(asking = false, answer = a) } }
                .onFailure { e ->
                    _state.update { it.copy(asking = false) }
                    messages.error(askErrorText((e as? AppException)?.code))
                }
        }
    }

    private fun listen(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(speech = Speech(text, ask.speech(text))) }
        }
    }
}

internal fun askErrorText(code: String?): UiText =
    when (code) {
        "NETWORK" -> UiText.Res(R.string.ask_error_offline)
        null -> UiText.Res(R.string.ask_error_generic)
        else -> errorText(code)
    }

/** Short answer; "not covered" message; or the best excerpt when there is no answer. */
fun spokenText(a: GroundedAnswer): UiText? =
    when {
        a.short != null -> UiText.Raw(a.short!!)
        a.mode == "NOT_COVERED" -> UiText.Res(R.string.ask_not_covered_spoken)
        else ->
            a.excerpts
                .firstOrNull()
                ?.snippet
                ?.let { UiText.Raw(it) }
    }
