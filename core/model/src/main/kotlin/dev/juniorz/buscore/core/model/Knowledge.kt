package dev.juniorz.buscore.core.model

/** One lecture moment found by the hybrid search. */
data class SearchHit(
    val sessionId: String,
    val sessionTitle: String,
    val topicName: String,
    /** null when the match is the session title. */
    val startMs: Long?,
    /** Plain text; highlighted ranges are in [highlights]. */
    val snippet: String,
    val highlights: List<IntRange>,
    /** semantic / keyword / term / title. */
    val matchedBy: List<String>,
)

data class SearchResult(
    val query: String,
    val terms: List<String>,
    val hits: List<SearchHit>,
    val concepts: List<ConceptSummary>,
    /** Branches that could not run (e.g. semantic while the ML worker is down). */
    val degraded: List<String>,
    /** Answer from the offline cache (no connection). */
    val fromCache: Boolean,
)

data class ConceptSummary(
    val id: String,
    val name: String,
    /** COMPONENT, RAIL, SIGNAL… (backend enum). */
    val kind: String,
    val definition: String,
    val verified: Boolean,
    val mentionCount: Int,
    val sessionCount: Int,
)

data class ConceptMention(
    val sessionId: String,
    val sessionTitle: String,
    val startMs: Long,
    val quote: String,
    val grounded: Boolean,
)

data class ConceptRelation(
    /** POWERS, ENABLES… (backend enum). */
    val type: String,
    /** true: this concept → other. */
    val outgoing: Boolean,
    val otherId: String,
    val otherName: String,
)

data class ConceptMeasurement(
    val subject: String,
    val value: Double,
    val unit: String,
    val condition: String?,
    val sessionId: String,
    val startMs: Long,
)

data class ConceptDetail(
    val summary: ConceptSummary,
    val aliases: List<String>,
    val partNumbers: List<String>,
    val mentions: List<ConceptMention>,
    val relations: List<ConceptRelation>,
    val measurements: List<ConceptMeasurement>,
)
