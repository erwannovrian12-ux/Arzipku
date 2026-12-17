package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppAccentColor
import com.example.data.local.AppVisualStyle
import com.example.data.local.LocalFileCacheManager
import com.example.data.local.PreferencesManager
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.DocumentVersionEntity
import com.example.data.remote.AiChatMessage
import com.example.data.remote.AiChecklistResult
import com.example.data.remote.AiDocumentDraftAnalysis
import com.example.data.remote.AiSmartSearchResult
import com.example.data.remote.AiSummaryMode
import com.example.data.remote.AiTextUiState
import com.example.data.remote.AuthFlowResult
import com.example.data.remote.AuthManager
import com.example.data.remote.DrivePermissionDto
import com.example.data.remote.GeminiAiParser
import com.example.data.remote.GeminiAiService
import com.example.data.repository.MergePdfResult
import com.example.data.repository.SyncResult
import com.example.data.repository.VaultRepository
import com.example.security.VaultKeyManager
import com.example.util.Formatters
import com.example.util.NetworkMonitor
import com.example.worker.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

sealed interface VaultEvent {
    data class LaunchDriveConsent(val pendingIntent: android.app.PendingIntent) : VaultEvent
    data class ShowMessage(val message: String, val isError: Boolean = false) : VaultEvent
    data class OpenLocalFile(val file: File, val mimeType: String) : VaultEvent
    data class ShareLocalFile(val file: File, val mimeType: String, val title: String) : VaultEvent
    data class ShareViaWhatsApp(val file: File, val mimeType: String, val title: String) : VaultEvent
    data class OpenCalendarIntent(val intent: Intent) : VaultEvent
}

data class MergePdfUiState(
    val isMerging: Boolean = false,
    val result: MergePdfResult? = null,
    val errorMessage: String? = null
)

data class DriveSharingUiState(
    val targetLabel: String = "",
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val permissions: List<DrivePermissionDto> = emptyList(),
    val errorMessage: String? = null
)

data class AiDraftUiState(
    val isAnalyzing: Boolean = false,
    val result: AiDocumentDraftAnalysis? = null,
    val errorMessage: String? = null
)

data class AiDocumentDetailUiState(
    val documentId: String? = null,
    val summaryState: AiTextUiState = AiTextUiState.Idle,
    val isRefiningMetadata: Boolean = false,
    val refinedMetadata: AiDocumentDraftAnalysis? = null,
    val refineError: String? = null,
    val chatMessages: List<AiChatMessage> = emptyList(),
    val streamingChatReply: String = "",
    val isChatResponding: Boolean = false,
    val chatError: String? = null
)

data class AiSmartSearchUiState(
    val isSearching: Boolean = false,
    val result: AiSmartSearchResult? = null,
    val errorMessage: String? = null
)

data class AiChecklistUiState(
    val isChecking: Boolean = false,
    val purposeInput: String = "",
    val result: AiChecklistResult? = null,
    val errorMessage: String? = null
)

private data class StatusFlags(
    val isSyncing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val syncError: String? = null,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val isConfigMissing: Boolean = false,
    val isAppLocked: Boolean = false,
    val isIndexingOcr: Boolean = false,
    val needsDriveReauth: Boolean = false
)

private data class DocumentsFilterState(
    val categoryId: String? = null,
    val onlyExpiring: Boolean = false,
    val ownerTag: String? = null
)

data class VaultUiState(
    val preferences: UserPreferences = UserPreferences(),
    val isOnline: Boolean = true,
    val categories: List<CategoryEntity> = emptyList(),
    val activeDocuments: List<DocumentEntity> = emptyList(),
    val trashedDocuments: List<DocumentEntity> = emptyList(),
    val filterCategoryId: String? = null,
    val filterOnlyExpiring: Boolean = false,
    val filterOwnerTag: String? = null,
    val isSyncing: Boolean = false,
    val isInitialLoading: Boolean = true,
    val syncError: String? = null,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val isConfigMissing: Boolean = false,
    val isAppLocked: Boolean = false,
    val isIndexingOcr: Boolean = false,
    val needsDriveReauth: Boolean = false
) {
    val totalDocumentCount: Int get() = activeDocuments.size
    val totalCategoryCount: Int get() = categories.count { it.parentCategoryId == null }
    val renewalNeededCount: Int get() = activeDocuments.count { Formatters.needsRenewal(it) }
    val indexedOcrCount: Int get() = activeDocuments.count { it.ocrText.isNotBlank() }
    val unindexedLocalCount: Int get() = activeDocuments.count {
        it.ocrText.isBlank() && it.localCachedPath != null
    }
    val conflictCount: Int get() = activeDocuments.count {
        it.syncStatus == com.example.data.local.entity.SyncStatus.CONFLICT
    }
    val distinctOwnerTags: List<String> get() = activeDocuments
        .mapNotNull { it.ownerTag.trim().takeIf(String::isNotEmpty) }
        .distinct()
        .sorted()
}

