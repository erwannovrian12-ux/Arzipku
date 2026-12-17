package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.data.local.DefaultCategories
import com.example.data.local.entity.CategoryEntity
import com.example.data.remote.GeminiAiParser
import com.example.ui.components.CategoryFormDialog
import com.example.ui.components.categoryPathLabel
import com.example.ui.theme.PulsingSparkleIcon
import com.example.ui.viewmodel.AiDraftUiState
import com.example.util.DocumentOcrExtractor
import com.example.util.Formatters
import com.example.util.OcrExtractionResult
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddDocumentScreen(
    categories: List<CategoryEntity>,
    existingOwnerTags: List<String>,
    preselectedCategoryId: String?,
    aiDraftState: AiDraftUiState,
    onAnalyzeWithAi: (Uri, String?, String) -> Unit,
    onResetAiDraft: () -> Unit,
    createTempCameraFile: () -> File,
    onAddCategory: (String, String, Long, String?) -> Unit,
    onSaveDocument: (
        name: String,
        categoryId: String,
        documentNumber: String,
        expiryDateMillis: Long?,
        sourceUri: Uri,
        preferredMimeType: String?,
        offlineAvailable: Boolean,
        ownerTag: String,
        notes: String,
        ocrText: String,
        alias: String
    ) -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val coroutineScope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedMimeType by remember { mutableStateOf<String?>(null) }
    var ocrImageHintUri by remember { mutableStateOf<Uri?>(null) }
    var name by remember { mutableStateOf("") }
    var alias by remember { mutableStateOf("") }
    var selectedCategoryId by remember(preselectedCategoryId, categories) {
        mutableStateOf(
            preselectedCategoryId
                ?: categories.firstOrNull()?.id
                ?: DefaultCategories.OTHER_CATEGORY_ID
        )
    }
    var documentNumber by remember { mutableStateOf("") }
    var ownerTag by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var noExpiry by remember { mutableStateOf(false) }
    var expiryDateMillis by remember { mutableStateOf<Long?>(null) }
    var offlineAvailable by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var isScanningOcr by remember { mutableStateOf(false) }
    var ocrSummary by remember { mutableStateOf<String?>(null) }
    var extractedOcrText by remember { mutableStateOf("") }

    val applyOcrResult: (OcrExtractionResult, Boolean) -> Unit = { ocr, overwriteExisting ->
        if (ocr.fullText.isNotBlank()) {
            extractedOcrText = ocr.fullText
        }
        val filledParts = mutableListOf<String>()
        if ((overwriteExisting || name.isBlank()) && !ocr.suggestedName.isNullOrBlank()) {
            name = ocr.suggestedName
            filledParts.add("nama")
        }
        if (ocr.suggestedCategoryId != null &&
            (overwriteExisting || preselectedCategoryId == null) &&
            categories.any { it.id == ocr.suggestedCategoryId }
        ) {
            selectedCategoryId = ocr.suggestedCategoryId
        }
        if ((overwriteExisting || documentNumber.isBlank()) && !ocr.documentNumber.isNullOrBlank()) {
            documentNumber = ocr.documentNumber
            filledParts.add("nomor")
        }
        if (ocr.isLifetime && (overwriteExisting || (!noExpiry && expiryDateMillis == null))) {
            noExpiry = true
            expiryDateMillis = null
            filledParts.add("seumur hidup")
        } else if ((overwriteExisting || expiryDateMillis == null) && ocr.expiryDateMillis != null) {
            noExpiry = false
            expiryDateMillis = ocr.expiryDateMillis
            filledParts.add("masa berlaku")
        }
        if ((overwriteExisting || ownerTag.isBlank()) && !ocr.suggestedOwnerName.isNullOrBlank()) {
            ownerTag = ocr.suggestedOwnerName
            filledParts.add("pemilik")
        }

        ocrSummary = if (filledParts.isNotEmpty()) {
            "Terisi otomatis dari OCR: ${filledParts.joinToString(", ")}"
        } else if (ocr.rawTextPreview.isNotBlank()) {
            "Teks isi dokumen terindeks; silakan lengkapi detail secara manual."
        } else {
            "Tidak ada teks yang terbaca jelas. Anda dapat mengisi detail manual."
        }
    }

    val runOcrForUri: (Uri, String?, Boolean) -> Unit = { uri, mime, overwrite ->
        coroutineScope.launch {
            isScanningOcr = true
            val res = DocumentOcrExtractor.extractFromUri(context, uri, mime)
            res.onSuccess { extracted ->
                applyOcrResult(extracted, overwrite)
            }.onFailure {
                ocrSummary = "OCR tidak dapat membaca berkas ini; silakan isi detail manual."
            }
            isScanningOcr = false
        }
    }

    LaunchedEffect(selectedUri, selectedMimeType, ocrImageHintUri) {
        extractedOcrText = ""
        onResetAiDraft()
        val targetUri = ocrImageHintUri ?: selectedUri ?: return@LaunchedEffect
        val targetMime = if (ocrImageHintUri != null) "image/jpeg" else selectedMimeType
        runOcrForUri(targetUri, targetMime, false)
    }

    LaunchedEffect(aiDraftState.result) {
        val ai = aiDraftState.result ?: return@LaunchedEffect
        if (ai.suggestedTitle.isNotBlank()) {
            name = ai.suggestedTitle
        }
        if (alias.isBlank() && ai.suggestedAlias.isNotBlank()) {
            alias = ai.suggestedAlias
        }
        if (ai.documentNumber.isNotBlank()) {
            documentNumber = ai.documentNumber
        }
        if (ai.suggestedOwnerName.isNotBlank()) {
            ownerTag = ai.suggestedOwnerName
        }
        if (ai.suggestedNotes.isNotBlank()) {
            notes = ai.suggestedNotes
        }
        if (ai.suggestedCategoryId != null &&
            preselectedCategoryId == null &&
            categories.any { it.id == ai.suggestedCategoryId }
        ) {
            selectedCategoryId = ai.suggestedCategoryId
        }
        if (ai.isLifetime) {
            noExpiry = true
            expiryDateMillis = null
        } else if (ai.expiryDateMillis != null) {
            noExpiry = false
            expiryDateMillis = ai.expiryDateMillis
        }
        if (ai.searchTags.isNotEmpty()) {
            extractedOcrText = GeminiAiParser.mergeAiTagsIntoOcrText(extractedOcrText, ai.searchTags)
        }
        onShowMessage("Detail dokumen berhasil diisi otomatis dengan Gemini AI.")
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ocrImageHintUri = null
            selectedUri = uri
            selectedMimeType = context.contentResolver.getType(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ocrImageHintUri = null
            selectedUri = uri
            selectedMimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraUri != null) {
            ocrImageHintUri = null
            selectedUri = pendingCameraUri
            selectedMimeType = "image/jpeg"
        }
    }

    val launchCameraCapture = {
        val tempFile = createTempCameraFile()
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onShowMessage("Izin kamera diperlukan untuk mengambil foto dokumen.")
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pdfUri = scanResult?.pdf?.uri
            val pages = scanResult?.pages.orEmpty()
            val firstImageUri = pages.firstOrNull()?.imageUri
            if (pdfUri != null) {
                // Single-page scans (e.g. e-KTP) run OCR on the crisp JPEG directly; multi-page scans index all PDF pages.
                ocrImageHintUri = if (pages.size <= 1) firstImageUri else null
                selectedUri = pdfUri
                selectedMimeType = "application/pdf"
            } else if (firstImageUri != null) {
                ocrImageHintUri = null
                selectedUri = firstImageUri
                selectedMimeType = "image/jpeg"
            }
        }
    }

    val startDocumentScanner = {
        if (activity != null) {
            val options = GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(10)
                .setResultFormats(
                    GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                    GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
                )
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()

            GmsDocumentScanning.getClient(options)
                .getStartScanIntent(activity)
                .addOnSuccessListener { intentSender ->
                    scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                }
                .addOnFailureListener {
                    onShowMessage("Pemindai dokumen ML Kit tidak tersedia di perangkat ini. Gunakan foto kamera atau pilih berkas.")
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tambah Dokumen") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "1. Pilih atau Pindai Berkas",
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SourceOptionTile(
                    icon = Icons.Rounded.DocumentScanner,
                    label = "Scan Dokumen",
                    onClick = startDocumentScanner,
                    testTag = "source_scan_button",
                    modifier = Modifier.weight(1f)
                )
                SourceOptionTile(
                    icon = Icons.Rounded.CameraAlt,
                    label = "Kamera",
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) launchCameraCapture()
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    testTag = "source_camera_button",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SourceOptionTile(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = "Galeri Foto",
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    testTag = "source_gallery_button",
                    modifier = Modifier.weight(1f)
                )
                SourceOptionTile(
                    icon = Icons.Rounded.UploadFile,
                    label = "Pilih PDF/File",
                    onClick = {
                        filePickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                    },
                    testTag = "source_file_button",
                    modifier = Modifier.weight(1f)
                )
            }

            if (selectedUri != null) {
                val isPdf = selectedMimeType?.contains("pdf", ignoreCase = true) == true
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isPdf) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Berkas PDF terpilih",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Berkas PDF Siap Diunggah", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = selectedUri?.lastPathSegment ?: "dokumen.pdf",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = selectedUri,
                                contentDescription = "Pratinjau dokumen",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(22.dp))
                            )
                        }
                    }
                }

                // OCR Status & Re-scan Banner
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ocr_status_banner")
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
                            if (isScanningOcr) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isScanningOcr) {
                                    "Memindai nomor & masa berlaku otomatis (OCR)..."
                                } else {
                                    ocrSummary ?: "OCR otomatis siap membaca dokumen"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (!isScanningOcr) {
                            TextButton(
                                onClick = {
                                    val targetUri = ocrImageHintUri ?: selectedUri
                                    val targetMime = if (ocrImageHintUri != null) "image/jpeg" else selectedMimeType
                                    targetUri?.let { uri -> runOcrForUri(uri, targetMime, true) }
                                },
                                modifier = Modifier.testTag("rerun_ocr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Baca Ulang")
                            }
                        }
                    }
                }

                // Optional Gemini AI Smart Autofill Card
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                        .testTag("ai_autofill_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Isi Pintar & Nama Rapi (Gemini AI)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Opsional • Berkas dikirim ke Gemini AI hanya saat tombol ditekan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val targetUri = ocrImageHintUri ?: selectedUri
                                val targetMime = if (ocrImageHintUri != null) "image/jpeg" else selectedMimeType
                                targetUri?.let { uri ->
                                    onAnalyzeWithAi(uri, targetMime, extractedOcrText)
                                }
                            },
                            enabled = !aiDraftState.isAnalyzing,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ai_autofill_button")
                        ) {
                            PulsingSparkleIcon(
                                isActive = aiDraftState.isAnalyzing,
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (aiDraftState.isAnalyzing) {
                                    "Menganalisis berkas dengan Gemini AI..."
                                } else {
                                    "Isi Otomatis & Buat Tag AI"
                                }
                            )
                        }

                        if (!aiDraftState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = aiDraftState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        val tags = aiDraftState.result?.searchTags.orEmpty()
                        if (tags.isNotEmpty()) {
                            Text(
                                text = "Tag pencarian pintar tersimpan: ${tags.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Text(
                text = "2. Informasi Dokumen",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama Dokumen (mis. KTP Elektronik)") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_name_input")
            )

            OutlinedTextField(
                value = alias,
                onValueChange = { alias = it },
                label = { Text("Alias / Label Singkat (Opsional)") },
                placeholder = { Text("Contoh: Tahap 1, Ijazah S1, Asli") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_alias_input")
            )

            OutlinedTextField(
                value = documentNumber,
                onValueChange = { documentNumber = it },
                label = { Text("Nomor Dokumen / NIK / Paspor (Opsional)") },
                supportingText = { Text("Nomor akan dimasker otomatis dan dilindungi biometrik.") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_number_input")
            )

            // Owner / Family Tag
            OutlinedTextField(
                value = ownerTag,
                onValueChange = { ownerTag = it },
                label = { Text("Pemilik / Tag Keluarga (Opsional)") },
                placeholder = { Text("Contoh: Saya, Istri, Anak, Rumah") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_owner_tag_input")
            )

            val suggestedOwners = remember(existingOwnerTags) {
                (existingOwnerTags + listOf("Saya", "Istri", "Suami", "Anak", "Orang Tua"))
                    .distinct()
                    .take(8)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                suggestedOwners.forEach { tag ->
                    FilterChip(
                        selected = ownerTag.equals(tag, ignoreCase = true),
                        onClick = {
                            ownerTag = if (ownerTag.equals(tag, ignoreCase = true)) "" else tag
                        },
                        label = { Text(tag) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Bebas (Opsional)") },
                placeholder = { Text("Mis. Lokasi berkas fisik di map biru lemari kamar") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_notes_input")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Kategori", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showAddCategoryDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kategori Baru")
                }
            }

            val categoryMap = remember(categories) { categories.associateBy { it.id } }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(categoryPathLabel(cat, categoryMap)) }
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tanpa Masa Berlaku", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Aktifkan untuk dokumen seumur hidup (mis. KTP, Akta, Ijazah)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = noExpiry,
                            onCheckedChange = {
                                noExpiry = it
                                if (it) expiryDateMillis = null
                            }
                        )
                    }

                    if (!noExpiry) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("pick_expiry_date_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = expiryDateMillis?.let {
                                    "Berlaku s.d. ${Formatters.formatFullDate(it)}"
                                } ?: "Pilih Tanggal Masa Berlaku"
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tersedia Offline", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Simpan salinan di cache terenkripsi perangkat",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = offlineAvailable,
                        onCheckedChange = { offlineAvailable = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    val uri = selectedUri
                    if (uri == null) {
                        onShowMessage("Pilih atau pindai berkas dokumen terlebih dahulu.")
                        return@Button
                    }
                    if (name.isBlank()) {
                        onShowMessage("Isi nama dokumen terlebih dahulu.")
                        return@Button
                    }
                    onSaveDocument(
                        name.trim(),
                        selectedCategoryId,
                        documentNumber.trim(),
                        if (noExpiry) null else expiryDateMillis,
                        uri,
                        selectedMimeType,
                        offlineAvailable,
                        ownerTag.trim(),
                        notes.trim(),
                        extractedOcrText,
                        alias.trim()
                    )
                },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_document_button")
            ) {
                Text("Simpan ke Brankas", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = expiryDateMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        expiryDateMillis = datePickerState.selectedDateMillis
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showAddCategoryDialog) {
        CategoryFormDialog(
            initialCategory = null,
            availableParents = categories,
            onDismiss = { showAddCategoryDialog = false },
            onSave = { catName, iconKey, colorHex, parentId ->
                onAddCategory(catName, iconKey, colorHex, parentId)
                showAddCategoryDialog = false
            }
        )
    }
}

@Composable
private fun SourceOptionTile(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 2.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
