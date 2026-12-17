package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.entity.DocumentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentViewerScreen(
    document: DocumentEntity?,
    blockScreenshots: Boolean,
    onLoadFile: suspend (String) -> Result<File>,
    onOpenExternal: (String, String) -> Unit,
    onShareFile: (DocumentEntity) -> Unit,
    onShareWhatsApp: (DocumentEntity) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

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

    var localFile by remember { mutableStateOf<File?>(null) }
    var isLoadingFile by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    var pdfPageCount by remember { mutableIntStateOf(0) }
    var currentPdfPage by remember { mutableIntStateOf(0) }
    var renderedPdfPage by remember { mutableStateOf<ImageBitmap?>(null) }
    var isRenderingPdf by remember { mutableStateOf(false) }

    val isPdf = document?.mimeType?.contains("pdf", ignoreCase = true) == true
    val isImage = document?.mimeType?.startsWith("image/", ignoreCase = true) == true

    LaunchedEffect(document?.id, reloadTrigger) {
        val doc = document ?: return@LaunchedEffect
        isLoadingFile = true
        loadError = null
        onLoadFile(doc.id)
            .onSuccess { file ->
                localFile = file
                isLoadingFile = false
            }
            .onFailure { e ->
                loadError = e.localizedMessage ?: "Gagal memuat berkas dokumen."
                isLoadingFile = false
            }
    }

    LaunchedEffect(localFile, isPdf, currentPdfPage) {
        val file = localFile ?: return@LaunchedEffect
        if (!isPdf) return@LaunchedEffect
        isRenderingPdf = true
        val rendered = withContext(Dispatchers.IO) {
            renderPdfPage(file, currentPdfPage)
        }
        rendered.onSuccess { (count, bitmap) ->
            pdfPageCount = count
            renderedPdfPage = bitmap.asImageBitmap()
            loadError = null
        }.onFailure { e ->
            loadError = e.localizedMessage ?: "PDF tidak dapat dirender di penampil internal."
        }
        isRenderingPdf = false
    }

    val resetZoom: () -> Unit = {
        scale = 1f
        offset = Offset.Zero
    }

    Scaffold(
        containerColor = Color(0xFF0A0F0E),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF101817),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = {
                    Column {
                        Text(
                            text = document?.name ?: "Penampil Dokumen",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isPdf && pdfPageCount > 0) {
                            Text(
                                text = "Halaman ${currentPdfPage + 1} dari $pdfPageCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    if (document != null) {
                        IconButton(
                            onClick = { onShareWhatsApp(document) },
                            modifier = Modifier.testTag("viewer_whatsapp_button")
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_whatsapp),
                                contentDescription = "Kirim via WhatsApp",
                                tint = Color(0xFF25D366)
                            )
                        }
                        IconButton(onClick = { onShareFile(document) }) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Bagikan dokumen"
                            )
                        }
                        IconButton(onClick = { onOpenExternal(document.id, document.mimeType) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Buka di aplikasi eksternal"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            when {
                document == null -> {
                    Text(
                        text = "Dokumen tidak ditemukan.",
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                isLoadingFile -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Menyiapkan dokumen...",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                loadError != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Text(
                            text = loadError!!,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { reloadTrigger++ }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Coba lagi")
                            }
                            TextButton(onClick = { onOpenExternal(document.id, document.mimeType) }) {
                                Text("Buka di App Lain", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                localFile != null && (isImage || isPdf) -> {
                    BoxWithConstraints(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(currentPdfPage, localFile) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.4f
                                        }
                                    }
                                )
                            }
                            .pointerInput(currentPdfPage, localFile) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                                    val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                                    val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                                    val nextOffset = if (newScale <= 1.01f) {
                                        Offset.Zero
                                    } else {
                                        Offset(
                                            x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                            y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                        )
                                    }
                                    scale = newScale
                                    offset = nextOffset
                                }
                            }
                            .testTag("in_app_viewer_canvas")
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )

                        if (isPdf) {
                            val pageBitmap = renderedPdfPage
                            if (pageBitmap != null) {
                                Image(
                                    bitmap = pageBitmap,
                                    contentDescription = "Halaman PDF ${currentPdfPage + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = contentModifier
                                )
                            }
                            if (isRenderingPdf) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        } else {
                            AsyncImage(
                                model = localFile,
                                contentDescription = "Pratinjau ${document.name}",
                                contentScale = ContentScale.Fit,
                                modifier = contentModifier
                            )
                        }
                    }

                    if (blockScreenshots) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Anti-Screenshot Aktif",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Bottom Zoom & PDF Page Controls
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isPdf && pdfPageCount > 1) {
                                Surface(
                                    color = Color(0xFF1A2422).copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(20.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        IconButton(
                                            enabled = currentPdfPage > 0,
                                            onClick = {
                                                currentPdfPage = (currentPdfPage - 1).coerceAtLeast(0)
                                                resetZoom()
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                                                contentDescription = "Halaman sebelumnya",
                                                tint = if (currentPdfPage > 0) Color.White else Color.Gray
                                            )
                                        }
                                        Text(
                                            text = "${currentPdfPage + 1} / $pdfPageCount",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        )
                                        IconButton(
                                            enabled = currentPdfPage < pdfPageCount - 1,
                                            onClick = {
                                                currentPdfPage = (currentPdfPage + 1).coerceAtMost(pdfPageCount - 1)
                                                resetZoom()
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                                                contentDescription = "Halaman berikutnya",
                                                tint = if (currentPdfPage < pdfPageCount - 1) Color.White else Color.Gray
                                            )
                                        }
                                    }
                                }
                            }

                            Surface(
                                color = Color(0xFF1A2422).copy(alpha = 0.92f),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    IconButton(
                                        enabled = scale > 1.05f,
                                        onClick = {
                                            val next = (scale - 0.5f).coerceIn(1f, 5f)
                                            scale = next
                                            if (next <= 1.01f) offset = Offset.Zero
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ZoomOut,
                                            contentDescription = "Perkecil",
                                            tint = if (scale > 1.05f) Color.White else Color.Gray
                                        )
                                    }
                                    TextButton(
                                        onClick = resetZoom,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(
                                            text = "${(scale * 100).roundToInt()}%",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    IconButton(
                                        enabled = scale < 4.9f,
                                        onClick = {
                                            scale = (scale + 0.5f).coerceIn(1f, 5f)
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ZoomIn,
                                            contentDescription = "Perbesar",
                                            tint = if (scale < 4.9f) Color.White else Color.Gray
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Cubit untuk zoom • Ketuk 2x untuk memperbesar/reset",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                }
                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Text(
                            text = "Format berkas ini tidak dapat ditampilkan langsung.",
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = { onOpenExternal(document.id, document.mimeType) }) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Buka dengan Aplikasi Lain")
                        }
                    }
                }
            }
        }
    }
}

private fun renderPdfPage(file: File, pageIndex: Int): Result<Pair<Int, Bitmap>> = runCatching {
    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    pfd.use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            val count = renderer.pageCount
            if (count <= 0) throw IllegalStateException("PDF tidak memiliki halaman.")
            val safeIndex = pageIndex.coerceIn(0, count - 1)
            renderer.openPage(safeIndex).use { page ->
                val targetScale = 2
                val width = (page.width * targetScale).coerceIn(400, 2200)
                val height = ((page.height.toFloat() / page.width.toFloat()) * width)
                    .toInt()
                    .coerceIn(400, 3200)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                count to bitmap
            }
        }
    }
}
