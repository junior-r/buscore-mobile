package dev.juniorz.buscore.core.data.auth

import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.UserProfile
import dev.juniorz.buscore.core.network.AuthApi
import dev.juniorz.buscore.core.security.TokenStore
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.IOException

class AuthRepositoryImplTest {
    private val profile = UserProfile("u1", "ana@example.test", "Ana", listOf("STUDENT"), listOf("content:read"))

    private class MemoryProfiles(
        var value: UserProfile?,
    ) : ProfileCache {
        override suspend fun save(profile: UserProfile) {
            value = profile
        }

        override suspend fun load() = value

        override suspend fun clear() {
            value = null
        }
    }

    private fun repo(
        api: AuthApi,
        tokens: TokenStore,
        profiles: ProfileCache,
    ) = AuthRepositoryImpl(api, { api }, tokens, profiles, UnconfinedTestDispatcher(), "test", onSignedOut = {})

    @Test
    fun `offline start with a refresh token opens with the cached profile (offline-first)`() =
        runTest {
            val api = mockk<AuthApi> { coEvery { refresh(any()) } throws IOException("offline") }
            val tokens = mockk<TokenStore>(relaxed = true) { coEvery { refreshToken() } returns "r1" }
            val r = repo(api, tokens, MemoryProfiles(profile))
            r.restore()
            assertEquals(AuthState.SignedIn(profile), r.state.value)
        }

    @Test
    fun `a revoked refresh token signs out and forgets the profile`() =
        runTest {
            val api =
                mockk<AuthApi> {
                    coEvery { refresh(any()) } throws
                        retrofit2.HttpException(
                            retrofit2.Response.error<Any>(
                                401,
                                okhttp3.ResponseBody.Companion.run {
                                    "{\"code\":\"REFRESH_TOKEN_REUSED\"}".toByteArray().let { okhttp3.ResponseBody.create(null, it) }
                                },
                            ),
                        )
                }
            val tokens = mockk<TokenStore>(relaxed = true) { coEvery { refreshToken() } returns "r1" }
            val profiles = MemoryProfiles(profile)
            val r = repo(api, tokens, profiles)
            r.restore()
            assertEquals(AuthState.SignedOut, r.state.value)
            assertNull(profiles.value)
        }
}
