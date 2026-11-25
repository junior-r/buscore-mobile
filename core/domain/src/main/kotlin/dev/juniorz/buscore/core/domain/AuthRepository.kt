package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.AuthState
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val state: StateFlow<AuthState>

    /** Restores the session from the encrypted refresh token, if any. */
    suspend fun restore()

    suspend fun signIn(
        email: String,
        password: String,
    ): Result<Unit>

    suspend fun signOut()
}
