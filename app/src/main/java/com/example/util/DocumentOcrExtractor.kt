package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.roundToInt

data class OcrExtractionResult(
    val suggestedName: String? = null,
    val suggestedCategoryId: String? = null,
    val documentNumber: String? = null,
    val expiryDateMillis: Long? = null,
    val isLifetime: Boolean = false,
    val suggestedOwnerName: String? = null,
    val rawTextPreview: String = "",
    val fullText: String = ""
)

object OcrTextParser {

    private const val MAX_INDEXED_CHARS = 25_000

    private val indonesianMonths = mapOf(
        "jan" to Calendar.JANUARY, "januari" to Calendar.JANUARY, "january" to Calendar.JANUARY,
        "feb" to Calendar.FEBRUARY, "februari" to Calendar.FEBRUARY, "february" to Calendar.FEBRUARY, "peb" to Calendar.FEBRUARY,
        "mar" to Calendar.MARCH, "maret" to Calendar.MARCH, "march" to Calendar.MARCH,
        "apr" to Calendar.APRIL, "april" to Calendar.APRIL,
        "mei" to Calendar.MAY, "may" to Calendar.MAY,
        "jun" to Calendar.JUNE, "juni" to Calendar.JUNE, "june" to Calendar.JUNE,
        "jul" to Calendar.JULY, "juli" to Calendar.JULY, "july" to Calendar.JULY,
        "agu" to Calendar.AUGUST, "agt" to Calendar.AUGUST, "agustus" to Calendar.AUGUST, "aug" to Calendar.AUGUST, "august" to Calendar.AUGUST,
        "sep" to Calendar.SEPTEMBER, "sept" to Calendar.SEPTEMBER, "september" to Calendar.SEPTEMBER,
        "okt" to Calendar.OCTOBER, "oktober" to Calendar.OCTOBER, "oct" to Calendar.OCTOBER, "october" to Calendar.OCTOBER,
        "nov" to Calendar.NOVEMBER, "november" to Calendar.NOVEMBER, "nop" to Calendar.NOVEMBER, "nopember" to Calendar.NOVEMBER,
        "des" to Calendar.DECEMBER, "desember" to Calendar.DECEMBER, "dec" to Calendar.DECEMBER, "december" to Calendar.DECEMBER
    )

    private val expiryLabelKeywords = listOf(
        "berlaku hingga", "berlaku s/d", "berlaku s.d", "berlaku sampai",
        "masa berlaku", "date of expiry", "expiry date", "valid until",
        "valid thru", "valid through", "expired", "exp date", "exp"
    )

    private val ktpFieldStopwords = listOf(
        "nik", "tempat", "tgl lahir", "tanggal lahir", "jenis kelamin",
        "laki-laki", "perempuan", "gol. darah", "gol darah", "alamat",
        "rt/rw", "rtrw", "kel/desa", "kelurahan", "kecamatan", "agama",
        "status perkawinan", "pekerjaan", "kewarganegaraan", "berlaku",
        "seumur", "provinsi", "kabupaten", "lengkap", "wni", "islam",
        "kristen", "katolik", "hindu", "buddha", "konghucu", "kawin",
        "belum kawin"
    )

    fun normalizeIndexedText(rawText: String, maxChars: Int = MAX_INDEXED_CHARS): String {
        if (rawText.isBlank()) return ""
        val cleaned = rawText
            .lines()
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
        return if (cleaned.length <= maxChars) cleaned else cleaned.take(maxChars)
    }

