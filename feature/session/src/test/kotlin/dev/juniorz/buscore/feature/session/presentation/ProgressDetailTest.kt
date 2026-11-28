package dev.juniorz.buscore.feature.session.presentation

import dev.juniorz.buscore.core.model.JobProgress
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ProgressDetailTest {
    private fun job(
        state: String,
        progress: Double? = null,
        ahead: Int? = null,
        remote: String? = null,
    ) = JobProgress(state, progress, ahead, remote)

    @Test
    fun `percent rounds like the web app and hides when settled`() {
        assertEquals(48, progressPercent(job("TRANSCRIBING_REMOTE", 0.4751)))
        assertEquals(100, progressPercent(job("INDEXING", 7.0)))
        assertNull(progressPercent(job("COMPLETED", 1.0)))
        assertNull(progressPercent(job("FAILED_PERMANENT")))
    }

    @Test
    fun `place in line first, then the GPU queue, then the step`() {
        assertEquals(ProgressDetail.Ahead(2), progressDetail(job("READY_FOR_TRANSCRIPTION", ahead = 2)))
        assertEquals(ProgressDetail.NextInLine, progressDetail(job("READY_FOR_TRANSCRIPTION", ahead = 0)))
        assertEquals(ProgressDetail.Step("PREPARING"), progressDetail(job("PREPARING", ahead = 0)))
        assertEquals(ProgressDetail.GpuQueued, progressDetail(job("TRANSCRIBING_REMOTE", remote = "QUEUED")))
        assertEquals(ProgressDetail.Step("ENRICHING"), progressDetail(job("ENRICHING")))
    }
}
