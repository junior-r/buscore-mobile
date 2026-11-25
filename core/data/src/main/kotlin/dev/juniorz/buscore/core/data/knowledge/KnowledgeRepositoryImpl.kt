package dev.juniorz.buscore.core.data.knowledge

import dev.juniorz.buscore.core.database.ConceptDetailEntity
import dev.juniorz.buscore.core.database.ConceptEntity
import dev.juniorz.buscore.core.database.KnowledgeDao
import dev.juniorz.buscore.core.database.SearchCacheEntity
import dev.juniorz.buscore.core.domain.KnowledgeRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.ConceptDetail
import dev.juniorz.buscore.core.model.ConceptMeasurement
import dev.juniorz.buscore.core.model.ConceptMention
import dev.juniorz.buscore.core.model.ConceptRelation
import dev.juniorz.buscore.core.model.ConceptSummary
import dev.juniorz.buscore.core.model.SearchHit
import dev.juniorz.buscore.core.model.SearchResult
import dev.juniorz.buscore.core.network.KnowledgeApi
import dev.juniorz.buscore.core.network.generated.model.ConceptDetailOutput
import dev.juniorz.buscore.core.network.generated.model.ConceptDetailOutputRelationsInner
import dev.juniorz.buscore.core.network.generated.model.SearchResultOutput
import dev.juniorz.buscore.core.network.problemCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Grounding threshold of the backend (a mention with a lower score is not shown as verified). */
private const val GROUNDED = 0.8

/**
 * Concepts: Room is the source of truth (list rows + detail JSON). Search: online first; the
 * answer is cached per normalized query, and a network failure falls back to the cached answer.
 */
class KnowledgeRepositoryImpl(
    private val api: KnowledgeApi,
    private val dao: KnowledgeDao,
    private val io: CoroutineDispatcher,
    private val now: () -> Long = System::currentTimeMillis,
) : KnowledgeRepository {
    private val json = Json { ignoreUnknownKeys = true }

    override fun concepts(): Flow<List<ConceptSummary>> =
        dao.concepts().map { list ->
            list.map { ConceptSummary(it.id, it.name, it.kind, it.definition, it.verified, it.mentionCount, it.sessionCount) }
        }

    override fun concept(id: String): Flow<ConceptDetail?> =
        dao.conceptDetail(id).map { row ->
            row?.let { runCatching { json.decodeFromString<ConceptDetailOutput>(it.json).toModel() }.getOrNull() }
        }

    override suspend fun refreshConcepts(): Result<Unit> =
        call {
            val items = api.concepts().items
            dao.replaceConcepts(
                items.mapIndexed { i, c ->
                    ConceptEntity(
                        c.id,
                        c.canonicalName,
                        c.kind.value,
                        c.definition,
                        c.status.value == "VERIFIED",
                        c.mentionCount,
                        c.sessionCount,
                        i,
                    )
                },
            )
        }

    override suspend fun refreshConcept(id: String): Result<Unit> =
        call {
            try {
                val detail = api.concept(id)
                dao.upsertConceptDetail(ConceptDetailEntity(id, json.encodeToString(ConceptDetailOutput.serializer(), detail), now()))
            } catch (e: retrofit2.HttpException) {
                // Merged, rejected or no longer visible: drop the stale copy.
                if (e.code() == 404) dao.deleteConceptDetail(id)
                throw e
            }
        }

    override suspend fun search(query: String): Result<SearchResult> =
        withContext(io) {
            val key = normalizeQuery(query)
            try {
                val out = api.search(query.trim())
                dao.putSearch(SearchCacheEntity(key, json.encodeToString(SearchResultOutput.serializer(), out), now()))
                Result.success(out.toModel(fromCache = false))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val code = e.problemCode()
                val cached = if (code == "NETWORK") dao.cachedSearch(key) else null
                if (cached != null) {
                    Result.success(json.decodeFromString<SearchResultOutput>(cached.json).toModel(fromCache = true))
                } else {
                    Result.failure(AppException(code))
                }
            }
        }

    private suspend fun call(block: suspend () -> Unit): Result<Unit> =
        withContext(io) {
            try {
                block()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }
}

/** Same key for "  Fase  del VRM" and "fase del vrm". */
internal fun normalizeQuery(query: String): String =
    query
        .trim()
        .lowercase()
        .replace(Regex("\\s+"), " ")

private const val MARK_START = ''
private const val MARK_END = ''

/** Splits the backend snippet (matches wrapped in U+E000…U+E001) into text + highlighted ranges. */
internal fun parseSnippet(snippet: String): Pair<String, List<IntRange>> {
    val text = StringBuilder()
    val ranges = mutableListOf<IntRange>()
    var start = -1
    for (c in snippet) {
        when (c) {
            MARK_START -> start = text.length
            MARK_END ->
                if (start >= 0 && text.length > start) {
                    ranges += start until text.length
                    start = -1
                }
            else -> text.append(c)
        }
    }
    return text.toString() to ranges
}

internal fun SearchResultOutput.toModel(fromCache: Boolean) =
    SearchResult(
        query = query,
        terms = terms,
        hits =
            hits.map { h ->
                val (text, ranges) = parseSnippet(h.snippet)
                SearchHit(
                    h.sessionId,
                    h.sessionTitle,
                    h.topic.name,
                    h.segment?.startMs?.toLong(),
                    text,
                    ranges,
                    h.matchedBy.map { it.value },
                )
            },
        concepts =
            concepts.map {
                ConceptSummary(it.id, it.canonicalName, it.kind, it.definition, verified = true, mentionCount = 0, sessionCount = 0)
            },
        degraded = degraded.map { it.value },
        fromCache = fromCache,
    )

internal fun ConceptDetailOutput.toModel() =
    ConceptDetail(
        summary = ConceptSummary(id, canonicalName, kind.value, definition, status.value == "VERIFIED", mentionCount, sessionCount),
        aliases = aliases,
        partNumbers = partNumbers,
        mentions =
            mentions.map {
                ConceptMention(
                    it.sessionId,
                    it.sessionTitle,
                    it.startMs.toLong(),
                    it.quote,
                    it.groundingScore >= GROUNDED,
                )
            },
        relations =
            relations.map {
                ConceptRelation(
                    it.type.value,
                    it.direction == ConceptDetailOutputRelationsInner.Direction.OUT,
                    it.concept.id,
                    it.concept.canonicalName,
                )
            },
        measurements =
            measurements.map {
                ConceptMeasurement(
                    it.subject,
                    it.`value`,
                    it.unit,
                    it.condition,
                    it.sessionId,
                    it.startMs.toLong(),
                )
            },
    )
