package dev.juniorz.buscore.core.model

data class UserProfile(
    val id: String,
    val email: String,
    val displayName: String,
    val roles: List<String>,
    val permissions: List<String>,
) {
    val canUpload: Boolean get() = "audio:upload" in permissions

    /** May create subcategories and topics (the backend still checks the grant's scope). */
    val canWriteContent: Boolean get() = "content:write" in permissions

    /** May ask the AI for diagrams and visual suggestions (owner/admin, same rule as the web app). */
    val canRequestVisuals: Boolean get() = "system:read" in permissions

    /** Top-level categories: OWNER and ADMIN only (backend ROOT_CATEGORY_FORBIDDEN). */
    val canCreateRootCategory: Boolean get() = canWriteContent && roles.any { it == "OWNER" || it == "ADMIN" }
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
