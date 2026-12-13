package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.AnalysisDepth
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.Photo
import kotlinx.coroutines.flow.Flow

/** Photos taken in the app (Room) and their optional, on-demand AI analysis. Never auto-synced. */
interface PhotoRepository {
    fun photos(): Flow<List<Photo>>

    fun photo(id: String): Flow<Photo?>

    /** Registers a picture already saved to MediaStore; returns the photo id. */
    suspend fun register(
        contentUri: String,
        name: String,
    ): String

    suspend fun rename(
        id: String,
        name: String,
    )

    suspend fun setTags(
        id: String,
        tags: List<String>,
    )

    suspend fun linkTopic(
        id: String,
        topicId: String?,
    )

    /** Queues the analysis (sent when online, retried with backoff). */
    suspend fun requestAnalysis(
        id: String,
        depth: AnalysisDepth,
    )

    /**
     * One attempt (called by the worker). Failure codes: NETWORK / HTTP_5xx / AI_UNAVAILABLE retry;
     * others are final. On the [lastAttempt] every failure is final, so the photo never stays waiting.
     */
    suspend fun runAnalysis(
        id: String,
        lastAttempt: Boolean = false,
    ): Result<Unit>

    /** Forgets the photo in BusCore; the image stays in the gallery. */
    suspend fun forget(id: String)
}

/** Copies a picked image (photo picker URI) into the shared gallery (Pictures/BusCore); returns its URI, or null. */
fun interface PhotoImporter {
    suspend fun import(uri: String): String?
}

/** Sends queued photo analyses (WorkManager, network required). */
fun interface PhotoAnalysisScheduler {
    fun schedule(photoId: String)
}

/** Names, tags and retry rules for photos (pure, unit-tested). */
object PhotoRules {
    const val MAX_NAME = 80
    const val MAX_TAG = 30
    const val MAX_TAGS = 12

    fun validName(name: String): Result<String> {
        val trimmed = name.trim()
        return if (trimmed.isEmpty() || trimmed.length > MAX_NAME) Result.failure(AppException("INVALID_NAME")) else Result.success(trimmed)
    }

    /** Lowercase, trimmed, `#` dropped, inner spaces collapsed to '-', no duplicates, at most 12. */
    fun normalizeTags(tags: List<String>): List<String> =
        tags
            .map {
                it
                    .trim()
                    .removePrefix("#")
                    .lowercase()
                    .replace(Regex("\\s+"), "-")
                    .take(MAX_TAG)
            }.filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_TAGS)

    /** Codes worth retrying later (connectivity, server or AI capacity); the rest is final. */
    fun isRetryable(code: String?): Boolean =
        code == null || code == "NETWORK" || code == "AI_UNAVAILABLE" || code.startsWith("HTTP_5") || code == "RATE_LIMITED"
}