    fun parse(rawText: String): OcrExtractionResult {
        if (rawText.isBlank()) return OcrExtractionResult()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val normalizedLower = rawText.lowercase(Locale.ROOT)

        val (suggestedName, suggestedCatId) = detectDocumentType(normalizedLower)
        val isKtp = suggestedCatId == "cat_ktp"
        val isLifetime = normalizedLower.contains("seumur hidup") ||
            normalizedLower.contains("seumurhidup") ||
            normalizedLower.contains("umur hidup") ||
            normalizedLower.contains("lifetime") ||
            Regex("""s[eo]umur\s*h[1il][do][uv]p""").containsMatchIn(normalizedLower)

        val docNumber = extractDocumentNumber(lines, normalizedLower, isKtp)
        val expiryMillis = if (isLifetime) null else extractExpiryDateMillis(lines, isKtp)
        val ownerName = extractOwnerName(lines, isKtp)

        return OcrExtractionResult(
            suggestedName = suggestedName,
            suggestedCategoryId = suggestedCatId,
            documentNumber = docNumber,
            expiryDateMillis = expiryMillis,
            isLifetime = isLifetime,
            suggestedOwnerName = ownerName,
            rawTextPreview = lines.take(4).joinToString(" • "),
            fullText = normalizeIndexedText(rawText)
        )
    }

    internal fun mergeResults(primary: OcrExtractionResult, secondary: OcrExtractionResult): OcrExtractionResult {
        val mergedNumber = chooseBetterNumber(primary.documentNumber, secondary.documentNumber)
        val mergedFullText = if (secondary.fullText.length > primary.fullText.length) {
            secondary.fullText
        } else {
            primary.fullText
        }
        return OcrExtractionResult(
            suggestedName = primary.suggestedName ?: secondary.suggestedName,
            suggestedCategoryId = primary.suggestedCategoryId ?: secondary.suggestedCategoryId,
            documentNumber = mergedNumber,
            expiryDateMillis = primary.expiryDateMillis ?: secondary.expiryDateMillis,
            isLifetime = primary.isLifetime || secondary.isLifetime,
            suggestedOwnerName = chooseBetterName(primary.suggestedOwnerName, secondary.suggestedOwnerName),
            rawTextPreview = primary.rawTextPreview.ifBlank { secondary.rawTextPreview },
            fullText = mergedFullText
        )
    }

    private fun chooseBetterNumber(first: String?, second: String?): String? {
        if (first.isNullOrBlank()) return second
        if (second.isNullOrBlank()) return first
        val first16 = first.length == 16 && first.all(Char::isDigit)
        val second16 = second.length == 16 && second.all(Char::isDigit)
        return when {
            first16 && !second16 -> first
            second16 && !first16 -> second
            second.count(Char::isDigit) > first.count(Char::isDigit) -> second
            else -> first
        }
    }

    private fun chooseBetterName(first: String?, second: String?): String? {
        if (first.isNullOrBlank()) return second
        if (second.isNullOrBlank()) return first
        return if (second.length > first.length && !looksLikeKtpFieldLabel(second.lowercase(Locale.ROOT))) {
            second
        } else {
            first
        }
    }

    private fun detectDocumentType(lower: String): Pair<String?, String?> {
        val looksLikeKtpFields = (lower.contains("provinsi") || lower.contains("kecamatan") ||
            lower.contains("kel/desa") || lower.contains("gol. darah") ||
            lower.contains("kewarganegaraan") || lower.contains("seumur hidup")) &&
            (lower.contains("nik") || lower.contains("tempat/tgl") || lower.contains("berlaku hingga"))

        return when {
            lower.contains("kartu tanda penduduk") || lower.contains("tanda penduduk") ||
                (lower.contains("nik") && lower.contains("provinsi")) || looksLikeKtpFields ->
                "KTP Elektronik" to "cat_ktp"
            lower.contains("kartu keluarga") || lower.contains("kepala keluarga") ->
                "Kartu Keluarga" to "cat_kk"
            lower.contains("paspor") || lower.contains("passport") || lower.contains("imigrasi") ->
                "Paspor RI" to "cat_paspor"
            lower.contains("surat izin mengemudi") || lower.contains("sim a") || lower.contains("sim c") ||
                lower.contains("sim b") ->
                "SIM" to "cat_sim"
            lower.contains("surat tanda nomor kendaraan") || lower.contains("stnk") ||
                lower.contains("nomor polisi") || lower.contains("no. polisi") ->
                "STNK Kendaraan" to "cat_stnk"
            lower.contains("bpjs") || lower.contains("kartu indonesia sehat") || lower.contains("jkn-kis") ->
                "Kartu BPJS" to "cat_bpjs"
            lower.contains("npwp") || lower.contains("direktorat jenderal pajak") ->
                "NPWP" to "cat_lainnya"
            lower.contains("akta kelahiran") || lower.contains("akta nikah") || lower.contains("kutipan akta") ->
                "Akta Catatan Sipil" to "cat_akta"
            lower.contains("ijazah") || lower.contains("transkrip") || lower.contains("sarjana") ->
                "Ijazah" to "cat_ijazah"
            lower.contains("polis") || lower.contains("asuransi") ->
                "Polis Asuransi" to "cat_asuransi"
            lower.contains("sertifikat") ->
                "Sertifikat" to "cat_sertifikat"
            lower.contains("piagam") ->
                "Piagam" to "cat_piagam"
            else -> null to null
        }
    }

