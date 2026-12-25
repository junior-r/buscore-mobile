package dev.juniorz.buscore.feature.home.presentation

import dev.juniorz.buscore.core.model.AppLanguage
import dev.juniorz.buscore.core.model.ThemeMode

sealed interface HomeUiState {
    data object Checking : HomeUiState

    data class Online(
        val version: String,
    ) : HomeUiState

    data object Offline : HomeUiState
}

sealed interface HomeIntent {
    data object Refresh : HomeIntent

    data object SignOut : HomeIntent

    data class SetTheme(
        val mode: ThemeMode,
    ) : HomeIntent

    /** Sent only after the system prompt succeeded (turning on) or at once (turning off). */
    data class SetBiometricLock(
        val enabled: Boolean,
    ) : HomeIntent

    data class SetLanguage(
        val language: AppLanguage,
    ) : HomeIntent
}
