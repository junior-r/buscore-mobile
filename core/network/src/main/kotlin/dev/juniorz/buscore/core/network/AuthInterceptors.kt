package dev.juniorz.buscore.core.network

import dev.juniorz.buscore.core.network.generated.model.RefreshRequest
import dev.juniorz.buscore.core.security.TokenStore
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

private fun Request.isAuthCall() = url.encodedPath.startsWith("/api/v1/auth/")

/** Adds `Authorization: Bearer <access>` to every BusCore call except auth endpoints. */
class BearerInterceptor(
    private val tokens: TokenStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val access = tokens.accessToken
        if (access == null || request.isAuthCall() || request.header("Authorization") != null) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header("Authorization", "Bearer $access").build())
    }
}

/** Emitted when the session cannot be renewed (expired, revoked or reused): the app signs out. */
fun interface SessionExpiredListener {
    fun onSessionExpired()
}

/**
 * On 401, rotates the refresh token once and retries. Refreshes are serialized: two parallel
 * refreshes with the same token count as reuse on the server and revoke the whole session.
 */
class TokenAuthenticator(
    private val tokens: TokenStore,
    private val authApi: () -> AuthApi,
    private val onExpired: SessionExpiredListener,
) : Authenticator {
    private val lock = Any()

    override fun authenticate(
        route: Route?,
        response: Response,
    ): Request? {
        val request = response.request
        if (request.isAuthCall() || response.priorResponse != null) return null
        val used = request.header("Authorization")?.removePrefix("Bearer ")
        synchronized(lock) {
            val current = tokens.accessToken
            // Another request already refreshed while we waited: just retry with the new token.
            if (current != null && current != used) return request.withBearer(current)
            val refresh = tokens.refreshTokenBlocking() ?: return expire()
            val session =
                runCatching { runBlocking { authApi().refresh(RefreshRequest(refreshToken = refresh)) } }.getOrNull()
                    ?: return expire()
            val access = session.accessToken ?: return expire()
            session.refreshToken?.let(tokens::saveRefreshTokenBlocking)
            tokens.accessToken = access
            return request.withBearer(access)
        }
    }

    private fun expire(): Request? {
        tokens.accessToken = null
        onExpired.onSessionExpired()
        return null
    }

    private fun Request.withBearer(token: String) = newBuilder().header("Authorization", "Bearer $token").build()
}
