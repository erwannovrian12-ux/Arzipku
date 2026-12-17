package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE isTrashed = 0 ORDER BY modifiedTimeMillis DESC")
    fun observeActiveDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isTrashed = 1 ORDER BY trashedAtMillis DESC")
    fun observeTrashedDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE driveFileId = :driveFileId LIMIT 1")
    suspend fun getByDriveFileId(driveFileId: String): DocumentEntity?

    @Query("SELECT * FROM documents")
    suspend fun getAllOnce(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE isTrashed = 0")
    suspend fun getActiveOnce(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE isTrashed = 0 AND categoryId = :categoryId ORDER BY sortOrder ASC, modifiedTimeMillis DESC")
    suspend fun getActiveByCategoryOnce(categoryId: String): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE syncStatus != :syncedStatus")
    suspend fun getPendingSyncDocuments(syncedStatus: SyncStatus = SyncStatus.SYNCED): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE isTrashed = 1 AND trashedAtMillis <= :cutoffMillis")
    suspend fun getExpiredTrashedDocuments(cutoffMillis: Long): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(document: DocumentEntity)

    @Update
    suspend fun update(document: DocumentEntity)

    @Update
    suspend fun updateAll(documents: List<DocumentEntity>)

    @Query("UPDATE documents SET categoryId = :fallbackCategoryId WHERE categoryId = :deletedCategoryId")
    suspend fun reassignCategory(deletedCategoryId: String, fallbackCategoryId: String)

    @Query("UPDATE documents SET lastNotifiedStage = :stage WHERE id = :id")
    suspend fun updateLastNotifiedStage(id: String, stage: Int)

    @Query("UPDATE documents SET ocrText = :ocrText WHERE id = :id")
    suspend fun updateOcrText(id: String, ocrText: String)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM documents")
    suspend fun deleteAll()
}
