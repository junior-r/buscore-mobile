package dev.juniorz.buscore.core.model

data class UserProfile(
    val id: String,
    val email: String,
    val displayName: String,
    val roles: List<String>,
    val permissions: List<String>,
) {
    val canUpload: Boolean get() = "audio:upload" in permissions
}

sealed interface AuthState {
    data object Loading : AuthState

    data object SignedOut : AuthState

    data class SignedIn(
        val user: UserProfile,
    ) : AuthState
}

/** Expected failures the UI explains (server `code` from problem+json, or connectivity). */
class AppException(
    val code: String,
    message: String = code,
) : Exception(message)
