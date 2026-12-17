package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import com.example.data.local.entity.DocumentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

data class MergedPdfOutput(
    val file: File,
    val pageCount: Int,
    val sizeBytes: Long
)

object PdfMergeHelper {

    private const val A4_SHORT = 1240
    private const val A4_LONG = 1754
    private const val PAGE_MARGIN = 44f

    suspend fun mergeToPdf(
        inputs: List<Pair<DocumentEntity, File>>,
        outputFile: File
    ): Result<MergedPdfOutput> = withContext(Dispatchers.IO) {
        runCatching {
            require(inputs.size >= 2) { "Pilih minimal 2 dokumen untuk digabungkan." }
            outputFile.parentFile?.mkdirs()

            val pdfDocument = PdfDocument()
            var pageNumber = 1

            try {
                for ((doc, file) in inputs) {
                    if (!file.exists() || file.length() == 0L) continue
                    val isPdf = doc.mimeType.contains("pdf", ignoreCase = true) ||
                        file.extension.equals("pdf", ignoreCase = true)

                    if (isPdf) {
                        pageNumber = appendPdfPages(pdfDocument, file, pageNumber)
                    } else {
                        val appended = appendImagePage(pdfDocument, file, pageNumber)
                        if (appended) pageNumber++
                    }
                }

                val totalPages = pageNumber - 1
                if (totalPages <= 0) {
                    throw IllegalStateException("Tidak ada halaman PDF atau gambar yang dapat digabungkan.")
                }

                outputFile.outputStream().use { out ->
                    pdfDocument.writeTo(out)
                }

                MergedPdfOutput(
                    file = outputFile,
                    pageCount = totalPages,
                    sizeBytes = outputFile.length()
                )
            } finally {
                pdfDocument.close()
            }
        }
    }

    private fun appendPdfPages(
        pdfDocument: PdfDocument,
        sourcePdf: File,
        startingPageNumber: Int
    ): Int {
        var nextPageNum = startingPageNumber
        val pfd = ParcelFileDescriptor.open(sourcePdf, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    val pageBitmap = renderer.openPage(i).use { srcPage ->
                        val rawW = (srcPage.width * 2).coerceAtLeast(600)
                        val rawH = (srcPage.height * 2).coerceAtLeast(600)
                        val maxScale = min(
                            1654f / rawW.toFloat(),
                            2340f / rawH.toFloat()
                        ).coerceAtMost(1f)
                        val targetW = (rawW * maxScale).roundToInt().coerceAtLeast(1)
                        val targetH = (rawH * maxScale).roundToInt().coerceAtLeast(1)
                        Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888).also { bmp ->
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }

                    try {
                        val pageInfo = PdfDocument.PageInfo.Builder(
                            pageBitmap.width,
                            pageBitmap.height,
                            nextPageNum
                        ).create()
                        val destPage = pdfDocument.startPage(pageInfo)
                        destPage.canvas.drawColor(Color.WHITE)
                        destPage.canvas.drawBitmap(pageBitmap, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
                        pdfDocument.finishPage(destPage)
                        nextPageNum++
                    } finally {
                        pageBitmap.recycle()
                    }
                }
            }
        }
        return nextPageNum
    }

    private fun appendImagePage(
        pdfDocument: PdfDocument,
        imageFile: File,
        pageNumber: Int
    ): Boolean {
        val bitmap = decodeOrientedBitmap(imageFile) ?: return false
        try {
            val isLandscape = bitmap.width > bitmap.height * 1.15f
            val pageW = if (isLandscape) A4_LONG else A4_SHORT
            val pageH = if (isLandscape) A4_SHORT else A4_LONG

            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val availW = pageW - PAGE_MARGIN * 2f
            val availH = pageH - PAGE_MARGIN * 2f
            val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
            val drawnW = bitmap.width * scale
            val drawnH = bitmap.height * scale
            val left = (pageW - drawnW) / 2f
            val top = (pageH - drawnH) / 2f

            val destRect = RectF(left, top, left + drawnW, top + drawnH)
            canvas.drawBitmap(
                bitmap,
                null,
                destRect,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            pdfDocument.finishPage(page)
            return true
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeOrientedBitmap(file: File): Bitmap? = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return@runCatching null

        var sampleSize = 1
        while (maxOf(rawW / sampleSize, rawH / sampleSize) > 2000) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@runCatching null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return@runCatching decoded

        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) {
            decoded.recycle()
        }
        rotated
    }.getOrNull()
}
