package com.example.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.DocumentVersionEntity
import com.example.data.local.entity.SyncStatus
import com.example.data.remote.AiDocumentDraftAnalysis
import com.example.data.remote.AiSummaryMode
import com.example.security.BiometricHelper
import com.example.ui.components.AiDocumentAssistantCard
import com.example.ui.components.AiDocumentChatDialog
import com.example.ui.components.CategoryIconMapper
import com.example.ui.components.DrivePermissionsDialog
import com.example.ui.components.categoryPathLabel
import com.example.ui.theme.ArzipkuStyledCard
import com.example.ui.theme.DangerRose
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessEmerald
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AiDocumentDetailUiState
import com.example.ui.viewmodel.DriveSharingUiState
import com.example.util.Formatters
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DocumentDetailScreen(
    document: DocumentEntity?,
    category: CategoryEntity?,
    allCategories: List<CategoryEntity>,
    versions: List<DocumentVersionEntity>,
    blockScreenshots: Boolean,
    sharingState: DriveSharingUiState,
    aiDetailState: AiDocumentDetailUiState,
    onPrepareAiDetail: (String) -> Unit,
    onRunAiSummary: (DocumentEntity, AiSummaryMode) -> Unit,
    onClearAiSummary: () -> Unit,
    onRefineMetadataWithAi: (DocumentEntity) -> Unit,
    onApplyRefinedMetadata: (DocumentEntity, AiDocumentDraftAnalysis) -> Unit,
    onDismissRefinedMetadata: () -> Unit,
    onSendAiChatQuestion: (DocumentEntity, String) -> Unit,
    onClearAiChat: () -> Unit,
    onBack: () -> Unit,
    onToggleOffline: (String, Boolean) -> Unit,
    onOpenInAppViewer: (String) -> Unit,
    onOpenFile: (String, String) -> Unit,
    onSaveToDevice: (String, Uri) -> Unit,
    onShareFile: (DocumentEntity) -> Unit,
    onShareWhatsApp: (DocumentEntity) -> Unit,
    onAddVersion: (String, Uri, String, String?) -> Unit,
    onUpdateMetadata: (String, String, String, String, Long?, String, String, String) -> Unit,
    onAddToCalendar: (DocumentEntity) -> Unit,
    onResolveConflict: (String, Boolean) -> Unit,
    onLoadDrivePermissions: (String, String) -> Unit,
    onShareDriveGmail: (String, String, String) -> Unit,
    onRevokeDrivePermission: (String, String) -> Unit,
    onMoveToTrash: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    // Apply FLAG_SECURE while on Document Detail screen if enabled
    DisposableEffect(activity, blockScreenshots) {
        if (activity != null && blockScreenshots) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (activity != null && !blockScreenshots) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    var isNumberRevealed by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showTrashConfirm by remember { mutableStateOf(false) }
    var showVersionSourceDialog by remember { mutableStateOf(false) }
    var showDriveSharingDialog by remember { mutableStateOf(false) }
    var showAiChatDialog by remember { mutableStateOf(false) }

    LaunchedEffect(document?.id) {
        document?.id?.let { onPrepareAiDetail(it) }
    }

    val saveToDeviceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(document?.mimeType ?: "*/*")
    ) { uri ->
        if (uri != null && document != null) {
            onSaveToDevice(document.id, uri)
        }
    }

    val versionFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && document != null) {
            val mime = context.contentResolver.getType(uri)
            onAddVersion(document.id, uri, "Pembaruan berkas", mime)
        }
    }

    val versionScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && document != null) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pdfUri = scanResult?.pdf?.uri
            val imgUri = scanResult?.pages?.firstOrNull()?.imageUri
            if (pdfUri != null) {
                onAddVersion(document.id, pdfUri, "Pindai versi baru (PDF)", "application/pdf")
            } else if (imgUri != null) {
                onAddVersion(document.id, imgUri, "Pindai versi baru", "image/jpeg")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Rincian Dokumen",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (document != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Ubah metadata dokumen")
                        }
                        IconButton(onClick = { showTrashConfirm = true }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Pindahkan ke Sampah",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (document == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Text("Dokumen tidak ditemukan.")
            }
            return@Scaffold
        }

        val isPdf = document.mimeType.contains("pdf", ignoreCase = true)
        val localFile = remember(document.localCachedPath) {
            document.localCachedPath?.let { File(it) }?.takeIf { it.exists() }
        }
        var pdfThumbnail by remember(localFile?.absolutePath, isPdf) {
            mutableStateOf<ImageBitmap?>(null)
        }
        LaunchedEffect(localFile?.absolutePath, isPdf) {
            if (isPdf && localFile != null) {
                pdfThumbnail = withContext(Dispatchers.IO) {
                    renderPdfFirstPageThumb(localFile)
                }?.asImageBitmap()
            } else {
                pdfThumbnail = null
            }
        }

        val catColor = Color(category?.colorHex ?: 0xFF2DD4A8)
        val daysLeft = document.expiryDateMillis?.let { Formatters.daysUntil(it) }
        val expiryBadgeColor = when {
            daysLeft == null -> MaterialTheme.colorScheme.onSurfaceVariant
            daysLeft <= 30 -> DangerRose
            daysLeft <= 90 -> WarningAmber
            else -> SuccessEmerald
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            if (document.syncStatus == SyncStatus.CONFLICT) {
                item {
                    ArzipkuStyledCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = WarningAmber
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Konflik Sinkronisasi Terdeteksi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = "Berkas di Google Drive berubah pada ${
                                    Formatters.formatDateTime(
                                        document.conflictRemoteModifiedTimeMillis ?: document.modifiedTimeMillis
                                    )
                                }, sementara ada perubahan lokal (${Formatters.formatDateTime(document.modifiedTimeMillis)}).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onResolveConflict(document.id, true) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Pakai Lokal")
                                }
                                OutlinedButton(
                                    onClick = { onResolveConflict(document.id, false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Pakai Drive")
                                }
                            }
                        }
                    }
                }
            }

            // 1. Hero Visual Preview Card with live PDF page-1 / image thumbnail, badges & full title
            item {
                ArzipkuStyledCard(
                    onClick = { onOpenInAppViewer(document.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("document_preview_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(236.dp)
                    ) {
                        when {
                            !isPdf && localFile != null -> {
                                AsyncImage(
                                    model = localFile,
                                    contentDescription = "Pratinjau ${document.name}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            isPdf && pdfThumbnail != null -> {
                                Image(
                                    bitmap = pdfThumbnail!!,
                                    contentDescription = "Pratinjau halaman pertama ${document.name}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    catColor.copy(alpha = 0.22f),
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                )
                                            )
                                        )
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(catColor.copy(alpha = 0.18f))
                                    ) {
                                        Icon(
                                            imageVector = if (isPdf) Icons.Rounded.PictureAsPdf else Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = catColor,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Gradient scrim for crisp legibility at top & bottom
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Black.copy(alpha = 0.45f),
                                            0.35f to Color.Transparent,
                                            0.58f to Color.Black.copy(alpha = 0.3f),
                                            1.0f to Color.Black.copy(alpha = 0.84f)
                                        )
                                    )
                                )
                        )

                        // Top badges: Category + Security / Sync status
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(14.dp)
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconForKey(category?.iconKey ?: "folder"),
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = category?.name ?: "Lainnya",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (blockScreenshots) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.58f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Shield,
                                                contentDescription = "Anti-screenshot aktif",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Terlindungi",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                val syncChipIcon = when (document.syncStatus) {
                                    SyncStatus.SYNCED -> Icons.Rounded.CloudDone
                                    SyncStatus.CONFLICT -> Icons.Rounded.WarningAmber
                                    else -> Icons.Rounded.CloudQueue
                                }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.58f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = syncChipIcon,
                                        contentDescription = "Status sinkronisasi",
                                        tint = if (document.syncStatus == SyncStatus.CONFLICT) WarningAmber else Color.White,
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                            .size(15.dp)
                                    )
                                }
                            }
                        }

                        // Bottom title + file info + Zoom pill
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(16.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = document.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        if (document.alias.isNotBlank()) {
                                            append(document.alias)
                                            append(" • ")
                                        }
                                        append(if (isPdf) "PDF" else "Gambar")
                                        append(" • ")
                                        append(Formatters.formatFileSize(document.fileSizeBytes))
                                        if (document.ownerTag.isNotBlank()) {
                                            append(" • ")
                                            append(document.ownerTag)
                                        }
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ZoomIn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Buka",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Quick Action Pill Row (Immediately reachable above fold)
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DetailQuickActionTile(
                        icon = Icons.Rounded.ZoomIn,
                        label = "Lihat",
                        highlighted = true,
                        onClick = { onOpenInAppViewer(document.id) },
                        testTag = "open_file_button",
                        modifier = Modifier.weight(1f)
                    )
                    DetailQuickActionTile(
                        icon = Icons.Rounded.Download,
                        label = "Simpan",
                        highlighted = false,
                        onClick = {
                            val ext = if (isPdf) ".pdf" else ".jpg"
                            saveToDeviceLauncher.launch("${document.name}$ext")
                        },
                        testTag = "save_device_button",
                        modifier = Modifier.weight(1f)
                    )
                    DetailQuickActionTile(
                        icon = Icons.Rounded.Share,
                        label = "Bagikan",
                        highlighted = false,
                        onClick = { onShareFile(document) },
                        testTag = "share_file_button",
                        modifier = Modifier.weight(1f)
                    )
                    DetailQuickActionTile(
                        icon = Icons.Rounded.GroupAdd,
                        label = "Keluarga",
                        highlighted = false,
                        onClick = {
                            onLoadDrivePermissions(document.id, document.name)
                            showDriveSharingDialog = true
                        },
                        testTag = "manage_drive_access_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2b. Direct WhatsApp Send CTA
            item {
                val waGreen = Color(0xFF1B9E4B)
                Surface(
                    color = waGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, waGreen.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onShareWhatsApp(document) }
                        .minimumInteractiveComponentSize()
                        .testTag("send_whatsapp_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_whatsapp),
                            contentDescription = null,
                            tint = waGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Kirim via WhatsApp",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = waGreen
                        )
                    }
                }
            }

            // 3. Compact Masked Document Number Card
            item {
                ArzipkuStyledCard(
                    modifier = Modifier.fillMaxWidth()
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
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Nomor Dokumen",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val displayedNumber = when {
                                    document.documentNumber.isBlank() -> "Belum diisi"
                                    isNumberRevealed -> document.documentNumber
                                    else -> Formatters.maskDocumentNumber(document.documentNumber)
                                }
                                Text(
                                    text = displayedNumber,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = if (document.documentNumber.isNotBlank()) JetBrainsMonoFamily else MaterialTheme.typography.titleMedium.fontFamily
                                    ),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (document.documentNumber.isBlank()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("document_number_text")
                                )
                            }
                        }

                        if (document.documentNumber.isNotBlank()) {
                            FilledTonalButton(
                                onClick = {
                                    if (isNumberRevealed) {
                                        isNumberRevealed = false
                                    } else if (activity != null) {
                                        BiometricHelper.authenticate(
                                            activity = activity,
                                            title = "Verifikasi Biometrik",
                                            subtitle = "Konfirmasi identitas untuk melihat nomor lengkap dokumen",
                                            onSuccess = { isNumberRevealed = true },
                                            onError = { msg -> onShowMessage(msg) }
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reveal_number_button")
                            ) {
                                Icon(
                                    imageVector = if (isNumberRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isNumberRevealed) "Tutup" else "Lihat")
                            }
                        } else {
                            TextButton(
                                onClick = { showEditDialog = true },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Isi")
                            }
                        }
                    }
                }
            }

            // 4. Structured Information & Expiry Card
            item {
                ArzipkuStyledCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "Informasi Berkas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        val categoryMap = remember(allCategories) { allCategories.associateBy { it.id } }
                        DetailIconRow(
                            icon = Icons.Rounded.Category,
                            iconTint = catColor,
                            label = "Kategori",
                            value = category?.let { categoryPathLabel(it, categoryMap) } ?: "Lainnya"
                        )
                        if (document.ownerTag.isNotBlank()) {
                            DetailRowDivider()
                            DetailIconRow(
                                icon = Icons.Rounded.Person,
                                iconTint = MaterialTheme.colorScheme.secondary,
                                label = "Pemilik / Tag",
                                value = document.ownerTag
                            )
                        }
                        DetailRowDivider()
                        DetailIconRow(
                            icon = Icons.Rounded.CalendarMonth,
                            iconTint = expiryBadgeColor,
                            label = "Masa Berlaku",
                            value = Formatters.expiryStatusLabel(document.expiryDateMillis),
                            valueColor = expiryBadgeColor
                        )
                        DetailRowDivider()
                        DetailIconRow(
                            icon = Icons.Rounded.History,
                            iconTint = MaterialTheme.colorScheme.primary,
                            label = "Versi",
                            value = "Versi ${document.currentVersion}"
                        )
                        DetailRowDivider()
                        DetailIconRow(
                            icon = Icons.Rounded.Storage,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "Ukuran",
                            value = Formatters.formatFileSize(document.fileSizeBytes)
                        )
                        DetailRowDivider()
                        DetailIconRow(
                            icon = Icons.Rounded.Schedule,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "Diperbarui",
                            value = Formatters.formatDateTime(document.modifiedTimeMillis)
                        )

                        if (document.expiryDateMillis != null) {
                            OutlinedButton(
                                onClick = { onAddToCalendar(document) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .padding(top = 2.dp)
                                    .testTag("add_calendar_button")
                            ) {
                                Icon(Icons.Rounded.EventAvailable, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tambah Pengingat ke Google Calendar")
                            }
                        }
                    }
                }
            }

            // 4b. Gemini AI Document Assistant Card
            item {
                AiDocumentAssistantCard(
                    document = document,
                    aiDetailState = aiDetailState,
                    onRunSummary = { mode -> onRunAiSummary(document, mode) },
                    onClearSummary = onClearAiSummary,
                    onSaveSummaryToNotes = { summaryText ->
                        val combinedNotes = if (document.notes.isBlank()) {
                            "[Ringkasan AI]:\n$summaryText"
                        } else {
                            "${document.notes}\n\n[Ringkasan AI]:\n$summaryText"
                        }
                        onUpdateMetadata(
                            document.id,
                            document.name,
                            document.categoryId,
                            document.documentNumber,
                            document.expiryDateMillis,
                            document.ownerTag,
                            combinedNotes,
                            document.alias
                        )
                    },
                    onOpenChat = { showAiChatDialog = true },
                    onRefineMetadata = { onRefineMetadataWithAi(document) },
                    onApplyRefinedMetadata = { analysis -> onApplyRefinedMetadata(document, analysis) },
                    onDismissRefinedMetadata = onDismissRefinedMetadata
                )
            }

            // 5. Grouped Notes, Offline Mode & Drive Sharing Card
            item {
                ArzipkuStyledCard(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Notes header + content
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Notes,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Catatan & Tag",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(
                                onClick = { showEditDialog = true },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(if (document.notes.isBlank() && document.ownerTag.isBlank()) "Tambah" else "Ubah")
                            }
                        }
                        Text(
                            text = document.notes.ifBlank { "Belum ada catatan lokasi berkas fisik atau info tambahan." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (document.notes.isBlank()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .testTag("document_notes_text")
                        )

                        DetailRowDivider()

                        // Offline Toggle Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (document.isOfflineAvailable) Icons.Rounded.OfflinePin else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = if (document.isOfflineAvailable) SuccessEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Tersedia Offline", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = "Simpan salinan di cache lokal terenkripsi",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = document.isOfflineAvailable,
                                onCheckedChange = { onToggleOffline(document.id, it) },
                                modifier = Modifier.testTag("offline_toggle_switch")
                            )
                        }

                        DetailRowDivider()

                        // Family Gmail Sharing Row
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onLoadDrivePermissions(document.id, document.name)
                                    showDriveSharingDialog = true
                                }
                                .padding(top = 12.dp, bottom = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GroupAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Akses Gmail Keluarga",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Atur izin Drive untuk pasangan atau keluarga",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Kelola akses Drive",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 6. Version History Section
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Riwayat Versi", style = MaterialTheme.typography.titleLarge)
                    }
                    TextButton(
                        onClick = { showVersionSourceDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_version_button")
                    ) {
                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tambah versi")
                    }
                }
            }

            items(versions, key = { it.id }) { ver ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "v${ver.versionNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ver.note,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${Formatters.formatDateTime(ver.uploadedAtMillis)} • ${Formatters.formatFileSize(ver.fileSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showVersionSourceDialog && document != null) {
        AlertDialog(
            onDismissRequest = { showVersionSourceDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Tambah Versi Baru") },
            text = { Text("Pilih sumber berkas untuk memperbarui versi dokumen ini.") },
            confirmButton = {
                Button(
                    onClick = {
                        showVersionSourceDialog = false
                        if (activity != null) {
                            val opts = GmsDocumentScannerOptions.Builder()
                                .setGalleryImportAllowed(true)
                                .setResultFormats(
                                    GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                                    GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
                                )
                                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                                .build()
                            GmsDocumentScanning.getClient(opts)
                                .getStartScanIntent(activity)
                                .addOnSuccessListener { sender ->
                                    versionScannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                }
                                .addOnFailureListener {
                                    versionFilePicker.launch(arrayOf("application/pdf", "image/*"))
                                }
                        }
                    }
                ) {
                    Text("Pindai Dokumen")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showVersionSourceDialog = false
                        versionFilePicker.launch(arrayOf("application/pdf", "image/*"))
                    }
                ) {
                    Text("Pilih Berkas / Foto")
                }
            }
        )
    }

    if (showTrashConfirm && document != null) {
        AlertDialog(
            onDismissRequest = { showTrashConfirm = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Pindahkan ke Sampah?") },
            text = { Text("Dokumen \"${document.name}\" akan disimpan di Sampah selama 30 hari sebelum dihapus permanen.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showTrashConfirm = false
                        onMoveToTrash(document.id)
                    }
                ) {
                    Text("Pindahkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTrashConfirm = false }) { Text("Batal") }
            }
        )
    }

    if (showEditDialog && document != null) {
        EditDocumentMetadataDialog(
            document = document,
            categories = allCategories,
            onDismiss = { showEditDialog = false },
            onSave = { newName, newAlias, newCat, newNum, newExp, newOwner, newNotes ->
                onUpdateMetadata(document.id, newName, newCat, newNum, newExp, newOwner, newNotes, newAlias)
                showEditDialog = false
            }
        )
    }

    if (showDriveSharingDialog && document != null) {
        DrivePermissionsDialog(
            title = "Akses Gmail Keluarga",
            subtitle = "Beri akses Google Drive untuk \"${document.name}\" ke akun Gmail keluarga Anda.",
            sharingState = sharingState,
            onDismiss = { showDriveSharingDialog = false },
            onShareEmail = { email, role ->
                onShareDriveGmail(document.id, email, role)
            },
            onRevokePermission = { permId ->
                onRevokeDrivePermission(document.id, permId)
            }
        )
    }

    if (showAiChatDialog && document != null) {
        AiDocumentChatDialog(
            documentName = document.name,
            aiDetailState = aiDetailState,
            onSendQuestion = { q -> onSendAiChatQuestion(document, q) },
            onClearChat = onClearAiChat,
            onDismiss = { showAiChatDialog = false }
        )
    }
}

@Composable
private fun DetailQuickActionTile(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bgColor = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = if (highlighted) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(18.dp),
        border = if (highlighted) null else BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fgColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailIconRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailRowDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
    )
}

