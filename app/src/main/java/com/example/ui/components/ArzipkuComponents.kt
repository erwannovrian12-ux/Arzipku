package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.local.AppVisualStyle
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.SyncStatus
import com.example.ui.theme.ArzipkuMotionSpecs
import com.example.ui.theme.ArzipkuStyleTokens
import com.example.ui.theme.ArzipkuStyledCard
import com.example.ui.theme.DangerRose
import com.example.ui.theme.LocalAppVisualStyle
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.clayInnerDepth
import com.example.ui.theme.clayPuffShadow
import com.example.ui.theme.neoBrutalistShadow
import com.example.ui.theme.tactilePressMotion
import com.example.util.Formatters

enum class TopTab {
    HOME, DOCUMENTS, TRASH, SETTINGS
}

@Composable
fun OfflineStatusBanner(
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !isOnline,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val style = LocalAppVisualStyle.current
        val isDark = LocalIsDarkTheme.current
        val shape = RoundedCornerShape(ArzipkuStyleTokens.smallCornerRadius(style))
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = shape,
            border = if (style == AppVisualStyle.NEO_BRUTALISM) {
                BorderStroke(2.dp, ArzipkuStyleTokens.neoBorderColor(isDark))
            } else null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("offline_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = "Mode offline",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Mode Offline — Perubahan akan disinkronkan saat terhubung",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
fun ErrorRetryBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalAppVisualStyle.current
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(ArzipkuStyleTokens.smallCornerRadius(style))
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = shape,
        border = if (style == AppVisualStyle.NEO_BRUTALISM) {
            BorderStroke(2.dp, ArzipkuStyleTokens.neoBorderColor(isDark))
        } else null,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("error_retry_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Galat",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("retry_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Coba lagi")
            }
        }
    }
}

