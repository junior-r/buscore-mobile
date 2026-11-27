package dev.juniorz.buscore.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Query("SELECT * FROM categories ORDER BY depth, sortOrder, name")
    fun categories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM topics WHERE categoryId = :categoryId ORDER BY sortOrder, name")
    fun topics(categoryId: String): Flow<List<TopicEntity>>

    @Query("SELECT * FROM topics ORDER BY name")
    fun allTopics(): Flow<List<TopicEntity>>

    /** Replace the visible tree: grants may have shrunk since the last sync. */
    @Transaction
    suspend fun replaceCategories(items: List<CategoryEntity>) {
        deleteCategories()
        upsertCategories(items)
    }

    @Query("DELETE FROM categories")
    suspend fun deleteCategories()

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    @Query("DELETE FROM topics")
    suspend fun deleteAllTopics()

    @Upsert
    suspend fun upsertCategories(items: List<CategoryEntity>)

    @Transaction
    suspend fun replaceTopics(
        categoryId: String,
        items: List<TopicEntity>,
    ) {
        deleteTopics(categoryId)
        upsertTopics(items)
    }

    @Query("DELETE FROM topics WHERE categoryId = :categoryId")
    suspend fun deleteTopics(categoryId: String)

    @Upsert
    suspend fun upsertTopics(items: List<TopicEntity>)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions WHERE topicId = :topicId ORDER BY createdAt DESC")
    fun sessions(topicId: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun session(id: String): Flow<SessionEntity?>

    @Transaction
    suspend fun replaceSessions(
        topicId: String,
        items: List<SessionEntity>,
    ) {
        deleteSessions(topicId)
        upsert(items)
    }

    @Query("DELETE FROM sessions WHERE topicId = :topicId")
    suspend fun deleteSessions(topicId: String)

    @Query("DELETE FROM sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM segments")
    suspend fun deleteAllSegments()

    @Upsert
    suspend fun upsert(items: List<SessionEntity>)

    @Query("SELECT * FROM segments WHERE sessionId = :sessionId ORDER BY idx")
    fun segments(sessionId: String): Flow<List<SegmentEntity>>

    @Transaction
    suspend fun replaceSegments(
        sessionId: String,
        items: List<SegmentEntity>,
    ) {
        deleteSegments(sessionId)
        insertSegments(items)
    }

    @Query("DELETE FROM segments WHERE sessionId = :sessionId")
    suspend fun deleteSegments(sessionId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(items: List<SegmentEntity>)
}

@Dao
interface RecordingDao {
    private companion object {
        const val JOIN = """
            SELECT r.clientUploadId, r.topicId, r.title, r.filePath, r.sizeBytes, r.durationMs, r.mimeType, r.createdAtMs, r.source,
                   t.state, t.tusUploadUrl, t.offset, t.attempt, t.lastError, t.sha256, t.serverAudioJobId, t.serverState, t.sessionId
            FROM local_recordings r JOIN upload_tasks t ON t.clientUploadId = r.clientUploadId"""
    }

    @Query("$JOIN ORDER BY r.createdAtMs DESC")
    fun all(): Flow<List<RecordingWithTask>>

    @Query("$JOIN WHERE r.clientUploadId = :id")
    suspend fun find(id: String): RecordingWithTask?

    @Query("$JOIN WHERE t.state = :state")
    suspend fun inState(state: String): List<RecordingWithTask>

    /** Recording + upload task in one transaction (mobile CLAUDE.md §4). */
    @Transaction
    suspend fun insertWithTask(
        recording: LocalRecordingEntity,
        task: UploadTaskEntity,
    ) {
        insertRecording(recording)
        insertTask(task)
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecording(recording: LocalRecordingEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTask(task: UploadTaskEntity)

    @Query("UPDATE upload_tasks SET state = :state, lastError = :lastError WHERE clientUploadId = :id")
    suspend fun setState(
        id: String,
        state: String,
        lastError: String? = null,
    )

    @Query("UPDATE upload_tasks SET sha256 = :sha256 WHERE clientUploadId = :id")
    suspend fun setSha256(
        id: String,
        sha256: String,
    )

    /** Persisted BEFORE the first PATCH so a crash resumes this upload instead of creating another. */
    @Query("UPDATE upload_tasks SET tusUploadUrl = :url, offset = 0, state = 'UPLOADING' WHERE clientUploadId = :id")
    suspend fun setUploadUrl(
        id: String,
        url: String,
    )

    @Query("UPDATE upload_tasks SET tusUploadUrl = NULL, offset = 0, state = 'CREATING', attempt = attempt + 1 WHERE clientUploadId = :id")
    suspend fun resetUpload(id: String)

    @Query("UPDATE upload_tasks SET offset = :offset WHERE clientUploadId = :id")
    suspend fun setOffset(
        id: String,
        offset: Long,
    )

    @Query("UPDATE upload_tasks SET state = :state, serverAudioJobId = :jobId, lastError = NULL WHERE clientUploadId = :id")
    suspend fun markUploaded(
        id: String,
        jobId: String,
        state: String,
    )

    @Query("UPDATE upload_tasks SET serverState = :serverState, sessionId = :sessionId, state = :state WHERE clientUploadId = :id")
    suspend fun setServerStatus(
        id: String,
        serverState: String,
        sessionId: String?,
        state: String,
    )
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos ORDER BY createdAtMs DESC")
    fun all(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE id = :id")
    fun observe(id: String): Flow<PhotoEntity?>

    @Query("SELECT * FROM photos WHERE id = :id")
    suspend fun find(id: String): PhotoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(photo: PhotoEntity)

    @Query("UPDATE photos SET name = :name WHERE id = :id")
    suspend fun rename(
        id: String,
        name: String,
    )

    @Query("UPDATE photos SET tagsJson = :tagsJson WHERE id = :id")
    suspend fun setTags(
        id: String,
        tagsJson: String,
    )

    @Query("UPDATE photos SET topicId = :topicId WHERE id = :id")
    suspend fun linkTopic(
        id: String,
        topicId: String?,
    )

    @Query(
        "UPDATE photos SET analysisState = :state, analysisDepth = COALESCE(:depth, analysisDepth), analysisError = :error WHERE id = :id",
    )
    suspend fun setAnalysisState(
        id: String,
        state: String,
        depth: String?,
        error: String?,
    )

    @Query(
        "UPDATE photos SET analysisState = 'DONE', analysisJson = :json, analysisProvider = :provider, analyzedAtMs = :at, analysisError = NULL WHERE id = :id",
    )
    suspend fun saveAnalysis(
        id: String,
        json: String,
        provider: String,
        at: Long,
    )

    @Query("DELETE FROM photos WHERE id = :id")
    suspend fun delete(id: String)
}