private fun renderPdfFirstPageThumb(file: File): Bitmap? = runCatching {
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            if (renderer.pageCount <= 0) return null
            renderer.openPage(0).use { page ->
                val width = (page.width * 1.5f).toInt().coerceIn(320, 1200)
                val height = ((page.height.toFloat() / page.width.toFloat()) * width)
                    .toInt()
                    .coerceIn(320, 1600)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }
    }
}.getOrNull()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditDocumentMetadataDialog(
    document: DocumentEntity,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long?, String, String) -> Unit
) {
    var name by remember { mutableStateOf(document.name) }
    var alias by remember { mutableStateOf(document.alias) }
    var number by remember { mutableStateOf(document.documentNumber) }
    var ownerTag by remember { mutableStateOf(document.ownerTag) }
    var notes by remember { mutableStateOf(document.notes) }
    var catId by remember { mutableStateOf(document.categoryId) }
    var noExpiry by remember { mutableStateOf(document.expiryDateMillis == null) }
    var expiryMillis by remember { mutableStateOf(document.expiryDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Ubah Detail Dokumen") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama dokumen") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text("Alias / Label singkat (Opsional)") },
                    placeholder = { Text("Contoh: Tahap 1, Ijazah S1, Asli") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Nomor dokumen") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerTag,
                    onValueChange = { ownerTag = it },
                    label = { Text("Pemilik / Tag Keluarga") },
                    placeholder = { Text("Saya, Istri, Anak, dll.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                val categoryMap = remember(categories) { categories.associateBy { it.id } }
                Text("Kategori", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = catId == cat.id,
                            onClick = { catId = cat.id },
                            label = { Text(categoryPathLabel(cat, categoryMap)) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Tanpa masa berlaku", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = noExpiry,
                        onCheckedChange = {
                            noExpiry = it
                            if (it) expiryMillis = null
                        }
                    )
                }
                if (!noExpiry) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(expiryMillis?.let { Formatters.formatShortDate(it) } ?: "Pilih Tanggal")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim(),
                        alias.trim(),
                        catId,
                        number.trim(),
                        if (noExpiry) null else expiryMillis,
                        ownerTag.trim(),
                        notes.trim()
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = expiryMillis ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    expiryMillis = state.selectedDateMillis
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
