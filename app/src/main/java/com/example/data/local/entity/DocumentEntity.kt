package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SyncStatus {
    SYNCED,
    PENDING_UPLOAD,
    PENDING_UPDATE,
    PENDING_DELETE,
    CONFLICT
}

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val driveFileId: String? = null,
    val name: String,
    val categoryId: String,
    val documentNumber: String = "",
    val mimeType: String,
    val fileSizeBytes: Long = 0L,
    val expiryDateMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val modifiedTimeMillis: Long = System.currentTimeMillis(),
    val driveModifiedTimeMillis: Long = 0L,
    val isOfflineAvailable: Boolean = false,
    val localCachedPath: String? = null,
    val isTrashed: Boolean = false,
    val trashedAtMillis: Long? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    val conflictRemoteModifiedTimeMillis: Long? = null,
    val currentVersion: Int = 1,
    val lastNotifiedStage: Int = 0,
    val ownerTag: String = "",
    val notes: String = "",
    val ocrText: String = "",
    val sortOrder: Int = 0,
    val alias: String = ""
)
