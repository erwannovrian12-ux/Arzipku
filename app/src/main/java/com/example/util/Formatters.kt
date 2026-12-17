package com.example.util

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.example.data.local.entity.DocumentEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object Formatters {
    private val indonesiaLocale = Locale.forLanguageTag("id-ID")
    private val shortDateFormat = SimpleDateFormat("dd MMM yyyy", indonesiaLocale)
    private val fullDateFormat = SimpleDateFormat("dd MMMM yyyy", indonesiaLocale)
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesiaLocale)

    fun maskDocumentNumber(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return "Belum diisi"
        if (cleaned.length <= 4) return "••••••••"
        if (cleaned.length <= 8) {
            val prefix = cleaned.take(2)
            val suffix = cleaned.takeLast(2)
            return "$prefix••••$suffix"
        }
        val prefix = cleaned.take(4)
        val suffix = cleaned.takeLast(4)
        return "$prefix••••••••$suffix"
    }

    fun formatShortDate(millis: Long): String = shortDateFormat.format(Date(millis))

    fun formatFullDate(millis: Long): String = fullDateFormat.format(Date(millis))

    fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(indonesiaLocale, "%.0f KB", kb)
        val mb = kb / 1024.0
        return String.format(indonesiaLocale, "%.1f MB", mb)
    }

    fun daysUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Long {
        return TimeUnit.MILLISECONDS.toDays(targetMillis - nowMillis)
    }

    fun daysRemainingInTrash(trashedAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): Int {
        if (trashedAtMillis == null) return 30
        val elapsed = TimeUnit.MILLISECONDS.toDays(nowMillis - trashedAtMillis).toInt()
        return (30 - elapsed).coerceIn(0, 30)
    }

    fun expiryStatusLabel(expiryDateMillis: Long?): String {
        if (expiryDateMillis == null) return "Tanpa masa berlaku"
        val days = daysUntil(expiryDateMillis)
        return when {
            days < 0 -> "Kedaluwarsa ${-days} hari lalu"
            days == 0L -> "Kedaluwarsa hari ini"
            days <= 7L -> "Kedaluwarsa dalam $days hari"
            days <= 30L -> "Perbarui dalam $days hari"
            days <= 90L -> "Berlaku $days hari lagi"
            else -> "Berlaku s.d. ${formatShortDate(expiryDateMillis)}"
        }
    }

    fun needsRenewal(document: DocumentEntity, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val expiry = document.expiryDateMillis ?: return false
        return daysUntil(expiry, nowMillis) <= 90L
    }

    fun createGoogleCalendarExpiryIntent(document: DocumentEntity): Intent? {
        val expiryMillis = document.expiryDateMillis ?: return null
        return Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "Masa Berlaku: ${document.name}")
            putExtra(
                CalendarContract.Events.DESCRIPTION,
                "Pengingat perpanjangan dokumen pribadi (${document.name}) yang tersimpan di Arzipku."
            )
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, expiryMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, expiryMillis + TimeUnit.HOURS.toMillis(1))
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        }
    }

    fun parseIso8601ToMillis(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        return runCatching {
            java.time.Instant.parse(iso).toEpochMilli()
        }.getOrDefault(0L)
    }

    fun extractSearchSnippet(text: String, query: String, maxLength: Int = 88): String? {
        val q = query.trim()
        if (q.isEmpty() || text.isBlank()) return null
        val flattened = text.replace(Regex("""\s+"""), " ").trim()
        val matchIdx = flattened.indexOf(q, ignoreCase = true)
        if (matchIdx < 0) return null

        val halfWindow = ((maxLength - q.length).coerceAtLeast(16)) / 2
        val start = (matchIdx - halfWindow).coerceAtLeast(0)
        val end = (matchIdx + q.length + halfWindow).coerceAtMost(flattened.length)
        val prefix = if (start > 0) "..." else ""
        val suffix = if (end < flattened.length) "..." else ""
        return prefix + flattened.substring(start, end).trim() + suffix
    }
}
