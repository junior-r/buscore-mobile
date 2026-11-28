package dev.juniorz.buscore.core.data.study

import dev.juniorz.buscore.core.data.recording.Uuid7
import dev.juniorz.buscore.core.database.PendingReviewEntity
import dev.juniorz.buscore.core.database.StudyCardEntity
import dev.juniorz.buscore.core.database.StudyDao
import dev.juniorz.buscore.core.domain.AskRepository
import dev.juniorz.buscore.core.domain.ReviewSyncScheduler
import dev.juniorz.buscore.core.domain.StudyRepository
import dev.juniorz.buscore.core.model.AnswerCitation
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.GroundedAnswer
import dev.juniorz.buscore.core.model.Rating
import dev.juniorz.buscore.core.model.StudyCard
import dev.juniorz.buscore.core.model.VoiceAnswer
import dev.juniorz.buscore.core.network.QaApi
import dev.juniorz.buscore.core.network.StudyApi
import dev.juniorz.buscore.core.network.generated.model.AskQuestion
import dev.juniorz.buscore.core.network.generated.model.QaResultOutput
import dev.juniorz.buscore.core.network.generated.model.QaResultOutputCitationsInner
import dev.juniorz.buscore.core.network.generated.model.SpeakRequest
import dev.juniorz.buscore.core.network.generated.model.SubmitReviews
import dev.juniorz.buscore.core.network.generated.model.SubmitReviewsReviewsInner
import dev.juniorz.buscore.core.network.generated.model.VoiceAnswerOutput
import dev.juniorz.buscore.core.network.generated.model.VoiceAnswerOutputCitationsInner
import dev.juniorz.buscore.core.network.problemCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant

/** Batch size of one review sync request (the backend accepts up to 500). */
private const val SYNC_BATCH = 200

/** Local stand-in for FSRS until the server answers: "Otra vez" returns in a minute, the rest tomorrow. */
internal fun localNextDue(
    rating: Rating,
    nowMs: Long,
): Long = if (rating == Rating.AGAIN) nowMs + 60_000 else nowMs + 86_400_000

class StudyRepositoryImpl(
    private val api: StudyApi,
    private val dao: StudyDao,
    private val sync: ReviewSyncScheduler,
    private val io: CoroutineDispatcher,
    private val now: () -> Long = System::currentTimeMillis,
) : StudyRepository {
    /** Re-reads every 30 s so cards rated "Otra vez" come back by themselves. */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun dueCards(): Flow<List<StudyCard>> =
        flow {
            while (true) {
                emit(now())
                kotlinx.coroutines.delay(30_000)
            }
        }.flatMapLatest { t -> dao.due(t) }
            .map { rows -> rows.map { it.toModel() } }

    override fun pendingReviews(): Flow<Int> = dao.pendingCount()

    override suspend fun refreshQueue(): Result<Unit> =
        call {
            val queue = api.queue()
            dao.replaceQueue(
                queue.items.mapIndexed { i, c ->
                    StudyCardEntity(
                        id = c.id,
                        conceptName = c.conceptName,
                        type = c.type.value,
                        front = c.front,
                        back = c.back,
                        sessionId = c.source.sessionId,
                        sessionTitle = c.source.sessionTitle,
                        quote = c.source.quote,
                        quoteStartMs = c.source.startMs?.toLong(),
                        isNew = c.state == null,
                        dueAtMs = c.state?.due?.let { Instant.parse(it).toEpochMilli() } ?: 0L,
                        position = i,
                    )
                },
            )
        }

    override suspend fun review(
        card: StudyCard,
        rating: Rating,
        durationMs: Long,
    ) {
        withContext(io) {
            val t = now()
            dao.recordReview(PendingReviewEntity(Uuid7.next(t), card.id, rating.value, t, durationMs), localNextDue(rating, t))
        }
        sync.schedule()
    }

    override suspend fun syncReviews(): Result<Unit> =
        call {
            while (true) {
                val batch = dao.pending(SYNC_BATCH)
                if (batch.isEmpty()) break
                api.reviews(
                    SubmitReviews(
                        device = SubmitReviews.Device.ANDROID,
                        reviews =
                            batch.map {
                                SubmitReviewsReviewsInner(
                                    id = it.id,
                                    cardId = it.cardId,
                                    rating = it.rating,
                                    reviewedAt = Instant.ofEpochMilli(it.reviewedAtMs).toString(),
                                    durationMs = it.durationMs.coerceAtMost(3_600_000).toInt(),
                                )
                            },
                    ),
                )
                // Accepted, duplicate (already stored) and rejected (card no longer studyable)
                // reviews are all final: none of them should be sent again.
                dao.deleteReviews(batch.map { it.id })
            }
            refreshQueue().getOrThrow()
        }

    private suspend fun call(block: suspend () -> Unit): Result<Unit> =
        withContext(io) {
            try {
                block()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e as? AppException ?: AppException(e.problemCode()))
            }
        }
}

class AskRepositoryImpl(
    private val api: QaApi,
    private val baseUrl: String,
    private val io: CoroutineDispatcher,
) : AskRepository {
    override suspend fun ask(question: String): Result<GroundedAnswer> =
        withContext(io) {
            try {
                Result.success(api.ask(AskQuestion(question = question.trim())).toModel())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }

    override suspend fun voiceAsk(
        clip: ByteArray,
        contentType: String,
    ): Result<VoiceAnswer> =
        withContext(io) {
            try {
                val out = api.voiceAsk(clip.toRequestBody(contentType.toMediaType()))
                Result.success(VoiceAnswer(out.transcript, out.toAnswer()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }

    override suspend fun speech(text: String): String? =
        withContext(io) {
            try {
                api
                    .speak(
                        SpeakRequest(text.take(AskRepository.MAX_SPEECH_CHARS)),
                    ).audioUrl
                    ?.let { "${baseUrl.trimEnd('/')}/${it.trimStart('/')}" }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
}

private fun StudyCardEntity.toModel() = StudyCard(id, conceptName, type, front, back, sessionId, sessionTitle, quote, quoteStartMs, isNew)

private fun QaResultOutputCitationsInner.toModel() =
    AnswerCitation(n, sessionId, sessionTitle, startMs?.toLong(), snippet.replace("", "").replace("", ""))

private fun VoiceAnswerOutputCitationsInner.toModel() =
    AnswerCitation(n, sessionId, sessionTitle, startMs?.toLong(), snippet.replace("\uE000", "").replace("\uE001", ""))

internal fun VoiceAnswerOutput.toAnswer() =
    GroundedAnswer(question, mode.value, answer, short, citations.map { it.toModel() }, excerpts.map { it.toModel() }, degradedReason)

internal fun QaResultOutput.toModel() =
    GroundedAnswer(question, mode.value, answer, short, citations.map { it.toModel() }, excerpts.map { it.toModel() }, degradedReason)