    private fun extractDocumentNumber(
        lines: List<String>,
        lowerAll: String,
        isKtp: Boolean
    ): String? {
        val fullText = lines.joinToString("\n")

        // Priority for e-KTP: dedicated 16-digit NIK extraction with OCR-A digit repair
        if (isKtp || lowerAll.contains("nik")) {
            extractNik16Digits(lines)?.let { return it }
        }

        // 1. NPWP dotted format (e.g. 12.345.678.9-012.000)
        Regex("""\b\d{2}\.\d{3}\.\d{3}\.\d-\d{3}\.\d{3}\b""").find(fullText)?.let {
            return it.value
        }

        // 2. SIM dashed format (e.g. 1234-5678-000123)
        Regex("""\b\d{4}-\d{4}-\d{5,7}\b""").find(fullText)?.let {
            return it.value
        }

        // 3. Labeled lines: NIK / No. KK / No. Paspor / Nomor / No. Kartu / No. Polisi / No. Seri
        val numberKeywords = listOf(
            "nik", "no. kk", "nomor kk", "no kk", "no. paspor", "passport no",
            "no. kartu", "no kartu", "nomor peserta", "no. sim", "no sim",
            "nomor polisi", "no. polisi", "no. stnk", "no. registrasi",
            "nomor dokumen", "no. seri", "nomor"
        )
        for (i in lines.indices) {
            val lineLower = lines[i].lowercase(Locale.ROOT)
            val hasLabel = numberKeywords.any { lineLower.contains(it) }
            if (hasLabel) {
                extractCodeToken(lines[i])?.let { return it }
                if (i + 1 < lines.size) {
                    extractCodeToken(lines[i + 1])?.let { return it }
                }
            }
        }

        // 4. 16-digit NIK / KK number (including spaced 4x4 groups or clean 16 digits)
        extractNik16Digits(lines)?.let { return it }

        // 5. 13-digit BPJS number
        if (lowerAll.contains("bpjs") || lowerAll.contains("kesehatan") || lowerAll.contains("peserta")) {
            Regex("""\b\d{13}\b""").find(fullText)?.let { return it.value }
        }

        // 6. Passport number (e.g. X123456 or A1234567 or E1234567)
        if (lowerAll.contains("paspor") || lowerAll.contains("passport")) {
            Regex("""\b[A-Z]{1,2}\s?\d{6,7}\b""").find(fullText)?.let {
                return it.value.replace(" ", "")
            }
        }

        // 7. Indonesian vehicle license plate for STNK (e.g. B 1234 ABC)
        if (lowerAll.contains("stnk") || lowerAll.contains("kendaraan") || lowerAll.contains("polisi")) {
            Regex("""\b[A-Z]{1,2}\s+\d{1,4}\s+[A-Z]{1,3}\b""").find(fullText)?.let {
                return it.value.replace(Regex("""\s+"""), " ")
            }
        }

        // 8. Fallback: any 12-16 digit number
        Regex("""\b\d{12,16}\b""").find(fullText)?.let { return it.value }

        return null
    }

