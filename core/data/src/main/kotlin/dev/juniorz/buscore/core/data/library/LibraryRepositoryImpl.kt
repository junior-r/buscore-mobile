package dev.juniorz.buscore.core.data.library

import dev.juniorz.buscore.core.database.CatalogDao
import dev.juniorz.buscore.core.database.CategoryEntity
import dev.juniorz.buscore.core.database.SegmentEntity
import dev.juniorz.buscore.core.database.SessionDao
import dev.juniorz.buscore.core.database.SessionEntity
import dev.juniorz.buscore.core.database.TopicEntity
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AuthorizedMedia
import dev.juniorz.buscore.core.model.Category
import dev.juniorz.buscore.core.model.ClassSession
import dev.juniorz.buscore.core.model.JobProgress
import dev.juniorz.buscore.core.model.SessionPart
import dev.juniorz.buscore.core.model.SessionTimeline
import dev.juniorz.buscore.core.model.Topic
import dev.juniorz.buscore.core.model.TranscriptSegment
import dev.juniorz.buscore.core.network.CatalogApi
import dev.juniorz.buscore.core.network.SessionsApi
import dev.juniorz.buscore.core.network.generated.model.CreateCategoryRequest
import dev.juniorz.buscore.core.network.generated.model.CreateTopicRequest
import dev.juniorz.buscore.core.network.generated.model.ReorderAssetsRequest
import dev.juniorz.buscore.core.network.generated.model.SessionDetailOutput
import dev.juniorz.buscore.core.network.generated.model.SessionJobOutput
import dev.juniorz.buscore.core.network.generated.model.SessionSummaryOutput
import dev.juniorz.buscore.core.network.problemCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.util.UUID

