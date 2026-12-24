package dev.juniorz.buscore.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.CheckBackendHealthUseCase
import dev.juniorz.buscore.core.domain.LanguageRepository
import dev.juniorz.buscore.core.domain.SettingsRepository
import dev.juniorz.buscore.core.domain.SignOutUseCase
import dev.juniorz.buscore.core.model.AppLanguage
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.ThemeMode
import dev.juniorz.buscore.core.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** "Cuenta" tab: backend status, who is signed in, appearance, biometric lock, language, sign out. */
class HomeViewModel(
    private val checkBackendHealth: CheckBackendHealthUseCase,
    private val signOut: SignOutUseCase,
    auth: AuthRepository,
    private val settings: SettingsRepository,
    private val languages: LanguageRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Checking)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    val user: StateFlow<UserProfile?> =
        auth.state.map { (it as? AuthState.SignedIn)?.user }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val themeMode: StateFlow<ThemeMode> =
        settings.themeMode.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ThemeMode.SYSTEM,
        )

    val biometricLock: StateFlow<Boolean> =
        settings.biometricLock.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _language = MutableStateFlow(languages.current())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    init {
        onIntent(HomeIntent.Refresh)
    }

    fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.Refresh -> refresh()
            HomeIntent.SignOut -> viewModelScope.launch { signOut() }
            is HomeIntent.SetTheme -> viewModelScope.launch { settings.setThemeMode(intent.mode) }
            is HomeIntent.SetBiometricLock -> viewModelScope.launch { settings.setBiometricLock(intent.enabled) }
            is HomeIntent.SetLanguage -> {
                _language.value = intent.language
                languages.set(intent.language)
            }
        }
    }

    private fun refresh() {
        _state.value = HomeUiState.Checking
        viewModelScope.launch {
            _state.value =
                checkBackendHealth().fold(
                    onSuccess = { if (it.isUp) HomeUiState.Online(it.version) else HomeUiState.Offline },
                    onFailure = { HomeUiState.Offline },
                )
        }
    }
}
