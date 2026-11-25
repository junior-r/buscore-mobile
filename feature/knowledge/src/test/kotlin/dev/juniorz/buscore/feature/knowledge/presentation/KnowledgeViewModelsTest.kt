package dev.juniorz.buscore.feature.knowledge.presentation

import app.cash.turbine.test
import dev.juniorz.buscore.core.domain.KnowledgeRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.ConceptSummary
import dev.juniorz.buscore.core.model.SearchResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KnowledgeViewModelsTest {
    private val repo = mockk<KnowledgeRepository>(relaxed = true)
    private val vrm = ConceptSummary("c1", "VRM phase", "CIRCUIT_STAGE", "Etapa buck", true, 3, 1)
    private val vcore = ConceptSummary("c2", "VCORE", "RAIL", "Rail de la CPU", true, 2, 1)

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `search shows the result and marks cached answers`() =
        runTest {
            val cached = SearchResult("IRF3205", listOf("IRF3205"), emptyList(), listOf(vrm), emptyList(), fromCache = true)
            coEvery { repo.search("IRF3205") } returns Result.success(cached)
            val vm = SearchViewModel(repo)
            vm.onIntent(SearchIntent.Edit("  IRF3205 "))
            vm.onIntent(SearchIntent.Submit)
            val state = vm.state.value
            assertEquals(cached, state.result)
            assertTrue(state.result!!.fromCache)
            assertNull(state.error)
        }

    @Test
    fun `too short queries are refused without calling the backend`() =
        runTest {
            val vm = SearchViewModel(repo)
            vm.onIntent(SearchIntent.Edit("a"))
            vm.onIntent(SearchIntent.Submit)
            assertEquals("Escribe al menos 2 caracteres.", vm.state.value.error)
            coVerify(exactly = 0) { repo.search(any()) }
        }

    @Test
    fun `offline search without a cached answer explains why`() =
        runTest {
            coEvery { repo.search(any()) } returns Result.failure(AppException("NETWORK"))
            val vm = SearchViewModel(repo)
            vm.onIntent(SearchIntent.Edit("fase"))
            vm.onIntent(SearchIntent.Submit)
            assertEquals("Sin conexión y sin resultados guardados para esta búsqueda.", vm.state.value.error)
        }

    @Test
    fun `concepts come from Room, filter locally and flag offline refreshes`() =
        runTest {
            every { repo.concepts() } returns flowOf(listOf(vrm, vcore))
            coEvery { repo.refreshConcepts() } returns Result.failure(AppException("NETWORK"))
            val vm = ConceptsViewModel(repo)
            vm.state.test {
                assertEquals(listOf(vrm, vcore), expectMostRecentItem().concepts)
                vm.onFilter("rail")
                val state = expectMostRecentItem()
                assertEquals(listOf(vcore), state.concepts)
                assertTrue(state.offline)
            }
        }

    @Test
    fun `a concept that disappeared on the server is reported as gone`() =
        runTest {
            every { repo.concept("c9") } returns flowOf(null)
            coEvery { repo.refreshConcept("c9") } returns Result.failure(AppException("CONCEPT_NOT_FOUND"))
            val vm = ConceptDetailViewModel("c9", repo)
            vm.state.test {
                val state = expectMostRecentItem()
                assertTrue(state.gone)
                assertNull(state.concept)
            }
        }

    @Test
    fun `labels and clock`() {
        assertEquals("alimenta a", relationLabel("POWERS", outgoing = true))
        assertEquals("es alimentado por", relationLabel("POWERS", outgoing = false))
        assertEquals("Línea de alimentación", kindLabel("RAIL"))
        assertEquals("1:05", formatClock(65_000))
        assertEquals("1:00:05", formatClock(3_605_000))
    }
}
