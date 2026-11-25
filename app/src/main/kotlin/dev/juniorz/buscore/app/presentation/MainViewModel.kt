package dev.juniorz.buscore.app.presentation

import androidx.lifecycle.ViewModel
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.model.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Top-level state: signed in or not, and a pending "Share to BusCore" file. */
class MainViewModel(
    auth: AuthRepository,
) : ViewModel() {
    val auth: StateFlow<AuthState> = auth.state

    private val _sharedUri = MutableStateFlow<String?>(null)
    val sharedUri: StateFlow<String?> = _sharedUri.asStateFlow()

    fun onShared(uri: String?) {
        if (uri != null) _sharedUri.value = uri
    }

    fun consumeShared() {
        _sharedUri.value = null
    }
}

val appModule = module { viewModelOf(::MainViewModel) }
