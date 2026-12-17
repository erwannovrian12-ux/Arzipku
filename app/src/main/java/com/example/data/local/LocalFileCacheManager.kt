package com.example.data.local

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

data class CachedFileInfo(
    val path: String,
    val sizeBytes: Long,
    val mimeType: String
)

@Singleton
class LocalFileCacheManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cacheDir: File
        get() = File(context.filesDir, "vault_cache").apply { if (!exists()) mkdirs() }

    private val tempDir: File
        get() = File(context.cacheDir, "temp_captures").apply { if (!exists()) mkdirs() }

    private val sharedDocsDir: File
        get() = File(context.cacheDir, "shared_docs").apply { if (!exists()) mkdirs() }

    fun createTempCameraFile(): File {
        return File(tempDir, "arzipku_cam_${System.currentTimeMillis()}.jpg")
    }

    fun createTempMergedPdfFile(title: String): File {
        val batchDir = File(tempDir, "merged_${System.currentTimeMillis()}").apply { mkdirs() }
        val fileName = buildShareFileName(title, "application/pdf")
        return File(batchDir, fileName)
    }

    suspend fun prepareNamedShareFile(
        sourceFile: File,
        displayTitle: String,
        mimeType: String
    ): File = withContext(Dispatchers.IO) {
        pruneStaleShareDirs()
        val exportDir = File(sharedDocsDir, System.nanoTime().toString()).apply { mkdirs() }
        val targetFile = File(exportDir, buildShareFileName(displayTitle, mimeType))
        sourceFile.inputStream().use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        targetFile
    }

    private fun pruneStaleShareDirs(maxAgeMillis: Long = 6L * 60L * 60L * 1000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        sharedDocsDir.listFiles()?.forEach { child ->
            if (child.lastModified() < cutoff) {
                runCatching { child.deleteRecursively() }
            }
        }
    }

    suspend fun importFromUri(documentId: String, uri: Uri, preferredMimeType: String? = null): CachedFileInfo =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val detectedMime = preferredMimeType
                ?: resolver.getType(uri)
                ?: "application/octet-stream"
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(detectedMime)
                ?: if (detectedMime.contains("pdf")) "pdf" else "jpg"
            val destFile = File(cacheDir, "${documentId}.$ext")

            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Berkas tidak dapat dibaca dari perangkat.")

            CachedFileInfo(
                path = destFile.absolutePath,
                sizeBytes = destFile.length(),
                mimeType = detectedMime
            )
        }

    suspend fun saveStreamToCache(documentId: String, mimeType: String, inputStream: InputStream): CachedFileInfo =
        withContext(Dispatchers.IO) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                ?: if (mimeType.contains("pdf")) "pdf" else "bin"
            val destFile = File(cacheDir, "${documentId}.$ext")
            inputStream.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            CachedFileInfo(
                path = destFile.absolutePath,
                sizeBytes = destFile.length(),
                mimeType = mimeType
            )
        }

    suspend fun copyCacheToUri(cachedPath: String, targetUri: Uri) = withContext(Dispatchers.IO) {
        val src = File(cachedPath)
        if (!src.exists()) throw IllegalStateException("Berkas lokal belum tersedia di perangkat.")
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            src.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("Tidak dapat menulis ke lokasi tujuan.")
    }

    fun getFileIfExists(path: String?): File? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun deleteCachedFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    fun clearAllCachedFiles() {
        runCatching { cacheDir.deleteRecursively() }
        runCatching { tempDir.deleteRecursively() }
        runCatching { sharedDocsDir.deleteRecursively() }
    }

    companion object {
        fun buildShareFileName(displayTitle: String, mimeType: String): String {
            val normalizedMime = mimeType.lowercase()
            val ext = when {
                normalizedMime.contains("pdf") -> "pdf"
                normalizedMime == "image/jpeg" || normalizedMime == "image/jpg" -> "jpg"
                normalizedMime == "image/png" -> "png"
                normalizedMime == "image/webp" -> "webp"
                else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                    ?.takeIf { it.isNotBlank() }
                    ?: "bin"
            }
            var base = displayTitle
                .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), " ")
                .replace("..", " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .trim('.')
                .trim()
            val suffix = ".$ext"
            if (base.endsWith(suffix, ignoreCase = true)) {
                base = base.dropLast(suffix.length).trim().trim('.').trim()
            }
            val safeBase = base.take(80).trim().ifBlank { "Dokumen" }
            return "$safeBase$suffix"
        }
    }
}
