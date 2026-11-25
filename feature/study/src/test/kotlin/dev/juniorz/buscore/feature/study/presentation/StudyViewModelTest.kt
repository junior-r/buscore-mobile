package dev.juniorz.buscore.feature.study.presentation

import app.cash.turbine.test
import dev.juniorz.buscore.core.domain.StudyRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.Rating
import dev.juniorz.buscore.core.model.StudyCard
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
class StudyViewModelTest {
    private val card =
        StudyCard(
            "k1",
            "VRM phase",
            "QA",
            "¿Qué tiene la fase?",
            "Dos MOSFET",
            "s1",
            "Clase",
            "cada fase tiene dos MOSFET",
            5000,
            isNew = true,
        )
    private val repo = mockk<StudyRepository>(relaxed = true)

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `reveal then rate records the review with its duration and hides the answer`() =
        runTest {
            var t = 1_000L
            every { repo.dueCards() } returns flowOf(listOf(card))
            every { repo.pendingReviews() } returns flowOf(0)
            coEvery { repo.syncReviews() } returns Result.success(Unit)
            val vm = StudyViewModel(repo) { t }
            vm.state.test {
                assertEquals(card, expectMostRecentItem().current)
                vm.onIntent(StudyIntent.Reveal)
                assertTrue(expectMostRecentItem().revealed)
                t = 7_000L
                vm.onIntent(StudyIntent.Rate(Rating.GOOD))
                assertFalse(expectMostRecentItem().revealed)
            }
            coVerify { repo.review(card, Rating.GOOD, 6_000L) }
        }

    @Test
    fun `offline sync flags offline and keeps the local queue and pending count`() =
        runTest {
            every { repo.dueCards() } returns MutableStateFlow(listOf(card))
            every { repo.pendingReviews() } returns flowOf(3)
            coEvery { repo.syncReviews() } returns Result.failure(AppException("NETWORK"))
            val vm = StudyViewModel(repo)
            vm.state.test {
                val s = expectMostRecentItem()
                assertTrue(s.offline)
                assertEquals(3, s.pending)
                assertEquals(1, s.remaining)
            }
        }
}
