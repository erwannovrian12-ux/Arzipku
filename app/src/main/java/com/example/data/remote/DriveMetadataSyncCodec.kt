package com.example.data.remote

import com.example.data.local.DefaultCategories
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.SyncStatus
import com.example.util.Formatters
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class DriveVaultMetadataIndex(
    val schemaVersion: Int = 1,
    val updatedAtMillis: Long = 0L,
    val categories: List<DriveCategoryMetadataDto> = emptyList(),
    val documents: List<DriveDocumentMetadataDto> = emptyList()
)

@Serializable
data class DriveCategoryMetadataDto(
    val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean,
    val sortOrder: Int,
    val createdAtMillis: Long = 0L,
    val showTimeline: Boolean = false,
    val parentCategoryId: String? = null
)

@Serializable
data class DriveDocumentMetadataDto(
    val id: String,
    val driveFileId: String? = null,
    val name: String,
    val categoryId: String,
    val documentNumber: String = "",
    val mimeType: String = "application/octet-stream",
    val expiryDateMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val modifiedTimeMillis: Long = 0L,
    val isTrashed: Boolean = false,
    val trashedAtMillis: Long? = null,
    val currentVersion: Int = 1,
    val ownerTag: String = "",
    val notes: String = "",
    val sortOrder: Int = 0,
    val alias: String = ""
)

object DriveMetadataSyncCodec {
    const val METADATA_INDEX_FILENAME = ".arzipku_vault_meta.json"
    const val METADATA_INDEX_TYPE = "vault_metadata_index"
    const val METADATA_INDEX_MIME = "application/json"

    fun isMetadataIndexFile(remote: DriveFileDto): Boolean {
        return remote.appProperties?.get("arzipkuType") == METADATA_INDEX_TYPE ||
            remote.name == METADATA_INDEX_FILENAME
    }

    fun CategoryEntity.toMetadataDto(): DriveCategoryMetadataDto = DriveCategoryMetadataDto(
        id = id,
        name = name,
        iconKey = iconKey,
        colorHex = colorHex,
        isDefault = isDefault,
        sortOrder = sortOrder,
        createdAtMillis = createdAtMillis,
        showTimeline = showTimeline,
        parentCategoryId = parentCategoryId
    )

    fun DriveCategoryMetadataDto.toEntity(): CategoryEntity = CategoryEntity(
        id = id,
        name = name,
        iconKey = iconKey,
        colorHex = colorHex,
        isDefault = isDefault,
        sortOrder = sortOrder,
        createdAtMillis = createdAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
        showTimeline = showTimeline,
        parentCategoryId = parentCategoryId?.takeIf { it.isNotBlank() && it != id }
    )

    fun DocumentEntity.toMetadataDto(): DriveDocumentMetadataDto = DriveDocumentMetadataDto(
        id = id,
        driveFileId = driveFileId,
        name = name,
        categoryId = categoryId,
        documentNumber = documentNumber,
        mimeType = mimeType,
        expiryDateMillis = expiryDateMillis,
        createdAtMillis = createdAtMillis,
        modifiedTimeMillis = modifiedTimeMillis,
        isTrashed = isTrashed,
        trashedAtMillis = trashedAtMillis,
        currentVersion = currentVersion,
        ownerTag = ownerTag,
        notes = notes,
        sortOrder = sortOrder,
        alias = alias
    )

    fun buildIndex(
        categories: List<CategoryEntity>,
        documents: List<DocumentEntity>,
        updatedAtMillis: Long = System.currentTimeMillis()
    ): DriveVaultMetadataIndex {
        return DriveVaultMetadataIndex(
            schemaVersion = 1,
            updatedAtMillis = updatedAtMillis,
            categories = categories.sortedBy { it.id }.map { it.toMetadataDto() },
            documents = documents
                .filter { it.syncStatus != SyncStatus.PENDING_DELETE }
                .sortedBy { it.id }
                .map { it.toMetadataDto() }
        )
    }

    fun hasIndexChanged(
        remote: DriveVaultMetadataIndex?,
        localCategories: List<CategoryEntity>,
        localDocuments: List<DocumentEntity>
    ): Boolean {
        if (remote == null) return true
        val current = buildIndex(localCategories, localDocuments, updatedAtMillis = remote.updatedAtMillis)
        val normalizedRemote = remote.copy(
            categories = remote.categories.sortedBy { it.id },
            documents = remote.documents.sortedBy { it.id }
        )
        return normalizedRemote != current
    }

