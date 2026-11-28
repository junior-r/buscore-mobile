package dev.juniorz.buscore.feature.knowledge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.MessageKind
import dev.juniorz.buscore.core.designsystem.UiMessage
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.AskRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.GroundedAnswer
import dev.juniorz.buscore.feature.knowledge.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Voice conversation: idle → listening → thinking → speaking → idle. */
enum class VoicePhase { IDLE, LISTENING, THINKING, SPEAKING }

data class AskUiState(
    val question: String = "",
    val asking: Boolean = false,
    val answer: GroundedAnswer? = null,
    val phase: VoicePhase = VoicePhase.IDLE,
    /** Live words from the device recognizer while listening. */
    val heard: String = "",
    /** Server recognition is down: the phone's recognizer listens instead (for this screen). */
    val deviceRecognition: Boolean = false,
    /** One-shot: start the phone's recognizer now (the server could not take the clip). */
    val listenOnDevice: Boolean = false,
    /** One-shot: the answer to a spoken question should be read aloud as soon as it shows. */
    val speakAnswer: Boolean = false,
    /** What is being read aloud, part by part. */
    val speech: SpeechPlan? = null,
)

/** One sentence-aligned part of a spoken text: server audio when [audioUrl] is set, else device TTS. */
data class SpeechPart(
    val text: String,
    val audioUrl: String? = null,
    /** The server was asked (audio or not): the part can play. */
    val ready: Boolean = false,
)

data class SpeechPlan(
    val id: Long,
    val parts: List<SpeechPart>,
    val current: Int = 0,
) {
    val playing: SpeechPart? get() = parts.getOrNull(current)
}

sealed interface AskIntent {
    data class Edit(
        val question: String,
    ) : AskIntent

    /** Typed question. */
    data object Submit : AskIntent

    /** The UI started the recorder or the device recognizer. */
    data object ListeningStarted : AskIntent

    /** Partial words from the device recognizer. */
    data class Hearing(
        val text: String,
    ) : AskIntent

    /** Push-to-talk clip for the server (recognition + answer). */
    data class ClipRecorded(
        val clip: ByteArray,
        val contentType: String,
    ) : AskIntent {
        override fun equals(other: Any?) = other is ClipRecorded && other.contentType == contentType && other.clip.contentEquals(clip)

        override fun hashCode() = 31 * clip.contentHashCode() + contentType.hashCode()
    }

    /** Final words from the device recognizer. */
    data class Recognized(
        val text: String,
    ) : AskIntent

    /** Listening ended without a question ([reason] null = the user cancelled). */
    data class ListenFailed(
        val reason: ListenFailure?,
    ) : AskIntent

    data object ListenOnDeviceConsumed : AskIntent

    data object SpeakAnswerConsumed : AskIntent

    /**
     * Reads [text] aloud (resolved by the UI from [spokenText], so it is in the app language).
     * [serverVoice] false = the device voice only (the server voice speaks Spanish).
     */
    data class Listen(
        val text: String,
        val serverVoice: Boolean = true,
    ) : AskIntent

    data class SpeechPartDone(
        val planId: Long,
        val index: Int,
    ) : AskIntent

    data object StopSpeaking : AskIntent
}

enum class ListenFailure { NOTHING_HEARD, NO_RECOGNIZER, MIC_DENIED, MIC_BUSY }

/**
 * Ask BusCore by text or voice. A spoken question is recorded and sent to the server
 * (`/voice/ask`); when server recognition is down the phone's recognizer takes over. Answers to
 * spoken questions are read aloud automatically, whole, in sentence parts: server voice (Piper)
 * part by part while the previous one plays, device TTS when the server has no audio.
 */
