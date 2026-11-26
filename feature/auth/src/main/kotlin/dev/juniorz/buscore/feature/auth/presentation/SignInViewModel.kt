package dev.juniorz.buscore.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.SignInUseCase
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.feature.auth.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SignInUiState(
    val email: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val errorCode: String? = null,
)

sealed interface SignInIntent {
    data class EmailChanged(
        val value: String,
    ) : SignInIntent

    data class PasswordChanged(
        val value: String,
    ) : SignInIntent

    data object Submit : SignInIntent
}

/** On success the app switches to the signed-in graph (it observes AuthRepository.state). */
class SignInViewModel(
    private val signIn: SignInUseCase,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(SignInUiState())
    val state: StateFlow<SignInUiState> = _state.asStateFlow()

    fun onIntent(intent: SignInIntent) {
        when (intent) {
            is SignInIntent.EmailChanged -> _state.update { it.copy(email = intent.value, errorCode = null) }
            is SignInIntent.PasswordChanged -> _state.update { it.copy(password = intent.value, errorCode = null) }
            SignInIntent.Submit -> submit()
        }
    }

    private fun submit() {
        val current = _state.value
        if (current.loading) return
        _state.update { it.copy(loading = true, errorCode = null) }
        viewModelScope.launch {
            val result = signIn(current.email, current.password)
            _state.update {
                it.copy(
                    loading = false,
                    errorCode =
                        result.exceptionOrNull()?.let { e ->
                            (e as? AppException)?.code ?: "UNKNOWN"
                        },
                    password = if (result.isSuccess) "" else it.password,
                )
            }
            _state.value.errorCode?.let { messages.error(signInErrorText(it)) }
        }
    }
}

/** Sign-in wording for its own codes; the rest (RATE_LIMITED, NETWORK…) use the shared copy. */
internal fun signInErrorText(code: String): UiText =
    when (code) {
        "INVALID_CREDENTIALS" -> UiText.Res(R.string.sign_in_error_credentials)
        "ACCOUNT_DISABLED" -> UiText.Res(R.string.sign_in_error_disabled)
        "INVALID_INPUT" -> UiText.Res(R.string.sign_in_error_input)
        else -> errorText(code)
    }
