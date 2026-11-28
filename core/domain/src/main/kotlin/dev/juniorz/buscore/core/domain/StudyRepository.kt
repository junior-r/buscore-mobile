package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.GroundedAnswer
import dev.juniorz.buscore.core.model.Rating
import dev.juniorz.buscore.core.model.StudyCard
import dev.juniorz.buscore.core.model.VoiceAnswer
import kotlinx.coroutines.flow.Flow

/**
 * Offline-first review queue (PROJECT_PROPOSAL §6.2): the server's due cards (plus those due in the
 * next days) are cached in Room; reviews are stored locally with a client UUIDv7 and synced in
 * idempotent batches. The server rebuilds FSRS from the logs, so late batches are fine.
 */
interface StudyRepository {
    /** Cards due now according to the local cache (local reviews already applied). */
    fun dueCards(): Flow<List<StudyCard>>

    /** Reviews not yet accepted by the server. */
    fun pendingReviews(): Flow<Int>

    suspend fun refreshQueue(): Result<Unit>

    /** Records the review locally and schedules a background sync. */
    suspend fun review(
        card: StudyCard,
        rating: Rating,
        durationMs: Long,
    )

    /** Sends pending reviews (called by the sync worker). */
    suspend fun syncReviews(): Result<Unit>
}

/** Background sync of pending reviews (WorkManager: unique, needs network, retries). */
fun interface ReviewSyncScheduler {
    fun schedule()
}

/** Ask BusCore (grounded answers) and server speech for answers. */
interface AskRepository {
    suspend fun ask(question: String): Result<GroundedAnswer>

    /**
     * Push-to-talk: a short clip (≤ 2 MB) → server speech recognition + grounded answer.
     * Fails with `LIVE_ENGINE_UNAVAILABLE` when server recognition is down: recognize on the device.
     */
    suspend fun voiceAsk(
        clip: ByteArray,
        contentType: String,
    ): Result<VoiceAnswer>

    /** URL of the spoken text (server Piper TTS, ≤ [MAX_SPEECH_CHARS]), or null → use the device's TextToSpeech. */
    suspend fun speech(text: String): String?

    companion object {
        /** Server TTS limit per request: longer texts are spoken in parts. */
        const val MAX_SPEECH_CHARS = 600
    }
}
