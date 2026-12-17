package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "document_versions",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("documentId")]
)
data class DocumentVersionEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val versionNumber: Int,
    val driveFileId: String? = null,
    val driveRevisionId: String? = null,
    val fileName: String,
    val fileSizeBytes: Long = 0L,
    val mimeType: String,
    val uploadedAtMillis: Long = System.currentTimeMillis(),
    val note: String = ""
)