    internal fun extractNik16Digits(lines: List<String>): String? {
        val nikLabelRegex = Regex("""\b(nik|n[1il]k)\b""", RegexOption.IGNORE_CASE)

        // Pass 1: Lines explicitly containing "NIK" (or combined with next line)
        for (i in lines.indices) {
            val line = lines[i]
            val match = nikLabelRegex.find(line)
            if (match != null) {
                val afterLabel = line.substring(match.range.last + 1).trim()
                findBestNikInCandidate(afterLabel, requireStrictNikStructure = false)?.let { return it }

                if (i + 1 < lines.size) {
                    val combined = "$afterLabel ${lines[i + 1]}"
                    findBestNikInCandidate(combined, requireStrictNikStructure = false)?.let { return it }
                    findBestNikInCandidate(lines[i + 1], requireStrictNikStructure = false)?.let { return it }
                }
            }
        }

        // Pass 2: Any line containing a valid 16-digit Indonesian NIK structure (PPKKCC DDMMYY SSSS)
        val candidates = mutableListOf<Pair<String, Int>>()
        for (line in lines) {
            findAllNikCandidates(line).forEach { nik ->
                val score = scoreIndonesianNik(nik)
                if (score > 0) {
                    candidates.add(nik to score)
                }
            }
        }
        return candidates.maxByOrNull { it.second }?.first
    }

    private fun findBestNikInCandidate(text: String, requireStrictNikStructure: Boolean): String? {
        val candidates = findAllNikCandidates(text)
        if (candidates.isEmpty()) return null
        val scored = candidates.map { it to scoreIndonesianNik(it) }
        val best = scored.maxByOrNull { it.second } ?: return null
        return if (!requireStrictNikStructure || best.second > 0) best.first else null
    }

    private fun findAllNikCandidates(raw: String): List<String> {
        val results = mutableListOf<String>()
        // Strip spaces/separators inside digit-heavy runs while preserving separation from normal words
        val compact = raw.replace(Regex("""(?<=[0-9OolI|ZSGBDq])\s+(?=[0-9OolI|ZSGBDq])"""), "")
        val tokens = compact.split(Regex("""[\s:;,]+"""))

        for (token in tokens) {
            val stripped = token.replace(".", "").replace("-", "").trim { !it.isLetterOrDigit() }
            if (stripped.length in 15..18) {
                val actualDigits = stripped.count(Char::isDigit)
                if (actualDigits >= 10) {
                    val normalized = normalizeOcrDigits(stripped)
                    Regex("""\d{16}""").find(normalized)?.let { results.add(it.value) }
                }
            }
        }

        // Also check pure contiguous 16 digits across the whole string
        Regex("""\b\d{16}\b""").findAll(raw.replace(" ", "")).forEach {
            results.add(it.value)
        }
        return results.distinct()
    }

