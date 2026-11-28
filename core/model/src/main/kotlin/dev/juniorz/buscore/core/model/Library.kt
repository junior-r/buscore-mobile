package dev.juniorz.buscore.core.model

data class Category(
    val id: String,
    val parentId: String?,
    val name: String,
    val depth: Int,
    val sortOrder: Int,
)

data class Topic(
    val id: String,
    val categoryId: String,
    val name: String,
)

data class ClassSession(
    val id: String,
    val title: String,
    val topicId: String,
    val topicName: String,
    val durationSec: Double?,
    val createdAt: String,
    val transcriptReady: Boolean,
    val hasAudio: Boolean,
    /** Latest processing job state (WAITING_TRANSCRIPTION_API is normal waiting). */
    val jobState: String?,
)

data class TranscriptSegment(
    val idx: Int,
    val startMs: Long,
    val endMs: Long,
    val speaker: String?,
    val text: String,
)

/** A URL the player may fetch, with the headers it needs (bearer token). */
data class AuthorizedMedia(
    val url: String,
    val headers: Map<String, String>,
)

/** One audio file of a class, at [offsetMs] in the class timeline. */
data class SessionPart(
    val id: String,
    val position: Int,
    val fileName: String,
    val durationSec: Double?,
    val offsetMs: Long,
    val transcriptReady: Boolean,
    val jobState: String?,
    val job: JobProgress? = null,
)

/** The ordered audio of a class. Send [version] back when reordering (409 TIMELINE_CONFLICT if stale). */
data class SessionTimeline(
    val version: Int,
    /** Version of the joined class audio; part of the audio URL so a rebuilt file is fetched again. */
    val mediaVersion: Int,
    val parts: List<SessionPart>,
    /** Latest job of the class with its progress (online only; the cached session keeps the state). */
    val job: JobProgress? = null,
)
