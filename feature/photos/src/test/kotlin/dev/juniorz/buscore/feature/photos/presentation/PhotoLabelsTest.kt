package dev.juniorz.buscore.feature.photos.presentation

import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.model.Photo
import dev.juniorz.buscore.core.model.PhotoAnalysisState
import dev.juniorz.buscore.feature.photos.R
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PhotoLabelsTest {
    private fun photo(state: PhotoAnalysisState) =
        Photo("p", "Foto", "content://x/1", emptyList(), null, 0, state, null, null, null, null, null)

    @Test
    fun `no pill until an analysis is requested, waiting reads as normal waiting`() {
        assertNull(analysisLabel(photo(PhotoAnalysisState.NONE)))
        assertEquals(Triple(R.string.photos_state_waiting, Tone.Warn, true), analysisLabel(photo(PhotoAnalysisState.WAITING)))
        assertEquals(Tone.Success, analysisLabel(photo(PhotoAnalysisState.DONE))!!.second)
        assertEquals(Tone.Danger, analysisLabel(photo(PhotoAnalysisState.FAILED))!!.second)
    }

    @Test
    fun `photo error codes get photo wording, others the shared copy`() {
        assertEquals(UiText.Res(R.string.photos_error_missing), photoErrorText("PHOTO_MISSING"))
        assertEquals(UiText.Res(R.string.photos_error_unsupported), photoErrorText("FILE_TOO_LARGE"))
        assertEquals(UiText.Res(R.string.photos_error_ai_unavailable), photoErrorText("AI_UNAVAILABLE"))
        assertEquals(
            dev.juniorz.buscore.core.designsystem
                .errorText("NETWORK"),
            photoErrorText("NETWORK"),
        )
    }

    @Test
    fun `provider label`() {
        assertEquals(R.string.photos_provider_claude, providerLabel("claude-cli"))
        assertEquals(R.string.photos_provider_openrouter, providerLabel("openrouter"))
    }
}
