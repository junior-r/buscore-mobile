package dev.juniorz.buscore.core.network

import dev.juniorz.buscore.core.security.TokenStore
import kotlinx.serialization.json.Json
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class TokenAuthenticatorTest {
    private val server = MockWebServer()
    private val refreshes = AtomicInteger()
    private val expired = AtomicBoolean(false)
    private val tokens =
        object : TokenStore {
            @Volatile override var accessToken: String? = "old"

            @Volatile var refresh: String? = "r1"

            override suspend fun refreshToken() = refresh

            override fun refreshTokenBlocking() = refresh

            override suspend fun saveRefreshToken(token: String) {
                refresh = token
            }

            override fun saveRefreshTokenBlocking(token: String) {
                refresh = token
            }

            override suspend fun clear() {
                accessToken = null
                refresh = null
            }
        }

    private fun client(refreshOk: Boolean = true): OkHttpClient {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse =
                    when {
                        request.url.encodedPath == "/api/v1/auth/refresh" -> {
                            refreshes.incrementAndGet()
                            Thread.sleep(200) // make concurrent refreshes overlap if they were allowed
                            if (refreshOk) {
                                MockResponse
                                    .Builder()
                                    .code(
                                        200,
                                    ).body(
                                        """{"accessTokenExpiresAt":"2026-11-23T00:00:00.000Z","refreshTokenExpiresAt":"2026-12-23T00:00:00.000Z","accessToken":"new","refreshToken":"r2"}""",
                                    ).build()
                            } else {
                                MockResponse
                                    .Builder()
                                    .code(401)
                                    .body("""{"code":"REFRESH_TOKEN_REUSED"}""")
                                    .build()
                            }
                        }
                        request.headers["Authorization"] == "Bearer new" ->
                            MockResponse
                                .Builder()
                                .code(200)
                                .body("ok")
                                .build()
                        else ->
                            MockResponse
                                .Builder()
                                .code(401)
                                .body("""{"code":"SESSION_INVALID"}""")
                                .build()
                    }
            }
        val plain = OkHttpClient()
        val authApi =
            Retrofit
                .Builder()
                .baseUrl(server.url("/"))
                .client(plain)
                .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(AuthApi::class.java)
        return plain
            .newBuilder()
            .addInterceptor(BearerInterceptor(tokens))
            .authenticator(TokenAuthenticator(tokens, { authApi }) { expired.set(true) })
            .build()
    }

    @BeforeEach
    fun setUp() = server.start()

    @AfterEach
    fun tearDown() = server.close()

    @Test
    fun `parallel 401s refresh once (rotation reuse would revoke the session) and all retry`() {
        val http = client()
        val pool = Executors.newFixedThreadPool(4)
        val results =
            (1..4).map {
                pool.submit<Int> { http.newCall(Request.Builder().url(server.url("/api/v1/me")).build()).execute().use { it.code } }
            }
        val codes = results.map { it.get(10, TimeUnit.SECONDS) }
        pool.shutdown()
        assertEquals(listOf(200, 200, 200, 200), codes)
        assertEquals(1, refreshes.get())
        assertEquals("new", tokens.accessToken)
        assertEquals("r2", tokens.refresh)
    }

    @Test
    fun `a failed refresh signs out instead of looping`() {
        val code = client(refreshOk = false).newCall(Request.Builder().url(server.url("/api/v1/me")).build()).execute().use { it.code }
        assertEquals(401, code)
        assertTrue(expired.get())
        assertEquals(null, tokens.accessToken)
    }
}
