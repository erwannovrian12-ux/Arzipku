package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.DefaultCategories
import com.example.data.local.LocalFileCacheManager
import com.example.data.local.PreferencesManager
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.DocumentDao
import com.example.data.local.dao.DocumentVersionDao
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.DocumentVersionEntity
import com.example.data.local.entity.SyncStatus
import com.example.data.remote.AuthManager
import com.example.data.remote.DriveApiService
import com.example.data.remote.DriveCreatePermissionRequest
import com.example.data.remote.DriveFileDto
import com.example.data.remote.DriveFolderCreateRequest
import com.example.data.remote.DriveMetadataPatchRequest
import com.example.data.remote.DriveMetadataSyncCodec
import com.example.data.remote.DriveMetadataSyncCodec.toEntity
import com.example.data.remote.DrivePermissionDto
import com.example.data.remote.DriveVaultMetadataIndex
import com.example.util.DocumentOcrExtractor
import com.example.util.Formatters
import com.example.util.NetworkMonitor
import com.example.util.PdfMergeHelper
import com.example.worker.WorkScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class VaultBackupPayload(
    val app: String = "Arzipku",
    val exportedAtMillis: Long,
    val categories: List<BackupCategoryDto>,
    val documents: List<BackupDocumentDto>
)

@Serializable
data class BackupCategoryDto(
    val id: String,
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean,
    val parentCategoryId: String? = null
)

@Serializable
data class BackupDocumentDto(
    val id: String,
    val driveFileId: String?,
    val name: String,
    val categoryId: String,
    val maskedNumber: String,
    val mimeType: String,
    val expiryDateMillis: Long?,
    val modifiedTimeMillis: Long,
    val currentVersion: Int,
    val isTrashed: Boolean,
    val ownerTag: String = "",
    val notes: String = "",
    val alias: String = ""
)

sealed class SyncResult {
    data class Success(val syncedCount: Int, val conflictCount: Int) : SyncResult()
    data object Offline : SyncResult()
    data object NeedsAuth : SyncResult()
    data class Error(val message: String) : SyncResult()
}

data class MergePdfResult(
    val file: File,
    val pageCount: Int,
    val sizeBytes: Long,
    val title: String,
    val savedDocumentId: String? = null
)

