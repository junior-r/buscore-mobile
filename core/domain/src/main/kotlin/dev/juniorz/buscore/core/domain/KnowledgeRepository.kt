package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.ConceptDetail
import dev.juniorz.buscore.core.model.ConceptSummary
import dev.juniorz.buscore.core.model.SearchResult
import kotlinx.coroutines.flow.Flow

/**
 * Search and concepts. Concepts are offline-first (Room flows, `refresh*` syncs them); search
 * needs the backend (hybrid retrieval), but the last answers are cached so a repeated query still
 * works without connection (`SearchResult.fromCache`).
 */
interface KnowledgeRepository {
    fun concepts(): Flow<List<ConceptSummary>>

    fun concept(id: String): Flow<ConceptDetail?>

    suspend fun refreshConcepts(): Result<Unit>

    suspend fun refreshConcept(id: String): Result<Unit>

    suspend fun search(query: String): Result<SearchResult>
}
