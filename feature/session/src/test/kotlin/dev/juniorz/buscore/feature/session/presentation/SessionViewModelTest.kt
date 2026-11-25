package dev.juniorz.buscore.feature.session.presentation

import dev.juniorz.buscore.core.model.TranscriptSegment
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SessionViewModelTest {
    private val segments = (0 until 3).map { TranscriptSegment(it, it * 5_000L, it * 5_000L + 4_000L, null, "s$it") }

    @Test
    fun `active segment follows playback, gaps keep the previous one`() {
        assertEquals(-1, activeSegment(emptyList(), 0))
        assertEquals(0, activeSegment(segments, 0))
        assertEquals(0, activeSegment(segments, 4_500))
        assertEquals(1, activeSegment(segments, 5_000))
        assertEquals(2, activeSegment(segments, 60_000))
    }

    @Test
    fun `clock format`() {
        assertEquals("1:15", formatClock(75_500))
        assertEquals("1:02:05", formatClock(3_725_000))
    }
}
