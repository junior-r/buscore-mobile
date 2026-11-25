package dev.juniorz.buscore.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Cached review card (schema v4). `dueAtMs` is the server due time, or the local one after a review. */
@Entity(tableName = "study_cards")
data class StudyCardEntity(
    @PrimaryKey val id: String,
    val conceptName: String,
    val type: String,
    val front: String,
    val back: String,
    val sessionId: String,
    val sessionTitle: String,
    val quote: String?,
    val quoteStartMs: Long?,
    val isNew: Boolean,
    val dueAtMs: Long,
    val position: Int,
)

/** Review recorded offline, waiting for sync (outbox; schema v4). */
@Entity(tableName = "pending_reviews")
data class PendingReviewEntity(
    /** Client UUIDv7: the server stores each review once. */
    @PrimaryKey val id: String,
    val cardId: String,
    val rating: Int,
    val reviewedAtMs: Long,
    val durationMs: Long,
)

@Dao
interface StudyDao {
    @Query("SELECT * FROM study_cards WHERE dueAtMs <= :nowMs ORDER BY isNew, dueAtMs, position")
    fun due(nowMs: Long): Flow<List<StudyCardEntity>>

    @Query("SELECT COUNT(*) FROM pending_reviews")
    fun pendingCount(): Flow<Int>

    @Query("SELECT * FROM pending_reviews ORDER BY reviewedAtMs LIMIT :limit")
    suspend fun pending(limit: Int): List<PendingReviewEntity>

    /**
     * Server queue replaces the cache, except cards with unsynced local reviews (the local schedule
     * wins until the server has seen them).
     */
    @Transaction
    suspend fun replaceQueue(items: List<StudyCardEntity>) {
        deleteSyncedCards()
        upsertCards(items.filterNot { hasPending(it.id) })
    }

    @Query("DELETE FROM study_cards WHERE id NOT IN (SELECT cardId FROM pending_reviews)")
    suspend fun deleteSyncedCards()

    @Query("SELECT EXISTS(SELECT 1 FROM pending_reviews WHERE cardId = :cardId)")
    suspend fun hasPending(cardId: String): Boolean

    @Upsert
    suspend fun upsertCards(items: List<StudyCardEntity>)

    /** Local review: outbox row + the card's next local due time, together. */
    @Transaction
    suspend fun recordReview(
        review: PendingReviewEntity,
        nextDueAtMs: Long,
    ) {
        insertReview(review)
        reschedule(review.cardId, nextDueAtMs)
    }

    @Upsert
    suspend fun insertReview(review: PendingReviewEntity)

    @Query("UPDATE study_cards SET dueAtMs = :dueAtMs, isNew = 0 WHERE id = :cardId")
    suspend fun reschedule(
        cardId: String,
        dueAtMs: Long,
    )

    @Query("DELETE FROM pending_reviews WHERE id IN (:ids)")
    suspend fun deleteReviews(ids: List<String>)

    @Query("DELETE FROM study_cards")
    suspend fun deleteAllCards()
}
