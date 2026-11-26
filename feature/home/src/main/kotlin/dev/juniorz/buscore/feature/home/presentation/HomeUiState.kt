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

    data class SetLanguage(
        val language: AppLanguage,
    ) : HomeIntent
}
