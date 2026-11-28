package com.example.data.cache

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.model.CloudDocument
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentCacheDao {

    @Query(
        "SELECT * FROM cached_documents " +
            "WHERE userId = :userId AND pendingDelete = 0 " +
            "ORDER BY updatedAtMs DESC"
    )
    fun observeDocumentsForUser(userId: String): Flow<List<CachedDocumentEntity>>

    @Query(
        "SELECT * FROM cached_documents " +
            "WHERE userId = :userId AND id = :docId AND pendingDelete = 0 " +
            "LIMIT 1"
    )
    fun observeDocumentById(userId: String, docId: String): Flow<CachedDocumentEntity?>

    @Query("SELECT * FROM cached_documents WHERE id = :docId LIMIT 1")
    suspend fun getDocumentById(docId: String): CachedDocumentEntity?

    @Query("SELECT * FROM cached_documents WHERE userId = :userId ORDER BY updatedAtMs DESC")
    suspend fun getDocumentsForUserSync(userId: String): List<CachedDocumentEntity>

    @Query(
        "SELECT * FROM cached_documents " +
            "WHERE userId = :userId AND (pendingSync = 1 OR pendingCreate = 1 OR pendingDelete = 1) " +
            "ORDER BY updatedAtMs ASC"
    )
    suspend fun getPendingSyncDocuments(userId: String): List<CachedDocumentEntity>

    @Query(
        "SELECT COUNT(*) FROM cached_documents " +
            "WHERE userId = :userId AND (pendingSync = 1 OR pendingCreate = 1 OR pendingDelete = 1)"
    )
    fun observePendingSyncCount(userId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedDocumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CachedDocumentEntity>)

    @Query("DELETE FROM cached_documents WHERE id = :docId")
    suspend fun deleteById(docId: String)

    @Query("DELETE FROM cached_documents WHERE userId = :userId AND id IN (:ids)")
    suspend fun deleteByIds(userId: String, ids: List<String>)

    @Query(
        "UPDATE cached_documents " +
            "SET pendingSync = 0, pendingCreate = 0, dirtyContent = 0, dirtyLayout = 0, dirtyMeta = 0, lastSyncedAtMs = :syncedAtMs " +
            "WHERE id = :docId AND localVersion = :expectedVersion"
    )
    suspend fun markSyncedIfVersionMatches(
        docId: String,
        expectedVersion: Long,
        syncedAtMs: Long
    ): Int

    @Transaction
    suspend fun mergeRemoteSnapshots(
        userId: String,
        remoteDocs: List<CloudDocument>,
        syncedAtMs: Long
    ) {
        val existingMap = getDocumentsForUserSync(userId).associateBy { it.id }
        val remoteIds = remoteDocs.mapTo(HashSet(remoteDocs.size)) { it.id }

        val toUpsert = mutableListOf<CachedDocumentEntity>()
        for (remote in remoteDocs) {
            val local = existingMap[remote.id]
            if (local != null && (local.pendingSync || local.pendingCreate || local.pendingDelete)) {
                // Never overwrite unsynced local edits with stale remote snapshots
                continue
            }
            toUpsert.add(
                CachedDocumentEntity.fromCloudDocument(
                    doc = remote,
                    pendingSync = false,
                    pendingCreate = false,
                    pendingDelete = false,
                    dirtyContent = false,
                    dirtyLayout = false,
                    dirtyMeta = false,
                    localVersion = local?.localVersion ?: 0L,
                    lastSyncedAtMs = syncedAtMs
                )
            )
        }
        if (toUpsert.isNotEmpty()) {
            upsertAll(toUpsert)
        }

        val staleCleanIds = existingMap.values
            .filter { it.id !in remoteIds && !it.pendingSync && !it.pendingCreate && !it.pendingDelete }
            .map { it.id }
        if (staleCleanIds.isNotEmpty()) {
            deleteByIds(userId, staleCleanIds)
        }
    }

    @Transaction
    suspend fun mergeSingleRemoteDocument(
        userId: String,
        docId: String,
        remoteDoc: CloudDocument?,
        syncedAtMs: Long
    ) {
        val local = getDocumentById(docId)
        if (local != null && (local.pendingSync || local.pendingCreate || local.pendingDelete)) {
            return
        }
        if (remoteDoc != null) {
            upsert(
                CachedDocumentEntity.fromCloudDocument(
                    doc = remoteDoc.copy(userId = userId),
                    pendingSync = false,
                    pendingCreate = false,
                    pendingDelete = false,
                    dirtyContent = false,
                    dirtyLayout = false,
                    dirtyMeta = false,
                    localVersion = local?.localVersion ?: 0L,
                    lastSyncedAtMs = syncedAtMs
                )
            )
        } else if (local != null && !local.pendingCreate && !local.pendingSync) {
            deleteById(docId)
        }
    }
}
