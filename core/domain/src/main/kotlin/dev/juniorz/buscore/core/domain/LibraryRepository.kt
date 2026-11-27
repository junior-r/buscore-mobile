package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.AuthorizedMedia
import dev.juniorz.buscore.core.model.Category
import dev.juniorz.buscore.core.model.ClassSession
import dev.juniorz.buscore.core.model.SessionTimeline
import dev.juniorz.buscore.core.model.Topic
import dev.juniorz.buscore.core.model.TranscriptSegment
import kotlinx.coroutines.flow.Flow

/**
 * Offline-first catalog: Room is the source of truth for the UI (flows), `refresh*` syncs it from
 * the backend. Refresh failures leave the cached data in place.
 */
interface LibraryRepository {
    fun categories(): Flow<List<Category>>

    fun topics(categoryId: String): Flow<List<Topic>>

    fun allTopics(): Flow<List<Topic>>

    fun sessions(topicId: String): Flow<List<ClassSession>>

    fun session(sessionId: String): Flow<ClassSession?>

    fun transcript(sessionId: String): Flow<List<TranscriptSegment>>

    suspend fun refreshCategories(): Result<Unit>

    suspend fun refreshTopics(categoryId: String): Result<Unit>

    suspend fun refreshSessions(topicId: String): Result<Unit>

    suspend fun refreshSession(sessionId: String): Result<Unit>

    suspend fun refreshTranscript(sessionId: String): Result<Unit>

    /** The class audio (all parts joined); [mediaVersion] busts HTTP caches after a reorder. */
    fun audio(
        sessionId: String,
        mediaVersion: Int = 0,
    ): AuthorizedMedia

    /** Ordered audio parts of a class (online only). */
    suspend fun timeline(sessionId: String): Result<SessionTimeline>

    suspend fun reorderParts(
        sessionId: String,
        partIds: List<String>,
        version: Int,
    ): Result<SessionTimeline>

    /** 409 ASSET_BUSY while the part is still processing. */
    suspend fun removePart(
        sessionId: String,
        partId: String,
    ): Result<Unit>

    /** Creates on the server, then caches it in Room so lists update at once. */
    suspend fun createCategory(
        name: String,
        parentId: String?,
    ): Result<Category>

    suspend fun createTopic(
        categoryId: String,
        name: String,
    ): Result<Topic>
}