    internal fun normalizeOcrDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '0'..'9' -> sb.append(ch)
                'O', 'o', 'Q', 'D' -> sb.append('0')
                'I', 'i', 'l', '|', '!' -> sb.append('1')
                'Z', 'z' -> sb.append('2')
                'A' -> sb.append('4')
                'S', 's', '$' -> sb.append('5')
                'G', 'b' -> sb.append('6')
                'T' -> sb.append('7')
                'B' -> sb.append('8')
                'g', 'q' -> sb.append('9')
            }
        }
        return sb.toString()
    }

    private fun scoreIndonesianNik(nik: String): Int {
        if (nik.length != 16 || !nik.all(Char::isDigit)) return -1
        val province = nik.substring(0, 2).toIntOrNull() ?: return -1
        val dayRaw = nik.substring(6, 8).toIntOrNull() ?: return -1
        val month = nik.substring(8, 10).toIntOrNull() ?: return -1

        val validProvince = province in 11..94
        val validDay = dayRaw in 1..31 || dayRaw in 41..71
        val validMonth = month in 1..12

        var score = 0
        if (validProvince) score += 2
        if (validDay) score += 2
        if (validMonth) score += 2
        // Reject obvious phone numbers (08...) or all-same digits
        if (nik.startsWith("08")) score -= 5
        if (nik.toSet().size <= 2) score -= 5
        return if (validProvince && validDay && validMonth) score else if (score > 0 && validProvince) 1 else -1
    }

    private fun extractCodeToken(line: String): String? {
        val afterColon = if (line.contains(':')) line.substringAfter(':').trim() else line
        // Look for long digits or alphanumeric IDs (>= 6 chars, containing at least 5 digits)
        Regex("""[A-Z0-9][A-Z0-9.\-/ ]{4,24}[A-Z0-9]""", RegexOption.IGNORE_CASE)
            .findAll(afterColon)
            .map { it.value.trim() }
            .firstOrNull { token ->
                val digitCount = token.count(Char::isDigit)
                val looksLikeDate = Regex("""^\d{1,2}[-/]\d{1,2}[-/]\d{2,4}$""").matches(token)
                digitCount >= 5 && !looksLikeDate
            }?.let { candidate ->
                return candidate.replace(Regex("""\s+"""), " ")
            }
        return null
    }

    private fun extractExpiryDateMillis(lines: List<String>, isKtp: Boolean): Long? {
        // Priority 1: dates on lines with explicit expiry keywords (or the next line)
        for (i in lines.indices) {
            val lower = lines[i].lowercase(Locale.ROOT)
            if (expiryLabelKeywords.any { lower.contains(it) }) {
                parseDateFromText(lines[i])?.let { return it }
                if (i + 1 < lines.size) {
                    parseDateFromText(lines[i + 1])?.let { return it }
                }
            }
        }

        // On KTP, never fall back to birth date or signature print date as an expiry date
        if (isKtp) return null

        // Priority 2: pick the latest future date (or plausible expiry year >= currentYear - 1) among all dates
        val allDates = lines.mapNotNull { parseDateFromText(it) }
        if (allDates.isEmpty()) return null

        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)
        val futureOrRecent = allDates.filter { millis ->
            cal.timeInMillis = millis
            cal.get(Calendar.YEAR) >= currentYear - 1
        }
        return futureOrRecent.maxOrNull() ?: allDates.maxOrNull()
    }

    internal fun parseDateFromText(text: String): Long? {
        val cleaned = text.trim()

        // Pattern A: dd-MM-yyyy or dd/MM/yyyy or dd.MM.yyyy
        Regex("""\b(\d{1,2})[-/.](\d{1,2})[-/.](\d{4})\b""").find(cleaned)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val month = match.groupValues[2].toIntOrNull() ?: return@let
            val year = match.groupValues[3].toIntOrNull() ?: return@let
            return buildValidDateMillis(year, month - 1, day)
        }

        // Pattern B: yyyy-MM-dd
        Regex("""\b(\d{4})[-/](\d{1,2})[-/](\d{1,2})\b""").find(cleaned)?.let { match ->
            val year = match.groupValues[1].toIntOrNull() ?: return@let
            val month = match.groupValues[2].toIntOrNull() ?: return@let
            val day = match.groupValues[3].toIntOrNull() ?: return@let
            return buildValidDateMillis(year, month - 1, day)
        }

        // Pattern C: dd MMM yyyy or dd MMMM yyyy (e.g. 17 Agustus 2030, 05 DES 2029)
        Regex("""\b(\d{1,2})\s+([A-Za-z]{3,10})\s+(\d{2,4})\b""").find(cleaned)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val monthStr = match.groupValues[2].lowercase(Locale.ROOT)
            val monthIdx = indonesianMonths[monthStr] ?: return@let
            val rawYear = match.groupValues[3].toIntOrNull() ?: return@let
            val year = if (rawYear < 100) 2000 + rawYear else rawYear
            return buildValidDateMillis(year, monthIdx, day)
        }

        // Pattern D: dd-MM-yy or dd/MM/yy
        Regex("""\b(\d{1,2})[-/](\d{1,2})[-/](\d{2})\b""").find(cleaned)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val month = match.groupValues[2].toIntOrNull() ?: return@let
            val shortYear = match.groupValues[3].toIntOrNull() ?: return@let
            val year = if (shortYear >= 70) 1900 + shortYear else 2000 + shortYear
            return buildValidDateMillis(year, month - 1, day)
        }

        return null
    }

    private fun buildValidDateMillis(year: Int, monthZeroBased: Int, day: Int): Long? {
        if (year !in 1950..2100 || monthZeroBased !in 0..11 || day !in 1..31) return null
        val cal = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return runCatching { cal.timeInMillis }.getOrNull()
    }

    private fun extractOwnerName(lines: List<String>, isKtp: Boolean): String? {
        val nameLabelRegex = Regex("""^\s*(nama(?:\s+lengkap|\s+pemilik)?|nam[ao]|name)\b""", RegexOption.IGNORE_CASE)
        for (i in lines.indices) {
            val line = lines[i]
            val labelMatch = nameLabelRegex.find(line)
            val hasInlineName = line.lowercase(Locale.ROOT).contains("nama lengkap") ||
                line.lowercase(Locale.ROOT).contains("nama pemilik")
            if (labelMatch != null || hasInlineName) {
                val afterLabel = if (line.contains(':')) {
                    line.substringAfter(':').trim()
                } else if (labelMatch != null) {
                    line.substring(labelMatch.range.last + 1).trim()
                } else {
                    ""
                }

                val candidate = if (afterLabel.length >= 3) {
                    afterLabel
                } else if (i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    if (isKtp && looksLikeKtpFieldLabel(nextLine.lowercase(Locale.ROOT))) "" else nextLine
                } else {
                    ""
                }

                val sanitized = cleanNameCandidate(candidate)
                if (sanitized != null) return sanitized
            }
        }
        return null
    }

    private fun cleanNameCandidate(raw: String): String? {
        if (raw.isBlank()) return null
        val strippedLeading = raw.trim().trimStart(':', ';', '-', '.', '|')
        // Repair digit-in-letter OCR artifacts adjacent to letters (e.g. BUD1 -> BUDI, SANT0S0 -> SANTOSO, 5ITI -> SITI)
        val letterFixed = buildString(strippedLeading.length) {
            for (idx in strippedLeading.indices) {
                val ch = strippedLeading[idx]
                val prevIsLetter = idx > 0 && strippedLeading[idx - 1].isLetter()
                val nextIsLetter = idx + 1 < strippedLeading.length && strippedLeading[idx + 1].isLetter()
                if ((prevIsLetter || nextIsLetter) && (ch == '0' || ch == '1' || ch == '5')) {
                    when (ch) {
                        '0' -> append('O')
                        '1' -> append('I')
                        '5' -> append('S')
                    }
                } else {
                    append(ch)
                }
            }
        }
        val cleaned = letterFixed
            .replace(Regex("""[^A-Za-z.,'\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.', ',')

        val lower = cleaned.lowercase(Locale.ROOT)
        if (cleaned.length !in 3..50) return null
        if (looksLikeKtpFieldLabel(lower)) return null

        return cleaned.split(Regex("""\s+""")).joinToString(" ") { word ->
            word.lowercase(Locale.ROOT).replaceFirstChar { it.uppercaseChar() }
        }
    }

    private fun looksLikeKtpFieldLabel(lower: String): Boolean {
        return ktpFieldStopwords.any { stop ->
            lower == stop || lower.startsWith("$stop ") || lower.startsWith("$stop:")
        }
    }
}

object DocumentOcrExtractor {

    private const val MAX_PDF_OCR_PAGES = 5

    suspend fun extractFromUri(
        context: Context,
        uri: Uri,
        mimeType: String?
    ): Result<OcrExtractionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedMime = mimeType ?: context.contentResolver.getType(uri) ?: ""
            if (resolvedMime.contains("pdf", ignoreCase = true)) {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw IllegalStateException("Tidak dapat membuka berkas PDF untuk OCR.")
                extractPdfWithEnhancement(pfd)
            } else {
                extractImageWithEnhancement(context, uri)
            }
        }
    }

    suspend fun extractFullTextFromFile(
        context: Context,
        file: File,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) return@runCatching ""
            val raw = if (mimeType.contains("pdf", ignoreCase = true) ||
                file.extension.equals("pdf", ignoreCase = true)
            ) {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                extractTextFromPdfDescriptor(pfd)
            } else {
                recognizeText(InputImage.fromFilePath(context, Uri.fromFile(file)))
            }
            OcrTextParser.normalizeIndexedText(raw)
        }
    }

    private suspend fun extractImageWithEnhancement(
        context: Context,
        uri: Uri
    ): OcrExtractionResult {
        val pass1Text = recognizeText(InputImage.fromFilePath(context, uri))
        val pass1Result = OcrTextParser.parse(pass1Text)

        val needsSecondPass = pass1Result.documentNumber == null ||
            pass1Result.suggestedOwnerName == null ||
            (pass1Result.suggestedCategoryId == null && pass1Result.documentNumber.length != 16) ||
            (pass1Result.suggestedCategoryId == "cat_ktp" &&
                (pass1Result.documentNumber.length != 16 || !pass1Result.isLifetime))

        if (!needsSecondPass) return pass1Result

        val enhancedBitmap = loadContrastEnhancedBitmap(context, uri) ?: return pass1Result
        return try {
            val pass2Text = recognizeText(InputImage.fromBitmap(enhancedBitmap, 0))
            val pass2Result = OcrTextParser.parse(pass2Text)
            OcrTextParser.mergeResults(pass1Result, pass2Result)
        } finally {
            enhancedBitmap.recycle()
        }
    }

    private suspend fun extractPdfWithEnhancement(pfd: ParcelFileDescriptor): OcrExtractionResult {
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount <= 0) {
                    throw IllegalStateException("PDF kosong dan tidak memiliki halaman untuk OCR.")
                }
                val pageLimit = renderer.pageCount.coerceAtMost(MAX_PDF_OCR_PAGES)
                val pagesText = mutableListOf<String>()
                var firstPageEnhancedResult: OcrExtractionResult? = null

                for (pageIndex in 0 until pageLimit) {
                    val bitmap = renderer.openPage(pageIndex).use { page ->
                        val scale = if (pageIndex == 0) 3 else 2
                        val width = (page.width * scale).coerceAtMost(2800)
                        val height = (page.height * scale).coerceAtMost(3600)
                        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                    try {
                        val pageText = recognizeText(InputImage.fromBitmap(bitmap, 0))
                        if (pageText.isNotBlank()) {
                            pagesText.add(pageText)
                        }
                        if (pageIndex == 0) {
                            val page1Parsed = OcrTextParser.parse(pageText)
                            val needsSecondPass = page1Parsed.documentNumber == null ||
                                page1Parsed.suggestedOwnerName == null ||
                                (page1Parsed.suggestedCategoryId == "cat_ktp" && page1Parsed.documentNumber.length != 16)
                            if (needsSecondPass) {
                                val enhanced = applyHighContrastGrayscale(bitmap)
                                try {
                                    val pass2Text = recognizeText(InputImage.fromBitmap(enhanced, 0))
                                    firstPageEnhancedResult = OcrTextParser.parse(pass2Text)
                                } finally {
                                    enhanced.recycle()
                                }
                            }
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }

                val combinedResult = OcrTextParser.parse(pagesText.joinToString("\n"))
                if (firstPageEnhancedResult != null) {
                    OcrTextParser.mergeResults(combinedResult, firstPageEnhancedResult!!)
                } else {
                    combinedResult
                }
            }
        }
    }

    private suspend fun extractTextFromPdfDescriptor(pfd: ParcelFileDescriptor): String {
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount <= 0) {
                    throw IllegalStateException("PDF kosong dan tidak memiliki halaman untuk OCR.")
                }
                val pageLimit = renderer.pageCount.coerceAtMost(MAX_PDF_OCR_PAGES)
                val pagesText = mutableListOf<String>()
                for (pageIndex in 0 until pageLimit) {
                    val bitmap = renderer.openPage(pageIndex).use { page ->
                        val scale = 2
                        val width = (page.width * scale).coerceAtMost(2400)
                        val height = (page.height * scale).coerceAtMost(3200)
                        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bmp ->
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                    try {
                        val pageText = recognizeText(InputImage.fromBitmap(bitmap, 0))
                        if (pageText.isNotBlank()) {
                            pagesText.add(pageText)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
                pagesText.joinToString("\n")
            }
        }
    }

    private fun loadContrastEnhancedBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return@runCatching null

        var sampleSize = 1
        while (maxOf(rawW / sampleSize, rawH / sampleSize) > 2400) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val oriented = rotateIfNeeded(decoded, orientation)
        if (oriented !== decoded) {
            decoded.recycle()
        }

        // Upscale small card crops so OCR-A NIK digits have crisp height (>= 1400px wide)
        val upscaled = if (maxOf(oriented.width, oriented.height) < 1400) {
            val factor = 1400f / maxOf(oriented.width, oriented.height).toFloat()
            val targetW = (oriented.width * factor).roundToInt().coerceAtLeast(1)
            val targetH = (oriented.height * factor).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(oriented, targetW, targetH, true).also {
                if (it !== oriented) oriented.recycle()
            }
        } else {
            oriented
        }

        applyHighContrastGrayscale(upscaled).also {
            upscaled.recycle()
        }
    }.getOrNull()

    private fun rotateIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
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

    private fun applyHighContrastGrayscale(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val grayMatrix = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.55f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        grayMatrix.postConcat(contrastMatrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(grayMatrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private suspend fun recognizeText(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    recognizer.close()
                    val reconstructed = reconstructVisualLines(visionText)
                    if (cont.isActive) cont.resume(reconstructed)
                }
                .addOnFailureListener { e ->
                    recognizer.close()
                    if (cont.isActive) cont.resumeWithException(e)
                }
        }

    internal fun reconstructVisualLines(visionText: Text): String {
        val lines = visionText.textBlocks.flatMap { it.lines }
        if (lines.isEmpty()) return visionText.text

        data class BoxedLine(val text: String, val box: Rect, val height: Int)

        val boxedLines = lines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val cleaned = line.text.trim()
            if (cleaned.isEmpty()) return@mapNotNull null
            BoxedLine(cleaned, box, box.height().coerceAtLeast(12))
        }
        if (boxedLines.isEmpty()) return visionText.text

        val sortedByTop = boxedLines.sortedBy { it.box.centerY() }
        val rows = mutableListOf<MutableList<BoxedLine>>()

        for (entry in sortedByTop) {
            val currentRow = rows.lastOrNull()
            if (currentRow == null) {
                rows.add(mutableListOf(entry))
            } else {
                val rowAvgY = currentRow.map { it.box.centerY() }.average()
                val rowAvgH = currentRow.map { it.height }.average()
                val tolerance = (maxOf(rowAvgH, entry.height.toDouble()) * 0.58).coerceAtLeast(10.0)
                if (abs(entry.box.centerY() - rowAvgY) <= tolerance) {
                    currentRow.add(entry)
                } else {
                    rows.add(mutableListOf(entry))
                }
            }
        }

        return rows.joinToString("\n") { row ->
            row.sortedBy { it.box.left }.joinToString(" ") { it.text }
        }
    }
}


