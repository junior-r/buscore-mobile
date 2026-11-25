package dev.juniorz.buscore.core.upload

import dev.juniorz.buscore.core.database.LocalRecordingEntity
import dev.juniorz.buscore.core.database.RecordingDao
import dev.juniorz.buscore.core.database.RecordingWithTask
import dev.juniorz.buscore.core.database.UploadTaskEntity
import dev.juniorz.buscore.core.model.UploadState
import dev.juniorz.buscore.core.network.TusClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File

/** In-memory RecordingDao (same semantics as the Room queries). */
private class FakeDao : RecordingDao {
    val recordings = mutableMapOf<String, LocalRecordingEntity>()
    val tasks = mutableMapOf<String, UploadTaskEntity>()
    val stateLog = mutableListOf<String>()

    private fun join(id: String): RecordingWithTask? {
        val r = recordings[id] ?: return null
        val t = tasks[id] ?: return null
        return RecordingWithTask(
            r.clientUploadId,
            r.topicId,
            r.title,
            r.filePath,
            r.sizeBytes,
            r.durationMs,
            r.mimeType,
            r.createdAtMs,
            r.source,
            t.state,
            t.tusUploadUrl,
            t.offset,
            t.attempt,
            t.lastError,
            t.sha256,
            t.serverAudioJobId,
            t.serverState,
            t.sessionId,
        )
    }

    private fun edit(
        id: String,
        f: (UploadTaskEntity) -> UploadTaskEntity,
    ) {
        tasks[id] = f(tasks.getValue(id)).also { if (it.state != tasks.getValue(id).state) stateLog += it.state }
    }

    override fun all(): Flow<List<RecordingWithTask>> = flowOf(recordings.keys.mapNotNull(::join))

    override suspend fun find(id: String) = join(id)

    override suspend fun inState(state: String) = recordings.keys.mapNotNull(::join).filter { it.state == state }

    override suspend fun insertRecording(recording: LocalRecordingEntity) {
        recordings[recording.clientUploadId] = recording
    }

    override suspend fun insertTask(task: UploadTaskEntity) {
        tasks[task.clientUploadId] = task
    }

    override suspend fun setState(
        id: String,
        state: String,
        lastError: String?,
    ) = edit(id) { it.copy(state = state, lastError = lastError) }

    override suspend fun setSha256(
        id: String,
        sha256: String,
    ) = edit(id) { it.copy(sha256 = sha256) }

    override suspend fun setUploadUrl(
        id: String,
        url: String,
    ) = edit(id) { it.copy(tusUploadUrl = url, offset = 0, state = "UPLOADING") }

    override suspend fun resetUpload(id: String) =
        edit(id) {
            it.copy(
                tusUploadUrl = null,
                offset = 0,
                state = "CREATING",
                attempt =
                    it.attempt + 1,
            )
        }

    override suspend fun setOffset(
        id: String,
        offset: Long,
    ) = edit(id) { it.copy(offset = offset) }

    override suspend fun markUploaded(
        id: String,
        jobId: String,
        state: String,
    ) = edit(id) { it.copy(state = state, serverAudioJobId = jobId, lastError = null) }

    override suspend fun setServerStatus(
        id: String,
        serverState: String,
        sessionId: String?,
        state: String,
    ) = edit(id) { it.copy(serverState = serverState, sessionId = sessionId, state = state) }
}

/** Minimal tus server: creation, HEAD, PATCH; switches to simulate failures. */
private class FakeTusd {
    val server = MockWebServer()
    val uploads = mutableMapOf<String, ByteArrayOutputStream>()
    var creations = 0
    var failPatchesAfter = Int.MAX_VALUE
    var createStatus: Pair<Int, String>? = null
    private var patches = 0

    fun start() {
        server.dispatcher =
            object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.url.encodedPath
                    return when (request.method) {
                        "POST" -> {
                            createStatus?.let { (code, body) ->
                                return MockResponse
                                    .Builder()
                                    .code(code)
                                    .body(body)
                                    .build()
                            }
                            creations += 1
                            val id = "0193c0de-0000-7000-8000-00000000000$creations"
                            uploads[id] = ByteArrayOutputStream()
                            MockResponse
                                .Builder()
                                .code(201)
                                .addHeader("Location", "/files/$id")
                                .build()
                        }
                        "HEAD" ->
                            uploads[
                                path.substringAfterLast(
                                    '/',
                                ),
                            ]?.let {
                                MockResponse
                                    .Builder()
                                    .code(200)
                                    .addHeader("Upload-Offset", it.size().toString())
                                    .build()
                            }
                                ?: MockResponse.Builder().code(404).build()
                        "PATCH" -> {
                            val upload = uploads[path.substringAfterLast('/')] ?: return MockResponse.Builder().code(404).build()
                            if (patches++ >= failPatchesAfter) return MockResponse.Builder().code(503).build()
                            upload.write(request.body!!.toByteArray())
                            MockResponse
                                .Builder()
                                .code(204)
                                .addHeader("Upload-Offset", upload.size().toString())
                                .build()
                        }
                        else -> MockResponse.Builder().code(405).build()
                    }
                }
            }
        server.start()
    }
}

