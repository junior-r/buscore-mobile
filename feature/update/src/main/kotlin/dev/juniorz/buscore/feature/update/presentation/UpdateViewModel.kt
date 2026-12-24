package dev.juniorz.buscore.feature.update.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.domain.InstallUpdateUseCase
import dev.juniorz.buscore.core.domain.UpdateRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AppUpdate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UpdateUiState {
    data object Idle : UpdateUiState

    data class Available(
        val update: AppUpdate,
        val dismissed: Boolean = false,
    ) : UpdateUiState

    data class Downloading(
        val update: AppUpdate,
        val progress: Float,
    ) : UpdateUiState

    data class NeedsPermission(
        val update: AppUpdate,
    ) : UpdateUiState

    data class Failed(
        val update: AppUpdate,
        val code: String,
    ) : UpdateUiState
}

val UpdateUiState.update: AppUpdate?
    get() =
        when (this) {
            UpdateUiState.Idle -> null
            is UpdateUiState.Available -> update
            is UpdateUiState.Downloading -> update
            is UpdateUiState.NeedsPermission -> update
            is UpdateUiState.Failed -> update
        }

/** True when the app must not be used until updated (installed < minSupportedVersionCode). */
val UpdateUiState.blocking: Boolean get() = update?.mandatory == true

sealed interface UpdateIntent {
    data object Check : UpdateIntent

    data object Install : UpdateIntent

    data object Dismiss : UpdateIntent
}

/**
 * In-app update from the private portal (PROJECT_PROPOSAL §6.4). The UI sends [UpdateIntent.Check]
 * on every resume and periodically while the app is open.
 */
class UpdateViewModel(
    private val updates: UpdateRepository,
    private val installUpdate: InstallUpdateUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun onIntent(intent: UpdateIntent) {
        when (intent) {
            UpdateIntent.Check ->
                viewModelScope.launch {
                    updates.check().onSuccess { found -> _state.update { merge(it, found) } }
                }
            UpdateIntent.Dismiss ->
                _state.update { cur ->
                    val update = cur.update
                    if (update == null ||
                        update.mandatory ||
                        cur is UpdateUiState.Downloading
                    ) {
                        cur
                    } else {
                        UpdateUiState.Available(update, dismissed = true)
                    }
                }
            UpdateIntent.Install -> install()
        }
    }

    /**
     * Keeps a running download and a "later" for the same version; otherwise takes the fresh result,
     * whose short-lived download link replaces the old one.
     */
    private fun merge(
        cur: UpdateUiState,
        found: AppUpdate?,
    ): UpdateUiState =
        when {
            cur is UpdateUiState.Downloading -> cur
            found == null -> UpdateUiState.Idle
            cur.update?.versionCode != found.versionCode -> UpdateUiState.Available(found)
            cur is UpdateUiState.Available -> cur.copy(update = found)
            cur is UpdateUiState.NeedsPermission -> cur.copy(update = found)
            cur is UpdateUiState.Failed -> cur.copy(update = found)
            else -> UpdateUiState.Available(found)
        }

    private fun install() {
        val update = _state.value.update ?: return
        _state.value = UpdateUiState.Downloading(update, 0f)
        viewModelScope.launch {
            installUpdate(update) { p -> _state.value = UpdateUiState.Downloading(update, p) }
                .onSuccess { _state.value = UpdateUiState.Available(update) } // Android shows its installer now
                .onFailure {
                    val code = (it as? AppException)?.code ?: "INSTALL_FAILED"
                    _state.value =
                        if (code ==
                            "INSTALL_PERMISSION_REQUIRED"
                        ) {
                            UpdateUiState.NeedsPermission(update)
                        } else {
                            UpdateUiState.Failed(update, code)
                        }
                }
        }
    }
}
