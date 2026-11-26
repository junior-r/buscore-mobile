package dev.juniorz.buscore.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.app.locale.AppCompatLanguageRepository
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.LanguageRepository
import dev.juniorz.buscore.core.domain.SettingsRepository
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Top-level state: signed in or not, theme, and a pending "Share to BusCore" file. */
class MainViewModel(
    auth: AuthRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val auth: StateFlow<AuthState> = auth.state

    /** Appearance from "Cuenta"; null until DataStore answers, so the first frame never flips. */
    val themeMode: StateFlow<ThemeMode?> = settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, null)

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
