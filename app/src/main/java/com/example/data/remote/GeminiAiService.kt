package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeminiAiService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private class TransientAiRetryException(
        message: String,
        cause: Throwable? = null
    ) : Exception(message, cause)

    companion object {
        private const val TAG = "GeminiAiService"
        private const val FAST_MODEL = "gemini-3.5-flash-lite"
        private const val FALLBACK_MODEL = "gemini-4-hydrogen"
        private const val PRIMARY_TIMEOUT_MS = 18_000L
        private const val FALLBACK_TIMEOUT_MS = 32_000L
        private const val MAX_IMAGE_DIM = 960
        private const val MAX_PDF_PAGES = 2

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("""\b(?:408|429|500|502|503|504)\b""")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("""\b(?:400|401|403)\b""")
        private val NON_TRANSIENT_PHRASES = listOf(
            "app check",
            "attestation",
            "api key",
            "permission denied",
            "unauthenticated",
            "invalid argument",
            "safety",
            "blocked"
        )
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
            "timeout",
            "timed out",
            "temporarily",
            "try again",
            "internal",
            "connection",
            "reset",
            "eof"
        )
    }

    private val draftAnalysisSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "suggestedTitle" to Schema.string(description = "Nama berkas singkat dan rapi dalam bahasa Indonesia tanpa ekstensi, misal 'KTP Erwan Novrian'"),
                "suggestedAlias" to Schema.string(description = "Label singkat opsional seperti 'Asli', 'Tahap 1', atau string kosong jika tidak perlu"),
                "documentNumber" to Schema.string(description = "Nomor dokumen penting seperti NIK, No. SIM, No. Paspor, NPWP, atau string kosong"),
                "expiryDateIso" to Schema.string(description = "Tanggal masa berlaku format YYYY-MM-DD, atau string kosong jika tidak ada atau seumur hidup"),
                "isLifetime" to Schema.boolean(description = "true jika berlaku seumur hidup seperti e-KTP atau ijazah"),
                "suggestedCategoryId" to Schema.string(description = "ID kategori yang paling sesuai dari daftar yang diberikan, atau string kosong"),
                "suggestedOwnerName" to Schema.string(description = "Nama pemilik yang tertera di dokumen, atau string kosong"),
                "suggestedNotes" to Schema.string(description = "Ringkasan catatan 1-2 kalimat dalam bahasa Indonesia tentang isi penting dokumen"),
                "searchTags" to Schema.array(
                    items = Schema.string(),
                    description = "4 sampai 6 kata kunci pencarian huruf kecil dalam bahasa Indonesia/Inggris"
                )
            ),
            optionalProperties = listOf("suggestedAlias", "documentNumber", "expiryDateIso", "suggestedOwnerName")
        )
    }

    private val smartSearchSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "matchedDocumentIds" to Schema.array(
                    items = Schema.string(),
                    description = "Daftar ID dokumen dari katalog yang paling relevan dengan maksud pencarian"
                ),
                "explanation" to Schema.string(description = "Penjelasan singkat 1 kalimat dalam bahasa Indonesia mengapa dokumen tersebut dipilih")
            )
        )
    }

    private val checklistSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "purposeTitle" to Schema.string(description = "Judul keperluan atau pengurusan berkas"),
                "readinessSummary" to Schema.string(description = "Ringkasan status kesiapan berkas pengguna dalam bahasa Indonesia"),
                "availableItems" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "requirementName" to Schema.string(description = "Nama dokumen persyaratan"),
                            "matchedDocumentId" to Schema.string(description = "ID dokumen yang cocok dari katalog brankas"),
                            "statusNote" to Schema.string(description = "Catatan singkat misal 'Berlaku' atau 'Periksa masa berlaku'")
                        )
                    )
                ),
                "missingItems" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "requirementName" to Schema.string(description = "Nama dokumen persyaratan yang belum ditemukan di brankas"),
                            "advice" to Schema.string(description = "Saran singkat cara menyiapkan dokumen tersebut")
                        )
                    )
                )
            )
        )
    }

    private fun createGeneralModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val draftPrimaryModel by lazy {
        createStructuredModel(FAST_MODEL, ThinkingLevel.MINIMAL, draftAnalysisSchema, 4096)
    }
    private val draftFallbackModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.LOW, draftAnalysisSchema, 4096)
    }

    private val searchPrimaryModel by lazy {
        createStructuredModel(FAST_MODEL, ThinkingLevel.MINIMAL, smartSearchSchema, 4096)
    }
    private val searchFallbackModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.LOW, smartSearchSchema, 4096)
    }

    private val checklistPrimaryModel by lazy {
        createStructuredModel(FAST_MODEL, ThinkingLevel.MINIMAL, checklistSchema, 8192)
    }
    private val checklistFallbackModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.LOW, checklistSchema, 8192)
    }

    private val readerPrimaryModel by lazy {
        createGeneralModel(
            modelName = FAST_MODEL,
            level = ThinkingLevel.MINIMAL,
            systemPrompt = "Anda adalah asisten analisis dokumen pribadi Arzipku. Jawab dalam bahasa Indonesia yang jelas, ringkas, akurat sesuai isi dokumen tanpa mengarang fakta."
        )
    }
    private val readerFallbackModel by lazy {
        createGeneralModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.LOW,
            systemPrompt = "Anda adalah asisten analisis dokumen pribadi Arzipku. Jawab dalam bahasa Indonesia yang jelas, ringkas, akurat sesuai isi dokumen tanpa mengarang fakta."
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is TransientAiRetryException ||
            e is RequestTimeoutException ||
            e is QuotaExceededException ||
            e is IOException
        ) {
            return true
        }
        if (e is PromptBlockedException) {
            return false
        }
        val fullMsg = buildString {
            append(e.message.orEmpty())
            append(' ')
            append(e.cause?.message.orEmpty())
        }.lowercase()

        if (NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(fullMsg) ||
            NON_TRANSIENT_PHRASES.any { phrase -> phrase in fullMsg }
        ) {
            return false
        }

        if (e is FirebaseAIException) {
            return true
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(fullMsg) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in fullMsg }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back: ${e.message}", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun toFriendlyErrorMessage(e: Exception, defaultMsg: String): String {
        if (e is TimeoutCancellationException || e is RequestTimeoutException) {
            return "Permintaan ke Gemini AI melebihi batas waktu. Periksa koneksi lalu coba lagi."
        }
        val msg = e.localizedMessage.orEmpty()
        val causeMsg = e.cause?.localizedMessage.orEmpty()
        val lower = "$msg $causeMsg".lowercase()
        return when {
            "app check" in lower || "403" in lower || "attestation" in lower ->
                "Verifikasi App Check belum aktif untuk permintaan AI ($msg)."
            "quota" in lower || "429" in lower || "resource_exhausted" in lower || "resource exhausted" in lower ->
                "Kuota gratis Gemini AI sedang sibuk sementara. Coba lagi beberapa detik."
            e is IOException ||
                "network" in lower ||
                "unable to resolve host" in lower ||
                "failed to connect" in lower ||
                "socket" in lower ||
                "unavailable" in lower ->
                "Koneksi internet tidak stabil atau terputus. Coba lagi."
            "blocked" in lower || "safety" in lower ->
                "Permintaan ditahan oleh filter keamanan model AI."
            else -> msg.ifBlank { defaultMsg }
        }
    }

    suspend fun analyzeDocumentDraft(
        uri: Uri,
        mimeType: String?,
        categories: List<CategoryEntity>,
        ocrTextHint: String = ""
    ): Result<AiDocumentDraftAnalysis> = withContext(Dispatchers.IO) {
        val cleanHint = GeminiAiParser.stripAiTags(ocrTextHint)
        val resolvedMime = mimeType ?: context.contentResolver.getType(uri).orEmpty()
        val maxPages = if (cleanHint.length >= 500) 1 else MAX_PDF_PAGES
        val bitmaps = loadBitmapsFromUri(uri, resolvedMime, maxPages = maxPages, maxDim = MAX_IMAGE_DIM)
        try {
            if (bitmaps.isEmpty() && cleanHint.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Berkas tidak dapat dibaca untuk analisis Gemini AI.")
                )
            }
            val result = executeDraftAnalysis(bitmaps, cleanHint, categories)
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "analyzeDocumentDraft failed", e)
            Result.failure(IllegalStateException(toFriendlyErrorMessage(e, "Gagal menganalisis dokumen dengan Gemini AI.")))
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun analyzeExistingDocument(
        document: DocumentEntity,
        localFile: File?,
        categories: List<CategoryEntity>
    ): Result<AiDocumentDraftAnalysis> = withContext(Dispatchers.IO) {
        val cleanOcr = GeminiAiParser.stripAiTags(document.ocrText)
        val maxPages = if (cleanOcr.length >= 500) 1 else MAX_PDF_PAGES
        val bitmaps = if (localFile != null && localFile.exists()) {
            loadBitmapsFromFile(localFile, document.mimeType, maxPages = maxPages, maxDim = MAX_IMAGE_DIM)
        } else {
            emptyList()
        }
        try {
            if (bitmaps.isEmpty() && cleanOcr.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Berkas lokal atau teks OCR belum tersedia untuk dianalisis.")
                )
            }
            val hint = buildString {
                append("Judul saat ini: ${document.name}\n")
                if (document.notes.isNotBlank()) append("Catatan: ${document.notes}\n")
                if (cleanOcr.isNotBlank()) append(cleanOcr.take(8_000))
            }
            val result = executeDraftAnalysis(bitmaps, hint, categories)
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "analyzeExistingDocument failed", e)
            Result.failure(IllegalStateException(toFriendlyErrorMessage(e, "Gagal merapikan metadata dokumen dengan Gemini AI.")))
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    private suspend fun executeDraftAnalysis(
        bitmaps: List<Bitmap>,
        ocrTextHint: String,
        categories: List<CategoryEntity>
    ): AiDocumentDraftAnalysis {
        val catLines = categories.joinToString("\n") { "- ${it.id}: ${it.name}" }
        val validCategoryIds = categories.map { it.id }.toSet()
        val promptContent = content {
            bitmaps.forEach { bmp -> image(bmp) }
            text(
                buildString {
                    appendLine("Analisis dokumen ini dan ekstrak informasi untuk brankas arsip pribadi.")
                    appendLine("Aturan:")
                    appendLine("1. suggestedTitle: Buat nama file yang sangat rapi dan manusiawi (misal 'KTP Erwan Novrian', 'STNK Honda Vario B 1234 XY', 'Polis Asuransi Kesehatan'), maksimal 60 karakter, tanpa ekstensi .pdf/.jpg.")
                    appendLine("2. documentNumber: Isi nomor identitas utama (NIK 16 digit, No SIM, No Paspor, NPWP, No Polis, Plat/No STNK, atau nomor surat) jika terlihat.")
                    appendLine("3. expiryDateIso: Format YYYY-MM-DD jika ada tanggal berlaku/jatuh tempo. Jika e-KTP / Seumur Hidup / tidak memiliki masa berlaku, set isLifetime=true dan expiryDateIso=\"\".")
                    appendLine("4. suggestedCategoryId: Pilih satu ID paling cocok dari daftar berikut:")
                    appendLine(catLines)
                    appendLine("5. suggestedNotes: Buat ringkasan isi/detail penting 1-2 kalimat bahasa Indonesia.")
                    appendLine("6. searchTags: Beri 4-6 kata kunci pencarian huruf kecil agar mudah dicari.")
                    if (ocrTextHint.isNotBlank()) {
                        appendLine("\nTeks OCR tambahan:")
                        appendLine(ocrTextHint.take(6_000))
                    }
                }
            )
        }

        return runWithFallback(draftPrimaryModel, draftFallbackModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            val jsonString = buffer.toString()
            if (jsonString.isBlank()) {
                throw TransientAiRetryException("Gemini AI tidak mengembalikan hasil analisis.")
            }
            try {
                GeminiAiParser.parseDraftAnalysisJson(
                    jsonString = jsonString,
                    validCategoryIds = validCategoryIds
                )
            } catch (e: Exception) {
                throw TransientAiRetryException("Respons JSON analisis tidak lengkap.", e)
            }
        }
    }

    fun streamDocumentSummaryOrTranslation(
        document: DocumentEntity,
        localFile: File?,
        mode: AiSummaryMode
    ): Flow<AiTextUiState> = flow {
        emit(AiTextUiState.Loading)
        val cleanOcr = GeminiAiParser.stripAiTags(document.ocrText)
        val isPdf = document.mimeType.contains("pdf", ignoreCase = true)
        val hasRichText = if (isPdf) cleanOcr.length >= 250 else cleanOcr.length >= 450
        val bitmaps = withContext(Dispatchers.IO) {
            if (!hasRichText && localFile != null && localFile.exists()) {
                loadBitmapsFromFile(localFile, document.mimeType, maxPages = 2, maxDim = 900)
            } else {
                emptyList()
            }
        }
        try {
            if (bitmaps.isEmpty() && cleanOcr.isBlank()) {
                emit(
                    AiTextUiState.Error(
                        mode,
                        "Unduh salinan lokal atau jalankan OCR terlebih dahulu agar Gemini AI bisa membaca dokumen ini."
                    )
                )
                return@flow
            }

            val instructionText = when (mode) {
                AiSummaryMode.SUMMARY -> buildString {
                    appendLine("Ringkas isi dokumen \"${document.name}\" dalam bahasa Indonesia menggunakan poin-poin singkat yang jelas:")
                    appendLine("- Jenis & tujuan dokumen")
                    appendLine("- Pihak / pemilik / instansi penerbit")
                    appendLine("- Angka, nominal biaya, atau nomor penting (jika ada)")
                    appendLine("- Tanggal terbit, jatuh tempo, atau masa berlaku")
                    appendLine("- Poin hak, kewajiban, atau syarat utama yang perlu diperhatikan")
                }
                AiSummaryMode.TRANSLATE_ID -> buildString {
                    appendLine("Terjemahkan dan jelaskan isi utama dokumen \"${document.name}\" ke dalam bahasa Indonesia yang rapi, natural, dan mudah dipahami.")
                    appendLine("Pertahankan istilah resmi atau angka penting agar tetap akurat.")
                }
            }

            val promptContent = content {
                bitmaps.forEach { bmp -> image(bmp) }
                text(
                    buildString {
                        appendLine(instructionText)
                        if (document.notes.isNotBlank()) {
                            appendLine("Catatan pengguna: ${document.notes}")
                        }
                        if (cleanOcr.isNotBlank()) {
                            appendLine("\nTeks dokumen:")
                            appendLine(cleanOcr.take(10_000))
                        }
                    }
                )
            }

            val fullText = runWithFallback(readerPrimaryModel, readerFallbackModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiTextUiState.Streaming(mode, buffer.toString()))
                    }
                }
                val result = buffer.toString()
                if (result.isBlank()) {
                    throw TransientAiRetryException("Gemini AI mengembalikan respons kosong.")
                }
                result
            }

            emit(AiTextUiState.Success(mode, fullText))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "streamDocumentSummaryOrTranslation failed", e)
            emit(
                AiTextUiState.Error(
                    mode,
                    toFriendlyErrorMessage(e, "Gagal memproses dokumen dengan Gemini AI.")
                )
            )
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }.flowOn(Dispatchers.IO)

    fun streamDocumentChatReply(
        document: DocumentEntity,
        localFile: File?,
        priorMessages: List<AiChatMessage>,
        userQuestion: String
    ): Flow<Result<Pair<String, Boolean>>> = flow {
        val cleanOcr = GeminiAiParser.stripAiTags(document.ocrText)
        val hasUsableText = cleanOcr.length >= 200
        val bitmaps = withContext(Dispatchers.IO) {
            if (!hasUsableText && localFile != null && localFile.exists()) {
                loadBitmapsFromFile(localFile, document.mimeType, maxPages = 1, maxDim = 850)
            } else {
                emptyList()
            }
        }
        try {
            if (bitmaps.isEmpty() && cleanOcr.isBlank()) {
                emit(
                    Result.failure(
                        IllegalStateException("Dokumen belum tersedia secara lokal atau belum memiliki teks OCR untuk ditanyakan.")
                    )
                )
                return@flow
            }

            val docContextText = buildString {
                appendLine("Konteks dokumen yang sedang dibahas:")
                appendLine("Judul: ${document.name}")
                if (document.alias.isNotBlank()) appendLine("Alias: ${document.alias}")
                if (document.ownerTag.isNotBlank()) appendLine("Pemilik: ${document.ownerTag}")
                if (document.expiryDateMillis != null) {
                    appendLine("Masa berlaku: ${Formatters.expiryStatusLabel(document.expiryDateMillis)}")
                }
                if (document.notes.isNotBlank()) appendLine("Catatan: ${document.notes}")
                if (cleanOcr.isNotBlank()) {
                    appendLine("Teks isi dokumen:")
                    appendLine(cleanOcr.take(8_000))
                }
            }

            val history = mutableListOf<Content>()
            history.add(
                content("user") {
                    bitmaps.forEach { bmp -> image(bmp) }
                    text("Pelajari dokumen berikut untuk sesi tanya jawab:\n$docContextText")
                }
            )
            history.add(
                content("model") {
                    text("Baik, saya sudah mempelajari dokumen \"${document.name}\". Silakan ajukan pertanyaan Anda.")
                }
            )
            priorMessages.takeLast(8).forEach { msg ->
                history.add(
                    content(if (msg.isUser) "user" else "model") {
                        text(msg.text)
                    }
                )
            }

            val finalReply = runWithFallback(readerPrimaryModel, readerFallbackModel) { model ->
                val chat = model.startChat(history = history)
                val buffer = StringBuilder()
                chat.sendMessageStream(userQuestion).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(Result.success(buffer.toString() to false))
                    }
                }
                val result = buffer.toString()
                if (result.isBlank()) {
                    throw TransientAiRetryException("Gemini AI tidak mengembalikan jawaban.")
                }
                result
            }

            emit(Result.success(finalReply to true))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "streamDocumentChatReply failed", e)
            emit(Result.failure(IllegalStateException(toFriendlyErrorMessage(e, "Gagal menjawab pertanyaan tentang dokumen."))))
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun smartSearchDocuments(
        query: String,
        documents: List<DocumentEntity>,
        categoryMap: Map<String, CategoryEntity>
    ): Result<AiSmartSearchResult> = withContext(Dispatchers.IO) {
        try {
            if (query.isBlank() || documents.isEmpty()) {
                return@withContext Result.success(AiSmartSearchResult(query = query))
            }
            val catalog = GeminiAiParser.buildSafeCatalogForPrompt(documents, categoryMap)
            val validIds = documents.map { it.id }.toSet()
            val prompt = buildString {
                appendLine("Pengguna mencari dokumen di brankas dengan kueri bahasa alami: \"$query\"")
                appendLine("Pilih semua ID dokumen yang relevan berdasarkan makna, sinonim, kategori, pemilik, catatan, atau cuplikan isi.")
                appendLine("\nKatalog dokumen:")
                appendLine(catalog)
            }

            val parsed = runWithFallback(searchPrimaryModel, searchFallbackModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                val jsonString = buffer.toString()
                if (jsonString.isBlank()) {
                    throw TransientAiRetryException("Gemini AI mengembalikan hasil pencarian kosong.")
                }
                try {
                    GeminiAiParser.parseSmartSearchJson(
                        query = query,
                        jsonString = jsonString,
                        validDocumentIds = validIds
                    )
                } catch (e: Exception) {
                    throw TransientAiRetryException("Respons JSON pencarian pintar tidak lengkap.", e)
                }
            }
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "smartSearchDocuments failed", e)
            Result.failure(IllegalStateException(toFriendlyErrorMessage(e, "Gagal melakukan pencarian pintar AI.")))
        }
    }

    suspend fun checkDocumentChecklist(
        purpose: String,
        documents: List<DocumentEntity>,
        categoryMap: Map<String, CategoryEntity>
    ): Result<AiChecklistResult> = withContext(Dispatchers.IO) {
        try {
            if (purpose.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Isi keperluan pengurusan berkas terlebih dahulu."))
            }
            val catalog = if (documents.isEmpty()) {
                "(Brankas saat ini belum memiliki dokumen)"
            } else {
                GeminiAiParser.buildSafeCatalogForPrompt(documents, categoryMap)
            }
            val docsById = documents.associateBy { it.id }
            val prompt = buildString {
                appendLine("Pengguna ingin menyiapkan kelengkapan berkas untuk keperluan: \"$purpose\".")
                appendLine("Periksa daftar dokumen persyaratan umum di Indonesia untuk keperluan tersebut, lalu cocokkan dengan dokumen yang sudah tersedia di katalog brankas.")
                appendLine("Untuk setiap persyaratan yang sudah ada di katalog, masukkan ke availableItems dengan matchedDocumentId yang PERSIS sama dari katalog.")
                appendLine("Untuk persyaratan yang belum ada di katalog, masukkan ke missingItems beserta saran singkat.")
                appendLine("\nKatalog brankas:")
                appendLine(catalog)
            }

            val parsed = runWithFallback(checklistPrimaryModel, checklistFallbackModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                val jsonString = buffer.toString()
                if (jsonString.isBlank()) {
                    throw TransientAiRetryException("Gemini AI tidak mengembalikan daftar kelengkapan berkas.")
                }
                try {
                    GeminiAiParser.parseChecklistJson(
                        jsonString = jsonString,
                        documentsById = docsById
                    )
                } catch (e: Exception) {
                    throw TransientAiRetryException("Respons JSON checklist berkas tidak lengkap.", e)
                }
            }
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "checkDocumentChecklist failed", e)
            Result.failure(IllegalStateException(toFriendlyErrorMessage(e, "Gagal memeriksa kelengkapan berkas dengan Gemini AI.")))
        }
    }

    private fun loadBitmapsFromUri(
        uri: Uri,
        mimeType: String?,
        maxPages: Int = MAX_PDF_PAGES,
        maxDim: Int = MAX_IMAGE_DIM
    ): List<Bitmap> = runCatching {
        val resolvedMime = mimeType ?: context.contentResolver.getType(uri) ?: ""
        if (resolvedMime.contains("pdf", ignoreCase = true)) {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return emptyList()
            renderPdfBitmaps(pfd, maxPages, maxDim)
        } else {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val sample = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return emptyList()
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val rotated = rotateBitmapIfNeeded(decoded, orientation)
            if (rotated !== decoded) decoded.recycle()
            val scaled = downscaleIfNeeded(rotated, maxDim)
            if (scaled !== rotated) rotated.recycle()
            listOf(scaled)
        }
    }.getOrDefault(emptyList())

    private fun loadBitmapsFromFile(
        file: File,
        mimeType: String,
        maxPages: Int = MAX_PDF_PAGES,
        maxDim: Int = MAX_IMAGE_DIM
    ): List<Bitmap> = runCatching {
        if (!file.exists()) return emptyList()
        if (mimeType.contains("pdf", ignoreCase = true) || file.extension.equals("pdf", ignoreCase = true)) {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderPdfBitmaps(pfd, maxPages, maxDim)
        } else {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val sample = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDim)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return emptyList()
            val orientation = runCatching {
                ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            val rotated = rotateBitmapIfNeeded(decoded, orientation)
            if (rotated !== decoded) decoded.recycle()
            val scaled = downscaleIfNeeded(rotated, maxDim)
            if (scaled !== rotated) rotated.recycle()
            listOf(scaled)
        }
    }.getOrDefault(emptyList())

    private fun renderPdfBitmaps(
        pfd: ParcelFileDescriptor,
        maxPages: Int,
        maxDim: Int
    ): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val pageW = page.width.coerceAtLeast(1).toFloat()
                        val pageH = page.height.coerceAtLeast(1).toFloat()
                        val scale = minOf(maxDim.toFloat() / pageW, maxDim.toFloat() / pageH)
                            .coerceAtMost(2f)
                        val targetW = (pageW * scale).toInt().coerceAtLeast(320)
                        val targetH = (pageH * scale).toInt().coerceAtLeast(320)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        result.add(bmp)
                    }
                }
            }
        }
        return result
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim || largest <= 0) return bitmap
        val scale = maxDim.toFloat() / largest.toFloat()
        val newW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (maxOf(width / sample, height / sample) > maxDim) {
            sample *= 2
        }
        return sample
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
