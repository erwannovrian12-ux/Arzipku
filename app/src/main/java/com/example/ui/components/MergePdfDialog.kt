package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.repository.MergePdfResult
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.MergePdfUiState
import com.example.util.Formatters
import java.io.File

@Composable
fun MergePdfDialog(
    candidateDocuments: List<DocumentEntity>,
    categoryMap: Map<String, CategoryEntity>,
    selectedCategory: CategoryEntity?,
    mergeState: MergePdfUiState,
    initialSelectedIds: List<String> = emptyList(),
    initialOutputTitle: String? = null,
    onDismiss: () -> Unit,
    onConfirmMerge: (orderedIds: List<String>, outputTitle: String, targetCategoryId: String?, saveToVault: Boolean) -> Unit,
    onShareViaWhatsApp: (File, String) -> Unit,
    onShareGeneric: (File, String) -> Unit,
    onOpenMergedPdf: (MergePdfResult) -> Unit
) {
    val defaultTitle = remember(selectedCategory?.id, initialOutputTitle) {
        when {
            !initialOutputTitle.isNullOrBlank() -> initialOutputTitle
            selectedCategory != null -> "Gabungan ${selectedCategory.name}"
            else -> "Gabungan Dokumen"
        }
    }
    var outputTitle by remember(defaultTitle) { mutableStateOf(defaultTitle) }
    var saveToVault by remember { mutableStateOf(true) }
    var selectedOrderedIds by remember(candidateDocuments, initialSelectedIds) {
        mutableStateOf(initialSelectedIds.filter { id -> candidateDocuments.any { it.id == id } }.distinct())
    }

    val orderedDisplayDocs = remember(candidateDocuments, selectedOrderedIds) {
        val byId = candidateDocuments.associateBy { it.id }
        val selected = selectedOrderedIds.mapNotNull { byId[it] }
        val selectedSet = selectedOrderedIds.toSet()
        val unselected = candidateDocuments.filterNot { it.id in selectedSet }
        selected + unselected
    }

    Dialog(
        onDismissRequest = { if (!mergeState.isMerging) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 660.dp)
                .testTag("merge_pdf_dialog")
        ) {
            val result = mergeState.result
            if (result != null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(22.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(SuccessEmerald.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SuccessEmerald,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PDF Gabungan Siap",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = result.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${result.pageCount} halaman • ${Formatters.formatFileSize(result.sizeBytes)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (result.savedDocumentId != null) {
                                        "Tersimpan aman di brankas & siap dikirim"
                                    } else {
                                        "Siap dikirim atau dibuka langsung"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { onShareViaWhatsApp(result.file, result.title) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1B9E4B),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("merged_send_whatsapp_button")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_whatsapp),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kirim via WhatsApp", fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { onShareGeneric(result.file, result.title) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bagikan")
                        }
                        OutlinedButton(
                            onClick = { onOpenMergedPdf(result) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buka PDF")
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Tutup")
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Gabung Jadi Satu PDF",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pilih minimal 2 dokumen (PDF atau foto) dan atur urutan halamannya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = outputTitle,
                        onValueChange = { outputTitle = it },
                        label = { Text("Nama File PDF Gabungan") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("merge_pdf_title_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Simpan ke brankas",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Otomatis masuk ${selectedCategory?.name ?: "kategori dokumen pertama"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = saveToVault,
                            onCheckedChange = { saveToVault = it },
                            enabled = !mergeState.isMerging
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${selectedOrderedIds.size} dokumen dipilih",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (selectedOrderedIds.isNotEmpty()) {
                                TextButton(
                                    onClick = { selectedOrderedIds = emptyList() },
                                    enabled = !mergeState.isMerging
                                ) {
                                    Text("Reset")
                                }
                            }
                            if (selectedOrderedIds.size < candidateDocuments.size) {
                                TextButton(
                                    onClick = {
                                        selectedOrderedIds = candidateDocuments.map { it.id }
                                    },
                                    enabled = !mergeState.isMerging
                                ) {
                                    Text("Pilih Semua")
                                }
                            }
                        }
                    }

                    if (!mergeState.errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = mergeState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 300.dp)
                    ) {
                        items(
                            items = orderedDisplayDocs,
                            key = { it.id }
                        ) { doc ->
                            val selectedIndex = selectedOrderedIds.indexOf(doc.id)
                            val isSelected = selectedIndex >= 0
                            val isPdf = doc.mimeType.contains("pdf", ignoreCase = true)
                            val catName = categoryMap[doc.categoryId]?.name ?: "Lainnya"

                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = !mergeState.isMerging) {
                                        selectedOrderedIds = if (isSelected) {
                                            selectedOrderedIds - doc.id
                                        } else {
                                            selectedOrderedIds + doc.id
                                        }
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        enabled = !mergeState.isMerging,
                                        onCheckedChange = { checked ->
                                            selectedOrderedIds = if (checked) {
                                                if (doc.id in selectedOrderedIds) selectedOrderedIds else selectedOrderedIds + doc.id
                                            } else {
                                                selectedOrderedIds - doc.id
                                            }
                                        }
                                    )

                                    if (isSelected) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "#${selectedIndex + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = doc.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildList {
                                                add(if (isPdf) "PDF" else "Gambar")
                                                if (doc.alias.isNotBlank()) add(doc.alias)
                                                if (selectedCategory == null) add(catName)
                                                if (doc.ownerTag.isNotBlank()) add(doc.ownerTag)
                                            }.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (isSelected) {
                                        IconButton(
                                            onClick = {
                                                if (selectedIndex > 0) {
                                                    val mutable = selectedOrderedIds.toMutableList()
                                                    val moved = mutable.removeAt(selectedIndex)
                                                    mutable.add(selectedIndex - 1, moved)
                                                    selectedOrderedIds = mutable
                                                }
                                            },
                                            enabled = !mergeState.isMerging && selectedIndex > 0,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                                contentDescription = "Naikkan urutan ${doc.name}"
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (selectedIndex < selectedOrderedIds.lastIndex) {
                                                    val mutable = selectedOrderedIds.toMutableList()
                                                    val moved = mutable.removeAt(selectedIndex)
                                                    mutable.add(selectedIndex + 1, moved)
                                                    selectedOrderedIds = mutable
                                                }
                                            },
                                            enabled = !mergeState.isMerging && selectedIndex < selectedOrderedIds.lastIndex,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Turunkan urutan ${doc.name}"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            enabled = !mergeState.isMerging
                        ) {
                            Text("Batal")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onConfirmMerge(
                                    selectedOrderedIds,
                                    outputTitle.trim(),
                                    selectedCategory?.id,
                                    saveToVault
                                )
                            },
                            enabled = !mergeState.isMerging && selectedOrderedIds.size >= 2,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("confirm_merge_pdf_button")
                        ) {
                            if (mergeState.isMerging) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Menggabungkan...")
                            } else {
                                Text("Gabung PDF")
                            }
                        }
                    }
                }
            }
        }
    }
}