@Composable
fun DocumentCard(
    document: DocumentEntity,
    category: CategoryEntity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    ocrSnippet: String? = null,
    showAliasHint: Boolean = false,
    onAliasClick: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val catColor = Color(category?.colorHex ?: 0xFF2DD4A8)
    val isPdf = document.mimeType.contains("pdf", ignoreCase = true)
    val daysLeft = document.expiryDateMillis?.let { Formatters.daysUntil(it) }
    val expiryColor = when {
        daysLeft == null -> MaterialTheme.colorScheme.onSurfaceVariant
        daysLeft < 0 -> DangerRose
        daysLeft <= 30 -> DangerRose
        daysLeft <= 90 -> WarningAmber
        else -> SuccessEmerald
    }

    val style = LocalAppVisualStyle.current
    val isDark = LocalIsDarkTheme.current
    val iconCorner = ArzipkuStyleTokens.smallCornerRadius(style)

    ArzipkuStyledCard(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("document_card_${document.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(iconCorner))
                    .background(catColor.copy(alpha = if (style == AppVisualStyle.NEO_BRUTALISM) 0.24f else 0.16f))
                    .then(
                        if (style == AppVisualStyle.NEO_BRUTALISM) {
                            Modifier.border(
                                1.5.dp,
                                ArzipkuStyleTokens.neoBorderColor(isDark),
                                RoundedCornerShape(iconCorner)
                            )
                        } else {
                            Modifier
                        }
                    )
            ) {
                Icon(
                    imageVector = if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Image,
                    contentDescription = if (isPdf) "Berkas PDF" else "Gambar dokumen",
                    tint = catColor,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                if (document.alias.isNotBlank() || (showAliasHint && onAliasClick != null)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        val hasAlias = document.alias.isNotBlank()
                        Surface(
                            color = if (hasAlias) {
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = if (hasAlias) null else BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (onAliasClick != null) {
                                        Modifier.clickable { onAliasClick() }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Label,
                                    contentDescription = null,
                                    tint = if (hasAlias) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (hasAlias) document.alias else "+ Alias",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (hasAlias) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (hasAlias) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = document.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (document.syncStatus == SyncStatus.CONFLICT) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Konflik sinkronisasi",
                            tint = WarningAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = catColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = category?.name ?: "Lainnya",
                            style = MaterialTheme.typography.labelMedium,
                            color = catColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (document.ownerTag.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = document.ownerTag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (document.documentNumber.isNotBlank()) {
                        Text(
                            text = Formatters.maskDocumentNumber(document.documentNumber),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = Formatters.expiryStatusLabel(document.expiryDateMillis),
                        style = MaterialTheme.typography.bodyMedium,
                        color = expiryColor,
                        fontWeight = if (daysLeft != null && daysLeft <= 90) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                if (!ocrSnippet.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val highlightedSnippet = remember(ocrSnippet, searchQuery, primaryColor) {
                        buildAnnotatedString {
                            val q = searchQuery.trim()
                            if (q.isEmpty()) {
                                append(ocrSnippet)
                            } else {
                                var cursor = 0
                                while (cursor < ocrSnippet.length) {
                                    val found = ocrSnippet.indexOf(q, startIndex = cursor, ignoreCase = true)
                                    if (found < 0) {
                                        append(ocrSnippet.substring(cursor))
                                        break
                                    }
                                    if (found > cursor) {
                                        append(ocrSnippet.substring(cursor, found))
                                    }
                                    withStyle(
                                        SpanStyle(
                                            color = primaryColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    ) {
                                        append(ocrSnippet.substring(found, found + q.length))
                                    }
                                    cursor = found + q.length
                                }
                            }
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FindInPage,
                                contentDescription = "Cocok di isi teks dokumen",
                                tint = primaryColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = highlightedSnippet,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val syncIcon = when (document.syncStatus) {
                    SyncStatus.SYNCED -> Icons.Rounded.CloudDone
                    SyncStatus.CONFLICT -> Icons.Rounded.WarningAmber
                    else -> Icons.Rounded.CloudQueue
                }
                val syncTint = when (document.syncStatus) {
                    SyncStatus.SYNCED -> MaterialTheme.colorScheme.primary
                    SyncStatus.CONFLICT -> WarningAmber
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Icon(
                    imageVector = syncIcon,
                    contentDescription = "Status sinkronisasi: ${document.syncStatus.name}",
                    tint = syncTint,
                    modifier = Modifier.size(18.dp)
                )
                if (document.isOfflineAvailable) {
                    Icon(
                        imageVector = Icons.Rounded.OfflinePin,
                        contentDescription = "Tersedia offline",
                        tint = SuccessEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DocumentSkeletonList(count: Int = 4) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer"
    )
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainer
    val brush = Brush.linearGradient(
        colors = listOf(baseColor, highlight, baseColor),
        start = Offset(translate - 300f, 0f),
        end = Offset(translate, 200f)
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = 16.dp)
    ) {
        repeat(count) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(brush)
            )
        }
    }
}

@Composable
fun ArzipkuBottomBar(
    selectedTab: TopTab,
    onSelectTab: (TopTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val style = LocalAppVisualStyle.current
    val isDark = LocalIsDarkTheme.current
    val barShape = when (style) {
        AppVisualStyle.NEO_BRUTALISM -> RoundedCornerShape(0.dp)
        AppVisualStyle.CLAYMORPHISM -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        AppVisualStyle.MATERIAL -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = if (style == AppVisualStyle.MATERIAL) 6.dp else 0.dp,
        shadowElevation = if (style == AppVisualStyle.NEO_BRUTALISM) 0.dp else 10.dp,
        shape = barShape,
        border = when (style) {
            AppVisualStyle.NEO_BRUTALISM -> BorderStroke(2.dp, ArzipkuStyleTokens.neoBorderColor(isDark))
            AppVisualStyle.CLAYMORPHISM -> BorderStroke(
                1.dp,
                ArzipkuStyleTokens.clayInnerHighlight(isDark).copy(alpha = if (isDark) 0.16f else 0.85f)
            )
            AppVisualStyle.MATERIAL -> null
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround,
                modifier = Modifier.fillMaxWidth()
            ) {
                BottomNavItem(
                    label = "Beranda",
                    selected = selectedTab == TopTab.HOME,
                    selectedIcon = Icons.Rounded.Home,
                    unselectedIcon = Icons.Outlined.Home,
                    testTag = "nav_home",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(TopTab.HOME)
                    }
                )
                BottomNavItem(
                    label = "Dokumen",
                    selected = selectedTab == TopTab.DOCUMENTS,
                    selectedIcon = Icons.Rounded.Description,
                    unselectedIcon = Icons.Outlined.Description,
                    testTag = "nav_documents",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(TopTab.DOCUMENTS)
                    }
                )

                // Center elevated "+" FAB
                val fabInteractionSource = remember { MutableInteractionSource() }
                val fabPressed by fabInteractionSource.collectIsPressedAsState()
                val fabShape = when (style) {
                    AppVisualStyle.NEO_BRUTALISM -> RoundedCornerShape(10.dp)
                    else -> CircleShape
                }
                val fabOuterMod = when (style) {
                    AppVisualStyle.NEO_BRUTALISM -> Modifier
                        .offset(y = (-4).dp)
                        .neoBrutalistShadow(
                            cornerRadius = 10.dp,
                            shadowColor = ArzipkuStyleTokens.neoBorderColor(isDark),
                            offset = 3.dp
                        )
                    AppVisualStyle.CLAYMORPHISM -> Modifier
                        .offset(y = (-4).dp)
                        .tactilePressMotion(isPressed = fabPressed, style = style)
                        .clayPuffShadow(cornerRadius = 28.dp, isDark = isDark)
                    AppVisualStyle.MATERIAL -> Modifier
                        .offset(y = (-4).dp)
                        .tactilePressMotion(isPressed = fabPressed, style = style)
                }
                Box(modifier = fabOuterMod) {
                    FloatingActionButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAddClick()
                        },
                        interactionSource = fabInteractionSource,
                        shape = fabShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = if (style == AppVisualStyle.MATERIAL) 4.dp else 0.dp
                        ),
                        modifier = Modifier
                            .size(56.dp)
                            .then(
                                if (style == AppVisualStyle.NEO_BRUTALISM) {
                                    Modifier.tactilePressMotion(
                                        isPressed = fabPressed,
                                        style = style,
                                        neoShiftDp = 2f
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .then(
                                when (style) {
                                    AppVisualStyle.NEO_BRUTALISM -> Modifier.border(
                                        2.5.dp,
                                        ArzipkuStyleTokens.neoBorderColor(isDark),
                                        fabShape
                                    )
                                    AppVisualStyle.CLAYMORPHISM -> Modifier.clayInnerDepth(
                                        cornerRadius = 28.dp,
                                        isDark = isDark
                                    )
                                    AppVisualStyle.MATERIAL -> Modifier
                                }
                            )
                            .testTag("fab_add_document")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Tambah dokumen baru",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                BottomNavItem(
                    label = "Sampah",
                    selected = selectedTab == TopTab.TRASH,
                    selectedIcon = Icons.Rounded.Delete,
                    unselectedIcon = Icons.Outlined.DeleteOutline,
                    testTag = "nav_trash",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(TopTab.TRASH)
                    }
                )
                BottomNavItem(
                    label = "Pengaturan",
                    selected = selectedTab == TopTab.SETTINGS,
                    selectedIcon = Icons.Rounded.Settings,
                    unselectedIcon = Icons.Outlined.Settings,
                    testTag = "nav_settings",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(TopTab.SETTINGS)
                    }
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val style = LocalAppVisualStyle.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = ArzipkuMotionSpecs.ColorTween,
        label = "navItemColor"
    )
    val pillColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            Color.Transparent
        },
        animationSpec = ArzipkuMotionSpecs.ColorTween,
        label = "navPillColor"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = ArzipkuMotionSpecs.QuickSpring,
        label = "navIconScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .tactilePressMotion(isPressed = isPressed, style = style, neoShiftDp = 1.5f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics { contentDescription = label }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(pillColor)
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

fun categoryPathLabel(
    category: CategoryEntity,
    categoryMap: Map<String, CategoryEntity>
): String {
    val parts = mutableListOf(category.name)
    var currentParentId = category.parentCategoryId
    val visited = mutableSetOf(category.id)
    while (currentParentId != null && visited.add(currentParentId)) {
        val parent = categoryMap[currentParentId] ?: break
        parts.add(0, parent.name)
        currentParentId = parent.parentCategoryId
    }
    return parts.joinToString(" / ")
}

@Composable
fun CategoryFormDialog(
    initialCategory: CategoryEntity?,
    availableParents: List<CategoryEntity> = emptyList(),
    initialParentCategoryId: String? = initialCategory?.parentCategoryId,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorHex: Long, parentCategoryId: String?) -> Unit
) {
    var name by remember { mutableStateOf(initialCategory?.name ?: "") }
    var selectedIcon by remember { mutableStateOf(initialCategory?.iconKey ?: "folder") }
    var selectedColor by remember { mutableLongStateOf(initialCategory?.colorHex ?: 0xFF2DD4A8) }
    var selectedParentId by remember(initialCategory?.id, initialParentCategoryId) {
        mutableStateOf(initialParentCategoryId)
    }

    val allMap = remember(availableParents) { availableParents.associateBy { it.id } }
    val validParents = remember(availableParents, initialCategory?.id) {
        if (initialCategory == null) {
            availableParents
        } else {
            val byParent = availableParents.groupBy { it.parentCategoryId }
            val excluded = mutableSetOf(initialCategory.id)
            val queue = ArrayDeque<String>()
            queue.add(initialCategory.id)
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                byParent[cur].orEmpty().forEach { child ->
                    if (excluded.add(child.id)) {
                        queue.add(child.id)
                    }
                }
            }
            availableParents.filterNot { it.id in excluded }
        }
    }
    val selectedParentLabel = remember(allMap, selectedParentId) {
        selectedParentId?.let { pid -> allMap[pid]?.let { categoryPathLabel(it, allMap) } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                text = when {
                    initialCategory != null -> "Ubah Kategori"
                    selectedParentLabel != null -> "Tambah Subkategori"
                    else -> "Tambah Kategori"
                },
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                // Live preview header
                val animatedPreviewColor by animateColorAsState(
                    targetValue = Color(selectedColor),
                    animationSpec = ArzipkuMotionSpecs.ColorTween,
                    label = "catPreviewColor"
                )
                Surface(
                    color = animatedPreviewColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(animatedPreviewColor.copy(alpha = 0.22f))
                        ) {
                            Icon(
                                imageVector = CategoryIconMapper.iconForKey(selectedIcon),
                                contentDescription = null,
                                tint = animatedPreviewColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = name.trim().ifBlank { "Nama Kategori Baru" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (selectedParentLabel != null) {
                                    "Di dalam kategori $selectedParentLabel"
                                } else {
                                    "Kategori utama • Pratinjau ikon & warna"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (selectedParentLabel != null) "Nama subkategori" else "Nama kategori") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_input")
                )

                if (validParents.isNotEmpty()) {
                    Text(
                        text = "Letakkan di dalam kategori (Opsional)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item(key = "parent_root") {
                            FilterChip(
                                selected = selectedParentId == null,
                                onClick = { selectedParentId = null },
                                label = { Text("Kategori Utama") }
                            )
                        }
                        lazyRowItems(validParents, key = { "parent_${it.id}" }) { parent ->
                            FilterChip(
                                selected = selectedParentId == parent.id,
                                onClick = { selectedParentId = parent.id },
                                label = { Text(categoryPathLabel(parent, allMap)) }
                            )
                        }
                    }
                }

                Text("Pilih warna", style = MaterialTheme.typography.labelLarge)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    lazyRowItems(CategoryIconMapper.availableColorHexes) { hex ->
                        val selected = selectedColor == hex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { selectedColor = hex }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (selected) Modifier.border(
                                            3.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape
                                        ) else Modifier
                                    )
                            )
                        }
                    }
                }

                Text(
                    text = "Pilih ikon (${CategoryIconMapper.availableIcons.size} pilihan)",
                    style = MaterialTheme.typography.labelLarge
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    items(CategoryIconMapper.availableIcons) { (key, desc) ->
                        val isChosen = selectedIcon == key
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .height(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isChosen) Color(selectedColor).copy(alpha = 0.22f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    width = if (isChosen) 2.dp else 0.dp,
                                    color = if (isChosen) Color(selectedColor) else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedIcon = key }
                                .padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = CategoryIconMapper.iconForKey(key),
                                contentDescription = desc,
                                tint = if (isChosen) Color(selectedColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isChosen) Color(selectedColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), selectedIcon, selectedColor, selectedParentId) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_category_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.PrivacyTip,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Kebijakan Privasi & Izin Akses") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                PrivacyBulletSection(
                    title = "1. Login Google & Identitas Akun",
                    body = "Arzipku hanya membaca nama, alamat email, dan foto profil Google Anda untuk menampilkan akun yang aktif dan menautkan penyimpanan pribadi Anda."
                )
                PrivacyBulletSection(
                    title = "2. Izin Terbatas Google Drive (drive.file)",
                    body = "Arzipku hanya meminta akses ke folder \"Arzipku Vault\" dan berkas yang Anda unggah atau buka melalui aplikasi. Arzipku tidak dapat membaca atau menghapus file lain di Google Drive Anda."
                )
                PrivacyBulletSection(
                    title = "3. Penyimpanan & Enkripsi",
                    body = "Aplikasi ini tidak memiliki server backend pihak ketiga. Semua dokumen disimpan langsung di Google Drive pribadi Anda serta di-cache secara lokal menggunakan basis data terenkripsi SQLCipher dan Android Keystore."
                )
                PrivacyBulletSection(
                    title = "4. Izin Perangkat Minimal",
                    body = "Kamera hanya digunakan saat Anda memilih memindai atau memotret dokumen. Notifikasi bersifat opsional untuk pengingat masa berlaku. Pemilihan foto memakai Android Photo Picker tanpa izin baca penyimpanan luas."
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Mengerti")
            }
        }
    )
}

@Composable
private fun PrivacyBulletSection(
    title: String,
    body: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
