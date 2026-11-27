package dev.juniorz.buscore.feature.photos.presentation

import androidx.annotation.StringRes
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.model.Photo
import dev.juniorz.buscore.core.model.PhotoAnalysisState
import dev.juniorz.buscore.feature.photos.R

/** Pill for the analysis state; null when nothing was requested. Waiting is normal, not an error. */
fun analysisLabel(photo: Photo): Triple<Int, Tone, Boolean>? =
    when (photo.analysisState) {
        PhotoAnalysisState.NONE -> null
        PhotoAnalysisState.QUEUED -> Triple(R.string.photos_state_queued, Tone.Info, true)
        PhotoAnalysisState.RUNNING -> Triple(R.string.photos_state_running, Tone.Info, true)
        PhotoAnalysisState.WAITING -> Triple(R.string.photos_state_waiting, Tone.Warn, true)
        PhotoAnalysisState.DONE -> Triple(R.string.photos_state_done, Tone.Success, false)
        PhotoAnalysisState.FAILED -> Triple(R.string.photos_state_failed, Tone.Danger, false)
    }

@StringRes
fun providerLabel(provider: String?): Int =
    if (provider ==
        "claude-cli"
    ) {
        R.string.photos_provider_claude
    } else {
        R.string.photos_provider_openrouter
    }
