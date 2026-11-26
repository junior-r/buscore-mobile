package dev.juniorz.buscore.core.database

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

@Database(
    entities = [
        CategoryEntity::class,
        TopicEntity::class,
        SessionEntity::class,
        SegmentEntity::class,
        LocalRecordingEntity::class,
        UploadTaskEntity::class,
        ConceptEntity::class,
        ConceptDetailEntity::class,
        SearchCacheEntity::class,
        StudyCardEntity::class,
        PendingReviewEntity::class,
        PhotoEntity::class,
    ],
    version = 5,
    exportSchema = true,
    // Schema changes ship with a migration: pending recordings on devices must survive updates.
    autoMigrations = [
        AutoMigration(
            from = 1,
            to = 2,
        ), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5),
    ],
)
abstract class BusCoreDatabase : RoomDatabase() {
    abstract fun catalog(): CatalogDao

    abstract fun sessions(): SessionDao

    abstract fun recordings(): RecordingDao

    abstract fun knowledge(): KnowledgeDao

    abstract fun study(): StudyDao

    abstract fun photos(): PhotoDao

    /**
     * Sign-out: drop cached content of the previous user. Local recordings and their upload tasks
     * stay (they resume after the next sign-in).
     */
    suspend fun clearContentCache() {
        catalog().deleteAllCategories()
        catalog().deleteAllTopics()
        sessions().deleteAllSessions()
        sessions().deleteAllSegments()
        knowledge().deleteAllConcepts()
        knowledge().deleteAllConceptDetails()
        knowledge().deleteAllSearches()
        // Pending reviews stay (like pending uploads) and sync after the next sign-in. Photos stay
        // too: they are the device owner's pictures, not server content.
        study().deleteAllCards()
    }

    companion object {
        fun build(context: Context): BusCoreDatabase = Room.databaseBuilder(context, BusCoreDatabase::class.java, "buscore.db").build()
    }
}

val databaseModule =
    module {
        single { BusCoreDatabase.build(androidContext()) }
        single { get<BusCoreDatabase>().catalog() }
        single { get<BusCoreDatabase>().sessions() }
        single { get<BusCoreDatabase>().recordings() }
        single { get<BusCoreDatabase>().knowledge() }
        single { get<BusCoreDatabase>().photos() }
        single { get<BusCoreDatabase>().study() }
    }
