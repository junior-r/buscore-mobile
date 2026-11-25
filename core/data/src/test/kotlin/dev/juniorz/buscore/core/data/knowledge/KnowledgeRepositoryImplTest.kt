package dev.juniorz.buscore.core.data.knowledge

import dev.juniorz.buscore.core.database.KnowledgeDao
import dev.juniorz.buscore.core.database.SearchCacheEntity
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.network.KnowledgeApi
import dev.juniorz.buscore.core.network.generated.model.SearchResultOutput
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class KnowledgeRepositoryImplTest {
    private val sample =
        Json.decodeFromString<SearchResultOutput>(
            """
            {"query":"fase","terms":[],"degraded":[],"concepts":[{"id":"c1","canonicalName":"VRM phase","kind":"CIRCUIT_STAGE","definition":"Etapa"}],
             "hits":[{"sessionId":"s1","sessionTitle":"Clase VRM","topic":{"id":"t1","name":"VRM"},"chunkId":"k1",
               "segment":{"idx":1,"startMs":5000,"endMs":9000,"speaker":null},"segmentTo":2,
               "snippet":"Cada fase tiene dos MOSFET","rank":0.03,"matchedBy":["semantic","keyword"]}]}
            """.trimIndent(),
        )

    @Test
    fun `online search maps hits, strips highlight markers and caches the answer by normalized query`() =
        runTest {
            val api = mockk<KnowledgeApi> { coEvery { search("Fase  del VRM", any()) } returns sample }
            val stored = slot<SearchCacheEntity>()
            val dao = mockk<KnowledgeDao>(relaxed = true) { coEvery { putSearch(capture(stored), any()) } returns Unit }
            val result = KnowledgeRepositoryImpl(api, dao, UnconfinedTestDispatcher()) { 42L }.search("  Fase  del VRM ").getOrThrow()
            val hit = result.hits.single()
            assertEquals("Cada fase tiene dos MOSFET", hit.snippet)
            assertEquals(listOf(5..8), hit.highlights)
            assertEquals(5000L, hit.startMs)
            assertEquals(listOf("semantic", "keyword"), hit.matchedBy)
            assertFalse(result.fromCache)
            assertEquals("fase del vrm", stored.captured.queryKey)
        }

    @Test
    fun `offline search falls back to the cached answer`() =
        runTest {
            val api = mockk<KnowledgeApi> { coEvery { search(any(), any()) } throws IOException("offline") }
            val json = Json.encodeToString(SearchResultOutput.serializer(), sample)
            val dao = mockk<KnowledgeDao>(relaxed = true) { coEvery { cachedSearch("fase") } returns SearchCacheEntity("fase", json, 1L) }
            val result = KnowledgeRepositoryImpl(api, dao, UnconfinedTestDispatcher()).search("Fase").getOrThrow()
            assertTrue(result.fromCache)
            assertEquals("Clase VRM", result.hits.single().sessionTitle)
        }

    @Test
    fun `offline search without cache fails with NETWORK, server errors never use the cache`() =
        runTest {
            val offline = mockk<KnowledgeApi> { coEvery { search(any(), any()) } throws IOException("offline") }
            val dao = mockk<KnowledgeDao>(relaxed = true) { coEvery { cachedSearch(any()) } returns null }
            assertEquals(
                "NETWORK",
                (KnowledgeRepositoryImpl(offline, dao, UnconfinedTestDispatcher()).search("x y").exceptionOrNull() as AppException).code,
            )

            val broken = mockk<KnowledgeApi> { coEvery { search(any(), any()) } throws IllegalStateException("boom") }
            KnowledgeRepositoryImpl(broken, dao, UnconfinedTestDispatcher()).search("x y")
            coVerify(exactly = 1) { dao.cachedSearch(any()) }
        }

    @Test
    fun `snippet parsing ignores unbalanced markers`() {
        assertEquals("a b" to emptyList<IntRange>(), parseSnippet("a b"))
        assertEquals("ab" to listOf(0..1), parseSnippet("ab"))
    }
}