class AskViewModel(
    private val ask: AskRepository,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(AskUiState())
    val state: StateFlow<AskUiState> = _state.asStateFlow()

    private var speechJob: Job? = null
    private var planSeq = 0L

    fun onIntent(intent: AskIntent) {
        when (intent) {
            is AskIntent.Edit -> _state.update { it.copy(question = intent.question) }
            AskIntent.Submit -> submit(byVoice = false)
            AskIntent.ListeningStarted -> {
                stopSpeaking()
                _state.update { it.copy(phase = VoicePhase.LISTENING, heard = "") }
            }
            is AskIntent.Hearing -> _state.update { it.copy(heard = intent.text) }
            is AskIntent.ClipRecorded -> voiceAsk(intent.clip, intent.contentType)
            is AskIntent.Recognized -> {
                _state.update { it.copy(question = intent.text, heard = "") }
                submit(byVoice = true)
            }
            is AskIntent.ListenFailed -> listenFailed(intent.reason)
            AskIntent.ListenOnDeviceConsumed -> _state.update { it.copy(listenOnDevice = false) }
            AskIntent.SpeakAnswerConsumed -> _state.update { it.copy(speakAnswer = false) }
            is AskIntent.Listen -> speak(intent.text, intent.serverVoice)
            is AskIntent.SpeechPartDone -> partDone(intent.planId, intent.index)
            AskIntent.StopSpeaking -> stopSpeaking()
        }
    }

    private fun submit(byVoice: Boolean) {
        val q = _state.value.question.trim()
        if (q.length < 3) {
            _state.update { it.copy(phase = VoicePhase.IDLE) }
            messages.error(errorText("QUESTION_TOO_SHORT"))
            return
        }
        stopSpeaking()
        viewModelScope.launch {
            _state.update { it.copy(asking = true, phase = if (byVoice) VoicePhase.THINKING else VoicePhase.IDLE) }
            ask
                .ask(q)
                .onSuccess { a -> _state.update { it.copy(asking = false, answer = a, phase = VoicePhase.IDLE, speakAnswer = byVoice) } }
                .onFailure { e ->
                    _state.update { it.copy(asking = false, phase = VoicePhase.IDLE) }
                    messages.error(askErrorText((e as? AppException)?.code))
                }
        }
    }

    private fun voiceAsk(
        clip: ByteArray,
        contentType: String,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(asking = true, phase = VoicePhase.THINKING) }
            ask
                .voiceAsk(clip, contentType)
                .onSuccess { v ->
                    _state.update {
                        it.copy(asking = false, question = v.transcript, answer = v.answer, phase = VoicePhase.IDLE, speakAnswer = true)
                    }
                }.onFailure { e ->
                    val code = (e as? AppException)?.code
                    _state.update { it.copy(asking = false, phase = VoicePhase.IDLE) }
                    when (code) {
                        // Server recognition is down: the phone listens instead, right away.
                        "LIVE_ENGINE_UNAVAILABLE" -> {
                            _state.update { it.copy(deviceRecognition = true, listenOnDevice = true) }
                            messages.show(UiMessage(UiText.Res(R.string.ask_device_stt), MessageKind.INFO))
                        }
                        "NOTHING_HEARD" -> messages.error(UiText.Res(R.string.ask_nothing_heard))
                        else -> messages.error(askErrorText(code))
                    }
                }
        }
    }

    private fun listenFailed(reason: ListenFailure?) {
        _state.update { it.copy(phase = VoicePhase.IDLE, heard = "") }
        when (reason) {
            null -> Unit
            ListenFailure.NOTHING_HEARD -> messages.error(UiText.Res(R.string.ask_nothing_heard))
            ListenFailure.NO_RECOGNIZER -> messages.error(UiText.Res(R.string.ask_no_recognizer))
            ListenFailure.MIC_DENIED -> messages.error(UiText.Res(R.string.ask_mic_denied))
            ListenFailure.MIC_BUSY -> messages.error(UiText.Res(R.string.ask_mic_busy))
        }
    }

    private fun speak(
        text: String,
        serverVoice: Boolean,
    ) {
        val parts = speechParts(text)
        if (parts.isEmpty()) return
        speechJob?.cancel()
        val id = ++planSeq
        _state.update { it.copy(phase = VoicePhase.SPEAKING, speech = SpeechPlan(id, parts.map { p -> SpeechPart(p) })) }
        // Parts are synthesized in order while earlier ones play; once the server has no audio,
        // the rest goes to the device voice too (one voice per answer).
        speechJob =
            viewModelScope.launch {
                var server = serverVoice
                parts.forEachIndexed { i, part ->
                    val url = if (server) ask.speech(part) else null
                    if (url == null) server = false
                    _state.update { s ->
                        val plan = s.speech?.takeIf { it.id == id } ?: return@update s
                        s.copy(speech = plan.copy(parts = plan.parts.toMutableList().also { it[i] = SpeechPart(part, url, ready = true) }))
                    }
                }
            }
    }

    private fun partDone(
        planId: Long,
        index: Int,
    ) {
        val plan = _state.value.speech ?: return
        if (plan.id != planId || plan.current != index) return
        if (index + 1 >= plan.parts.size) {
            _state.update { it.copy(speech = null, phase = VoicePhase.IDLE) }
        } else {
            _state.update { it.copy(speech = plan.copy(current = index + 1)) }
        }
    }

    private fun stopSpeaking() {
        speechJob?.cancel()
        speechJob = null
        _state.update { if (it.speech == null) it else it.copy(speech = null, phase = VoicePhase.IDLE) }
    }
}

internal fun askErrorText(code: String?): UiText =
    when (code) {
        "NETWORK" -> UiText.Res(R.string.ask_error_offline)
        null -> UiText.Res(R.string.ask_error_generic)
        else -> errorText(code)
    }

/** The whole answer; the "not covered" message; or the best excerpt when there is no answer. */
fun spokenText(a: GroundedAnswer): UiText? =
    when {
        a.mode == "ANSWER" && !a.answer.isNullOrBlank() -> UiText.Raw(a.answer!!)
        a.short != null -> UiText.Raw(a.short!!)
        a.mode == "NOT_COVERED" -> UiText.Res(R.string.ask_not_covered_spoken)
        else ->
            a.excerpts
                .firstOrNull()
                ?.snippet
                ?.let { UiText.Raw(it) }
    }
