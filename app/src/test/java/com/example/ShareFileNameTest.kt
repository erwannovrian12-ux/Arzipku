package com.example

import com.example.data.local.LocalFileCacheManager
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareFileNameTest {

    @Test
    fun buildShareFileName_preservesHumanTitleAndSpacesForPdf() {
        assertEquals(
            "ktp erwan.pdf",
            LocalFileCacheManager.buildShareFileName("ktp erwan", "application/pdf")
        )
        assertEquals(
            "KTP Erwan.pdf",
            LocalFileCacheManager.buildShareFileName("KTP Erwan.pdf", "application/pdf")
        )
    }

    @Test
    fun buildShareFileName_sanitizesIllegalCharsAndHandlesImages() {
        assertEquals(
            "KK Akta Keluarga 2026.pdf",
            LocalFileCacheManager.buildShareFileName("  KK / Akta:   Keluarga *2026 ", "application/pdf")
        )
        assertEquals(
            "SIM A Erwan.jpg",
            LocalFileCacheManager.buildShareFileName("SIM A Erwan", "image/jpeg")
        )
        assertEquals(
            "Dokumen.pdf",
            LocalFileCacheManager.buildShareFileName("   ...", "application/pdf")
        )
    }
}
