package dev.juniorz.buscore.core.data.study

import dev.juniorz.buscore.core.database.PendingReviewEntity
import dev.juniorz.buscore.core.database.StudyCardEntity
import dev.juniorz.buscore.core.database.StudyDao
import dev.juniorz.buscore.core.domain.ReviewSyncScheduler
import dev.juniorz.buscore.core.model.Rating
import dev.juniorz.buscore.core.model.StudyCard
import dev.juniorz.buscore.core.network.StudyApi
import dev.juniorz.buscore.core.network.generated.model.ReviewResultOutput
import dev.juniorz.buscore.core.network.generated.model.StudyQueueOutput
import dev.juniorz.buscore.core.network.generated.model.SubmitReviews
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class StudyRepositoryImplTest {
    private val card = StudyCard("k1", "VRM", "QA", "f", "b", "s1", "Clase", null, null, isNew = true)

    @Test
    fun `a review is stored offline with a UUIDv7 and a local next due, then a sync is scheduled`() =
        runTest {
            val dao = mockk<StudyDao>(relaxed = true)
            val review = slot<PendingReviewEntity>()
            val due = slot<Long>()
            coEvery { dao.recordReview(capture(review), capture(due)) } returns Unit
            val sync = mockk<ReviewSyncScheduler>(relaxed = true)
            StudyRepositoryImpl(mockk(), dao, sync, UnconfinedTestDispatcher()) { 1_000_000L }.review(card, Rating.AGAIN, 4_000)
            assertEquals(Regex("^[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$").matches(review.captured.id), true)
            assertEquals(1, review.captured.rating)
            assertEquals(1_060_000L, due.captured)
            verify { sync.schedule() }
        }

    @Test
    fun `sync sends pending reviews in one batch, deletes them, and refreshes the queue`() =
        runTest {
            val pending = listOf(PendingReviewEntity("r1", "k1", 3, 0L, 2_000L))
            val dao =
                mockk<StudyDao>(relaxed = true) {
                    coEvery { pending(any()) } returnsMany listOf(pending, emptyList())
                }
            val sent = slot<SubmitReviews>()
            val queue =
                Json.decodeFromString<StudyQueueOutput>(
                    """{"now":"2026-11-24T10:00:00.000Z","dueCount":0,"newCount":1,"reviewedToday":1,"items":[{"id":"k2","conceptId":"c","conceptName":"VCORE","type":"DEFINITION","front":"¿Qué es?","back":"Rail","source":{"sessionId":"s1","sessionTitle":"Clase","quote":null,"startMs":null},"state":null}]}""",
                )
            val api =
                mockk<StudyApi> {
                    coEvery { reviews(capture(sent)) } returns ReviewResultOutput(1, 0, emptyList(), emptyList())
                    coEvery { queue(any(), any()) } returns queue
                }
            val cards = slot<List<StudyCardEntity>>()
            coEvery { dao.replaceQueue(capture(cards)) } returns Unit
            assertTrue(StudyRepositoryImpl(api, dao, mockk(relaxed = true), UnconfinedTestDispatcher()).syncReviews().isSuccess)
            assertEquals(SubmitReviews.Device.ANDROID, sent.captured.device)
            assertEquals(
                "1970-01-01T00:00:00Z",
                sent.captured.reviews
                    .single()
                    .reviewedAt,
            )
            coVerify { dao.deleteReviews(listOf("r1")) }
            assertEquals(listOf("k2"), cards.captured.map { it.id })
            assertTrue(cards.captured.single().isNew)
        }

    @Test
    fun `offline sync keeps the pending reviews`() =
        runTest {
            val dao =
                mockk<StudyDao>(relaxed = true) {
                    coEvery { pending(any()) } returns
                        listOf(PendingReviewEntity("r1", "k1", 3, 0L, 0L))
                }
            val api = mockk<StudyApi> { coEvery { reviews(any()) } throws IOException("offline") }
            val r = StudyRepositoryImpl(api, dao, mockk(relaxed = true), UnconfinedTestDispatcher()).syncReviews()
            assertTrue(r.isFailure)
            coVerify(exactly = 0) { dao.deleteReviews(any()) }
        }
}