@HiltViewModel
class VaultViewModel @Inject constructor(
    private val repository: VaultRepository,
    private val authManager: AuthManager,
    private val preferencesManager: PreferencesManager,
    private val localFileCache: LocalFileCacheManager,
    private val vaultKeyManager: VaultKeyManager,
    private val networkMonitor: NetworkMonitor,
    private val workScheduler: WorkScheduler,
    private val geminiAiService: GeminiAiService
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    private val _isInitialLoading = MutableStateFlow(true)
    private val _syncError = MutableStateFlow<String?>(null)
    private val _authLoading = MutableStateFlow(false)
    private val _authError = MutableStateFlow<String?>(null)
    private val _isConfigMissing = MutableStateFlow(false)
    private val _isAppLocked = MutableStateFlow(false)
    private val _isIndexingOcr = MutableStateFlow(false)
    private val _needsDriveReauth = MutableStateFlow(false)
    private val _documentsFilter = MutableStateFlow(DocumentsFilterState())

    private val _events = MutableSharedFlow<VaultEvent>()
    val events = _events.asSharedFlow()

    private val _sharingState = MutableStateFlow(DriveSharingUiState())
    val sharingState: StateFlow<DriveSharingUiState> = _sharingState

    private val _mergeState = MutableStateFlow(MergePdfUiState())
    val mergeState: StateFlow<MergePdfUiState> = _mergeState

    private val _aiDraftState = MutableStateFlow(AiDraftUiState())
    val aiDraftState: StateFlow<AiDraftUiState> = _aiDraftState

    private val _aiDetailState = MutableStateFlow(AiDocumentDetailUiState())
    val aiDetailState: StateFlow<AiDocumentDetailUiState> = _aiDetailState

    private val _aiSearchState = MutableStateFlow(AiSmartSearchUiState())
    val aiSearchState: StateFlow<AiSmartSearchUiState> = _aiSearchState

    private val _aiChecklistState = MutableStateFlow(AiChecklistUiState())
    val aiChecklistState: StateFlow<AiChecklistUiState> = _aiChecklistState

    private var aiSummaryJob: Job? = null
    private var aiChatJob: Job? = null
    private var aiDraftJob: Job? = null
    private var aiRefineJob: Job? = null
    private var aiSearchJob: Job? = null
    private var aiChecklistJob: Job? = null

    private val statusFlow: Flow<StatusFlags> = combine(
        _isSyncing,
        _isInitialLoading,
        _syncError,
        _authLoading,
        _authError
    ) { syncing, loading, syncErr, authLoad, authErr ->
        StatusFlags(
            isSyncing = syncing,
            isInitialLoading = loading,
            syncError = syncErr,
            authLoading = authLoad,
            authError = authErr
        )
    }.combine(_isConfigMissing) { flags, cfg ->
        flags.copy(isConfigMissing = cfg)
    }.combine(_isAppLocked) { flags, locked ->
        flags.copy(isAppLocked = locked)
    }.combine(_isIndexingOcr) { flags, indexing ->
        flags.copy(isIndexingOcr = indexing)
    }.combine(_needsDriveReauth) { flags, reauth ->
        flags.copy(needsDriveReauth = reauth)
    }

    private val dataFlow = combine(
        preferencesManager.preferencesFlow,
        networkMonitor.isOnline,
        repository.categoriesFlow,
        repository.activeDocumentsFlow,
        repository.trashedDocumentsFlow
    ) { prefs, online, categories, activeDocs, trashedDocs ->
        VaultUiState(
            preferences = prefs,
            isOnline = online,
            categories = categories,
            activeDocuments = activeDocs,
            trashedDocuments = trashedDocs
        )
    }

    val uiState: StateFlow<VaultUiState> = combine(
        dataFlow,
        statusFlow,
        _documentsFilter
    ) { base, flags, filter ->
        base.copy(
            filterCategoryId = filter.categoryId,
            filterOnlyExpiring = filter.onlyExpiring,
            filterOwnerTag = filter.ownerTag,
            isSyncing = flags.isSyncing,
            isInitialLoading = flags.isInitialLoading,
            syncError = flags.syncError,
            authLoading = flags.authLoading,
            authError = flags.authError,
            isConfigMissing = flags.isConfigMissing,
            isAppLocked = flags.isAppLocked,
            isIndexingOcr = flags.isIndexingOcr,
            needsDriveReauth = flags.needsDriveReauth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VaultUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategories()
            val prefs = preferencesManager.preferencesFlow.first()
            if (prefs.appLockEnabled && prefs.isSignedIn) {
                _isAppLocked.value = true
            }
            _isInitialLoading.value = false
            indexPendingOcrDocuments(forceAll = false, showFeedback = false)
            if (prefs.isSignedIn && networkMonitor.checkCurrentConnectivity()) {
                syncNow(silent = true)
            }
        }
    }

    fun observeDocument(id: String): Flow<DocumentEntity?> = repository.observeDocument(id)
    fun observeVersions(id: String): Flow<List<DocumentVersionEntity>> = repository.observeVersions(id)

    fun setDocumentsFilter(
        categoryId: String?,
        onlyExpiring: Boolean,
        ownerTag: String? = null
    ) {
        _documentsFilter.value = DocumentsFilterState(categoryId, onlyExpiring, ownerTag)
    }

    fun showMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(VaultEvent.ShowMessage(message, isError))
        }
    }

    fun unlockApp() {
        _isAppLocked.value = false
    }

    fun lockAppIfEnabled() {
        viewModelScope.launch {
            val prefs = preferencesManager.preferencesFlow.first()
            if (prefs.appLockEnabled && prefs.isSignedIn) {
                _isAppLocked.value = true
            }
        }
    }

    fun verifyPin(pin: String): Boolean {
        val prefs = uiState.value.preferences
        val hash = prefs.pinHash ?: return false
        val salt = prefs.pinSalt ?: return false
        val valid = vaultKeyManager.verifyPin(pin, salt, hash)
        if (valid) {
            _isAppLocked.value = false
        }
        return valid
    }

    fun signInWithGoogle(activity: FragmentActivity) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            _isConfigMissing.value = false
            when (val result = authManager.signInWithGoogle(activity)) {
                is AuthFlowResult.Success -> {
                    _authLoading.value = false
                    syncNow(silent = true)
                }
                is AuthFlowResult.NeedsDriveConsent -> {
                    _authLoading.value = false
                    _events.emit(VaultEvent.LaunchDriveConsent(result.pendingIntent))
                }
                AuthFlowResult.Cancelled -> {
                    _authLoading.value = false
                }
                is AuthFlowResult.Error -> {
                    _authLoading.value = false
                    _authError.value = result.message
                    _isConfigMissing.value = result.isConfigMissing
                }
            }
        }
    }

    fun reauthorizeDrive(activity: FragmentActivity) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            when (val result = authManager.reauthorizeDrive(activity)) {
                is AuthFlowResult.Success -> {
                    _needsDriveReauth.value = false
                    _events.emit(VaultEvent.ShowMessage("Izin Google Drive terverifikasi."))
                    syncNow(silent = false)
                }
                is AuthFlowResult.NeedsDriveConsent -> {
                    _isSyncing.value = false
                    _events.emit(VaultEvent.LaunchDriveConsent(result.pendingIntent))
                }
                AuthFlowResult.Cancelled -> {
                    _isSyncing.value = false
                }
                is AuthFlowResult.Error -> {
                    _isSyncing.value = false
                    _syncError.value = result.message
                }
            }
        }
    }

    fun handleDriveConsentResult(context: Context, data: Intent?) {
        viewModelScope.launch {
            val ok = authManager.handleDriveConsentResult(context, data)
            if (ok) {
                _authError.value = null
                _syncError.value = null
                _needsDriveReauth.value = false
                syncNow(silent = true)
            } else {
                _needsDriveReauth.value = true
                _authError.value = "Izin akses Google Drive dibatalkan. Aplikasi memerlukan izin drive.file untuk menyimpan dokumen Anda."
            }
        }
    }

    fun syncNow(silent: Boolean = false) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            when (val result = repository.syncWithDrive()) {
                is SyncResult.Success -> {
                    _needsDriveReauth.value = false
                    if (!silent) {
                        val msg = if (result.conflictCount > 0) {
                            "Sinkronisasi selesai (${result.conflictCount} konflik perlu ditinjau)."
                        } else {
                            "Brankas tersinkron dengan Google Drive."
                        }
                        _events.emit(VaultEvent.ShowMessage(msg))
                    }
                    workScheduler.triggerExpiryCheckNow()
                    indexPendingOcrDocuments(forceAll = false, showFeedback = false)
                }
                SyncResult.Offline -> {
                    if (!silent) {
                        _events.emit(VaultEvent.ShowMessage("Tidak ada koneksi internet. Bekerja dalam mode offline."))
                    }
                }
                SyncResult.NeedsAuth -> {
                    _needsDriveReauth.value = true
                    if (!silent) {
                        _syncError.value = "Sesi Google Drive kedaluwarsa. Ketuk untuk autentikasi ulang."
                    }
                }
                is SyncResult.Error -> {
                    _syncError.value = result.message
                }
            }
            _isSyncing.value = false
        }
    }

    fun indexPendingOcrDocuments(forceAll: Boolean = false, showFeedback: Boolean = true) {
        if (_isIndexingOcr.value) return
        viewModelScope.launch {
            _isIndexingOcr.value = true
            val count = runCatching {
                repository.indexUnindexedLocalDocuments(forceAll = forceAll)
            }.getOrDefault(0)
            _isIndexingOcr.value = false
            if (showFeedback) {
                val msg = if (count > 0) {
                    "$count dokumen berhasil diindeks untuk pencarian isi teks."
                } else {
                    "Semua dokumen lokal sudah terindeks."
                }
                _events.emit(VaultEvent.ShowMessage(msg))
            }
        }
    }

    fun createTempCameraFile(): File = localFileCache.createTempCameraFile()

    fun addDocument(
        name: String,
        categoryId: String,
        documentNumber: String,
        expiryDateMillis: Long?,
        sourceUri: Uri,
        preferredMimeType: String?,
        offlineAvailable: Boolean,
        ownerTag: String = "",
        notes: String = "",
        ocrText: String = "",
        alias: String = "",
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                repository.addDocument(
                    name = name,
                    categoryId = categoryId,
                    documentNumber = documentNumber,
                    expiryDateMillis = expiryDateMillis,
                    sourceUri = sourceUri,
                    preferredMimeType = preferredMimeType,
                    offlineAvailable = offlineAvailable,
                    ownerTag = ownerTag,
                    notes = notes,
                    ocrText = ocrText,
                    alias = alias
                )
            }.onSuccess {
                workScheduler.triggerExpiryCheckNow()
                _events.emit(VaultEvent.ShowMessage("Dokumen disimpan ke brankas."))
                onComplete()
            }.onFailure { e ->
                _events.emit(
                    VaultEvent.ShowMessage(
                        "Gagal menyimpan dokumen: ${e.localizedMessage ?: "Coba lagi"}",
                        isError = true
                    )
                )
            }
        }
    }

    fun addDocumentVersion(documentId: String, sourceUri: Uri, note: String, mimeType: String?) {
        viewModelScope.launch {
            runCatching {
                repository.addDocumentVersion(documentId, sourceUri, note, mimeType)
            }.onSuccess {
                _events.emit(VaultEvent.ShowMessage("Versi baru dokumen berhasil ditambahkan."))
            }.onFailure { e ->
                _events.emit(VaultEvent.ShowMessage("Gagal menambah versi: ${e.localizedMessage}", true))
            }
        }
    }

    fun updateDocumentMetadata(
        documentId: String,
        name: String,
        categoryId: String,
        documentNumber: String,
        expiryDateMillis: Long?,
        ownerTag: String = "",
        notes: String = "",
        alias: String = ""
    ) {
        viewModelScope.launch {
            repository.updateDocumentMetadata(
                documentId = documentId,
                name = name,
                categoryId = categoryId,
                documentNumber = documentNumber,
                expiryDateMillis = expiryDateMillis,
                ownerTag = ownerTag,
                notes = notes,
                alias = alias
            )
            workScheduler.triggerExpiryCheckNow()
            _events.emit(VaultEvent.ShowMessage("Perubahan dokumen disimpan."))
        }
    }

    fun updateDocumentAlias(documentId: String, alias: String) {
        viewModelScope.launch {
            repository.updateDocumentAlias(documentId, alias)
            val msg = if (alias.isBlank()) "Alias dokumen dihapus." else "Alias \"${alias.trim()}\" disimpan."
            _events.emit(VaultEvent.ShowMessage(msg))
        }
    }

    fun toggleOfflineAvailable(documentId: String, enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.toggleOfflineAvailable(documentId, enabled)
            if (res.isSuccess) {
                val msg = if (enabled) "Dokumen disimpan untuk akses offline." else "Mode offline dinonaktifkan."
                _events.emit(VaultEvent.ShowMessage(msg))
            } else {
                _events.emit(
                    VaultEvent.ShowMessage(
                        res.exceptionOrNull()?.localizedMessage ?: "Gagal mengunduh berkas offline.",
                        isError = true
                    )
                )
            }
        }
    }

    fun openDocumentFile(documentId: String, mimeType: String) {
        viewModelScope.launch {
            val res = repository.ensureLocalFileForViewing(documentId)
            res.onSuccess { file ->
                _events.emit(VaultEvent.OpenLocalFile(file, mimeType))
            }.onFailure { e ->
                _events.emit(VaultEvent.ShowMessage(e.localizedMessage ?: "Gagal membuka berkas.", true))
            }
        }
    }

    fun shareDocumentFile(document: DocumentEntity) {
        viewModelScope.launch {
            val res = repository.ensureLocalFileForViewing(document.id)
            res.onSuccess { file ->
                val namedFile = localFileCache.prepareNamedShareFile(file, document.name, document.mimeType)
                _events.emit(VaultEvent.ShareLocalFile(namedFile, document.mimeType, document.name))
            }.onFailure { e ->
                _events.emit(VaultEvent.ShowMessage(e.localizedMessage ?: "Gagal membagikan berkas.", true))
            }
        }
    }

    fun shareDocumentViaWhatsApp(document: DocumentEntity) {
        viewModelScope.launch {
            val res = repository.ensureLocalFileForViewing(document.id)
            res.onSuccess { file ->
                val namedFile = localFileCache.prepareNamedShareFile(file, document.name, document.mimeType)
                _events.emit(VaultEvent.ShareViaWhatsApp(namedFile, document.mimeType, document.name))
            }.onFailure { e ->
                _events.emit(VaultEvent.ShowMessage(e.localizedMessage ?: "Gagal mengirim ke WhatsApp.", true))
            }
        }
    }

    fun mergeDocumentsToPdf(
        documentIds: List<String>,
        outputTitle: String,
        targetCategoryId: String?,
        saveToVault: Boolean
    ) {
        if (_mergeState.value.isMerging) return
        viewModelScope.launch {
            _mergeState.value = MergePdfUiState(isMerging = true)
            repository.mergeDocumentsToPdf(
                documentIds = documentIds,
                outputTitle = outputTitle,
                targetCategoryId = targetCategoryId,
                saveToVault = saveToVault
            ).onSuccess { result ->
                _mergeState.value = MergePdfUiState(isMerging = false, result = result)
                if (result.savedDocumentId != null) {
                    _events.emit(VaultEvent.ShowMessage("PDF gabungan disimpan ke brankas."))
                }
            }.onFailure { e ->
                _mergeState.value = MergePdfUiState(
                    isMerging = false,
                    errorMessage = e.localizedMessage ?: "Gagal menggabungkan dokumen menjadi PDF."
                )
            }
        }
    }

    fun resetMergePdfState() {
        _mergeState.value = MergePdfUiState()
    }

    fun shareFileViaWhatsApp(file: File, title: String) {
        viewModelScope.launch {
            val namedFile = localFileCache.prepareNamedShareFile(file, title, "application/pdf")
            _events.emit(VaultEvent.ShareViaWhatsApp(namedFile, "application/pdf", title))
        }
    }

    fun sharePdfFileGeneric(file: File, title: String) {
        viewModelScope.launch {
            val namedFile = localFileCache.prepareNamedShareFile(file, title, "application/pdf")
            _events.emit(VaultEvent.ShareLocalFile(namedFile, "application/pdf", title))
        }
    }

    fun openPdfFileExternal(file: File) {
        viewModelScope.launch {
            _events.emit(VaultEvent.OpenLocalFile(file, "application/pdf"))
        }
    }

    fun saveDocumentToDevice(documentId: String, targetUri: Uri) {
        viewModelScope.launch {
            val fileRes = repository.ensureLocalFileForViewing(documentId)
            fileRes.onSuccess { file ->
                runCatching {
                    localFileCache.copyCacheToUri(file.absolutePath, targetUri)
                }.onSuccess {
                    _events.emit(VaultEvent.ShowMessage("Berkas berhasil disimpan ke perangkat."))
                }.onFailure { e ->
                    _events.emit(VaultEvent.ShowMessage(e.localizedMessage ?: "Gagal menyimpan berkas.", true))
                }
            }.onFailure { e ->
                _events.emit(VaultEvent.ShowMessage(e.localizedMessage ?: "Berkas tidak tersedia.", true))
            }
        }
    }

    fun addExpiryToCalendar(document: DocumentEntity) {
        viewModelScope.launch {
            val intent = Formatters.createGoogleCalendarExpiryIntent(document)
            if (intent != null) {
                _events.emit(VaultEvent.OpenCalendarIntent(intent))
            } else {
                _events.emit(VaultEvent.ShowMessage("Dokumen ini tidak memiliki masa berlaku."))
            }
        }
    }

    fun moveToTrash(documentId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.moveToTrash(documentId)
            _events.emit(VaultEvent.ShowMessage("Dokumen dipindahkan ke Sampah (disimpan 30 hari)."))
            onDone()
        }
    }

    fun restoreFromTrash(documentId: String) {
        viewModelScope.launch {
            repository.restoreFromTrash(documentId)
            _events.emit(VaultEvent.ShowMessage("Dokumen dipulihkan dari Sampah."))
        }
    }

    fun deletePermanently(documentId: String) {
        viewModelScope.launch {
            repository.deletePermanently(documentId)
            _events.emit(VaultEvent.ShowMessage("Dokumen dihapus permanen."))
        }
    }

    fun resolveConflict(documentId: String, keepLocal: Boolean) {
        viewModelScope.launch {
            _isSyncing.value = true
            when (val res = repository.resolveConflict(documentId, keepLocal)) {
                is SyncResult.Success -> _events.emit(VaultEvent.ShowMessage("Konflik dokumen diselesaikan."))
                SyncResult.Offline -> _events.emit(VaultEvent.ShowMessage("Perlu koneksi internet untuk menyelesaikan konflik.", true))
                SyncResult.NeedsAuth -> _events.emit(VaultEvent.ShowMessage("Autentikasi ulang Google Drive diperlukan.", true))
                is SyncResult.Error -> _events.emit(VaultEvent.ShowMessage(res.message, true))
            }
            _isSyncing.value = false
        }
    }

    fun addCategory(
        name: String,
        iconKey: String,
        colorHex: Long,
        parentCategoryId: String? = null
    ) {
        viewModelScope.launch {
            if (name.isBlank()) return@launch
            repository.addCategory(name, iconKey, colorHex, parentCategoryId)
            val label = if (parentCategoryId != null) "Subkategori" else "Kategori"
            _events.emit(VaultEvent.ShowMessage("$label \"$name\" ditambahkan."))
        }
    }

    fun updateCategory(category: CategoryEntity) {
        viewModelScope.launch {
            if (category.name.isBlank()) return@launch
            repository.updateCategory(category)
            _events.emit(VaultEvent.ShowMessage("Kategori diperbarui."))
        }
    }

    fun reorderCategories(orderedCategoryIds: List<String>) {
        viewModelScope.launch {
            if (orderedCategoryIds.isEmpty()) return@launch
            repository.reorderCategories(orderedCategoryIds)
            _events.emit(VaultEvent.ShowMessage("Peletakan kategori disimpan."))
        }
    }

    fun reorderDocumentsInCategory(categoryId: String, orderedDocumentIds: List<String>) {
        viewModelScope.launch {
            if (orderedDocumentIds.isEmpty()) return@launch
            repository.reorderDocumentsInCategory(categoryId, orderedDocumentIds)
            _events.emit(VaultEvent.ShowMessage("Urutan dokumen dalam kategori disimpan."))
        }
    }

    fun setCategoryShowTimeline(categoryId: String, showTimeline: Boolean) {
        viewModelScope.launch {
            repository.setCategoryShowTimeline(categoryId, showTimeline)
            val msg = if (showTimeline) "Garis timeline diaktifkan untuk kategori ini." else "Garis timeline dinonaktifkan."
            _events.emit(VaultEvent.ShowMessage(msg))
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            _events.emit(VaultEvent.ShowMessage("Kategori dihapus; dokumen dan subkategori dipindahkan dengan aman."))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun setAccentColor(color: AppAccentColor) {
        viewModelScope.launch { preferencesManager.setAccentColor(color) }
    }

    fun setVisualStyle(style: AppVisualStyle) {
        viewModelScope.launch { preferencesManager.setVisualStyle(style) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setAppLockEnabled(enabled) }
    }

    fun setPreferBiometric(prefer: Boolean) {
        viewModelScope.launch { preferencesManager.setPreferBiometric(prefer) }
    }

    fun setupPin(pin: String) {
        viewModelScope.launch {
            val salt = vaultKeyManager.generatePinSalt()
            val hash = vaultKeyManager.hashPin(pin, salt)
            preferencesManager.savePinCredentials(hash, salt)
            _events.emit(VaultEvent.ShowMessage("PIN keamanan 6 digit berhasil disimpan."))
        }
    }

    fun setBlockScreenshots(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setBlockScreenshots(enabled) }
    }

    fun exportBackup(targetUri: Uri) {
        viewModelScope.launch {
            repository.exportVaultBackup(targetUri)
                .onSuccess { _events.emit(VaultEvent.ShowMessage("Cadangan indeks brankas berhasil diekspor.")) }
                .onFailure { e ->
                    _events.emit(VaultEvent.ShowMessage("Gagal mengekspor cadangan: ${e.localizedMessage}", true))
                }
        }
    }

    fun signOut(wipeLocalCache: Boolean) {
        viewModelScope.launch {
            _isAppLocked.value = false
            repository.clearLocalVaultOnSignOut(wipeLocalCache)
            _events.emit(VaultEvent.ShowMessage("Anda telah keluar dari akun Google."))
        }
    }

    suspend fun loadFileForInAppViewer(documentId: String): Result<File> =
        repository.ensureLocalFileForViewing(documentId)

    fun loadDocumentPermissions(documentId: String, documentName: String) {
        viewModelScope.launch {
            _sharingState.value = DriveSharingUiState(
                targetLabel = documentName,
                isLoading = true
            )
            repository.listDocumentDrivePermissions(documentId)
                .onSuccess { list ->
                    _sharingState.value = _sharingState.value.copy(
                        isLoading = false,
                        permissions = list,
                        errorMessage = null
                    )
                }
                .onFailure { e ->
                    _sharingState.value = _sharingState.value.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Gagal memuat daftar akses Drive."
                    )
                }
        }
    }

    fun shareDocumentWithGmail(documentId: String, email: String, role: String) {
        viewModelScope.launch {
            _sharingState.value = _sharingState.value.copy(isSubmitting = true, errorMessage = null)
            repository.shareDocumentWithGmail(documentId, email, role)
                .onSuccess {
                    _events.emit(VaultEvent.ShowMessage("Akses Google Drive diberikan ke ${email.trim()}."))
                    repository.listDocumentDrivePermissions(documentId).onSuccess { list ->
                        _sharingState.value = _sharingState.value.copy(
                            isSubmitting = false,
                            permissions = list,
                            errorMessage = null
                        )
                    }.onFailure {
                        _sharingState.value = _sharingState.value.copy(isSubmitting = false)
                    }
                }
                .onFailure { e ->
                    _sharingState.value = _sharingState.value.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal membagikan akses."
                    )
                }
        }
    }

    fun revokeDocumentPermission(documentId: String, permissionId: String) {
        viewModelScope.launch {
            _sharingState.value = _sharingState.value.copy(isSubmitting = true, errorMessage = null)
            repository.revokeDocumentDrivePermission(documentId, permissionId)
                .onSuccess {
                    _events.emit(VaultEvent.ShowMessage("Akses Google Drive berhasil dicabut."))
                    val updated = _sharingState.value.permissions.filterNot { it.id == permissionId }
                    _sharingState.value = _sharingState.value.copy(
                        isSubmitting = false,
                        permissions = updated
                    )
                }
                .onFailure { e ->
                    _sharingState.value = _sharingState.value.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal mencabut akses."
                    )
                }
        }
    }

    fun loadVaultFolderPermissions() {
        viewModelScope.launch {
            _sharingState.value = DriveSharingUiState(
                targetLabel = "Folder Arzipku Vault",
                isLoading = true
            )
            repository.listVaultFolderPermissions()
                .onSuccess { list ->
                    _sharingState.value = _sharingState.value.copy(
                        isLoading = false,
                        permissions = list,
                        errorMessage = null
                    )
                }
                .onFailure { e ->
                    _sharingState.value = _sharingState.value.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Gagal memuat akses folder Drive."
                    )
                }
        }
    }

    fun shareVaultFolderWithGmail(email: String, role: String) {
        viewModelScope.launch {
            _sharingState.value = _sharingState.value.copy(isSubmitting = true, errorMessage = null)
            repository.shareVaultFolderWithGmail(email, role)
                .onSuccess {
                    _events.emit(VaultEvent.ShowMessage("Folder brankas dibagikan ke ${email.trim()}."))
                    repository.listVaultFolderPermissions().onSuccess { list ->
                        _sharingState.value = _sharingState.value.copy(
                            isSubmitting = false,
                            permissions = list,
                            errorMessage = null
                        )
                    }.onFailure {
                        _sharingState.value = _sharingState.value.copy(isSubmitting = false)
                    }
                }
                .onFailure { e ->
                    _sharingState.value = _sharingState.value.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal membagikan folder brankas."
                    )
                }
        }
    }

    fun revokeVaultFolderPermission(permissionId: String) {
        viewModelScope.launch {
            _sharingState.value = _sharingState.value.copy(isSubmitting = true, errorMessage = null)
            repository.revokeVaultFolderPermission(permissionId)
                .onSuccess {
                    _events.emit(VaultEvent.ShowMessage("Akses folder brankas berhasil dicabut."))
                    val updated = _sharingState.value.permissions.filterNot { it.id == permissionId }
                    _sharingState.value = _sharingState.value.copy(
                        isSubmitting = false,
                        permissions = updated
                    )
                }
                .onFailure { e ->
                    _sharingState.value = _sharingState.value.copy(
                        isSubmitting = false,
                        errorMessage = e.localizedMessage ?: "Gagal mencabut akses folder."
                    )
                }
        }
    }

    // --- Gemini AI Features ---

    private suspend fun resolveLocalFileForAi(document: DocumentEntity): File? {
        localFileCache.getFileIfExists(document.localCachedPath)?.let { return it }
        val cleanOcr = GeminiAiParser.stripAiTags(document.ocrText)
        if (cleanOcr.length >= 200) {
            return null
        }
        return repository.ensureLocalFileForViewing(document.id).getOrNull()
    }

    fun analyzeDraftWithAi(uri: Uri, mimeType: String?, ocrTextHint: String) {
        if (_aiDraftState.value.isAnalyzing) return
        aiDraftJob?.cancel()
        aiDraftJob = viewModelScope.launch {
            _aiDraftState.value = AiDraftUiState(isAnalyzing = true)
            val categories = uiState.value.categories
            geminiAiService.analyzeDocumentDraft(
                uri = uri,
                mimeType = mimeType,
                categories = categories,
                ocrTextHint = ocrTextHint
            ).onSuccess { analysis ->
                _aiDraftState.value = AiDraftUiState(isAnalyzing = false, result = analysis)
            }.onFailure { e ->
                _aiDraftState.value = AiDraftUiState(
                    isAnalyzing = false,
                    errorMessage = e.localizedMessage ?: "Gagal menganalisis berkas dengan Gemini AI."
                )
            }
        }
    }

    fun resetAiDraftState() {
        aiDraftJob?.cancel()
        _aiDraftState.value = AiDraftUiState()
    }

    fun prepareAiDetailForDocument(documentId: String) {
        if (_aiDetailState.value.documentId != documentId) {
            aiSummaryJob?.cancel()
            aiChatJob?.cancel()
            aiRefineJob?.cancel()
            _aiDetailState.value = AiDocumentDetailUiState(documentId = documentId)
        }
    }

    fun runDocumentAiSummary(document: DocumentEntity, mode: AiSummaryMode) {
        prepareAiDetailForDocument(document.id)
        aiSummaryJob?.cancel()
        aiSummaryJob = viewModelScope.launch {
            _aiDetailState.value = _aiDetailState.value.copy(summaryState = AiTextUiState.Loading)
            val localFile = resolveLocalFileForAi(document)
            geminiAiService.streamDocumentSummaryOrTranslation(
                document = document,
                localFile = localFile,
                mode = mode
            ).collect { state ->
                _aiDetailState.value = _aiDetailState.value.copy(summaryState = state)
            }
        }
    }

    fun clearDocumentAiSummary() {
        aiSummaryJob?.cancel()
        _aiDetailState.value = _aiDetailState.value.copy(summaryState = AiTextUiState.Idle)
    }

    fun refineDocumentMetadataWithAi(document: DocumentEntity) {
        prepareAiDetailForDocument(document.id)
        if (_aiDetailState.value.isRefiningMetadata) return
        aiRefineJob?.cancel()
        aiRefineJob = viewModelScope.launch {
            _aiDetailState.value = _aiDetailState.value.copy(
                isRefiningMetadata = true,
                refineError = null
            )
            val localFile = resolveLocalFileForAi(document)
            geminiAiService.analyzeExistingDocument(
                document = document,
                localFile = localFile,
                categories = uiState.value.categories
            ).onSuccess { analysis ->
                _aiDetailState.value = _aiDetailState.value.copy(
                    isRefiningMetadata = false,
                    refinedMetadata = analysis,
                    refineError = null
                )
            }.onFailure { e ->
                _aiDetailState.value = _aiDetailState.value.copy(
                    isRefiningMetadata = false,
                    refineError = e.localizedMessage ?: "Gagal merapikan metadata dengan Gemini AI."
                )
            }
        }
    }

    fun dismissRefinedMetadata() {
        _aiDetailState.value = _aiDetailState.value.copy(refinedMetadata = null, refineError = null)
    }

    fun applyRefinedMetadata(
        document: DocumentEntity,
        analysis: AiDocumentDraftAnalysis,
        applyTitle: Boolean = true,
        applyNumber: Boolean = true,
        applyNotes: Boolean = true,
        applyTags: Boolean = true
    ) {
        viewModelScope.launch {
            val newName = if (applyTitle && analysis.suggestedTitle.isNotBlank()) {
                analysis.suggestedTitle
            } else {
                document.name
            }
            val newAlias = document.alias.ifBlank { analysis.suggestedAlias }
            val newCat = analysis.suggestedCategoryId?.takeIf { id ->
                uiState.value.categories.any { it.id == id }
            } ?: document.categoryId
            val newNumber = if (applyNumber && analysis.documentNumber.isNotBlank()) {
                analysis.documentNumber
            } else {
                document.documentNumber
            }
            val newOwner = document.ownerTag.ifBlank { analysis.suggestedOwnerName }
            val newExpiry = when {
                document.expiryDateMillis != null -> document.expiryDateMillis
                analysis.isLifetime -> null
                else -> analysis.expiryDateMillis
            }
            val newNotes = if (applyNotes && analysis.suggestedNotes.isNotBlank()) {
                if (document.notes.isBlank()) analysis.suggestedNotes else "${document.notes}\n\n[Ringkasan AI]: ${analysis.suggestedNotes}"
            } else {
                document.notes
            }
            val newOcrText = if (applyTags && analysis.searchTags.isNotEmpty()) {
                GeminiAiParser.mergeAiTagsIntoOcrText(document.ocrText, analysis.searchTags)
            } else {
                document.ocrText
            }
            repository.updateDocumentMetadata(
                documentId = document.id,
                name = newName,
                categoryId = newCat,
                documentNumber = newNumber,
                expiryDateMillis = newExpiry,
                ownerTag = newOwner,
                notes = newNotes,
                alias = newAlias,
                ocrText = newOcrText
            )
            workScheduler.triggerExpiryCheckNow()
            _aiDetailState.value = _aiDetailState.value.copy(refinedMetadata = null, refineError = null)
            _events.emit(VaultEvent.ShowMessage("Metadata, nama file, & tag pencarian AI disimpan."))
        }
    }

    fun sendDocumentChatQuestion(document: DocumentEntity, question: String) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isBlank()) return
        prepareAiDetailForDocument(document.id)
        if (_aiDetailState.value.isChatResponding) return

        val priorHistory = _aiDetailState.value.chatMessages
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = cleanQuestion
        )
        _aiDetailState.value = _aiDetailState.value.copy(
            chatMessages = priorHistory + userMsg,
            streamingChatReply = "",
            isChatResponding = true,
            chatError = null
        )

        aiChatJob?.cancel()
        aiChatJob = viewModelScope.launch {
            val localFile = resolveLocalFileForAi(document)
            geminiAiService.streamDocumentChatReply(
                document = document,
                localFile = localFile,
                priorMessages = priorHistory,
                userQuestion = cleanQuestion
            ).collect { result ->
                result.onSuccess { (text, isFinal) ->
                    if (isFinal) {
                        val modelMsg = AiChatMessage(
                            id = UUID.randomUUID().toString(),
                            isUser = false,
                            text = text
                        )
                        _aiDetailState.value = _aiDetailState.value.copy(
                            chatMessages = _aiDetailState.value.chatMessages + modelMsg,
                            streamingChatReply = "",
                            isChatResponding = false,
                            chatError = null
                        )
                    } else {
                        _aiDetailState.value = _aiDetailState.value.copy(
                            streamingChatReply = text,
                            isChatResponding = true,
                            chatError = null
                        )
                    }
                }.onFailure { e ->
                    _aiDetailState.value = _aiDetailState.value.copy(
                        streamingChatReply = "",
                        isChatResponding = false,
                        chatError = e.localizedMessage ?: "Gagal menjawab pertanyaan."
                    )
                }
            }
        }
    }

    fun clearDocumentChat() {
        aiChatJob?.cancel()
        _aiDetailState.value = _aiDetailState.value.copy(
            chatMessages = emptyList(),
            streamingChatReply = "",
            isChatResponding = false,
            chatError = null
        )
    }

    fun runAiSmartSearch(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank() || _aiSearchState.value.isSearching) return
        aiSearchJob?.cancel()
        aiSearchJob = viewModelScope.launch {
            _aiSearchState.value = AiSmartSearchUiState(isSearching = true)
            val docs = uiState.value.activeDocuments
            val categoryMap = uiState.value.categories.associateBy { it.id }
            geminiAiService.smartSearchDocuments(
                query = cleanQuery,
                documents = docs,
                categoryMap = categoryMap
            ).onSuccess { result ->
                _aiSearchState.value = AiSmartSearchUiState(isSearching = false, result = result)
            }.onFailure { e ->
                _aiSearchState.value = AiSmartSearchUiState(
                    isSearching = false,
                    errorMessage = e.localizedMessage ?: "Pencarian pintar AI gagal."
                )
            }
        }
    }

    fun clearAiSmartSearch() {
        aiSearchJob?.cancel()
        _aiSearchState.value = AiSmartSearchUiState()
    }

    fun runAiDocumentChecklist(purpose: String) {
        val cleanPurpose = purpose.trim()
        if (cleanPurpose.isBlank() || _aiChecklistState.value.isChecking) return
        aiChecklistJob?.cancel()
        aiChecklistJob = viewModelScope.launch {
            _aiChecklistState.value = AiChecklistUiState(
                isChecking = true,
                purposeInput = cleanPurpose
            )
            val docs = uiState.value.activeDocuments
            val categoryMap = uiState.value.categories.associateBy { it.id }
            geminiAiService.checkDocumentChecklist(
                purpose = cleanPurpose,
                documents = docs,
                categoryMap = categoryMap
            ).onSuccess { result ->
                _aiChecklistState.value = AiChecklistUiState(
                    isChecking = false,
                    purposeInput = cleanPurpose,
                    result = result
                )
            }.onFailure { e ->
                _aiChecklistState.value = AiChecklistUiState(
                    isChecking = false,
                    purposeInput = cleanPurpose,
                    errorMessage = e.localizedMessage ?: "Gagal mengecek kelengkapan berkas."
                )
            }
        }
    }

    fun resetAiChecklist() {
        aiChecklistJob?.cancel()
        _aiChecklistState.value = AiChecklistUiState()
    }
}
