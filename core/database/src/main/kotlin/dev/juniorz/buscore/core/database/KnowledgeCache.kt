package dev.juniorz.buscore.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Concepts the user may read (server list, already RBAC-filtered). Added in schema v3. */
@Entity(tableName = "concepts")
data class ConceptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val definition: String,
    val verified: Boolean,
    val mentionCount: Int,
    val sessionCount: Int,
    /** Server order (most mentioned first). */
    val position: Int,
)

/** Concept detail as the backend's JSON (mentions, relations, measurements): read whole, never queried by field. */
@Entity(tableName = "concept_details")
data class ConceptDetailEntity(
    @PrimaryKey val id: String,
    val json: String,
    val fetchedAtMs: Long,
)

/** Last search answers, so a repeated query works offline. Keyed by the normalized query. */
@Entity(tableName = "search_cache")
data class SearchCacheEntity(
    @PrimaryKey val queryKey: String,
    val json: String,
    val fetchedAtMs: Long,
)

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM concepts ORDER BY position")
    fun concepts(): Flow<List<ConceptEntity>>

    @Query("SELECT * FROM concept_details WHERE id = :id")
    fun conceptDetail(id: String): Flow<ConceptDetailEntity?>

    /** Replace the list: grants may have shrunk or concepts been merged since the last sync. */
    @Transaction
    suspend fun replaceConcepts(items: List<ConceptEntity>) {
        deleteConcepts()
        upsertConcepts(items)
    }

    @Upsert
    suspend fun upsertConcepts(items: List<ConceptEntity>)

    @Query("DELETE FROM concepts")
    suspend fun deleteConcepts()

    @Upsert
    suspend fun upsertConceptDetail(item: ConceptDetailEntity)

    @Query("DELETE FROM concept_details WHERE id = :id")
    suspend fun deleteConceptDetail(id: String)

    @Query("SELECT * FROM search_cache WHERE queryKey = :key")
    suspend fun cachedSearch(key: String): SearchCacheEntity?

    /** Keeps the newest [keep] answers. */
    @Transaction
    suspend fun putSearch(
        item: SearchCacheEntity,
        keep: Int = 30,
    ) {
        upsertSearch(item)
        trimSearch(keep)
    }

    @Upsert
    suspend fun upsertSearch(item: SearchCacheEntity)

    @Query("DELETE FROM search_cache WHERE queryKey NOT IN (SELECT queryKey FROM search_cache ORDER BY fetchedAtMs DESC LIMIT :keep)")
    suspend fun trimSearch(keep: Int)

    @Query("DELETE FROM concepts")
    suspend fun deleteAllConcepts()

    @Query("DELETE FROM concept_details")
    suspend fun deleteAllConceptDetails()

    @Query("DELETE FROM search_cache")
    suspend fun deleteAllSearches()
}