@Singleton
class VaultRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val categoryDao: CategoryDao,
    private val documentDao: DocumentDao,
    private val versionDao: DocumentVersionDao,
    private val localFileCache: LocalFileCacheManager,
    private val driveApi: DriveApiService,
    private val authManager: AuthManager,
    private val preferencesManager: PreferencesManager,
    private val networkMonitor: NetworkMonitor,
    private val workScheduler: WorkScheduler
) {
    private val syncMutex = Mutex()
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    companion object {
        private const val VAULT_FOLDER_NAME = "Arzipku Vault"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private const val TRASH_RETENTION_DAYS = 30L
    }

    val categoriesFlow: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val activeDocumentsFlow: Flow<List<DocumentEntity>> = documentDao.observeActiveDocuments()
    val trashedDocumentsFlow: Flow<List<DocumentEntity>> = documentDao.observeTrashedDocuments()

    fun observeDocument(documentId: String): Flow<DocumentEntity?> = documentDao.observeById(documentId)
    fun observeVersions(documentId: String): Flow<List<DocumentVersionEntity>> =
        versionDao.observeVersionsForDocument(documentId)

    suspend fun ensureDefaultCategories() {
        if (categoryDao.count() == 0) {
            categoryDao.insertAll(DefaultCategories.list)
        }
    }

    suspend fun addCategory(
        name: String,
        iconKey: String,
        colorHex: Long,
        parentCategoryId: String? = null
    ) {
        val current = categoryDao.getAllOnce()
        val nextSort = (current.maxOfOrNull { it.sortOrder } ?: 12) + 1
        val resolvedParent = parentCategoryId?.takeIf { pid ->
            pid.isNotBlank() && current.any { it.id == pid }
        }
        val category = CategoryEntity(
            id = "cat_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            iconKey = iconKey,
            colorHex = colorHex,
            isDefault = false,
            sortOrder = nextSort,
            parentCategoryId = resolvedParent
        )
        categoryDao.insert(category)
        preferencesManager.markLocalMetadataUpdated()
        scheduleOrSyncNow()
    }

    suspend fun updateCategory(category: CategoryEntity) {
        val all = categoryDao.getAllOnce()
        val existing = all.firstOrNull { it.id == category.id }
        val candidateParent = category.parentCategoryId?.takeIf { pid ->
            pid.isNotBlank() && pid != category.id && all.any { it.id == pid }
        }
        val safeParent = if (wouldCreateCycle(all, category.id, candidateParent)) {
            existing?.parentCategoryId
        } else {
            candidateParent
        }
        categoryDao.update(
            category.copy(
                name = category.name.trim(),
                parentCategoryId = safeParent
            )
        )
        preferencesManager.markLocalMetadataUpdated()
        scheduleOrSyncNow()
    }

    private fun wouldCreateCycle(
        categories: List<CategoryEntity>,
        categoryId: String,
        newParentId: String?
    ): Boolean {
        if (newParentId == null) return false
        val byId = categories.associateBy { it.id }
        var cursor: String? = newParentId
        val visited = mutableSetOf(categoryId)
        while (cursor != null) {
            if (!visited.add(cursor)) return true
            cursor = byId[cursor]?.parentCategoryId
        }
        return false
    }

    suspend fun reorderCategories(orderedCategoryIds: List<String>) {
        val current = categoryDao.getAllOnce()
        if (current.isEmpty()) return
        val byId = current.associateBy { it.id }
        val ordered = mutableListOf<CategoryEntity>()
        val seen = mutableSetOf<String>()

        orderedCategoryIds.forEach { id ->
            val cat = byId[id]
            if (cat != null && seen.add(id)) {
                ordered.add(cat)
            }
        }
        current.forEach { cat ->
            if (seen.add(cat.id)) {
                ordered.add(cat)
            }
        }

        val updated = ordered.mapIndexed { index, cat ->
            cat.copy(sortOrder = index + 1)
        }
        categoryDao.updateAll(updated)
        preferencesManager.markLocalMetadataUpdated()
        scheduleOrSyncNow()
    }

    suspend fun reorderDocumentsInCategory(categoryId: String, orderedDocumentIds: List<String>) {
        val current = documentDao.getActiveByCategoryOnce(categoryId)
        if (current.isEmpty()) return
        val byId = current.associateBy { it.id }
        val ordered = mutableListOf<DocumentEntity>()
        val seen = mutableSetOf<String>()

        orderedDocumentIds.forEach { id ->
            val doc = byId[id]
            if (doc != null && seen.add(id)) {
                ordered.add(doc)
            }
        }
        current.forEach { doc ->
            if (seen.add(doc.id)) {
                ordered.add(doc)
            }
        }

        val updated = ordered.mapIndexed { index, doc ->
            doc.copy(sortOrder = index + 1)
        }
        documentDao.updateAll(updated)
        preferencesManager.markLocalMetadataUpdated()
        scheduleOrSyncNow()
    }

    suspend fun setCategoryShowTimeline(categoryId: String, showTimeline: Boolean) {
        categoryDao.updateShowTimeline(categoryId, showTimeline)
        preferencesManager.markLocalMetadataUpdated()
        scheduleOrSyncNow()
    }

    suspend fun deleteCategory(categoryId: String) {
        if (categoryId == DefaultCategories.OTHER_CATEGORY_ID) return
        ensureDefaultCategories()
        val target = categoryDao.getById(categoryId)
        val fallbackParentId = target?.parentCategoryId
        categoryDao.reassignParent(
            deletedParentId = categoryId,
            newParentId = fallbackParentId
        )
        documentDao.reassignCategory(
            deletedCategoryId = categoryId,
            fallbackCategoryId = fallbackParentId ?: DefaultCategories.OTHER_CATEGORY_ID
        )
        categoryDao.deleteById(categoryId)
        preferencesManager.markLocalMetadataUpdated()
        scheduleOrSyncNow()
    }

    suspend fun addDocument(
        name: String,
        categoryId: String,
        documentNumber: String,
        expiryDateMillis: Long?,
        sourceUri: Uri,
        preferredMimeType: String? = null,
        offlineAvailable: Boolean = true,
        ownerTag: String = "",
        notes: String = "",
        ocrText: String = "",
        alias: String = ""
    ): DocumentEntity {
        val docId = UUID.randomUUID().toString()
        val cached = localFileCache.importFromUri(docId, sourceUri, preferredMimeType)
        val now = System.currentTimeMillis()
        val resolvedOcrText = ocrText.trim().ifBlank {
            DocumentOcrExtractor.extractFullTextFromFile(
                context = context,
                file = File(cached.path),
                mimeType = cached.mimeType
            ).getOrDefault("")
        }
        val entity = DocumentEntity(
            id = docId,
            driveFileId = null,
            name = name.trim(),
            categoryId = categoryId,
            documentNumber = documentNumber.trim(),
            mimeType = cached.mimeType,
            fileSizeBytes = cached.sizeBytes,
            expiryDateMillis = expiryDateMillis,
            createdAtMillis = now,
            modifiedTimeMillis = now,
            driveModifiedTimeMillis = 0L,
            isOfflineAvailable = offlineAvailable,
            localCachedPath = cached.path,
            isTrashed = false,
            trashedAtMillis = null,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            currentVersion = 1,
            ownerTag = ownerTag.trim(),
            notes = notes.trim(),
            ocrText = resolvedOcrText,
            alias = alias.trim()
        )
        documentDao.insert(entity)

        val version = DocumentVersionEntity(
            id = UUID.randomUUID().toString(),
            documentId = docId,
            versionNumber = 1,
            fileName = entity.name,
            fileSizeBytes = cached.sizeBytes,
            mimeType = cached.mimeType,
            uploadedAtMillis = now,
            note = "Versi awal"
        )
        versionDao.insert(version)

        scheduleOrSyncNow()
        return entity
    }

    suspend fun addDocumentVersion(
        documentId: String,
        sourceUri: Uri,
        note: String = "",
        preferredMimeType: String? = null
    ) {
        val existing = documentDao.getById(documentId) ?: return
        val cached = localFileCache.importFromUri(documentId, sourceUri, preferredMimeType)
        val now = System.currentTimeMillis()
        val nextVersion = existing.currentVersion + 1
        val extractedOcr = DocumentOcrExtractor.extractFullTextFromFile(
            context = context,
            file = File(cached.path),
            mimeType = cached.mimeType
        ).getOrDefault("")

        val updated = existing.copy(
            mimeType = cached.mimeType,
            fileSizeBytes = cached.sizeBytes,
            localCachedPath = cached.path,
            modifiedTimeMillis = now,
            currentVersion = nextVersion,
            ocrText = extractedOcr.ifBlank { existing.ocrText },
            syncStatus = if (existing.driveFileId == null) SyncStatus.PENDING_UPLOAD else SyncStatus.PENDING_UPDATE
        )
        documentDao.update(updated)

        versionDao.insert(
            DocumentVersionEntity(
                id = UUID.randomUUID().toString(),
                documentId = documentId,
                versionNumber = nextVersion,
                driveFileId = existing.driveFileId,
                fileName = "${existing.name} (v$nextVersion)",
                fileSizeBytes = cached.sizeBytes,
                mimeType = cached.mimeType,
                uploadedAtMillis = now,
                note = note.ifBlank { "Pembaruan berkas v$nextVersion" }
            )
        )
        scheduleOrSyncNow()
    }

    suspend fun updateDocumentMetadata(
        documentId: String,
        name: String,
        categoryId: String,
        documentNumber: String,
        expiryDateMillis: Long?,
        ownerTag: String = "",
        notes: String = "",
        alias: String = "",
        ocrText: String? = null
    ) {
        val existing = documentDao.getById(documentId) ?: return
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            name = name.trim(),
            categoryId = categoryId,
            documentNumber = documentNumber.trim(),
            expiryDateMillis = expiryDateMillis,
            ownerTag = ownerTag.trim(),
            notes = notes.trim(),
            alias = alias.trim(),
            ocrText = ocrText ?: existing.ocrText,
            modifiedTimeMillis = now,
            sortOrder = if (categoryId != existing.categoryId) 0 else existing.sortOrder,
            syncStatus = if (existing.driveFileId == null) SyncStatus.PENDING_UPLOAD else SyncStatus.PENDING_UPDATE
        )
        documentDao.update(updated)
        scheduleOrSyncNow()
    }

    suspend fun updateDocumentAlias(documentId: String, alias: String) {
        val existing = documentDao.getById(documentId) ?: return
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            alias = alias.trim(),
            modifiedTimeMillis = now,
            syncStatus = if (existing.driveFileId == null) SyncStatus.PENDING_UPLOAD else SyncStatus.PENDING_UPDATE
        )
        documentDao.update(updated)
        scheduleOrSyncNow()
    }

    suspend fun toggleOfflineAvailable(documentId: String, enabled: Boolean): Result<Unit> {
        val doc = documentDao.getById(documentId) ?: return Result.failure(IllegalStateException("Dokumen tidak ditemukan"))
        if (enabled) {
            val cachedFile = localFileCache.getFileIfExists(doc.localCachedPath)
            if (cachedFile == null && doc.driveFileId != null) {
                val downloadResult = downloadDocumentToCache(doc)
                if (downloadResult.isFailure) return downloadResult.map { }
            }
            val refreshed = documentDao.getById(documentId) ?: doc
            documentDao.update(refreshed.copy(isOfflineAvailable = true))
        } else {
            documentDao.update(doc.copy(isOfflineAvailable = false))
        }
        return Result.success(Unit)
    }

    suspend fun ensureLocalFileForViewing(documentId: String): Result<File> {
        val doc = documentDao.getById(documentId)
            ?: return Result.failure(IllegalStateException("Dokumen tidak ditemukan."))
        val existing = localFileCache.getFileIfExists(doc.localCachedPath)
        if (existing != null) return Result.success(existing)

        if (doc.driveFileId == null) {
            return Result.failure(IllegalStateException("Berkas lokal belum tersedia dan belum terunggah ke Drive."))
        }
        return downloadDocumentToCache(doc)
    }

    suspend fun mergeDocumentsToPdf(
        documentIds: List<String>,
        outputTitle: String,
        targetCategoryId: String?,
        saveToVault: Boolean
    ): Result<MergePdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (documentIds.size < 2) {
                throw IllegalArgumentException("Pilih minimal 2 dokumen untuk digabungkan.")
            }
            val cleanTitle = outputTitle.trim().ifBlank { "Gabungan Dokumen" }
            val resolvedPairs = mutableListOf<Pair<DocumentEntity, File>>()
            for (docId in documentIds) {
                val doc = documentDao.getById(docId)
                    ?: throw IllegalStateException("Sebagian dokumen tidak ditemukan.")
                val localFile = ensureLocalFileForViewing(docId).getOrThrow()
                resolvedPairs.add(doc to localFile)
            }

            val tempOut = localFileCache.createTempMergedPdfFile(cleanTitle)
            val merged = PdfMergeHelper.mergeToPdf(resolvedPairs, tempOut).getOrThrow()

            val savedDocId = if (saveToVault) {
                val resolvedCategoryId = targetCategoryId?.takeIf { it.isNotBlank() }
                    ?: resolvedPairs.first().first.categoryId
                val sharedOwner = resolvedPairs
                    .mapNotNull { it.first.ownerTag.trim().takeIf(String::isNotEmpty) }
                    .distinct()
                    .singleOrNull()
                    .orEmpty()
                val sourceNames = resolvedPairs.joinToString(", ") { it.first.name }
                val saved = addDocument(
                    name = cleanTitle,
                    categoryId = resolvedCategoryId,
                    documentNumber = "",
                    expiryDateMillis = null,
                    sourceUri = Uri.fromFile(merged.file),
                    preferredMimeType = "application/pdf",
                    offlineAvailable = true,
                    ownerTag = sharedOwner,
                    notes = "PDF gabungan (${merged.pageCount} halaman) dari: $sourceNames"
                )
                saved.id
            } else {
                null
            }

            MergePdfResult(
                file = merged.file,
                pageCount = merged.pageCount,
                sizeBytes = merged.sizeBytes,
                title = cleanTitle,
                savedDocumentId = savedDocId
            )
        }
    }

    private suspend fun downloadDocumentToCache(doc: DocumentEntity): Result<File> = withContext(Dispatchers.IO) {
        val driveId = doc.driveFileId
            ?: return@withContext Result.failure(IllegalStateException("ID Google Drive tidak ditemukan."))
        if (!networkMonitor.checkCurrentConnectivity()) {
            return@withContext Result.failure(IllegalStateException("Tidak ada koneksi internet untuk mengunduh berkas."))
        }
        val token = authManager.refreshDriveTokenSilently()
            ?: return@withContext Result.failure(IllegalStateException("Sesi Google Drive berakhir. Silakan masuk ulang."))

        runCatching {
            val response = driveApi.downloadFile(driveId)
            if (!response.isSuccessful) {
                throw IllegalStateException("Gagal mengunduh dari Google Drive (HTTP ${response.code()}).")
            }
            val body = response.body() ?: throw IllegalStateException("Isi berkas kosong.")
            val cached = localFileCache.saveStreamToCache(doc.id, doc.mimeType, body.byteStream())
            val localFile = File(cached.path)
            val extractedOcr = if (doc.ocrText.isBlank()) {
                DocumentOcrExtractor.extractFullTextFromFile(
                    context = context,
                    file = localFile,
                    mimeType = doc.mimeType
                ).getOrDefault("")
            } else {
                doc.ocrText
            }
            documentDao.update(
                doc.copy(
                    localCachedPath = cached.path,
                    fileSizeBytes = cached.sizeBytes,
                    ocrText = extractedOcr
                )
            )
            localFile
        }
    }

    suspend fun indexUnindexedLocalDocuments(forceAll: Boolean = false): Int = withContext(Dispatchers.IO) {
        val docs = documentDao.getActiveOnce()
        var indexedCount = 0
        for (doc in docs) {
            if (!forceAll && doc.ocrText.isNotBlank()) continue
            val file = localFileCache.getFileIfExists(doc.localCachedPath) ?: continue
            val extracted = DocumentOcrExtractor.extractFullTextFromFile(
                context = context,
                file = file,
                mimeType = doc.mimeType
            ).getOrNull()
            if (!extracted.isNullOrBlank()) {
                documentDao.updateOcrText(doc.id, extracted)
                indexedCount++
            }
        }
        indexedCount
    }

    suspend fun moveToTrash(documentId: String) {
        val existing = documentDao.getById(documentId) ?: return
        val now = System.currentTimeMillis()
        documentDao.update(
            existing.copy(
                isTrashed = true,
                trashedAtMillis = now,
                modifiedTimeMillis = now,
                syncStatus = if (existing.driveFileId == null) SyncStatus.PENDING_UPLOAD else SyncStatus.PENDING_UPDATE
            )
        )
        scheduleOrSyncNow()
    }

    suspend fun restoreFromTrash(documentId: String) {
        val existing = documentDao.getById(documentId) ?: return
        val now = System.currentTimeMillis()
        documentDao.update(
            existing.copy(
                isTrashed = false,
                trashedAtMillis = null,
                modifiedTimeMillis = now,
                syncStatus = if (existing.driveFileId == null) SyncStatus.PENDING_UPLOAD else SyncStatus.PENDING_UPDATE
            )
        )
        scheduleOrSyncNow()
    }

    suspend fun deletePermanently(documentId: String) {
        val existing = documentDao.getById(documentId) ?: return
        localFileCache.deleteCachedFile(existing.localCachedPath)
        if (existing.driveFileId != null) {
            if (networkMonitor.checkCurrentConnectivity() && authManager.refreshDriveTokenSilently() != null) {
                val resp = runCatching { driveApi.deleteFile(existing.driveFileId) }.getOrNull()
                if (resp != null && (resp.isSuccessful || resp.code() == 404)) {
                    documentDao.deleteById(documentId)
                    return
                }
            }
            // Queue pending permanent delete for online sync
            documentDao.update(
                existing.copy(
                    isTrashed = true,
                    syncStatus = SyncStatus.PENDING_DELETE
                )
            )
            workScheduler.enqueueImmediateSync()
        } else {
            documentDao.deleteById(documentId)
        }
    }

    suspend fun resolveConflict(documentId: String, keepLocal: Boolean): SyncResult {
        val doc = documentDao.getById(documentId) ?: return SyncResult.Success(0, 0)
        if (!networkMonitor.checkCurrentConnectivity()) return SyncResult.Offline
        if (authManager.refreshDriveTokenSilently() == null) return SyncResult.NeedsAuth

        return if (keepLocal) {
            // Force push local version over remote
            val remoteMeta = doc.driveFileId?.let {
                runCatching { driveApi.getFileMetadata(it).body() }.getOrNull()
            }
            val baseRemoteMillis = Formatters.parseIso8601ToMillis(remoteMeta?.modifiedTime)
            documentDao.update(
                doc.copy(
                    driveModifiedTimeMillis = maxOf(doc.driveModifiedTimeMillis, baseRemoteMillis),
                    conflictRemoteModifiedTimeMillis = null,
                    syncStatus = SyncStatus.PENDING_UPDATE
                )
            )
            syncWithDrive()
        } else {
            // Pull remote metadata & download file
            val driveId = doc.driveFileId ?: return SyncResult.Success(0, 0)
            val remoteResp = driveApi.getFileMetadata(driveId)
            val remote = remoteResp.body()
                ?: return SyncResult.Error("Gagal mengambil versi Google Drive.")
            val folderId = ensureVaultFolderExists()
            val remoteFiles = runCatching { listAllFilesInFolder(folderId) }.getOrDefault(emptyList())
            val metadataFile = remoteFiles
                .filter { DriveMetadataSyncCodec.isMetadataIndexFile(it) }
                .maxByOrNull { Formatters.parseIso8601ToMillis(it.modifiedTime) }
            val remoteIndex = metadataFile?.let { downloadMetadataIndex(it.id) }
            val meta = remoteIndex?.documents?.firstOrNull {
                it.driveFileId == driveId || it.id == doc.id
            }
            val remoteModified = Formatters.parseIso8601ToMillis(remote.modifiedTime)
            val appProps = remote.appProperties.orEmpty()
            val updated = doc.copy(
                name = meta?.name?.takeIf { it.isNotBlank() } ?: remote.name,
                categoryId = meta?.categoryId?.takeIf { it.isNotBlank() }
                    ?: appProps["categoryId"]?.takeIf { it.isNotBlank() }
                    ?: doc.categoryId,
                documentNumber = meta?.documentNumber
                    ?: doc.documentNumber.ifBlank { appProps["docNumber"].orEmpty() },
                expiryDateMillis = meta?.expiryDateMillis
                    ?: appProps["expiryDateMillis"]?.toLongOrNull()
                    ?: doc.expiryDateMillis,
                ownerTag = meta?.ownerTag
                    ?: doc.ownerTag.ifBlank { appProps["ownerTag"].orEmpty() },
                notes = meta?.notes
                    ?: doc.notes.ifBlank { appProps["notes"].orEmpty() },
                alias = meta?.alias
                    ?: doc.alias.ifBlank { appProps["alias"].orEmpty() },
                sortOrder = meta?.sortOrder ?: doc.sortOrder,
                modifiedTimeMillis = maxOf(remoteModified, meta?.modifiedTimeMillis ?: 0L),
                driveModifiedTimeMillis = remoteModified,
                conflictRemoteModifiedTimeMillis = null,
                syncStatus = SyncStatus.SYNCED,
                isTrashed = remote.trashed == true
            )
            documentDao.update(updated)
            if (doc.isOfflineAvailable) {
                downloadDocumentToCache(updated)
            }
            SyncResult.Success(1, 0)
        }
    }

    suspend fun syncWithDrive(): SyncResult = syncMutex.withLock {
        if (!networkMonitor.checkCurrentConnectivity()) return@withLock SyncResult.Offline
        val token = authManager.refreshDriveTokenSilently()
        if (token.isNullOrBlank()) return@withLock SyncResult.NeedsAuth

        return@withLock withContext(Dispatchers.IO) {
            try {
                ensureDefaultCategories()
                val folderId = ensureVaultFolderExists()
                var syncedCount = 0
                var conflictCount = 0

                // 1. Clean up expired trashed docs (>= 30 days)
                val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(TRASH_RETENTION_DAYS)
                val expiredTrash = documentDao.getExpiredTrashedDocuments(cutoff)
                for (expired in expiredTrash) {
                    if (expired.driveFileId != null) {
                        runCatching { driveApi.deleteFile(expired.driveFileId) }
                    }
                    localFileCache.deleteCachedFile(expired.localCachedPath)
                    documentDao.deleteById(expired.id)
                }

                // 2. Push pending local changes
                val pendingDocs = documentDao.getPendingSyncDocuments()
                for (doc in pendingDocs) {
                    when (doc.syncStatus) {
                        SyncStatus.PENDING_DELETE -> {
                            val driveId = doc.driveFileId
                            if (driveId != null) {
                                val resp = driveApi.deleteFile(driveId)
                                if (resp.isSuccessful || resp.code() == 404) {
                                    documentDao.deleteById(doc.id)
                                    syncedCount++
                                }
                            } else {
                                documentDao.deleteById(doc.id)
                            }
                        }
                        SyncStatus.PENDING_UPLOAD -> {
                            val uploaded = uploadNewDocumentToDrive(doc, folderId)
                            if (uploaded != null) {
                                val remoteModified = Formatters.parseIso8601ToMillis(uploaded.modifiedTime)
                                documentDao.update(
                                    doc.copy(
                                        driveFileId = uploaded.id,
                                        driveModifiedTimeMillis = remoteModified,
                                        syncStatus = SyncStatus.SYNCED,
                                        conflictRemoteModifiedTimeMillis = null
                                    )
                                )
                                syncedCount++
                            }
                        }
                        SyncStatus.PENDING_UPDATE -> {
                            val driveId = doc.driveFileId
                            if (driveId == null) {
                                val uploaded = uploadNewDocumentToDrive(doc, folderId)
                                if (uploaded != null) {
                                    val remoteModified = Formatters.parseIso8601ToMillis(uploaded.modifiedTime)
                                    documentDao.update(
                                        doc.copy(
                                            driveFileId = uploaded.id,
                                            driveModifiedTimeMillis = remoteModified,
                                            syncStatus = SyncStatus.SYNCED
                                        )
                                    )
                                    syncedCount++
                                }
                            } else {
                                // Check remote modifiedTime for conflict detection
                                val remoteResp = driveApi.getFileMetadata(driveId)
                                if (remoteResp.isSuccessful) {
                                    val remoteDto = remoteResp.body()
                                    val remoteMod = Formatters.parseIso8601ToMillis(remoteDto?.modifiedTime)
                                    if (doc.driveModifiedTimeMillis > 0L && remoteMod > doc.driveModifiedTimeMillis) {
                                        documentDao.update(
                                            doc.copy(
                                                syncStatus = SyncStatus.CONFLICT,
                                                conflictRemoteModifiedTimeMillis = remoteMod
                                            )
                                        )
                                        conflictCount++
                                        continue
                                    }
                                }
                                val patched = pushDocumentUpdateToDrive(doc)
                                if (patched != null) {
                                    val remoteModified = Formatters.parseIso8601ToMillis(patched.modifiedTime)
                                    documentDao.update(
                                        doc.copy(
                                            driveModifiedTimeMillis = remoteModified,
                                            syncStatus = SyncStatus.SYNCED,
                                            conflictRemoteModifiedTimeMillis = null
                                        )
                                    )
                                    syncedCount++
                                }
                            }
                        }
                        SyncStatus.CONFLICT -> conflictCount++
                        SyncStatus.SYNCED -> Unit
                    }
                }

                // 3. List remote files in "Arzipku Vault" & read full metadata index
                val remoteFiles = listAllFilesInFolder(folderId)
                val metadataFiles = remoteFiles
                    .filter { DriveMetadataSyncCodec.isMetadataIndexFile(it) && it.trashed != true }
                    .sortedByDescending { Formatters.parseIso8601ToMillis(it.modifiedTime) }
                val primaryMetadataFile = metadataFiles.firstOrNull()
                val remoteIndex = primaryMetadataFile?.let { downloadMetadataIndex(it.id) }
                val remoteMetaByDriveId = remoteIndex?.documents
                    ?.mapNotNull { dto -> dto.driveFileId?.takeIf { it.isNotBlank() }?.let { it to dto } }
                    ?.toMap()
                    .orEmpty()
                val remoteMetaByDocId = remoteIndex?.documents
                    ?.associateBy { it.id }
                    .orEmpty()

                val prefs = preferencesManager.preferencesFlow.first()
                if (remoteIndex != null && remoteIndex.categories.isNotEmpty()) {
                    mergeRemoteCategories(
                        remoteIndex = remoteIndex,
                        localMetadataUpdatedAtMillis = prefs.localMetadataUpdatedAtMillis
                    )
                }

                // 4. Pull remote document files in "Arzipku Vault"
                val remoteDocFiles = remoteFiles.filterNot { DriveMetadataSyncCodec.isMetadataIndexFile(it) }
                for (remote in remoteDocFiles) {
                    val localByDrive = documentDao.getByDriveFileId(remote.id)
                    val appProps = remote.appProperties.orEmpty()
                    val localByAppId = appProps["arzipkuId"]?.let { documentDao.getById(it) }
                    val local = localByDrive ?: localByAppId
                    val meta = remoteMetaByDriveId[remote.id]
                        ?: appProps["arzipkuId"]?.let { remoteMetaByDocId[it] }

                    if (local == null) {
                        val newDoc = DriveMetadataSyncCodec.createNewLocalDocumentFromRemote(
                            remote = remote,
                            meta = meta
                        )
                        // Ensure category referenced by pulled doc exists locally if present in remote index
                        if (categoryDao.getById(newDoc.categoryId) == null) {
                            remoteIndex?.categories
                                ?.firstOrNull { it.id == newDoc.categoryId }
                                ?.let { categoryDao.insert(it.toEntity()) }
                        }
                        documentDao.insert(newDoc)
                        syncedCount++
                    } else {
                        val merged = DriveMetadataSyncCodec.mergeRemoteIntoExistingDocument(
                            local = local,
                            remote = remote,
                            meta = meta
                        )
                        if (merged != null) {
                            if (categoryDao.getById(merged.categoryId) == null) {
                                remoteIndex?.categories
                                    ?.firstOrNull { it.id == merged.categoryId }
                                    ?.let { categoryDao.insert(it.toEntity()) }
                            }
                            documentDao.update(merged)
                            syncedCount++
                        }
                    }
                }

                // 5. Push updated full metadata index (.arzipku_vault_meta.json) when needed
                val latestCategories = categoryDao.getAllOnce()
                val latestDocuments = documentDao.getAllOnce()
                if (primaryMetadataFile == null ||
                    DriveMetadataSyncCodec.hasIndexChanged(remoteIndex, latestCategories, latestDocuments)
                ) {
                    val newIndex = DriveMetadataSyncCodec.buildIndex(
                        categories = latestCategories,
                        documents = latestDocuments
                    )
                    uploadOrUpdateMetadataIndex(
                        folderId = folderId,
                        existingFileId = primaryMetadataFile?.id,
                        index = newIndex
                    )
                }
                if (metadataFiles.size > 1) {
                    metadataFiles.drop(1).forEach { duplicate ->
                        runCatching { driveApi.deleteFile(duplicate.id) }
                    }
                }

                preferencesManager.updateLastSyncMillis(System.currentTimeMillis())
                SyncResult.Success(syncedCount, conflictCount)
            } catch (e: Exception) {
                SyncResult.Error("Sinkronisasi gagal: ${e.localizedMessage ?: "Periksa koneksi internet Anda."}")
            }
        }
    }

    private suspend fun listAllFilesInFolder(folderId: String): List<DriveFileDto> {
        val collected = mutableListOf<DriveFileDto>()
        var pageToken: String? = null
        do {
            val resp = driveApi.listFiles(
                query = "'$folderId' in parents and mimeType != '$FOLDER_MIME'",
                pageToken = pageToken
            )
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gagal membaca daftar berkas Google Drive (HTTP ${resp.code()}).")
            }
            val body = resp.body()
            collected.addAll(body?.files.orEmpty())
            pageToken = body?.nextPageToken?.takeIf { it.isNotBlank() }
        } while (pageToken != null)
        return collected
    }

    private suspend fun downloadMetadataIndex(fileId: String): DriveVaultMetadataIndex? {
        return runCatching {
            val resp = driveApi.downloadFile(fileId)
            if (!resp.isSuccessful) return null
            val raw = resp.body()?.use { it.string() } ?: return null
            json.decodeFromString<DriveVaultMetadataIndex>(raw)
        }.getOrNull()
    }

    private suspend fun uploadOrUpdateMetadataIndex(
        folderId: String,
        existingFileId: String?,
        index: DriveVaultMetadataIndex
    ) {
        val payloadString = json.encodeToString(index)
        val fileBody = payloadString.toRequestBody(DriveMetadataSyncCodec.METADATA_INDEX_MIME.toMediaType())
        val filePart = MultipartBody.Part.createFormData(
            "file",
            DriveMetadataSyncCodec.METADATA_INDEX_FILENAME,
            fileBody
        )
        val metadataJson = JSONObject().apply {
            put("name", DriveMetadataSyncCodec.METADATA_INDEX_FILENAME)
            if (existingFileId == null) {
                put("parents", org.json.JSONArray(listOf(folderId)))
            }
            put("mimeType", DriveMetadataSyncCodec.METADATA_INDEX_MIME)
            put("appProperties", JSONObject().apply {
                put("arzipkuType", DriveMetadataSyncCodec.METADATA_INDEX_TYPE)
                put("schemaVersion", index.schemaVersion.toString())
            })
        }.toString()
        val metadataPart = metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType())

        val resp = if (existingFileId == null) {
            driveApi.uploadMultipart(metadataPart, filePart)
        } else {
            driveApi.updateMultipart(existingFileId, metadataPart, filePart)
        }
        if (!resp.isSuccessful) {
            throw IllegalStateException("Gagal menyinkronkan indeks metadata Arzipku (HTTP ${resp.code()}).")
        }
    }

    private suspend fun mergeRemoteCategories(
        remoteIndex: DriveVaultMetadataIndex,
        localMetadataUpdatedAtMillis: Long
    ) {
        val remoteIsAuthoritative = localMetadataUpdatedAtMillis == 0L ||
            remoteIndex.updatedAtMillis > localMetadataUpdatedAtMillis
        if (!remoteIsAuthoritative) return

        val existingById = categoryDao.getAllOnce().associateBy { it.id }.toMutableMap()
        val orderedRemote = remoteIndex.categories.sortedBy { if (it.parentCategoryId == null) 0 else 1 }
        for (remoteCat in orderedRemote) {
            val localCat = existingById[remoteCat.id]
            if (localCat == null) {
                val inserted = remoteCat.toEntity()
                categoryDao.insert(inserted)
                existingById[inserted.id] = inserted
            } else {
                val allCats = existingById.values.toList()
                val candidateParent = remoteCat.parentCategoryId?.takeIf { pid ->
                    pid.isNotBlank() && pid != localCat.id && existingById.containsKey(pid)
                }
                val safeParent = if (wouldCreateCycle(allCats, localCat.id, candidateParent)) {
                    localCat.parentCategoryId
                } else {
                    candidateParent
                }
                val updated = localCat.copy(
                    name = remoteCat.name,
                    iconKey = remoteCat.iconKey,
                    colorHex = remoteCat.colorHex,
                    sortOrder = remoteCat.sortOrder,
                    showTimeline = remoteCat.showTimeline,
                    parentCategoryId = safeParent
                )
                if (updated != localCat) {
                    categoryDao.update(updated)
                    existingById[updated.id] = updated
                }
            }
        }
    }

    private suspend fun ensureVaultFolderExists(): String {
        val savedId = preferencesManager.preferencesFlow.first().driveVaultFolderId
        if (!savedId.isNullOrBlank()) {
            val check = runCatching { driveApi.getFileMetadata(savedId) }.getOrNull()
            if (check?.isSuccessful == true && check.body()?.trashed != true) {
                return savedId
            }
        }

        val searchResp = driveApi.listFiles(
            query = "name = '$VAULT_FOLDER_NAME' and mimeType = '$FOLDER_MIME' and trashed = false"
        )
        val existing = searchResp.body()?.files?.firstOrNull()
        if (existing != null) {
            preferencesManager.setDriveFolderId(existing.id)
            return existing.id
        }

        val createResp = driveApi.createFolder(DriveFolderCreateRequest(name = VAULT_FOLDER_NAME))
        val created = createResp.body()
            ?: throw IllegalStateException("Tidak dapat membuat folder Arzipku Vault di Google Drive.")
        preferencesManager.setDriveFolderId(created.id)
        return created.id
    }

    private suspend fun uploadNewDocumentToDrive(doc: DocumentEntity, folderId: String): DriveFileDto? {
        val file = localFileCache.getFileIfExists(doc.localCachedPath) ?: return null
        val metadataJson = JSONObject().apply {
            put("name", doc.name)
            put("parents", org.json.JSONArray(listOf(folderId)))
            put("appProperties", JSONObject().apply {
                put("arzipkuId", doc.id)
                put("categoryId", doc.categoryId)
                put("docNumber", truncateUtf8(doc.documentNumber, 96))
                put("expiryDateMillis", doc.expiryDateMillis?.toString() ?: "")
                put("version", doc.currentVersion.toString())
                put("ownerTag", truncateUtf8(doc.ownerTag, 96))
                put("notes", truncateUtf8(doc.notes, 96))
                put("alias", truncateUtf8(doc.alias, 96))
            })
        }.toString()

        val metadataPart = metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType())
        val fileBody = file.asRequestBody(doc.mimeType.toMediaType())
        val filePart = MultipartBody.Part.createFormData("file", file.name, fileBody)
        val resp = driveApi.uploadMultipart(metadataPart, filePart)
        return if (resp.isSuccessful) resp.body() else null
    }

    private suspend fun pushDocumentUpdateToDrive(doc: DocumentEntity): DriveFileDto? {
        val driveId = doc.driveFileId ?: return null
        val appProps = mapOf(
            "arzipkuId" to doc.id,
            "categoryId" to doc.categoryId,
            "docNumber" to truncateUtf8(doc.documentNumber, 96),
            "expiryDateMillis" to (doc.expiryDateMillis?.toString() ?: ""),
            "version" to doc.currentVersion.toString(),
            "ownerTag" to truncateUtf8(doc.ownerTag, 96),
            "notes" to truncateUtf8(doc.notes, 96),
            "alias" to truncateUtf8(doc.alias, 96)
        )
        val cachedFile = localFileCache.getFileIfExists(doc.localCachedPath)
        return if (cachedFile != null) {
            val metadataJson = JSONObject().apply {
                put("name", doc.name)
                put("trashed", doc.isTrashed)
                put("appProperties", JSONObject(appProps))
            }.toString()
            val metadataPart = metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType())
            val filePart = MultipartBody.Part.createFormData(
                "file",
                cachedFile.name,
                cachedFile.asRequestBody(doc.mimeType.toMediaType())
            )
            val resp = driveApi.updateMultipart(driveId, metadataPart, filePart)
            if (resp.isSuccessful) resp.body() else null
        } else {
            val resp = driveApi.patchMetadata(
                driveId,
                DriveMetadataPatchRequest(
                    name = doc.name,
                    trashed = doc.isTrashed,
                    appProperties = appProps
                )
            )
            if (resp.isSuccessful) resp.body() else null
        }
    }

    suspend fun exportVaultBackup(targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val categories = categoryDao.getAllOnce().map {
                BackupCategoryDto(it.id, it.name, it.iconKey, it.colorHex, it.isDefault, it.parentCategoryId)
            }
            val documents = documentDao.getAllOnce().map {
                BackupDocumentDto(
                    id = it.id,
                    driveFileId = it.driveFileId,
                    name = it.name,
                    categoryId = it.categoryId,
                    maskedNumber = Formatters.maskDocumentNumber(it.documentNumber),
                    mimeType = it.mimeType,
                    expiryDateMillis = it.expiryDateMillis,
                    modifiedTimeMillis = it.modifiedTimeMillis,
                    currentVersion = it.currentVersion,
                    isTrashed = it.isTrashed,
                    ownerTag = it.ownerTag,
                    notes = it.notes,
                    alias = it.alias
                )
            }
            val payload = VaultBackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                categories = categories,
                documents = documents
            )
            val jsonString = json.encodeToString(payload)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(jsonString.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Gagal membuka berkas cadangan tujuan.")
        }
    }

    suspend fun clearLocalVaultOnSignOut(wipeLocalDatabase: Boolean) {
        authManager.signOut()
        if (wipeLocalDatabase) {
            localFileCache.clearAllCachedFiles()
            documentDao.deleteAll()
        }
    }

    suspend fun listDocumentDrivePermissions(documentId: String): Result<List<DrivePermissionDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val driveId = ensureDocumentUploadedToDrive(documentId)
                listPermissionsByDriveId(driveId)
            }
        }

    suspend fun shareDocumentWithGmail(
        documentId: String,
        email: String,
        role: String
    ): Result<DrivePermissionDto> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = documentDao.getById(documentId)
                ?: throw IllegalStateException("Dokumen tidak ditemukan.")
            val driveId = ensureDocumentUploadedToDrive(documentId)
            createPermissionByDriveId(
                driveId = driveId,
                email = email,
                role = role,
                emailMessage = "Anda diberi akses ke dokumen \"${doc.name}\" melalui Arzipku."
            )
        }
    }

    suspend fun revokeDocumentDrivePermission(
        documentId: String,
        permissionId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val driveId = ensureDocumentUploadedToDrive(documentId)
            deletePermissionByDriveId(driveId, permissionId)
        }
    }

    suspend fun listVaultFolderPermissions(): Result<List<DrivePermissionDto>> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureDriveReady()
                val folderId = ensureVaultFolderExists()
                listPermissionsByDriveId(folderId)
            }
        }

    suspend fun shareVaultFolderWithGmail(
        email: String,
        role: String
    ): Result<DrivePermissionDto> = withContext(Dispatchers.IO) {
        runCatching {
            ensureDriveReady()
            val folderId = ensureVaultFolderExists()
            createPermissionByDriveId(
                driveId = folderId,
                email = email,
                role = role,
                emailMessage = "Anda diberi akses ke folder Brankas Arzipku di Google Drive."
            )
        }
    }

    suspend fun revokeVaultFolderPermission(permissionId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureDriveReady()
                val folderId = ensureVaultFolderExists()
                deletePermissionByDriveId(folderId, permissionId)
            }
        }

    private suspend fun ensureDriveReady() {
        if (!networkMonitor.checkCurrentConnectivity()) {
            throw IllegalStateException("Perlu koneksi internet untuk mengelola akses Google Drive.")
        }
        val token = authManager.refreshDriveTokenSilently()
        if (token.isNullOrBlank()) {
            throw IllegalStateException("Sesi Google Drive berakhir. Silakan masuk atau sinkronkan ulang.")
        }
    }

    private suspend fun ensureDocumentUploadedToDrive(documentId: String): String {
        ensureDriveReady()
        val doc = documentDao.getById(documentId)
            ?: throw IllegalStateException("Dokumen tidak ditemukan.")
        doc.driveFileId?.let { return it }

        val folderId = ensureVaultFolderExists()
        val uploaded = uploadNewDocumentToDrive(doc, folderId)
            ?: throw IllegalStateException("Berkas belum bisa diunggah ke Google Drive. Coba sinkronkan dulu.")
        val remoteModified = Formatters.parseIso8601ToMillis(uploaded.modifiedTime)
        documentDao.update(
            doc.copy(
                driveFileId = uploaded.id,
                driveModifiedTimeMillis = remoteModified,
                syncStatus = SyncStatus.SYNCED,
                conflictRemoteModifiedTimeMillis = null
            )
        )
        return uploaded.id
    }

    private suspend fun listPermissionsByDriveId(driveId: String): List<DrivePermissionDto> {
        val resp = driveApi.listPermissions(driveId)
        if (!resp.isSuccessful) {
            throw IllegalStateException("Gagal mengambil daftar akses Drive (HTTP ${resp.code()}).")
        }
        return resp.body()?.permissions.orEmpty()
    }

    private suspend fun createPermissionByDriveId(
        driveId: String,
        email: String,
        role: String,
        emailMessage: String
    ): DrivePermissionDto {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            throw IllegalArgumentException("Masukkan alamat Gmail yang valid.")
        }
        val safeRole = if (role == "writer") "writer" else "reader"
        val resp = driveApi.createPermission(
            fileId = driveId,
            body = DriveCreatePermissionRequest(
                type = "user",
                role = safeRole,
                emailAddress = cleanEmail
            ),
            sendNotificationEmail = true,
            emailMessage = emailMessage
        )
        if (!resp.isSuccessful) {
            val errMsg = when (resp.code()) {
                400 -> "Alamat email tidak valid atau tidak terdaftar sebagai akun Google."
                403 -> "Anda tidak memiliki izin membagikan berkas ini."
                404 -> "Berkas tidak ditemukan di Google Drive."
                else -> "Gagal membagikan akses Drive (HTTP ${resp.code()})."
            }
            throw IllegalStateException(errMsg)
        }
        return resp.body() ?: DrivePermissionDto(id = "", type = "user", role = safeRole, emailAddress = cleanEmail)
    }

    private suspend fun deletePermissionByDriveId(driveId: String, permissionId: String) {
        val resp = driveApi.deletePermission(driveId, permissionId)
        if (!resp.isSuccessful && resp.code() != 404) {
            throw IllegalStateException("Gagal mencabut akses Drive (HTTP ${resp.code()}).")
        }
    }

    private fun scheduleOrSyncNow() {
        workScheduler.enqueueImmediateSync()
    }

    private fun truncateUtf8(value: String, maxBytes: Int): String {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder()
        var currentBytes = 0
        for (ch in trimmed) {
            val charBytes = ch.toString().toByteArray(Charsets.UTF_8).size
            if (currentBytes + charBytes > maxBytes) break
            sb.append(ch)
            currentBytes += charBytes
        }
        return sb.toString()
    }
}
