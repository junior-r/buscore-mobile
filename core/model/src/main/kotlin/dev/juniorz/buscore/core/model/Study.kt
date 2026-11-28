package dev.juniorz.buscore.core.model

/** A flashcard in the local review queue (cached from the server, reviewed offline). */
data class StudyCard(
    val id: String,
    val conceptName: String,
    /** DEFINITION, CLOZE or QA. */
    val type: String,
    val front: String,
    val back: String,
    val sessionId: String,
    val sessionTitle: String,
    val quote: String?,
    val quoteStartMs: Long?,
    /** Never reviewed by this user. */
    val isNew: Boolean,
)

/** FSRS grades (backend values). */
enum class Rating(
    val value: Int,
) {
    AGAIN(1),
    HARD(2),
    GOOD(3),
    EASY(4),
}

/** One lecture moment backing an answer. */
data class AnswerCitation(
    val n: Int,
    val sessionId: String,
    val sessionTitle: String,
    val startMs: Long?,
    val snippet: String,
)

data class GroundedAnswer(
    val question: String,
    /** ANSWER, NOT_COVERED or EXCERPTS_ONLY. */
    val mode: String,
    val answer: String?,
    /** ≤ 60 words, for speech. */
    val short: String?,
    val citations: List<AnswerCitation>,
    val excerpts: List<AnswerCitation>,
    val degradedReason: String?,
)

/** Answer to a spoken question: what the server heard plus the grounded answer. */
data class VoiceAnswer(
    val transcript: String,
    val answer: GroundedAnswer,
)
