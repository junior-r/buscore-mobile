package dev.juniorz.buscore.feature.library.presentation

import app.cash.turbine.test
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.CreateCategoryUseCase
import dev.juniorz.buscore.core.domain.CreateTopicUseCase
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.Category
import dev.juniorz.buscore.core.model.ClassSession
import dev.juniorz.buscore.core.model.Topic
import dev.juniorz.buscore.core.model.UserProfile
import dev.juniorz.buscore.feature.library.R
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {
    private val library = mockk<LibraryRepository>(relaxed = true)
    private val cats = listOf(Category("c1", null, "Placas", 0, 0))
    private val owner = UserProfile("u", "o@example.test", "Owner", listOf("OWNER"), listOf("content:read", "content:write"))
    private val auth = mockk<AuthRepository> { every { state } returns MutableStateFlow(AuthState.SignedIn(owner)) }
    private val messages = UserMessages()

    private fun vm() = LibraryViewModel(library, auth, CreateCategoryUseCase(library), CreateTopicUseCase(library), messages)

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { library.categories() } returns flowOf(cats)
        every { library.topics("c1") } returns flowOf(listOf(Topic("t1", "c1", "VRM")))
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `offline refresh keeps cached categories and flags offline`() =
        runTest {
            coEvery { library.refreshCategories() } returns Result.failure(AppException("NETWORK"))
            val vm = vm()
            vm.state.test {
                val state = expectMostRecentItem()
                assertEquals(cats, state.categories)
                assertTrue(state.offline)
            }
        }

    @Test
    fun `expanding a category loads and refreshes its topics`() =
        runTest {
            coEvery { library.refreshCategories() } returns Result.success(Unit)
            val vm = vm()
            vm.state.test {
                vm.onIntent(LibraryIntent.Toggle("c1"))
                assertEquals(listOf("VRM"), expectMostRecentItem().topics.map { it.name })
            }
            coVerify { library.refreshTopics("c1") }
        }

    @Test
    fun `waiting for transcription is shown as normal waiting`() {
        val waiting = ClassSession("s", "Clase", "t", "VRM", null, "", false, false, "WAITING_TRANSCRIPTION_API")
        assertEquals(UiText.Res(R.string.session_status_waiting), sessionStatusText(waiting))
    }

    @Test
    fun `a new category opens its first topic, and a taken name keeps the sheet open`() =
        runTest {
            val created = Category("c2", null, "Fuentes", 0, 0)
            coEvery { library.createCategory("Fuentes", null) } returns Result.success(created)
            coEvery { library.createTopic("c2", "ATX") } returns Result.failure(AppException("SLUG_TAKEN"))
            val vm = vm()
            vm.state.test {
                assertTrue(expectMostRecentItem().canCreateRoot)
                vm.onIntent(LibraryIntent.OpenSheet(CatalogSheet.NewCategory(null, null)))
                vm.onIntent(LibraryIntent.Create("  Fuentes "))
                assertEquals(CatalogSheet.NewTopic("c2", "Fuentes"), expectMostRecentItem().sheet)
                vm.onIntent(LibraryIntent.Create("ATX"))
                val state = expectMostRecentItem()
                assertEquals(CatalogSheet.NewTopic("c2", "Fuentes"), state.sheet)
                assertFalse(state.saving)
            }
            assertEquals(
                errorText("SLUG_TAKEN"),
                messages.shown.value
                    .last()
                    .message.text,
            )
        }

    @Test
    fun `a student without content write sees no create actions`() =
        runTest {
            val student = UserProfile("s", "s@example.test", "Student", listOf("STUDENT"), listOf("content:read"))
            every { auth.state } returns MutableStateFlow(AuthState.SignedIn(student))
            vm().state.test {
                val state = expectMostRecentItem()
                assertFalse(state.canCreateRoot)
                assertFalse(state.canWrite)
            }
        }
}
