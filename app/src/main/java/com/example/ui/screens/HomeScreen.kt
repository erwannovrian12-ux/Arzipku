package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.AppVisualStyle
import com.example.data.local.DefaultCategories
import com.example.data.local.entity.CategoryEntity
import com.example.ui.components.CategoryFormDialog
import com.example.ui.components.CategoryIconMapper
import com.example.ui.components.CategoryReorderDialog
import com.example.ui.components.DocumentCard
import com.example.ui.components.DocumentSkeletonList
import com.example.ui.components.ErrorRetryBanner
import com.example.ui.components.OfflineStatusBanner
import com.example.ui.theme.AnimatedCounterText
import com.example.ui.theme.ArzipkuStyleTokens
import com.example.ui.theme.ArzipkuStyledCard
import com.example.ui.theme.LocalAppVisualStyle
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.RotatingSyncIcon
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.ambientFloat
import com.example.ui.theme.tactilePressMotion
import com.example.ui.viewmodel.VaultUiState
import com.example.util.Formatters
import java.util.Calendar

@Composable
fun HomeScreen(
    uiState: VaultUiState,
    bottomPadding: Dp,
    onSyncNow: () -> Unit,
    onOpenDocumentsByCategory: (String?) -> Unit,
    onOpenDocumentsByOwner: (String) -> Unit,
    onOpenExpiringDocuments: () -> Unit,
    onOpenDocumentDetail: (String) -> Unit,
    onAddDocument: () -> Unit,
    onAddCategory: (String, String, Long, String?) -> Unit,
    onUpdateCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onReorderCategories: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var showAllCategories by rememberSaveable { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var addCategoryParentId by remember { mutableStateOf<String?>(null) }
    var showReorderCategoriesDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var deletingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val categoryMap = remember(uiState.categories) {
        uiState.categories.associateBy { it.id }
    }

    val filteredDocs = remember(uiState.activeDocuments, searchQuery, categoryMap) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            val q = searchQuery.trim().lowercase()
            uiState.activeDocuments.filter { doc ->
                doc.name.lowercase().contains(q) ||
                    doc.alias.lowercase().contains(q) ||
                    doc.documentNumber.lowercase().contains(q) ||
                    doc.ownerTag.lowercase().contains(q) ||
                    doc.notes.lowercase().contains(q) ||
                    doc.ocrText.lowercase().contains(q) ||
                    (categoryMap[doc.categoryId]?.name?.lowercase()?.contains(q) == true)
            }
        }
    }

    val expiringDocs = remember(uiState.activeDocuments) {
        uiState.activeDocuments
            .filter { Formatters.needsRenewal(it) }
            .sortedBy { it.expiryDateMillis ?: Long.MAX_VALUE }
            .take(3)
    }

    val recentDocs = remember(uiState.activeDocuments) {
        uiState.activeDocuments
            .sortedByDescending { it.modifiedTimeMillis }
            .take(3)
    }

    val directCountsByCategory = remember(uiState.activeDocuments) {
        uiState.activeDocuments.groupingBy { it.categoryId }.eachCount()
    }

    val subCategoriesByParent = remember(uiState.categories) {
        uiState.categories
            .filter { it.parentCategoryId != null }
            .groupBy { it.parentCategoryId!! }
    }

    val countsByCategory = remember(uiState.categories, directCountsByCategory, subCategoriesByParent) {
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
        uiState.categories.associate { cat ->
            cat.id to countRecursive(cat.id, mutableSetOf())
        }
    }

    val orderedCategories = remember(uiState.categories) {
        uiState.categories.filter { it.parentCategoryId == null }
    }

    val visibleCategories = remember(orderedCategories, showAllCategories) {
        if (showAllCategories) orderedCategories else orderedCategories.take(6)
    }

    val listState = rememberLazyListState()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 700.dp -> 4
            maxWidth >= 480.dp -> 3
            else -> 2
        }
        val chunkedCategories = remember(visibleCategories, columns) {
            visibleCategories.chunked(columns)
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding + 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Clean Synced Profile + Greeting Header (Foto Gmail | Ucapan + Icon -> Nama -> Email)
            item(key = "header_greeting", contentType = "header") {
                val prefs = uiState.preferences
                val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
                val (greeting, greetingIcon, greetingIconTint) = when (hour) {
                    in 4..10 -> Triple("Selamat Pagi", Icons.Rounded.WbTwilight, Color(0xFFF59E0B))
                    in 11..17 -> Triple("Selamat Siang", Icons.Rounded.WbSunny, Color(0xFFFBBF24))
                    else -> Triple("Selamat Malam", Icons.Rounded.NightsStay, Color(0xFF93C5FD))
                }
                val displayName = prefs.userName?.takeIf { it.isNotBlank() }
                    ?: prefs.userEmail?.substringBefore("@")
                    ?: "Pengguna"
                val emailText = prefs.userEmail?.takeIf { it.isNotBlank() } ?: "Akun Google terhubung"

                ArzipkuStyledCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (!prefs.userPhotoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = prefs.userPhotoUrl,
                                    contentDescription = "Foto profil $displayName",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 2.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                            shape = CircleShape
                                        )
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    val initial = displayName.firstOrNull()?.uppercaseChar()?.toString()
                                    if (initial != null) {
                                        Text(
                                            text = initial,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountCircle,
                                            contentDescription = "Foto profil",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = greeting,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("home_greeting_text")
                                    )
                                    Icon(
                                        imageVector = greetingIcon,
                                        contentDescription = greeting,
                                        tint = greetingIconTint,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .testTag("home_greeting_icon")
                                    )
                                }
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("home_user_name_text")
                                )
                                Text(
                                    text = emailText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("home_user_email_text")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSyncNow()
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_sync_button")
                        ) {
                            RotatingSyncIcon(
                                isSyncing = uiState.isSyncing,
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sinkronkan dengan Google Drive",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item(key = "offline_banner", contentType = "banner") {
                OfflineStatusBanner(isOnline = uiState.isOnline)
            }

            if (!uiState.syncError.isNullOrBlank()) {
                item(key = "sync_error_banner", contentType = "banner") {
                    ErrorRetryBanner(
                        message = uiState.syncError,
                        onRetry = onSyncNow
                    )
                }
            }

            // 2. Refined Hero Vault Summary Card
            item(key = "summary_card", contentType = "summary") {
                SummaryVaultCard(
                    totalDocuments = uiState.totalDocumentCount,
                    totalCategories = uiState.totalCategoryCount,
                    renewalCount = uiState.renewalNeededCount,
                    isOnline = uiState.isOnline,
                    onTotalDocsClick = { onOpenDocumentsByCategory(null) },
                    onRenewalClick = onOpenExpiringDocuments,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 3. Search Bar
            item(key = "search_bar", contentType = "search") {
                    val visualStyle = LocalAppVisualStyle.current
                    val isDark = LocalIsDarkTheme.current
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari judul, nomor, isi teks dokumen...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Cari"
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Bersihkan pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(ArzipkuStyleTokens.cardCornerRadius(visualStyle)),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedBorderColor = if (visualStyle == AppVisualStyle.NEO_BRUTALISM) {
                                ArzipkuStyleTokens.neoBorderColor(isDark)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            },
                            focusedBorderColor = if (visualStyle == AppVisualStyle.NEO_BRUTALISM) {
                                ArzipkuStyleTokens.neoBorderColor(isDark)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("home_search_input")
                    )
            }

            if (searchQuery.isNotBlank()) {
                item(key = "search_results_header", contentType = "section_header") {
                    Text(
                        text = "Hasil Pencarian (${filteredDocs.size})",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                if (filteredDocs.isEmpty()) {
                    item(key = "search_empty", contentType = "empty") {
                        Text(
                            text = "Tidak ada dokumen yang cocok dengan \"$searchQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                } else {
                    items(
                        items = filteredDocs,
                        key = { "search_${it.id}" },
                        contentType = { "document_card" }
                    ) { doc ->
                        DocumentCard(
                            document = doc,
                            category = categoryMap[doc.categoryId],
                            searchQuery = searchQuery,
                            ocrSnippet = Formatters.extractSearchSnippet(doc.ocrText, searchQuery),
                            onClick = { onOpenDocumentDetail(doc.id) },
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = 16.dp)
                        )
                    }
                }
            } else {
                // 4. Family / Owner Tag Quick Filter Strip (when tags exist)
                if (uiState.distinctOwnerTags.isNotEmpty()) {
                    item(key = "owner_tags_strip", contentType = "owner_strip") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Dokumen Keluarga & Pemilik",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(uiState.distinctOwnerTags, key = { "home_owner_$it" }) { owner ->
                                    AssistChip(
                                        onClick = { onOpenDocumentsByOwner(owner) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        label = { Text(owner) },
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Urgent Expiring Documents
                if (uiState.isInitialLoading) {
                    item(key = "initial_skeleton", contentType = "skeleton") {
                        DocumentSkeletonList(count = 2)
                    }
                } else if (expiringDocs.isNotEmpty()) {
                    item(key = "expiring_header", contentType = "section_header") {
                        SectionHeaderRow(
                            title = "Perlu Diperbarui",
                            icon = Icons.Rounded.WarningAmber,
                            iconTint = WarningAmber,
                            actionLabel = "Lihat semua",
                            onActionClick = onOpenExpiringDocuments
                        )
                    }
                    items(
                        items = expiringDocs,
                        key = { "exp_${it.id}" },
                        contentType = { "document_card" }
                    ) { doc ->
                        DocumentCard(
                            document = doc,
                            category = categoryMap[doc.categoryId],
                            onClick = { onOpenDocumentDetail(doc.id) },
                            modifier = Modifier
                                .animateItem()
                                .padding(horizontal = 16.dp)
                        )
                    }
                }

                // 6. Kategori Dokumen (di atas Dokumen Terbaru, di-chunk sebagai row individual untuk scroll mulus)
                item(key = "categories_header", contentType = "section_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Text(
                            text = "Kategori Dokumen",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (orderedCategories.size > 1) {
                                IconButton(
                                    onClick = { showReorderCategoriesDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("reorder_categories_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = "Atur peletakan kategori",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (orderedCategories.size > 6) {
                                TextButton(
                                    onClick = { showAllCategories = !showAllCategories },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(if (showAllCategories) "Ringkas" else "Semua (${orderedCategories.size})")
                                    Icon(
                                        imageVector = if (showAllCategories) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    addCategoryParentId = null
                                    showAddCategoryDialog = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("add_category_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Baru")
                            }
                        }
                    }
                }

                items(
                    items = chunkedCategories,
                    key = { row -> "cat_row_${row.joinToString("_") { it.id }}" },
                    contentType = { "category_row" }
                ) { rowCategories ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(horizontal = 16.dp)
                    ) {
                        rowCategories.forEach { category ->
                            val children = subCategoriesByParent[category.id].orEmpty()
                            CategoryGridTile(
                                category = category,
                                docCount = countsByCategory[category.id] ?: 0,
                                subCategories = children,
                                countsByCategory = countsByCategory,
                                onClick = { onOpenDocumentsByCategory(category.id) },
                                onOpenSubcategory = { subId -> onOpenDocumentsByCategory(subId) },
                                onAddSubcategory = {
                                    addCategoryParentId = category.id
                                    showAddCategoryDialog = true
                                },
                                onEdit = { editingCategory = category },
                                onReorder = { showReorderCategoriesDialog = true },
                                onDelete = { deletingCategory = category },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        repeat(columns - rowCategories.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // 7. Dokumen Terbaru (atau kartu kosong jika belum ada dokumen)
                if (!uiState.isInitialLoading) {
                    if (uiState.activeDocuments.isEmpty()) {
                        item(key = "empty_vault_card", contentType = "empty_card") {
                            ArzipkuStyledCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(18.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Brankas Masih Kosong",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Scan KTP, Paspor, atau KK—nomor & masa berlaku terisi otomatis.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Button(
                                            onClick = onAddDocument,
                                            shape = RoundedCornerShape(16.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DocumentScanner,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Pindai Dokumen")
                                        }
                                    }
                                }
                            }
                        }
                    } else if (recentDocs.isNotEmpty()) {
                        item(key = "recent_header", contentType = "section_header") {
                            SectionHeaderRow(
                                title = "Dokumen Terbaru",
                                icon = Icons.Rounded.Description,
                                iconTint = MaterialTheme.colorScheme.primary,
                                actionLabel = "Semua",
                                onActionClick = { onOpenDocumentsByCategory(null) }
                            )
                        }
                        items(
                            items = recentDocs,
                            key = { "recent_${it.id}" },
                            contentType = { "document_card" }
                        ) { doc ->
                            DocumentCard(
                                document = doc,
                                category = categoryMap[doc.categoryId],
                                onClick = { onOpenDocumentDetail(doc.id) },
                                modifier = Modifier
                                    .animateItem()
                                    .padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        CategoryFormDialog(
            initialCategory = null,
            availableParents = uiState.categories,
            initialParentCategoryId = addCategoryParentId,
            onDismiss = {
                showAddCategoryDialog = false
                addCategoryParentId = null
            },
            onSave = { name, iconKey, colorHex, parentId ->
                onAddCategory(name, iconKey, colorHex, parentId)
                showAddCategoryDialog = false
                addCategoryParentId = null
            }
        )
    }

    if (showReorderCategoriesDialog) {
        CategoryReorderDialog(
            categories = orderedCategories,
            countsByCategory = countsByCategory,
            onDismiss = { showReorderCategoriesDialog = false },
            onSaveOrder = { orderedIds ->
                onReorderCategories(orderedIds)
                showReorderCategoriesDialog = false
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
            title = { Text("Hapus Kategori \"${category.name}\"?") },
            text = {
                Text(
                    if (hasChildren) {
                        "Subkategori di dalamnya akan dinaikkan ke tingkat sebelumnya, dan semua dokumen dipindahkan ke kategori Lainnya agar tetap aman."
                    } else {
                        "Semua dokumen di kategori ini akan dipindahkan ke kategori Lainnya agar tetap aman."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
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
private fun SectionHeaderRow(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        }
        TextButton(
            onClick = onActionClick,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Text(actionLabel)
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SummaryVaultCard(
    totalDocuments: Int,
    totalCategories: Int,
    renewalCount: Int,
    isOnline: Boolean,
    onTotalDocsClick: () -> Unit,
    onRenewalClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalAppVisualStyle.current
    val isDark = LocalIsDarkTheme.current
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val gradient = remember(primaryContainer, secondaryContainer, visualStyle) {
        if (visualStyle == AppVisualStyle.NEO_BRUTALISM) {
            Brush.linearGradient(colors = listOf(primaryContainer, primaryContainer))
        } else {
            Brush.linearGradient(colors = listOf(primaryContainer, secondaryContainer))
        }
    }

    ArzipkuStyledCard(
        containerColor = primaryContainer,
        cornerRadius = when (visualStyle) {
            AppVisualStyle.NEO_BRUTALISM -> 8.dp
            AppVisualStyle.CLAYMORPHISM -> 30.dp
            AppVisualStyle.MATERIAL -> 28.dp
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(20.dp)
        ) {
            // Subtle decorative shape in top-right corner
            if (visualStyle != AppVisualStyle.NEO_BRUTALISM) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 24.dp, y = (-24).dp)
                        .ambientFloat(amplitudeDp = 4f, durationMillis = 3600)
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ringkasan Brankas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(
                            alpha = if (visualStyle == AppVisualStyle.NEO_BRUTALISM) 1f else 0.6f
                        ),
                        shape = RoundedCornerShape(ArzipkuStyleTokens.pillCornerRadius(visualStyle)),
                        border = if (visualStyle == AppVisualStyle.NEO_BRUTALISM) {
                            BorderStroke(1.5.dp, ArzipkuStyleTokens.neoBorderColor(isDark))
                        } else null
                    ) {
                        Text(
                            text = if (isOnline) "Drive Aktif" else "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SummaryMetricTile(
                        icon = Icons.Rounded.Description,
                        value = totalDocuments,
                        label = "Dokumen",
                        onClick = onTotalDocsClick,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        icon = Icons.Rounded.Category,
                        value = totalCategories,
                        label = "Kategori",
                        onClick = {},
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        icon = Icons.Rounded.WarningAmber,
                        value = renewalCount,
                        label = "Pembaruan",
                        highlightWarning = renewalCount > 0,
                        onClick = onRenewalClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    icon: ImageVector,
    value: Int,
    label: String,
    highlightWarning: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualStyle = LocalAppVisualStyle.current
    val isDark = LocalIsDarkTheme.current
    val tileShape = RoundedCornerShape(ArzipkuStyleTokens.smallCornerRadius(visualStyle))
    val accent = if (highlightWarning) WarningAmber else MaterialTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pulseScale = if (highlightWarning) {
        val transition = rememberInfiniteTransition(label = "warningPulse")
        val s by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "warnScale"
        )
        s
    } else {
        1f
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(
            alpha = if (visualStyle == AppVisualStyle.NEO_BRUTALISM) 1f else 0.65f
        ),
        shape = tileShape,
        border = when (visualStyle) {
            AppVisualStyle.NEO_BRUTALISM -> BorderStroke(2.dp, ArzipkuStyleTokens.neoBorderColor(isDark))
            AppVisualStyle.CLAYMORPHISM -> BorderStroke(
                1.dp,
                ArzipkuStyleTokens.clayInnerHighlight(isDark).copy(alpha = if (isDark) 0.16f else 0.8f)
            )
            AppVisualStyle.MATERIAL -> null
        },
        modifier = modifier
            .tactilePressMotion(isPressed = isPressed, style = visualStyle, neoShiftDp = 1.5f)
            .clip(tileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
            )
            Spacer(modifier = Modifier.height(6.dp))
            AnimatedCounterText(
                count = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryGridTile(
    category: CategoryEntity,
    docCount: Int,
    subCategories: List<CategoryEntity>,
    countsByCategory: Map<String, Int>,
    onClick: () -> Unit,
    onOpenSubcategory: (String) -> Unit,
    onAddSubcategory: () -> Unit,
    onEdit: () -> Unit,
    onReorder: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catColor = Color(category.colorHex)
    val visualStyle = LocalAppVisualStyle.current
    val isDark = LocalIsDarkTheme.current
    val iconShape = RoundedCornerShape(ArzipkuStyleTokens.smallCornerRadius(visualStyle))
    var menuExpanded by remember { mutableStateOf(false) }

    ArzipkuStyledCard(
        onClick = onClick,
        modifier = modifier.testTag("category_tile_${category.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.8f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(iconShape)
                        .background(catColor.copy(alpha = if (visualStyle == AppVisualStyle.NEO_BRUTALISM) 0.24f else 0.16f))
                        .then(
                            if (visualStyle == AppVisualStyle.NEO_BRUTALISM) {
                                Modifier.border(
                                    1.5.dp,
                                    ArzipkuStyleTokens.neoBorderColor(isDark),
                                    iconShape
                                )
                            } else Modifier
                        )
                ) {
                    Icon(
                        imageVector = CategoryIconMapper.iconForKey(category.iconKey),
                        contentDescription = category.name,
                        tint = catColor,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Opsi kategori ${category.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (menuExpanded) {
                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Tambah subkategori") },
                                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onAddSubcategory()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Ubah kategori") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Atur peletakan") },
                                leadingIcon = { Icon(Icons.Rounded.SwapVert, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onReorder()
                                }
                            )
                            if (category.id != DefaultCategories.OTHER_CATEGORY_ID) {
                                DropdownMenuItem(
                                    text = { Text("Hapus kategori") },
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

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = category.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val baseLabel = if (docCount > 0) "$docCount berkas" else "Kosong"
            val subtitleLabel = if (subCategories.isNotEmpty()) {
                "$baseLabel • ${subCategories.size} sub"
            } else {
                baseLabel
            }
            Text(
                text = subtitleLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = if (docCount > 0 || subCategories.isNotEmpty()) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (subCategories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    subCategories.take(3).forEach { sub ->
                        val subColor = Color(sub.colorHex)
                        val subCount = countsByCategory[sub.id] ?: 0
                        Surface(
                            color = subColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, subColor.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenSubcategory(sub.id) }
                                .testTag("home_subcategory_chip_${sub.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconForKey(sub.iconKey),
                                        contentDescription = null,
                                        tint = subColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = sub.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (subCount > 0) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = subCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = subColor
                                    )
                                }
                            }
                        }
                    }
                    if (subCategories.size > 3) {
                        Text(
                            text = "+${subCategories.size - 3} subkategori lainnya",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 2.dp, top = 1.dp)
                        )
                    }
                }
            }
        }
    }
}
