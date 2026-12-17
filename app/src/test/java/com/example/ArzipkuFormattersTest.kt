package com.example

import com.example.data.local.DefaultCategories
import com.example.data.local.entity.DocumentEntity
import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ArzipkuFormattersTest {

    @Test
    fun maskDocumentNumber_masksMiddleCharacters() {
        assertEquals("6311••••••••0001", Formatters.maskDocumentNumber("6311091234560001"))
        assertEquals("Belum diisi", Formatters.maskDocumentNumber("   "))
        assertEquals("••••••••", Formatters.maskDocumentNumber("1234"))
    }

    @Test
    fun defaultCategories_has12IndonesianCategories() {
        assertEquals(12, DefaultCategories.list.size)
        val names = DefaultCategories.list.map { it.name }
        assertTrue(names.contains("KTP"))
        assertTrue(names.contains("Kartu Keluarga"))
        assertTrue(names.contains("Paspor"))
        assertTrue(names.contains("Lainnya"))
    }

    @Test
    fun needsRenewal_returnsTrueWithin90Days() {
        val now = System.currentTimeMillis()
        val expiringIn30Days = DocumentEntity(
            id = "1",
            name = "Paspor",
            categoryId = "cat_paspor",
            mimeType = "application/pdf",
            expiryDateMillis = now + TimeUnit.DAYS.toMillis(30)
        )
        val expiringIn180Days = DocumentEntity(
            id = "2",
            name = "SIM",
            categoryId = "cat_sim",
            mimeType = "image/jpeg",
            expiryDateMillis = now + TimeUnit.DAYS.toMillis(180)
        )
        val noExpiry = DocumentEntity(
            id = "3",
            name = "KTP",
            categoryId = "cat_ktp",
            mimeType = "image/jpeg",
            expiryDateMillis = null
        )

        assertTrue(Formatters.needsRenewal(expiringIn30Days, now))
        assertFalse(Formatters.needsRenewal(expiringIn180Days, now))
        assertFalse(Formatters.needsRenewal(noExpiry, now))
    }

    @Test
    fun daysRemainingInTrash_computes30DayWindow() {
        val now = System.currentTimeMillis()
        val trashed5DaysAgo = now - TimeUnit.DAYS.toMillis(5)
        assertEquals(25, Formatters.daysRemainingInTrash(trashed5DaysAgo, now))
    }

    @Test
    fun extractSearchSnippet_returnsCenteredWindowAndNullWhenAbsent() {
        val text = "Kementerian Pendidikan dan Kebudayaan\nUniversitas Terbuka Prodi Ilmu Hukum\nNomor Ijazah 123456"
        val match = Formatters.extractSearchSnippet(text, "ilmu hukum")
        assertTrue(match != null && match.contains("Ilmu Hukum"))

        assertEquals(null, Formatters.extractSearchSnippet(text, "kedokteran"))
        assertEquals(null, Formatters.extractSearchSnippet("", "hukum"))
    }
}
