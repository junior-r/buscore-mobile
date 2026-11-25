package dev.juniorz.buscore.core.security

/**
 * Session tokens. The access JWT lives only in memory; the refresh token is persisted encrypted
 * (mobile CLAUDE.md §7). Never log either.
 */
interface TokenStore {
    /** In memory only (implementations keep it @Volatile). */
    var accessToken: String?

    suspend fun refreshToken(): String?

    /** Blocking variant for OkHttp's Authenticator thread. */
    fun refreshTokenBlocking(): String?

    suspend fun saveRefreshToken(token: String)

    fun saveRefreshTokenBlocking(token: String)

    suspend fun clear()
}