class UploadEngineTest {
    private val tusd = FakeTusd()
    private val dao = FakeDao()
    private lateinit var engine: UploadEngine

    @BeforeEach
    fun setUp() {
        tusd.start()
        engine = UploadEngine(dao, TusClient(OkHttpClient(), tusd.server.url("/files/").toString()), chunkBytes = 4)
    }

    @AfterEach
    fun tearDown() = tusd.server.close()

    private fun register(
        dir: File,
        bytes: ByteArray,
    ): String {
        val file = File(dir, "rec.aac").apply { writeBytes(bytes) }
        dao.recordings["r1"] = LocalRecordingEntity("r1", "topic", "Clase", file.path, bytes.size.toLong(), null, "audio/aac", 0)
        dao.tasks["r1"] = UploadTaskEntity("r1", UploadState.PENDING_UPLOAD.name, null, 0, 0, null, null, null, null, null)
        return "r1"
    }

    @Test
    fun `uploads in chunks, persisting the tus URL before the first byte`(
        @TempDir dir: File,
    ) = runTest {
        val bytes = ByteArray(10) { it.toByte() }
        val id = register(dir, bytes)
        assertEquals(UploadOutcome.DONE, engine.run(id))
        val task = dao.tasks.getValue(id)
        assertEquals(UploadState.SERVER_PROCESSING.name, task.state)
        assertEquals("0193c0de-0000-7000-8000-000000000001", task.serverAudioJobId)
        assertNotNull(task.sha256)
        assertArrayEquals(
            bytes,
            tusd.uploads.values
                .single()
                .toByteArray(),
        )
        assertEquals(listOf("HASHING", "CREATING", "UPLOADING", "SERVER_PROCESSING"), dao.stateLog)
    }

    @Test
    fun `a connection loss resumes from the server offset without a second upload`(
        @TempDir dir: File,
    ) = runTest {
        val bytes = ByteArray(10) { it.toByte() }
        val id = register(dir, bytes)
        tusd.failPatchesAfter = 1 // first 4-byte chunk lands, then the server fails
        assertEquals(UploadOutcome.RETRY, engine.run(id))
        assertEquals(4, dao.tasks.getValue(id).offset)

        tusd.failPatchesAfter = Int.MAX_VALUE
        assertEquals(UploadOutcome.DONE, engine.run(id))
        assertEquals(1, tusd.creations)
        assertArrayEquals(
            bytes,
            tusd.uploads.values
                .single()
                .toByteArray(),
        )
    }

    @Test
    fun `an upload purged on the server (404) starts over as a new upload`(
        @TempDir dir: File,
    ) = runTest {
        val id = register(dir, ByteArray(6) { 1 })
        dao.tasks[id] =
            dao.tasks.getValue(id).copy(tusUploadUrl = tusd.server.url("/files/gone").toString(), sha256 = "x", state = "UPLOADING")
        assertEquals(UploadOutcome.DONE, engine.run(id))
        assertEquals(1, tusd.creations)
        assertEquals(1, dao.tasks.getValue(id).attempt)
    }

    @Test
    fun `permanent rejections fail without retrying and an already finished upload is accepted`(
        @TempDir dir: File,
    ) = runTest {
        val id = register(dir, ByteArray(3))
        tusd.createStatus = 403 to """{"code":"FORBIDDEN"}"""
        assertEquals(UploadOutcome.FAILED, engine.run(id))
        assertEquals(UploadState.FAILED.name to "FORBIDDEN", dao.tasks.getValue(id).let { it.state to it.lastError })

        dao.tasks[id] = dao.tasks.getValue(id).copy(state = UploadState.PENDING_UPLOAD.name)
        tusd.createStatus = 409 to """{"code":"ALREADY_UPLOADED","audioJobId":"job-9"}"""
        assertEquals(UploadOutcome.DONE, engine.run(id))
        assertEquals("job-9", dao.tasks.getValue(id).serverAudioJobId)
    }
}
