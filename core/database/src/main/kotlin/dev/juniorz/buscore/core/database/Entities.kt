package dev.juniorz.buscore.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Offline cache of what the backend let this user see (refreshed on every visit). */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val parentId: String?,
    val name: String,
    val depth: Int,
    val sortOrder: Int,
)

@Entity(tableName = "topics", indices = [Index("categoryId")])
data class TopicEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val name: String,
    val sortOrder: Int,
)

@Entity(tableName = "sessions", indices = [Index("topicId")])
data class SessionEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    val topicName: String,
    val title: String,
    val durationSec: Double?,
    val createdAt: String,
    val transcriptReady: Boolean,
    val hasAudio: Boolean,
    val jobState: String?,
)

@Entity(tableName = "segments", primaryKeys = ["sessionId", "idx"])
data class SegmentEntity(
    val sessionId: String,
    val idx: Int,
    val startMs: Long,
    val endMs: Long,
    val speaker: String?,
    val text: String,
)

/** A recording/imported file kept in app storage until the server confirms it (mobile CLAUDE.md §4). */
@Entity(tableName = "local_recordings")
data class LocalRecordingEntity(
    @PrimaryKey val clientUploadId: String,
    val topicId: String,
    val title: String,
    val filePath: String,
    val sizeBytes: Long,
    val durationMs: Long?,
    val mimeType: String,
    val createdAtMs: Long,
    /** MOBILE_RECORDING or MOBILE_IMPORT (sent as tus metadata `source`). Added in schema v2. */
    @ColumnInfo(defaultValue = "MOBILE_RECORDING")
    val source: String = "MOBILE_RECORDING",
)

/** Upload outbox row. `tusUploadUrl` is persisted before the first PATCH (resume from HEAD). */
@Entity(tableName = "upload_tasks")
data class UploadTaskEntity(
    @PrimaryKey val clientUploadId: String,
    val state: String,
    val tusUploadUrl: String?,
    val offset: Long,
    val attempt: Int,
    val lastError: String?,
    val sha256: String?,
    val serverAudioJobId: String?,
    val serverState: String?,
    val sessionId: String?,
)

/** Recording joined with its upload task (one row per recording). */
data class RecordingWithTask(
    val clientUploadId: String,
    val topicId: String,
    val title: String,
    val filePath: String,
    val sizeBytes: Long,
    val durationMs: Long?,
    val mimeType: String,
    val createdAtMs: Long,
    val source: String,
    val state: String,
    val tusUploadUrl: String?,
    val offset: Long,
    val attempt: Int,
    val lastError: String?,
    val sha256: String?,
    val serverAudioJobId: String?,
    val serverState: String?,
    val sessionId: String?,
)

/**
 * A photo taken in the app (schema v5). The image itself is in MediaStore (Pictures/BusCore);
 * tags are stored as a JSON array, the analysis as the server's JSON.
 */
@Entity(tableName = "photos", indices = [Index("createdAtMs")])
data class PhotoEntity(
    @PrimaryKey val id: String,
    val name: String,
    val contentUri: String,
    val tagsJson: String,
    val topicId: String?,
    val createdAtMs: Long,
    val analysisState: String,
    val analysisDepth: String?,
    val analysisJson: String?,
    val analysisProvider: String?,
    val analyzedAtMs: Long?,
    val analysisError: String?,
)
