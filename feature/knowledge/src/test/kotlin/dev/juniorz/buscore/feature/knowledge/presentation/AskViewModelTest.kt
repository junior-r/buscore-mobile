package dev.juniorz.buscore.feature.knowledge.presentation

import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.domain.AskRepository
import dev.juniorz.buscore.core.model.AnswerCitation
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.GroundedAnswer
import dev.juniorz.buscore.core.model.VoiceAnswer
import dev.juniorz.buscore.feature.knowledge.R
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AskViewModelTest {
    private val excerpt = AnswerCitation(1, "s1", "Clase", 5000, "cada fase tiene dos MOSFET")
    private val answer = GroundedAnswer("¿fase?", "ANSWER", "Dos MOSFET [1].", "Dos MOSFET.", listOf(excerpt), listOf(excerpt), null)
    private val repo = mockk<AskRepository>()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `typed question, then the whole answer is spoken with the server voice`() =
        runTest {
            coEvery { repo.ask("¿fase?") } returns Result.success(answer)
            coEvery { repo.speech("Dos MOSFET.") } returns "http://host/api/v1/voice/audio/x"
            val vm = AskViewModel(repo, UserMessages())
            vm.onIntent(AskIntent.Edit("¿fase?"))
            vm.onIntent(AskIntent.Submit)
            assertFalse(vm.state.value.speakAnswer)
            // The full answer (citation markers dropped), not only the short one.
            assertEquals(UiText.Raw("Dos MOSFET [1]."), spokenText(vm.state.value.answer!!))
            vm.onIntent(AskIntent.Listen("Dos MOSFET [1]."))
            val plan = vm.state.value.speech!!
            assertEquals(listOf(SpeechPart("Dos MOSFET.", "http://host/api/v1/voice/audio/x", ready = true)), plan.parts)
            assertEquals(VoicePhase.SPEAKING, vm.state.value.phase)
            vm.onIntent(AskIntent.SpeechPartDone(plan.id, 0))
            assertNull(vm.state.value.speech)
            assertEquals(VoicePhase.IDLE, vm.state.value.phase)
        }

    @Test
    fun `long answers are spoken part by part and the device voice takes over without server audio`() =
        runTest {
            val long = (1..12).joinToString(" ") { "La fase $it del VRM usa dos MOSFET en paralelo para repartir la corriente." }
            coEvery { repo.speech(any()) } returns null
            val vm = AskViewModel(repo, UserMessages())
            vm.onIntent(AskIntent.Listen(long))
            val plan = vm.state.value.speech!!
            assertTrue(plan.parts.size > 2)
            assertEquals(speakableText(long), plan.parts.joinToString(" ") { it.text })
            assertTrue(plan.parts.all { it.ready && it.audioUrl == null })
            // The server is asked once: after a miss the rest goes to the device voice.
            coVerify(exactly = 1) { repo.speech(any()) }
            plan.parts.indices.forEach { vm.onIntent(AskIntent.SpeechPartDone(plan.id, it)) }
            assertNull(vm.state.value.speech)
        }

    @Test
    fun `a spoken question is answered out loud`() =
        runTest {
            coEvery { repo.voiceAsk(any(), "audio/ogg") } returns Result.success(VoiceAnswer("¿fase?", answer))
            val vm = AskViewModel(repo, UserMessages())
            vm.onIntent(AskIntent.ListeningStarted)
            assertEquals(VoicePhase.LISTENING, vm.state.value.phase)
            vm.onIntent(AskIntent.ClipRecorded(byteArrayOf(1, 2, 3), "audio/ogg"))
            assertEquals("¿fase?", vm.state.value.question)
            assertEquals(answer, vm.state.value.answer)
            assertTrue(vm.state.value.speakAnswer)
        }

    @Test
    fun `server recognition down switches to the phone recognizer`() =
        runTest {
            coEvery { repo.voiceAsk(any(), any()) } returns Result.failure(AppException("LIVE_ENGINE_UNAVAILABLE"))
            coEvery { repo.ask("¿qué es el VCORE?") } returns Result.success(answer)
            val messages = UserMessages()
            val vm = AskViewModel(repo, messages)
            vm.onIntent(AskIntent.ClipRecorded(byteArrayOf(1), "audio/ogg"))
            assertTrue(vm.state.value.deviceRecognition)
            assertTrue(vm.state.value.listenOnDevice)
            assertEquals(
                UiText.Res(R.string.ask_device_stt),
                messages.shown.value
                    .single()
                    .message.text,
            )
            vm.onIntent(AskIntent.ListenOnDeviceConsumed)
            vm.onIntent(AskIntent.Recognized("¿qué es el VCORE?"))
            assertEquals(answer, vm.state.value.answer)
            assertTrue(vm.state.value.speakAnswer)
        }

    @Test
    fun `no answer reads the best excerpt`() =
        runTest {
            coEvery { repo.ask(any()) } returns
                Result.success(answer.copy(mode = "EXCERPTS_ONLY", answer = null, short = null, citations = emptyList()))
            val vm = AskViewModel(repo, UserMessages())
            vm.onIntent(AskIntent.Edit("¿fase?"))
            vm.onIntent(AskIntent.Submit)
            assertEquals(UiText.Raw("cada fase tiene dos MOSFET"), spokenText(vm.state.value.answer!!))
        }

    @Test
    fun `offline asks explain that answers need the server`() =
        runTest {
            coEvery { repo.ask(any()) } returns Result.failure(AppException("NETWORK"))
            val messages = UserMessages()
            val vm = AskViewModel(repo, messages)
            vm.onIntent(AskIntent.Edit("¿fase del VRM?"))
            vm.onIntent(AskIntent.Submit)
            assertEquals(
                UiText.Res(R.string.ask_error_offline),
                messages.shown.value
                    .single()
                    .message.text,
            )
        }
}
