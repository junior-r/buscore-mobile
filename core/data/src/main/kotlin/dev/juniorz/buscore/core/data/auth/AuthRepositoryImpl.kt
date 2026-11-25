package dev.juniorz.buscore.core.data.auth

import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.UserProfile
import dev.juniorz.buscore.core.network.AuthApi
import dev.juniorz.buscore.core.network.generated.model.CurrentUserOutput
import dev.juniorz.buscore.core.network.generated.model.RefreshRequest
import dev.juniorz.buscore.core.network.generated.model.SignInRequest
import dev.juniorz.buscore.core.network.problemCode
import dev.juniorz.buscore.core.security.TokenStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Mobile session: `client = mobile` tokens; access JWT in memory, refresh token encrypted at rest.
 * [onSignedOut] wipes cached content (another person may sign in on this device).
 */
class AuthRepositoryImpl(
    private val api: AuthApi,
    private val meApi: () -> AuthApi,
    private val tokens: TokenStore,
    private val profiles: ProfileCache,
    private val io: CoroutineDispatcher,
    private val deviceLabel: String,
    private val onSignedOut: suspend () -> Unit,
) : AuthRepository {
    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    override val state: StateFlow<AuthState> = _state.asStateFlow()

    override suspend fun restore() =
        withContext(io) {
            val refresh = tokens.refreshToken()
            if (refresh == null) {
                _state.value = AuthState.SignedOut
                return@withContext
            }
            try {
                val session = api.refresh(RefreshRequest(refreshToken = refresh))
                store(session.accessToken, session.refreshToken)
                signedIn(meApi().me().toProfile())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Offline: open with the cached profile (offline-first); the first online call
                // refreshes the token. Revoked/expired: wipe everything.
                val cached = if (e.problemCode() == "NETWORK") profiles.load() else null
                if (cached != null) _state.value = AuthState.SignedIn(cached) else expire()
            }
        }

    override suspend fun signIn(
        email: String,
        password: String,
    ): Result<Unit> =
        withContext(io) {
            try {
                val session =
                    api.signIn(
                        SignInRequest(email = email, password = password, client = SignInRequest.Client.MOBILE, deviceLabel = deviceLabel),
                    )
                store(session.accessToken, session.refreshToken)
                signedIn(meApi().me().toProfile())
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }

    override suspend fun signOut() =
        withContext(io) {
            tokens.refreshToken()?.let { runCatching { api.signOut(RefreshRequest(refreshToken = it)) } }
            expire()
        }

    /** Called by the network layer when a refresh fails (expired, revoked, reused). */
    suspend fun expire() {
        tokens.clear()
        profiles.clear()
        onSignedOut()
        _state.value = AuthState.SignedOut
    }

    private suspend fun signedIn(profile: UserProfile) {
        profiles.save(profile)
        _state.value = AuthState.SignedIn(profile)
    }

    private suspend fun store(
        access: String?,
        refresh: String?,
    ) {
        if (access == null || refresh == null) throw AppException("SESSION_INVALID")
        tokens.accessToken = access
        tokens.saveRefreshToken(refresh)
    }
}

internal fun CurrentUserOutput.toProfile() =
    UserProfile(
        id = id,
        email = email,
        displayName = displayName,
        roles = roles.map { it.value },
        permissions = permissions.map { it.value },
    )
