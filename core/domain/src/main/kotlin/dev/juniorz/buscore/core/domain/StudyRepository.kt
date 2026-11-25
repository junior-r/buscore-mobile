package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.GroundedAnswer
import dev.juniorz.buscore.core.model.Rating
import dev.juniorz.buscore.core.model.StudyCard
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

    /** URL of the spoken text (server Piper TTS), or null → use the device's TextToSpeech. */
    suspend fun speech(text: String): String?
}
