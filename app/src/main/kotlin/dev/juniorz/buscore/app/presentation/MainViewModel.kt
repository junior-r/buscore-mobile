package dev.juniorz.buscore.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.app.locale.AppCompatLanguageRepository
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.domain.AppLock
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.LanguageRepository
import dev.juniorz.buscore.core.domain.SettingsRepository
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Top-level state: signed in or not, theme, first-run permissions, and a pending "Share to BusCore" file. */
class MainViewModel(
    private val authRepository: AuthRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    val auth: StateFlow<AuthState> = authRepository.state

    /** Appearance from "Cuenta"; null until DataStore answers, so the first frame never flips. */
    val themeMode: StateFlow<ThemeMode?> = settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** First-run permissions screen answered; null until DataStore answers. */
    val permissionsIntroDone: StateFlow<Boolean?> =
        settings.permissionsIntroDone.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun onPermissionsIntroDone() {
        viewModelScope.launch { settings.setPermissionsIntroDone() }
    }

    private val lock = AppLock()
    private val _locked = MutableStateFlow<Boolean?>(null)

    /**
     * Biometric lock ("Cuenta"): true while the signed-in app must stay behind the unlock screen;
     * null until DataStore answers. Rules in [AppLock].
     */
    val locked: StateFlow<Boolean?> = _locked.asStateFlow()

    init {
        viewModelScope.launch {
            lock.start(settings.biometricLock.first())
            _locked.value = lock.locked
            settings.biometricLock.collect { enabled ->
                lock.setEnabled(enabled)
                _locked.value = lock.locked
            }
        }
        // A password sign-in in this run already proved who it is: no second check.
        viewModelScope.launch {
            var signedOut = false
            authRepository.state.collect { state ->
                if (state == AuthState.SignedOut) {
                    signedOut = true
                } else if (state is AuthState.SignedIn && signedOut) {
                    signedOut = false
                    onUnlocked()
                }
            }
        }
    }

    fun onUnlocked() {
        lock.unlock()
        _locked.value = false
    }

    /** [now] from a monotonic clock (`SystemClock.elapsedRealtime()`). */
    fun onBackground(now: Long) = lock.onBackground(now)

    fun onForeground(now: Long) {
        lock.onForeground(now)
        if (_locked.value != null) _locked.value = lock.locked
    }

    private val _sharedUri = MutableStateFlow<String?>(null)
    val sharedUri: StateFlow<String?> = _sharedUri.asStateFlow()

    fun onShared(uri: String?) {
        if (uri != null) _sharedUri.value = uri
    }

    fun consumeShared() {
        _sharedUri.value = null
    }
}

val appModule =
    module {
        viewModelOf(::MainViewModel)
        single { UserMessages() }
        single<LanguageRepository> { AppCompatLanguageRepository() }
    }
