package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppVisualStyle
import com.example.data.local.DefaultCategories
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.repository.MergePdfResult
import com.example.ui.components.AiChecklistDialog
import com.example.ui.components.CategoryFormDialog
import com.example.ui.components.CategoryIconMapper
import com.example.ui.components.DocumentCard
import com.example.ui.components.DocumentReorderDialog
import com.example.ui.components.DocumentSkeletonList
import com.example.ui.components.ErrorRetryBanner
import com.example.ui.components.MergePdfDialog
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.components.categoryPathLabel
import com.example.ui.theme.ArzipkuStyleTokens
import com.example.ui.theme.ArzipkuStyledCard
import com.example.ui.theme.LocalAppVisualStyle
import com.example.ui.theme.PulsingSparkleIcon
import com.example.ui.theme.RotatingSyncIcon
import com.example.ui.viewmodel.AiChecklistUiState
import com.example.ui.viewmodel.AiSmartSearchUiState
import com.example.ui.viewmodel.MergePdfUiState
import com.example.ui.viewmodel.VaultUiState
import com.example.util.Formatters
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentsScreen(
    uiState: VaultUiState,
    bottomPadding: Dp,
    onFilterChanged: (categoryId: String?, onlyExpiring: Boolean, ownerTag: String?) -> Unit,
    onSyncNow: () -> Unit,
    onIndexOcrNow: () -> Unit,
    onOpenDocumentDetail: (String) -> Unit,
    onAddDocument: (String?) -> Unit,
    onReorderDocuments: (categoryId: String, orderedDocumentIds: List<String>) -> Unit,
    onToggleCategoryTimeline: (categoryId: String, showTimeline: Boolean) -> Unit,
    onUpdateDocumentAlias: (documentId: String, alias: String) -> Unit,
    onAddCategory: (String, String, Long, String?) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (String) -> Unit,
    mergeState: MergePdfUiState,
    onMergeDocumentsToPdf: (orderedIds: List<String>, outputTitle: String, targetCategoryId: String?, saveToVault: Boolean) -> Unit,
    onResetMergeState: () -> Unit,
    onShareMergedViaWhatsApp: (File, String) -> Unit,
    onShareMergedGeneric: (File, String) -> Unit,
    onOpenMergedPdf: (MergePdfResult) -> Unit,
    aiSearchState: AiSmartSearchUiState,
    onRunAiSmartSearch: (String) -> Unit,
    onClearAiSmartSearch: () -> Unit,
    aiChecklistState: AiChecklistUiState,
    onRunAiChecklist: (String) -> Unit,
    onResetAiChecklist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedCategoryId = uiState.filterCategoryId
    val onlyExpiring = uiState.filterOnlyExpiring
    val selectedOwnerTag = uiState.filterOwnerTag
    var onlyOffline by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showReorderDocumentsDialog by remember { mutableStateOf(false) }
    var showMergePdfDialog by remember { mutableStateOf(false) }
    var mergeInitialIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var mergeInitialTitle by remember { mutableStateOf<String?>(null) }
    var showChecklistDialog by remember { mutableStateOf(false) }
    var aliasEditingDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var showAddSubcategoryDialog by remember { mutableStateOf(false) }
    var addSubcategoryParentId by remember { mutableStateOf<String?>(null) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var deletingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val categoryMap = remember(uiState.categories) {
        uiState.categories.associateBy { it.id }
    }
    val selectedCategory = selectedCategoryId?.let { categoryMap[it] }
    val isTimelineActive = selectedCategory?.showTimeline == true

    val subCategoriesByParent = remember(uiState.categories) {
        uiState.categories
            .filter { it.parentCategoryId != null }
            .groupBy { it.parentCategoryId!! }
    }
    val childCategories = remember(subCategoriesByParent, selectedCategoryId) {
        selectedCategoryId?.let { subCategoriesByParent[it].orEmpty() }.orEmpty()
    }
    val directCountsByCategory = remember(uiState.activeDocuments) {
        uiState.activeDocuments.groupingBy { it.categoryId }.eachCount()
    }
    val totalCountsByCategory = remember(uiState.categories, directCountsByCategory, subCategoriesByParent) {
        val memo = mutableMapOf<String, Int>()
        fun countRecursive(catId: String, visiting: MutableSet<String>): Int {
            memo[catId]?.let { return it }
            if (!visiting.add(catId)) return 0
            var total = directCountsByCategory[catId] ?: 0
            subCategoriesByParent[catId].orEmpty().forEach { child ->
                total += countRecursive(child.id, visiting)
            }
            visiting.remove(catId)
            memo[catId] = total
            return total
        }
        uiState.categories.associate { cat -> cat.id to countRecursive(cat.id, mutableSetOf()) }
    }
    val breadcrumbCategories = remember(selectedCategory, categoryMap) {
        if (selectedCategory == null) {
            emptyList()
        } else {
            val trail = mutableListOf<CategoryEntity>()
            var cursor: CategoryEntity? = selectedCategory
            val visited = mutableSetOf<String>()
            while (cursor != null && visited.add(cursor.id)) {
                trail.add(0, cursor)
                cursor = cursor.parentCategoryId?.let { categoryMap[it] }
            }
            trail
        }
    }

    BackHandler(enabled = selectedCategory?.parentCategoryId != null) {
        onFilterChanged(selectedCategory?.parentCategoryId, onlyExpiring, selectedOwnerTag)
    }

    val categoryDocs = remember(uiState.activeDocuments, selectedCategoryId) {
        if (selectedCategoryId == null) {
            emptyList()
        } else {
            uiState.activeDocuments
                .filter { it.categoryId == selectedCategoryId }
                .sortedWith(
                    compareBy<DocumentEntity> { it.sortOrder }
                        .thenByDescending { it.modifiedTimeMillis }
                )
        }
    }

    val activeAiSearchResult = aiSearchState.result?.takeIf {
        searchQuery.isNotBlank() && it.query.equals(searchQuery.trim(), ignoreCase = true)
    }

    val filteredDocs = remember(
        uiState.activeDocuments,
        selectedCategoryId,
        onlyExpiring,
        selectedOwnerTag,
        onlyOffline,
        searchQuery,
        activeAiSearchResult,
        categoryMap
    ) {
        val q = searchQuery.trim().lowercase()
        val aiMatchedIds = activeAiSearchResult?.matchedDocumentIds?.toSet()
        val matched = uiState.activeDocuments.filter { doc ->
            val matchCat = selectedCategoryId == null || doc.categoryId == selectedCategoryId
            val matchExp = !onlyExpiring || Formatters.needsRenewal(doc)
            val matchOwner = selectedOwnerTag == null ||
                doc.ownerTag.equals(selectedOwnerTag, ignoreCase = true)
            val matchOffline = !onlyOffline || doc.isOfflineAvailable
            val matchQuery = when {
                aiMatchedIds != null -> doc.id in aiMatchedIds
                q.isEmpty() -> true
                else -> doc.name.lowercase().contains(q) ||
                    doc.alias.lowercase().contains(q) ||
                    doc.documentNumber.lowercase().contains(q) ||
                    doc.ownerTag.lowercase().contains(q) ||
                    doc.notes.lowercase().contains(q) ||
                    doc.ocrText.lowercase().contains(q) ||
                    (categoryMap[doc.categoryId]?.name?.lowercase()?.contains(q) == true)
            }
            matchCat && matchExp && matchOwner && matchOffline && matchQuery
        }
        if (selectedCategoryId != null) {
            matched.sortedWith(
                compareBy<DocumentEntity> { it.sortOrder }
                    .thenByDescending { it.modifiedTimeMillis }
            )
        } else {
            matched
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = selectedCategory?.name ?: "Semua Dokumen",
                        transitionSpec = {
                            (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 3 }) togetherWith
                                (fadeOut(tween(150)) + slideOutVertically(tween(160)) { -it / 3 })
                        },
                        label = "docsHeaderTitle"
                    ) { headerTitle ->
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = buildString {
                            append("${filteredDocs.size} berkas")
                            if (childCategories.isNotEmpty()) {
                                append(" • ${childCategories.size} subkategori")
                            } else {
                                append(" • ${uiState.indexedOcrCount} terindeks OCR")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedCategory != null) {
                        IconButton(
                            onClick = { onAddDocument(selectedCategory.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("category_add_document_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Tambah dokumen ke ${selectedCategory.name}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onSyncNow,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        RotatingSyncIcon(
                            isSyncing = uiState.isSyncing,
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Sinkronkan dokumen",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (breadcrumbCategories.isNotEmpty()) {
            item(key = "category_breadcrumb_bar") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .testTag("category_breadcrumb_bar")
                ) {
                    item(key = "crumb_root") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onFilterChanged(null, onlyExpiring, selectedOwnerTag) }
                        ) {
                            Text(
                                text = "Semua",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    itemsIndexed(
                        items = breadcrumbCategories,
                        key = { _, crumb -> "crumb_${crumb.id}" }
                    ) { index, crumb ->
                        val isCurrent = index == breadcrumbCategories.lastIndex
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Surface(
                                color = if (isCurrent) {
                                    Color(crumb.colorHex).copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isCurrent) {
                                        onFilterChanged(crumb.id, onlyExpiring, selectedOwnerTag)
                                    }
                            ) {
                                Text(
                                    text = crumb.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isCurrent) {
                                        Color(crumb.colorHex)
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            OfflineStatusBanner(
                isOnline = uiState.isOnline,
                modifier = Modifier.padding(bottom = if (uiState.isOnline) 0.dp else 6.dp)
            )
        }

        if (!uiState.syncError.isNullOrBlank()) {
            item {
                ErrorRetryBanner(
                    message = uiState.syncError,
                    onRetry = onSyncNow,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
        }

        if (uiState.conflictCount > 0) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${uiState.conflictCount} dokumen memiliki perbedaan versi dengan Google Drive. Ketuk dokumen bertanda peringatan untuk memilih versi.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    if (it.isBlank()) {
                        onClearAiSmartSearch()
                    }
                },
                placeholder = { Text("Cari judul, isi teks, atau tanya AI...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Cari") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onRunAiSmartSearch(searchQuery) },
                                enabled = !aiSearchState.isSearching,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_smart_search_button")
                            ) {
                                PulsingSparkleIcon(
                                    isActive = aiSearchState.isSearching,
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Cari Pintar Gemini AI",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    onClearAiSmartSearch()
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Hapus teks")
                            }
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
                    .testTag("documents_search_input")
            )
        }

        if (activeAiSearchResult != null || !aiSearchState.errorMessage.isNullOrBlank()) {
            item(key = "ai_smart_search_banner") {
                val isError = !aiSearchState.errorMessage.isNullOrBlank()
                Surface(
                    color = if (isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .animateItem()
                        .animateContentSize()
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = aiSearchState.errorMessage
                                    ?: activeAiSearchResult?.explanation?.ifBlank {
                                        "Ditemukan ${activeAiSearchResult.matchedDocumentIds.size} dokumen relevan oleh AI"
                                    }.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }
                        TextButton(onClick = onClearAiSmartSearch) {
                            Text("Reset AI")
                        }
                    }
                }
            }
        }

        if (uiState.isIndexingOcr || uiState.unindexedLocalCount > 0) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (uiState.isIndexingOcr) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.FindInPage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.isIndexingOcr) {
                                    "Mengindeks teks isi dokumen..."
                                } else {
                                    "${uiState.unindexedLocalCount} dokumen lokal siap diindeks untuk pencarian teks"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!uiState.isIndexingOcr) {
                            TextButton(
                                onClick = onIndexOcrNow,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("index_ocr_now_button")
                            ) {
                                Text("Indeks")
                            }
                        }
                    }
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null && !onlyExpiring && selectedOwnerTag == null && !onlyOffline,
                        onClick = {
                            onlyOffline = false
                            onFilterChanged(null, false, null)
                        },
                        label = { Text("Semua") }
                    )
                }
                item {
                    FilterChip(
                        selected = onlyExpiring,
                        onClick = { onFilterChanged(selectedCategoryId, !onlyExpiring, selectedOwnerTag) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Perlu Diperbarui") }
                    )
                }
                item {
                    FilterChip(
                        selected = onlyOffline,
                        onClick = { onlyOffline = !onlyOffline },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.OfflinePin,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Offline") }
                    )
                }
                items(uiState.distinctOwnerTags, key = { "owner_$it" }) { owner ->
                    FilterChip(
                        selected = selectedOwnerTag?.equals(owner, ignoreCase = true) == true,
                        onClick = {
                            val nextOwner = if (selectedOwnerTag?.equals(owner, ignoreCase = true) == true) null else owner
                            onFilterChanged(selectedCategoryId, onlyExpiring, nextOwner)
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(owner) }
                    )
                }
                items(uiState.categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            val nextCat = if (selectedCategoryId == cat.id) null else cat.id
                            onFilterChanged(nextCat, onlyExpiring, selectedOwnerTag)
                        },
                        label = { Text(categoryPathLabel(cat, categoryMap)) }
                    )
                }
            }
        }

        if (selectedCategory != null) {
            item(key = "category_doc_toolbar") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    LazyRow(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        item(key = "add_subcategory_btn") {
                            FilledTonalButton(
                                onClick = {
                                    addSubcategoryParentId = selectedCategory.id
                                    showAddSubcategoryDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("add_subcategory_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CreateNewFolder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Subkategori")
                            }
                        }

                        if (categoryDocs.isNotEmpty()) {
                            item(key = "timeline_chip") {
                                FilterChip(
                                    selected = isTimelineActive,
                                    onClick = {
                                        onToggleCategoryTimeline(selectedCategory.id, !isTimelineActive)
                                    },
                                    leadingIcon = {
                                        TimelineMiniGlyph(
                                            color = if (isTimelineActive) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    },
                                    label = { Text("Garis Timeline") },
                                    modifier = Modifier.testTag("toggle_category_timeline_chip")
                                )
                            }
                        }

                        item(key = "checklist_ai_cat_btn") {
                            FilledTonalButton(
                                onClick = {
                                    onResetAiChecklist()
                                    showChecklistDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_checklist_category_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cek Berkas AI")
                            }
                        }

                        if (categoryDocs.size >= 2) {
                            item(key = "reorder_docs_btn") {
                                FilledTonalButton(
                                    onClick = { showReorderDocumentsDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("reorder_documents_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Atur Urutan")
                                }
                            }
                            item(key = "merge_pdf_cat_btn") {
                                FilledTonalButton(
                                    onClick = {
                                        mergeInitialIds = emptyList()
                                        mergeInitialTitle = null
                                        onResetMergeState()
                                        showMergePdfDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("merge_pdf_category_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gabung PDF")
                                }
                            }
                        }
                    }
                }
            }

            if (childCategories.isNotEmpty()) {
                item(key = "subcategories_strip_header") {
                    Text(
                        text = "Subkategori (${childCategories.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 8.dp)
                    )
                }
                item(key = "subcategories_strip") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        items(childCategories, key = { "sub_${it.id}" }) { sub ->
                            SubcategoryTile(
                                category = sub,
                                docCount = totalCountsByCategory[sub.id] ?: 0,
                                subCount = subCategoriesByParent[sub.id]?.size ?: 0,
                                onClick = { onFilterChanged(sub.id, onlyExpiring, selectedOwnerTag) },
                                onAddSubcategory = {
                                    addSubcategoryParentId = sub.id
                                    showAddSubcategoryDialog = true
                                },
                                onEdit = { editingCategory = sub },
                                onDelete = { deletingCategory = sub },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        } else if (selectedCategory == null) {
            item(key = "all_docs_merge_toolbar") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                ) {
                    LazyRow(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        item(key = "ai_checklist_all_btn") {
                            FilledTonalButton(
                                onClick = {
                                    onResetAiChecklist()
                                    showChecklistDialog = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_checklist_all_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cek Berkas AI")
                            }
                        }
                        if (uiState.activeDocuments.size >= 2) {
                            item(key = "merge_pdf_all_btn") {
                                FilledTonalButton(
                                    onClick = {
                                        mergeInitialIds = emptyList()
                                        mergeInitialTitle = null
                                        onResetMergeState()
                                        showMergePdfDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("merge_pdf_all_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gabung PDF")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isInitialLoading) {
            item { DocumentSkeletonList() }
        } else if (filteredDocs.isEmpty() && selectedCategory != null && childCategories.isNotEmpty() && searchQuery.isBlank()) {
            item(key = "empty_direct_docs_with_subcategories") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Text(
                            text = "Belum ada dokumen langsung di ${selectedCategory.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Buka subkategori di atas atau simpan dokumen langsung di kategori ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = { onAddDocument(selectedCategory.id) },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Dokumen di Sini")
                        }
                    }
                }
            }
        } else if (filteredDocs.isEmpty()) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp, vertical = 24.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_empty_documents),
                        contentDescription = "Belum ada dokumen di kategori ini",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Belum Ada Dokumen",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pindai KTP, paspor, akta, atau unggah PDF langsung ke brankas Google Drive Anda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = { onAddDocument(selectedCategoryId) },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("empty_add_document_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tambah Dokumen Pertama")
                    }
                }
            }
        } else {
            itemsIndexed(
                items = filteredDocs,
                key = { _, doc -> doc.id },
                contentType = { _, _ -> if (isTimelineActive) "timeline_document_card" else "document_card" }
            ) { index, doc ->
                val snippet = if (searchQuery.isNotBlank()) {
                    Formatters.extractSearchSnippet(doc.ocrText, searchQuery)
                } else {
                    null
                }
                val isLast = index == filteredDocs.lastIndex
                if (isTimelineActive) {
                    TimelineDocumentRow(
                        isFirst = index == 0,
                        isLast = isLast,
                        ringColor = MaterialTheme.colorScheme.onSurface,
                        lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        nodeFillColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier.animateItem()
                    ) {
                        DocumentCard(
                            document = doc,
                            category = categoryMap[doc.categoryId],
                            searchQuery = searchQuery,
                            ocrSnippet = snippet,
                            showAliasHint = true,
                            onAliasClick = { aliasEditingDoc = doc },
                            onClick = { onOpenDocumentDetail(doc.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isLast) 0.dp else 12.dp)
                        )
                    }
                } else {
                    DocumentCard(
                        document = doc,
                        category = categoryMap[doc.categoryId],
                        searchQuery = searchQuery,
                        ocrSnippet = snippet,
                        showAliasHint = selectedCategory != null,
                        onAliasClick = if (selectedCategory != null) {
                            { aliasEditingDoc = doc }
                        } else {
                            null
                        },
                        onClick = { onOpenDocumentDetail(doc.id) },
                        modifier = Modifier
                            .animateItem()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = if (isLast) 0.dp else 12.dp)
                    )
                }
            }
        }
    }

    if (showReorderDocumentsDialog && selectedCategory != null && categoryDocs.isNotEmpty()) {
        DocumentReorderDialog(
            category = selectedCategory,
            documents = categoryDocs,
            onDismiss = { showReorderDocumentsDialog = false },
            onSaveOrder = { orderedIds ->
                showReorderDocumentsDialog = false
                onReorderDocuments(selectedCategory.id, orderedIds)
            }
        )
    }

    aliasEditingDoc?.let { targetDoc ->
        QuickAliasDialog(
            document = targetDoc,
            onDismiss = { aliasEditingDoc = null },
            onSave = { newAlias ->
                aliasEditingDoc = null
                onUpdateDocumentAlias(targetDoc.id, newAlias)
            }
        )
    }

    val mergeCandidates = if (selectedCategory != null && mergeInitialIds.isEmpty()) {
        categoryDocs
    } else {
        uiState.activeDocuments
    }
    if (showMergePdfDialog && mergeCandidates.size >= 2) {
        MergePdfDialog(
            candidateDocuments = mergeCandidates,
            categoryMap = categoryMap,
            selectedCategory = if (mergeInitialIds.isNotEmpty()) null else selectedCategory,
            mergeState = mergeState,
            initialSelectedIds = mergeInitialIds,
            initialOutputTitle = mergeInitialTitle,
            onDismiss = {
                showMergePdfDialog = false
                mergeInitialIds = emptyList()
                mergeInitialTitle = null
                onResetMergeState()
            },
            onConfirmMerge = onMergeDocumentsToPdf,
            onShareViaWhatsApp = onShareMergedViaWhatsApp,
            onShareGeneric = onShareMergedGeneric,
            onOpenMergedPdf = { result ->
                showMergePdfDialog = false
                mergeInitialIds = emptyList()
                mergeInitialTitle = null
                onResetMergeState()
                onOpenMergedPdf(result)
            }
        )
    }

    if (showChecklistDialog) {
        AiChecklistDialog(
            checklistState = aiChecklistState,
            onRunChecklist = onRunAiChecklist,
            onMergeAvailableDocs = { purposeTitle, matchedIds ->
                showChecklistDialog = false
                mergeInitialIds = matchedIds
                mergeInitialTitle = "Berkas $purposeTitle"
                onResetMergeState()
                showMergePdfDialog = true
            },
            onAddMissingDocument = {
                showChecklistDialog = false
                onAddDocument(selectedCategoryId)
            },
            onDismiss = { showChecklistDialog = false }
        )
    }

    if (showAddSubcategoryDialog) {
        CategoryFormDialog(
            initialCategory = null,
            availableParents = uiState.categories,
            initialParentCategoryId = addSubcategoryParentId ?: selectedCategoryId,
            onDismiss = {
                showAddSubcategoryDialog = false
                addSubcategoryParentId = null
            },
            onSave = { name, iconKey, colorHex, parentId ->
                onAddCategory(name, iconKey, colorHex, parentId)
                showAddSubcategoryDialog = false
                addSubcategoryParentId = null
            }
        )
    }

    editingCategory?.let { category ->
        CategoryFormDialog(
            initialCategory = category,
            availableParents = uiState.categories,
            onDismiss = { editingCategory = null },
            onSave = { name, iconKey, colorHex, parentId ->
                onUpdateCategory(
                    category.copy(
                        name = name,
                        iconKey = iconKey,
                        colorHex = colorHex,
                        parentCategoryId = parentId
                    )
                )
                editingCategory = null
            }
        )
    }

    deletingCategory?.let { category ->
        val hasChildren = (subCategoriesByParent[category.id]?.size ?: 0) > 0
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Hapus Subkategori \"${category.name}\"?") },
            text = {
                Text(
                    if (hasChildren) {
                        "Subkategori dan dokumen di dalamnya akan dipindahkan ke kategori induknya agar tetap aman."
                    } else {
                        "Semua dokumen di subkategori ini akan dipindahkan ke kategori induknya agar tetap aman."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedCategoryId == category.id) {
                            onFilterChanged(category.parentCategoryId, onlyExpiring, selectedOwnerTag)
                        }
                        onDeleteCategory(category.id)
                        deletingCategory = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun SubcategoryTile(
    category: CategoryEntity,
    docCount: Int,
    subCount: Int,
    onClick: () -> Unit,
    onAddSubcategory: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catColor = Color(category.colorHex)
    val visualStyle = LocalAppVisualStyle.current
    var menuExpanded by remember { mutableStateOf(false) }

    ArzipkuStyledCard(
        cornerRadius = ArzipkuStyleTokens.smallCornerRadius(visualStyle),
        borderColor = if (visualStyle == AppVisualStyle.MATERIAL) catColor.copy(alpha = 0.28f) else null,
        onClick = onClick,
        modifier = modifier
            .width(164.dp)
            .testTag("subcategory_tile_${category.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(catColor.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = CategoryIconMapper.iconForKey(category.iconKey),
                        contentDescription = category.name,
                        tint = catColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opsi subkategori ${category.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (menuExpanded) {
                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Buka subkategori") },
                                leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Tambah subkategori") },
                                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onAddSubcategory()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Ubah") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                }
                            )
                            if (category.id != DefaultCategories.OTHER_CATEGORY_ID) {
                                DropdownMenuItem(
                                    text = { Text("Hapus") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = category.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val baseLabel = if (docCount > 0) "$docCount berkas" else "Kosong"
            val subLabel = if (subCount > 0) "$baseLabel • $subCount sub" else baseLabel
            Text(
                text = subLabel,
                style = MaterialTheme.typography.bodySmall,
                color = if (docCount > 0 || subCount > 0) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimelineMiniGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(16.dp)) {
        val cx = size.width / 2f
        val r = 3.2.dp.toPx()
        val cy = r + 1.5.dp.toPx()
        drawLine(
            color = color.copy(alpha = 0.65f),
            start = Offset(cx, cy + r),
            end = Offset(cx, size.height - 1.dp.toPx()),
            strokeWidth = 1.6.dp.toPx()
        )
        drawCircle(
            color = color,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}

@Composable
private fun TimelineDocumentRow(
    isFirst: Boolean,
    isLast: Boolean,
    ringColor: Color,
    lineColor: Color,
    nodeFillColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(IntrinsicSize.Min)
    ) {
        Canvas(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
        ) {
            val circleRadius = 6.5.dp.toPx()
            val ringStroke = 2.4.dp.toPx()
            val connectorStroke = 2.2.dp.toPx()
            val gapAboveCircle = 5.dp.toPx()
            val cx = size.width / 2f
            val cy = 26.dp.toPx()

            if (!isFirst) {
                val topEnd = (cy - circleRadius - gapAboveCircle).coerceAtLeast(0f)
                if (topEnd > 0f) {
                    drawLine(
                        color = lineColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, topEnd),
                        strokeWidth = connectorStroke
                    )
                }
            }
            if (!isLast) {
                val bottomStart = cy + circleRadius
                if (size.height > bottomStart) {
                    drawLine(
                        color = lineColor,
                        start = Offset(cx, bottomStart),
                        end = Offset(cx, size.height),
                        strokeWidth = connectorStroke
                    )
                }
            }

            drawCircle(
                color = nodeFillColor,
                radius = circleRadius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = ringColor,
                radius = circleRadius,
                center = Offset(cx, cy),
                style = Stroke(width = ringStroke)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAliasDialog(
    document: DocumentEntity,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var aliasInput by remember(document.id) { mutableStateOf(document.alias) }
    val quickPresets = remember { listOf("Asli", "Salinan", "Tahap 1", "Tahap 2", "Terbaru") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Label,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Alias Dokumen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = document.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = aliasInput,
                    onValueChange = { aliasInput = it },
                    label = { Text("Alias / Label singkat (Opsional)") },
                    placeholder = { Text("Mis. S1 Hukum, Tahap 1, Asli") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_alias_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickPresets.forEach { preset ->
                        FilterChip(
                            selected = aliasInput.equals(preset, ignoreCase = true),
                            onClick = {
                                aliasInput = if (aliasInput.equals(preset, ignoreCase = true)) "" else preset
                            },
                            label = { Text(preset) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(aliasInput.trim()) },
                modifier = Modifier.testTag("save_quick_alias_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (document.alias.isNotBlank()) {
                    TextButton(onClick = { onSave("") }) {
                        Text("Hapus")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        }
    )
}
