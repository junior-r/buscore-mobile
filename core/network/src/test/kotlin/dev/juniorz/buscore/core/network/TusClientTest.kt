package dev.juniorz.buscore.core.network

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.Base64

class TusClientTest {
    private val server = MockWebServer()
    private lateinit var tus: TusClient

    @BeforeEach
    fun setUp() {
        server.start()
        tus = TusClient(OkHttpClient(), server.url("/files/").toString())
    }

    @AfterEach
    fun tearDown() = server.close()

    @Test
    fun `create sends length and base64 metadata, returns the absolute Location`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(201)
                .addHeader("Location", "/files/0193c0de-0000-7000-8000-000000000001")
                .build(),
        )
        val url = tus.create(1234, mapOf("topicId" to "t-1", "title" to "Clase VRM"))
        assertEquals(server.url("/files/0193c0de-0000-7000-8000-000000000001").toString(), url)
        val req = server.takeRequest()
        assertEquals("1234", req.headers["Upload-Length"])
        assertEquals("1.0.0", req.headers["Tus-Resumable"])
        assertTrue(req.headers["Upload-Metadata"]!!.contains("title ${Base64.getEncoder().encodeToString("Clase VRM".toByteArray())}"))
    }

    @Test
    fun `409 UPLOAD_EXISTS points at the upload to resume, 403 is permanent`() {
        server.enqueue(
            MockResponse
                .Builder()
                .code(409)
                .body("""{"code":"UPLOAD_EXISTS","audioJobId":"j1","uploadUrl":"/files/j1"}""")
                .build(),
        )
        val exists = assertThrows<TusException> { tus.create(1, emptyMap()) }
        assertEquals("UPLOAD_EXISTS", exists.code)
        assertFalse(exists.permanent)
        assertEquals(server.url("/files/j1").toString(), exists.uploadUrl)

        server.enqueue(
            MockResponse
                .Builder()
                .code(403)
                .body("""{"code":"FORBIDDEN"}""")
                .build(),
        )
        assertTrue(assertThrows<TusException> { tus.create(1, emptyMap()) }.permanent)
    }

    @Test
    fun `patch returns the new offset, a stale offset asks the server, 404 means gone`() {
        val url = server.url("/files/x").toString()
        server.enqueue(
            MockResponse
                .Builder()
                .code(204)
                .addHeader("Upload-Offset", "3")
                .build(),
        )
        assertEquals(3, tus.patch(url, 0, byteArrayOf(1, 2, 3)))

        server.enqueue(MockResponse.Builder().code(409).build())
        server.enqueue(
            MockResponse
                .Builder()
                .code(200)
                .addHeader("Upload-Offset", "8")
                .build(),
        )
        assertEquals(8, tus.patch(url, 3, byteArrayOf(4)))

        server.enqueue(MockResponse.Builder().code(404).build())
        assertThrows<TusUploadGone> { tus.offset(url) }
    }
}
