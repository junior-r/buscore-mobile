package dev.juniorz.buscore.core.data.photos

import android.net.Uri
import dev.juniorz.buscore.core.database.PhotoDao
import dev.juniorz.buscore.core.database.PhotoEntity
import dev.juniorz.buscore.core.domain.PhotoAnalysisScheduler
import dev.juniorz.buscore.core.domain.PhotoRepository
import dev.juniorz.buscore.core.domain.PhotoRules
import dev.juniorz.buscore.core.model.AnalysisDepth
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.Photo
import dev.juniorz.buscore.core.model.PhotoAnalysis
import dev.juniorz.buscore.core.model.PhotoAnalysisState
import dev.juniorz.buscore.core.model.PhotoComponent
import dev.juniorz.buscore.core.model.PhotoIssue
import dev.juniorz.buscore.core.network.PhotosApi
import dev.juniorz.buscore.core.network.generated.model.PhotoAnalysisOutput
import dev.juniorz.buscore.core.network.problemCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

/** Room is the source of truth; the server only sees a photo when its analysis is requested. */
class PhotoRepositoryImpl(
    private val dao: PhotoDao,
    private val api: PhotosApi,
    private val encoder: PhotoEncoder,
    private val scheduler: PhotoAnalysisScheduler,
    private val json: Json,
    private val io: CoroutineDispatcher,
    private val now: () -> Long = System::currentTimeMillis,
) : PhotoRepository {
    private val tagList = ListSerializer(String.serializer())

    override fun photos(): Flow<List<Photo>> = dao.all().map { rows -> rows.map { it.toModel() } }

    override fun photo(id: String): Flow<Photo?> = dao.observe(id).map { it?.toModel() }

    override suspend fun register(
        contentUri: String,
        name: String,
    ): String {
        val id = UUID.randomUUID().toString()
        dao.insert(
            PhotoEntity(
                id = id,
                name = PhotoRules.validName(name).getOrDefault(name.take(PhotoRules.MAX_NAME)),
                contentUri = contentUri,
                tagsJson = "[]",
                topicId = null,
                createdAtMs = now(),
                analysisState = PhotoAnalysisState.NONE.name,
                analysisDepth = null,
                analysisJson = null,
                analysisProvider = null,
                analyzedAtMs = null,
                analysisError = null,
            ),
        )
        return id
    }

    override suspend fun rename(
        id: String,
        name: String,
    ) = dao.rename(id, PhotoRules.validName(name).getOrThrow())

    override suspend fun setTags(
        id: String,
        tags: List<String>,
    ) = dao.setTags(id, json.encodeToString(tagList, PhotoRules.normalizeTags(tags)))

    override suspend fun linkTopic(
        id: String,
        topicId: String?,
    ) = dao.linkTopic(id, topicId)

    override suspend fun requestAnalysis(
        id: String,
        depth: AnalysisDepth,
    ) {
        dao.setAnalysisState(id, PhotoAnalysisState.QUEUED.name, depth.name, null)
        scheduler.schedule(id)
    }

    override suspend fun runAnalysis(
        id: String,
        lastAttempt: Boolean,
    ): Result<Unit> =
        withContext(io) {
            val row = dao.find(id) ?: return@withContext Result.success(Unit) // forgotten meanwhile
            val depth = row.analysisDepth?.let { runCatching { AnalysisDepth.valueOf(it) }.getOrNull() } ?: AnalysisDepth.QUICK
            dao.setAnalysisState(id, PhotoAnalysisState.RUNNING.name, null, null)
            try {
                val bytes = encoder.encode(Uri.parse(row.contentUri))
                val part = MultipartBody.Part.createFormData("photo", "photo.jpg", bytes.toRequestBody(JPEG))
                val out = api.analyze(part, depth.wire.toRequestBody(TEXT), null, row.topicId?.toRequestBody(TEXT))
                dao.saveAnalysis(id, json.encodeToString(PhotoAnalysisOutput.serializer(), out.analysis), out.provider, now())
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                fail(id, "PHOTO_MISSING", lastAttempt)
            } catch (e: java.io.FileNotFoundException) {
                fail(id, "PHOTO_MISSING", lastAttempt) // deleted from the gallery
            } catch (e: Exception) {
                fail(id, e.problemCode(), lastAttempt)
            }
        }

    private suspend fun fail(
        id: String,
        code: String,
        lastAttempt: Boolean,
    ): Result<Unit> {
        val state = if (!lastAttempt && PhotoRules.isRetryable(code)) PhotoAnalysisState.WAITING else PhotoAnalysisState.FAILED
        dao.setAnalysisState(id, state.name, null, code)
        return Result.failure(AppException(code))
    }

    override suspend fun forget(id: String) = dao.delete(id)

    private fun PhotoEntity.toModel() =
        Photo(
            id = id,
            name = name,
            contentUri = contentUri,
            tags = runCatching { json.decodeFromString(tagList, tagsJson) }.getOrDefault(emptyList()),
            topicId = topicId,
            createdAtMs = createdAtMs,
            analysisState = runCatching { PhotoAnalysisState.valueOf(analysisState) }.getOrDefault(PhotoAnalysisState.NONE),
            analysisDepth = analysisDepth?.let { runCatching { AnalysisDepth.valueOf(it) }.getOrNull() },
            analysis =
                analysisJson?.let { raw ->
                    runCatching { json.decodeFromString(PhotoAnalysisOutput.serializer(), raw).toModel() }.getOrNull()
                },
            analysisProvider = analysisProvider,
            analyzedAtMs = analyzedAtMs,
            analysisError = analysisError,
        )

    private companion object {
        val JPEG = "image/jpeg".toMediaType()
        val TEXT = "text/plain".toMediaType()
    }
}

private fun PhotoAnalysisOutput.toModel() =
    PhotoAnalysis(
        title = title,
        summary = summary,
        components = components.map { PhotoComponent(it.kind, it.designator, it.marking, it.notes) },
        observations = observations,
        possibleIssues = possibleIssues.map { PhotoIssue(it.issue, it.reason) },
        suggestedTags = suggestedTags,
        confidence = confidence,
    )