/** Offline-first: flows read Room; refresh* writes what the backend returns (already RBAC-filtered). */
class LibraryRepositoryImpl(
    private val catalogApi: CatalogApi,
    private val sessionsApi: SessionsApi,
    private val catalog: CatalogDao,
    private val sessions: SessionDao,
    private val baseUrl: String,
    private val io: CoroutineDispatcher,
) : LibraryRepository {
    override fun categories(): Flow<List<Category>> =
        catalog.categories().map { list ->
            list.map { Category(it.id, it.parentId, it.name, it.depth, it.sortOrder) }
        }

    override fun topics(categoryId: String): Flow<List<Topic>> =
        catalog.topics(categoryId).map { list ->
            list.map {
                Topic(it.id, it.categoryId, it.name)
            }
        }

    override fun allTopics(): Flow<List<Topic>> = catalog.allTopics().map { list -> list.map { Topic(it.id, it.categoryId, it.name) } }

    override fun sessions(topicId: String): Flow<List<ClassSession>> = sessions.sessions(topicId).map { list -> list.map { it.toModel() } }

    override fun session(sessionId: String): Flow<ClassSession?> = sessions.session(sessionId).map { it?.toModel() }

    override fun transcript(sessionId: String): Flow<List<TranscriptSegment>> =
        sessions.segments(sessionId).map { list -> list.map { TranscriptSegment(it.idx, it.startMs, it.endMs, it.speaker, it.text) } }

    override suspend fun refreshCategories() =
        call {
            val items = catalogApi.categories().items
            catalog.replaceCategories(items.map { CategoryEntity(it.id, it.parentId, it.name, it.ancestorIds.size - 1, it.sortOrder) })
        }

    override suspend fun refreshTopics(categoryId: String) =
        call {
            val items = catalogApi.topics(categoryId).items
            catalog.replaceTopics(categoryId, items.map { TopicEntity(it.id, it.categoryId, it.name, it.sortOrder) })
        }

    override suspend fun refreshSessions(topicId: String) =
        call {
            val items = sessionsApi.sessions(topicId).items
            sessions.replaceSessions(topicId, items.map { it.toEntity() })
        }

    override suspend fun refreshSession(sessionId: String) =
        call {
            sessions.upsert(listOf(sessionsApi.session(sessionId).toEntity()))
        }

    override suspend fun refreshTranscript(sessionId: String) =
        call {
            val transcript = sessionsApi.transcript(sessionId)
            sessions.replaceSegments(
                sessionId,
                transcript.segments.map { SegmentEntity(sessionId, it.idx, it.startMs.toLong(), it.endMs.toLong(), it.speaker, it.text) },
            )
        }

    override fun audio(
        sessionId: String,
        mediaVersion: Int,
    ) = AuthorizedMedia(url = "${baseUrl.trimEnd('/')}/api/v1/sessions/$sessionId/audio?v=$mediaVersion", headers = emptyMap())

    override suspend fun timeline(sessionId: String): Result<SessionTimeline> =
        callFor {
            val out = sessionsApi.session(sessionId)
            sessions.upsert(listOf(out.toEntity()))
            out.toTimeline()
        }

    override suspend fun reorderParts(
        sessionId: String,
        partIds: List<String>,
        version: Int,
    ): Result<SessionTimeline> =
        callFor {
            val out = sessionsApi.reorderAssets(sessionId, ReorderAssetsRequest(assetIds = partIds, version = version))
            sessions.upsert(listOf(out.toEntity()))
            out.toTimeline()
        }

    override suspend fun removePart(
        sessionId: String,
        partId: String,
    ): Result<Unit> =
        callFor {
            val response = sessionsApi.removeAsset(sessionId, partId)
            if (!response.isSuccessful) throw HttpException(response)
        }

    override suspend fun createCategory(
        name: String,
        parentId: String?,
    ): Result<Category> =
        callFor {
            val out = catalogApi.createCategory(CreateCategoryRequest(name = name, parentId = parentId), UUID.randomUUID().toString())
            val entity = CategoryEntity(out.id, out.parentId, out.name, out.ancestorIds.size - 1, out.sortOrder)
            catalog.upsertCategories(listOf(entity))
            Category(entity.id, entity.parentId, entity.name, entity.depth, entity.sortOrder)
        }

    override suspend fun createTopic(
        categoryId: String,
        name: String,
    ): Result<Topic> =
        callFor {
            val out = catalogApi.createTopic(categoryId, CreateTopicRequest(name = name), UUID.randomUUID().toString())
            catalog.upsertTopics(listOf(TopicEntity(out.id, out.categoryId, out.name, out.sortOrder)))
            Topic(out.id, out.categoryId, out.name)
        }

    private suspend fun <T> callFor(block: suspend () -> T): Result<T> =
        withContext(io) {
            try {
                Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }

    private suspend fun call(block: suspend () -> Unit): Result<Unit> =
        withContext(io) {
            try {
                block()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }
}

private fun SessionEntity.toModel() =
    ClassSession(id, title, topicId, topicName, durationSec, createdAt, transcriptReady, hasAudio, jobState)

private fun SessionSummaryOutput.toEntity() =
    SessionEntity(
        id,
        topic.id,
        topic.name,
        title,
        durationSec,
        createdAt,
        transcriptReady,
        hasAudio = transcriptReady,
        jobState = latestJob?.state,
    )

private fun SessionDetailOutput.toEntity() =
    SessionEntity(id, topic.id, topic.name, title, durationSec, createdAt, transcriptReady, hasAudio, latestJob?.state)

private fun SessionDetailOutput.toTimeline() =
    SessionTimeline(
        version = timelineVersion,
        mediaVersion = mediaVersion,
        parts =
            assets.map {
                SessionPart(
                    id = it.id,
                    position = it.position,
                    fileName = it.originalFilename,
                    durationSec = it.durationSec,
                    offsetMs = it.offsetMs.toLong(),
                    transcriptReady = it.transcriptReady,
                    jobState = it.job?.state,
                    job = it.job?.toProgress(),
                )
            },
        job = latestJob?.toProgress(),
    )

private fun SessionJobOutput.toProgress() = JobProgress(state, progress, queueAhead, remoteStatus)
