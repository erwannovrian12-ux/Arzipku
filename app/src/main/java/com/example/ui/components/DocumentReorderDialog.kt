package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.util.Formatters

@Composable
fun DocumentReorderDialog(
    category: CategoryEntity,
    documents: List<DocumentEntity>,
    onDismiss: () -> Unit,
    onSaveOrder: (List<String>) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var orderedDocs by remember(documents) { mutableStateOf(documents) }
    var draggedDocId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var itemHeightPx by remember { mutableFloatStateOf(168f) }

    val categoryColor = Color(category.colorHex)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp)
                .testTag("document_reorder_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(categoryColor.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = CategoryIconMapper.iconForKey(category.iconKey),
                            contentDescription = null,
                            tint = categoryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Atur Urutan Dokumen",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${category.name} • ${orderedDocs.size} berkas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Seret gagang kiri, ketuk panah naik/turun, atau pindah langsung ke paling atas atau paling bawah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Quick sort helpers
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            orderedDocs = orderedDocs.sortedByDescending { it.modifiedTimeMillis }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Terbaru dulu",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            orderedDocs = orderedDocs.sortedBy { it.name.lowercase() }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SortByAlpha,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Nama A–Z",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 390.dp)
                ) {
                    itemsIndexed(
                        items = orderedDocs,
                        key = { _, doc -> doc.id }
                    ) { index, doc ->
                        val isDragging = draggedDocId == doc.id
                        var rowMenuExpanded by remember { mutableStateOf(false) }

                        val subtitleText = remember(doc) {
                            buildList {
                                if (doc.alias.isNotBlank()) add(doc.alias)
                                if (doc.ownerTag.isNotBlank()) add(doc.ownerTag)
                                if (doc.documentNumber.isNotBlank()) {
                                    add(Formatters.maskDocumentNumber(doc.documentNumber))
                                } else {
                                    add(Formatters.formatFileSize(doc.fileSizeBytes))
                                }
                            }.joinToString(" • ")
                        }

                        Surface(
                            color = if (isDragging) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(
                                width = if (isDragging) 1.5.dp else 1.dp,
                                color = if (isDragging) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 1f else 0f)
                                .then(if (!isDragging) Modifier.animateItem() else Modifier)
                                .onGloballyPositioned { coords ->
                                    if (coords.size.height > 0) {
                                        itemHeightPx = coords.size.height.toFloat() + 16f
                                    }
                                }
                                .graphicsLayer {
                                    translationY = if (isDragging) dragOffsetY else 0f
                                    scaleX = if (isDragging) 1.02f else 1f
                                    scaleY = if (isDragging) 1.02f else 1f
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                // Drag handle
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .pointerInput(doc.id) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    draggedDocId = doc.id
                                                    dragOffsetY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount
                                                    val curIdx = orderedDocs.indexOfFirst { it.id == doc.id }
                                                    if (curIdx >= 0) {
                                                        val threshold = itemHeightPx * 0.6f
                                                        if (dragOffsetY > threshold && curIdx < orderedDocs.lastIndex) {
                                                            val mutable = orderedDocs.toMutableList()
                                                            val moved = mutable.removeAt(curIdx)
                                                            mutable.add(curIdx + 1, moved)
                                                            orderedDocs = mutable
                                                            dragOffsetY -= itemHeightPx
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        } else if (dragOffsetY < -threshold && curIdx > 0) {
                                                            val mutable = orderedDocs.toMutableList()
                                                            val moved = mutable.removeAt(curIdx)
                                                            mutable.add(curIdx - 1, moved)
                                                            orderedDocs = mutable
                                                            dragOffsetY += itemHeightPx
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    draggedDocId = null
                                                    dragOffsetY = 0f
                                                },
                                                onDragCancel = {
                                                    draggedDocId = null
                                                    dragOffsetY = 0f
                                                }
                                            )
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = "Seret ${doc.name}",
                                        tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // Position badge (1..N)
                                Surface(
                                    color = when (index) {
                                        0 -> MaterialTheme.colorScheme.primaryContainer
                                        orderedDocs.lastIndex -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = when (index) {
                                            0 -> MaterialTheme.colorScheme.onPrimaryContainer
                                            orderedDocs.lastIndex -> MaterialTheme.colorScheme.onSecondaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when (index) {
                                            0 -> "Paling atas • $subtitleText"
                                            orderedDocs.lastIndex -> "Paling bawah • $subtitleText"
                                            else -> subtitleText
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val mutable = orderedDocs.toMutableList()
                                            val moved = mutable.removeAt(index)
                                            mutable.add(index - 1, moved)
                                            orderedDocs = mutable
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Naikkan ${doc.name}"
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (index < orderedDocs.lastIndex) {
                                            val mutable = orderedDocs.toMutableList()
                                            val moved = mutable.removeAt(index)
                                            mutable.add(index + 1, moved)
                                            orderedDocs = mutable
                                        }
                                    },
                                    enabled = index < orderedDocs.lastIndex,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Turunkan ${doc.name}"
                                    )
                                }

                                Box {
                                    IconButton(
                                        onClick = { rowMenuExpanded = true },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Opsi posisi ${doc.name}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (rowMenuExpanded) {
                                        DropdownMenu(
                                            expanded = true,
                                            onDismissRequest = { rowMenuExpanded = false }
                                        ) {
                                            if (index > 0) {
                                                DropdownMenuItem(
                                                    text = { Text("Pindah ke paling atas") },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.VerticalAlignTop,
                                                            contentDescription = null
                                                        )
                                                    },
                                                    onClick = {
                                                        rowMenuExpanded = false
                                                        val mutable = orderedDocs.toMutableList()
                                                        val moved = mutable.removeAt(index)
                                                        mutable.add(0, moved)
                                                        orderedDocs = mutable
                                                    }
                                                )
                                            }
                                            if (index < orderedDocs.lastIndex) {
                                                DropdownMenuItem(
                                                    text = { Text("Pindah ke paling bawah") },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.VerticalAlignBottom,
                                                            contentDescription = null
                                                        )
                                                    },
                                                    onClick = {
                                                        rowMenuExpanded = false
                                                        val mutable = orderedDocs.toMutableList()
                                                        val moved = mutable.removeAt(index)
                                                        mutable.add(moved)
                                                        orderedDocs = mutable
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSaveOrder(orderedDocs.map { it.id }) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("save_document_order_button")
                    ) {
                        Text("Simpan Urutan")
                    }
                }
            }
        }
    }
}
