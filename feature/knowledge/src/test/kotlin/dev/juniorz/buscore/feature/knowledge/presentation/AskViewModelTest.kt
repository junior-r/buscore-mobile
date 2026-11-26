package dev.juniorz.buscore.feature.knowledge.presentation

import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.domain.AskRepository
import dev.juniorz.buscore.core.model.AnswerCitation
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.GroundedAnswer
import dev.juniorz.buscore.feature.knowledge.R
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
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
    fun `asks, then listens with the server voice`() =
        runTest {
            coEvery { repo.ask("¿fase?") } returns Result.success(answer)
            coEvery { repo.speech("Dos MOSFET.") } returns "http://host/api/v1/voice/audio/x"
            val vm = AskViewModel(repo, UserMessages())
            vm.onIntent(AskIntent.Edit("¿fase?"))
            vm.onIntent(AskIntent.Submit)
            assertEquals(UiText.Raw("Dos MOSFET."), spokenText(vm.state.value.answer!!))
            vm.onIntent(AskIntent.Listen("Dos MOSFET."))
            assertEquals(Speech("Dos MOSFET.", "http://host/api/v1/voice/audio/x"), vm.state.value.speech)
        }

    @Test
    fun `no server audio means device TTS and no answer reads the best excerpt`() =
        runTest {
            coEvery { repo.ask(any()) } returns
                Result.success(answer.copy(mode = "EXCERPTS_ONLY", answer = null, short = null, citations = emptyList()))
            coEvery { repo.speech(any()) } returns null
            val vm = AskViewModel(repo, UserMessages())
            vm.onIntent(AskIntent.Edit("¿fase?"))
            vm.onIntent(AskIntent.Submit)
            assertEquals(UiText.Raw("cada fase tiene dos MOSFET"), spokenText(vm.state.value.answer!!))
            vm.onIntent(AskIntent.Listen("cada fase tiene dos MOSFET"))
            assertEquals(Speech("cada fase tiene dos MOSFET", null), vm.state.value.speech)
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
