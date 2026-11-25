package dev.juniorz.buscore.feature.home.presentation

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
}
