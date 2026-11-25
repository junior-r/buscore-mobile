package dev.juniorz.buscore.feature.record.presentation

import dev.juniorz.buscore.core.model.Recording
import dev.juniorz.buscore.core.model.UploadState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecordViewModelTest {
    private fun rec(
        state: UploadState,
        sent: Long = 0,
        error: String? = null,
        server: String? = null,
    ) = Recording("id", "Clase", "t", "/f", 1_000, null, 0, state, sent, error, null, server, null)

    @Test
    fun `labels follow the upload state machine`() {
        assertEquals("Subiendo 50%", uploadLabel(rec(UploadState.UPLOADING, sent = 500)))
        assertTrue(uploadLabel(rec(UploadState.UPLOADING, sent = 500, error = "NETWORK")).contains("se reanudará"))
        assertTrue(uploadLabel(rec(UploadState.SERVER_PROCESSING, server = "WAITING_TRANSCRIPTION_API")).contains("se reanuda solo"))
        assertEquals("Este audio ya estaba subido", uploadLabel(rec(UploadState.FAILED, error = "DUPLICATE_CONTENT")))
        assertEquals("Transcripción lista", uploadLabel(rec(UploadState.SYNCED)))
    }
}
