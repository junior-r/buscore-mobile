package dev.juniorz.buscore.feature.record.presentation

import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.model.Recording
import dev.juniorz.buscore.core.model.UploadState
import dev.juniorz.buscore.feature.record.R
import org.junit.jupiter.api.Assertions.assertEquals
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
        assertEquals(UiText.Res(R.string.upload_progress, listOf(50)), uploadText(rec(UploadState.UPLOADING, sent = 500)))
        assertEquals(
            UiText.Res(R.string.upload_progress_offline, listOf(50)),
            uploadText(rec(UploadState.UPLOADING, sent = 500, error = "NETWORK")),
        )
        assertEquals(
            UiText.Res(R.string.upload_waiting_transcription),
            uploadText(rec(UploadState.SERVER_PROCESSING, server = "WAITING_TRANSCRIPTION_API")),
        )
        assertEquals(UiText.Res(R.string.upload_failed_duplicate), uploadText(rec(UploadState.FAILED, error = "DUPLICATE_CONTENT")))
        assertEquals(UiText.Res(R.string.upload_synced), uploadText(rec(UploadState.SYNCED)))
    }

    @Test
    fun `record errors use their own wording, then the shared one`() {
        assertEquals(UiText.Res(R.string.record_error_topic_required), recordErrorText("TOPIC_REQUIRED"))
        assertEquals(errorText("EMPTY_FILE"), recordErrorText("EMPTY_FILE"))
    }
}