    fun createNewLocalDocumentFromRemote(
        remote: DriveFileDto,
        meta: DriveDocumentMetadataDto?,
        nowMillis: Long = System.currentTimeMillis()
    ): DocumentEntity {
        val appProps = remote.appProperties.orEmpty()
        val remoteModified = Formatters.parseIso8601ToMillis(remote.modifiedTime)
        val resolvedId = meta?.id?.takeIf { it.isNotBlank() }
            ?: appProps["arzipkuId"]?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString()
        val resolvedCategoryId = meta?.categoryId?.takeIf { it.isNotBlank() }
            ?: appProps["categoryId"]?.takeIf { it.isNotBlank() }
            ?: DefaultCategories.OTHER_CATEGORY_ID
        val resolvedNumber = meta?.documentNumber?.takeIf { it.isNotBlank() }
            ?: appProps["docNumber"]?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedNotes = meta?.notes?.takeIf { it.isNotBlank() }
            ?: appProps["notes"]?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedOwnerTag = meta?.ownerTag?.takeIf { it.isNotBlank() }
            ?: appProps["ownerTag"]?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedAlias = meta?.alias?.takeIf { it.isNotBlank() }
            ?: appProps["alias"]?.takeIf { it.isNotBlank() }
            ?: ""
        val resolvedExpiry = meta?.expiryDateMillis ?: appProps["expiryDateMillis"]?.toLongOrNull()
        val resolvedCreated = meta?.createdAtMillis?.takeIf { it > 0L }
            ?: remoteModified.takeIf { it > 0L }
            ?: nowMillis
        val resolvedModified = meta?.modifiedTimeMillis?.takeIf { it > 0L }
            ?: remoteModified.takeIf { it > 0L }
            ?: nowMillis

        return DocumentEntity(
            id = resolvedId,
            driveFileId = remote.id,
            name = meta?.name?.takeIf { it.isNotBlank() } ?: remote.name,
            categoryId = resolvedCategoryId,
            documentNumber = resolvedNumber,
            mimeType = remote.mimeType ?: meta?.mimeType ?: "application/octet-stream",
            fileSizeBytes = remote.size?.toLongOrNull() ?: 0L,
            expiryDateMillis = resolvedExpiry,
            createdAtMillis = resolvedCreated,
            modifiedTimeMillis = resolvedModified,
            driveModifiedTimeMillis = remoteModified,
            isOfflineAvailable = false,
            localCachedPath = null,
            isTrashed = remote.trashed == true || meta?.isTrashed == true,
            trashedAtMillis = meta?.trashedAtMillis
                ?: if (remote.trashed == true) nowMillis else null,
            syncStatus = SyncStatus.SYNCED,
            currentVersion = meta?.currentVersion ?: appProps["version"]?.toIntOrNull() ?: 1,
            ownerTag = resolvedOwnerTag,
            notes = resolvedNotes,
            sortOrder = meta?.sortOrder ?: 0,
            alias = resolvedAlias
        )
    }

    /**
     * Merges remote Drive metadata into an existing local [DocumentEntity] without letting
     * truncated `appProperties` (max 96 bytes) overwrite full local `notes`, `documentNumber`,
     * `ownerTag`, or `alias` when the full manifest entry is absent.
     *
     * Returns `null` when no local fields need updating.
     */
    fun mergeRemoteIntoExistingDocument(
        local: DocumentEntity,
        remote: DriveFileDto,
        meta: DriveDocumentMetadataDto?
    ): DocumentEntity? {
        if (local.syncStatus != SyncStatus.SYNCED) return null

        val appProps = remote.appProperties.orEmpty()
        val remoteModified = Formatters.parseIso8601ToMillis(remote.modifiedTime)
        val isDriveNewer = remoteModified > local.driveModifiedTimeMillis
        val isMetaNewer = meta != null && meta.modifiedTimeMillis > local.modifiedTimeMillis

        if (isDriveNewer || isMetaNewer) {
            val useFullMeta = meta != null && (meta.modifiedTimeMillis >= local.modifiedTimeMillis || isDriveNewer)
            val updatedNumber = when {
                useFullMeta -> meta!!.documentNumber
                local.documentNumber.isNotBlank() -> local.documentNumber
                else -> appProps["docNumber"].orEmpty()
            }
            val updatedNotes = when {
                useFullMeta -> meta!!.notes
                local.notes.isNotBlank() -> local.notes
                else -> appProps["notes"].orEmpty()
            }
            val updatedOwnerTag = when {
                useFullMeta -> meta!!.ownerTag
                local.ownerTag.isNotBlank() -> local.ownerTag
                else -> appProps["ownerTag"].orEmpty()
            }
            val updatedAlias = when {
                useFullMeta -> meta!!.alias
                local.alias.isNotBlank() -> local.alias
                else -> appProps["alias"].orEmpty()
            }

            val candidate = local.copy(
                driveFileId = local.driveFileId ?: remote.id,
                name = (if (useFullMeta) meta?.name?.takeIf { it.isNotBlank() } else null) ?: remote.name,
                categoryId = (if (useFullMeta) meta?.categoryId?.takeIf { it.isNotBlank() } else null)
                    ?: appProps["categoryId"]?.takeIf { it.isNotBlank() }
                    ?: local.categoryId,
                documentNumber = updatedNumber,
                expiryDateMillis = (if (useFullMeta) meta?.expiryDateMillis else null)
                    ?: appProps["expiryDateMillis"]?.toLongOrNull()
                    ?: local.expiryDateMillis,
                ownerTag = updatedOwnerTag,
                notes = updatedNotes,
                alias = updatedAlias,
                sortOrder = if (useFullMeta) meta!!.sortOrder else local.sortOrder,
                modifiedTimeMillis = maxOf(
                    local.modifiedTimeMillis,
                    remoteModified,
                    meta?.modifiedTimeMillis ?: 0L
                ),
                driveModifiedTimeMillis = maxOf(local.driveModifiedTimeMillis, remoteModified),
                isTrashed = remote.trashed == true,
                currentVersion = (if (useFullMeta) meta?.currentVersion else null)
                    ?: appProps["version"]?.toIntOrNull()
                    ?: local.currentVersion
            )
            return candidate.takeIf { it != local }
        }

        // Even when remote is not newer, backfill any blank local metadata from the full remote index
        if (meta != null) {
            val backfilled = local.copy(
                driveFileId = local.driveFileId ?: remote.id,
                documentNumber = local.documentNumber.ifBlank { meta.documentNumber },
                notes = local.notes.ifBlank { meta.notes },
                ownerTag = local.ownerTag.ifBlank { meta.ownerTag },
                alias = local.alias.ifBlank { meta.alias },
                expiryDateMillis = local.expiryDateMillis ?: meta.expiryDateMillis,
                sortOrder = if (local.sortOrder == 0) meta.sortOrder else local.sortOrder
            )
            return backfilled.takeIf { it != local }
        }

        return null
    }
}
