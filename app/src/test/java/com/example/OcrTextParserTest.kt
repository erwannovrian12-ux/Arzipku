package com.example

import com.example.util.OcrTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class OcrTextParserTest {

    @Test
    fun parseKtpSample_detectsNikLifetimeAndOwner() {
        val sample = """
            PROVINSI DKI JAKARTA
            KARTU TANDA PENDUDUK
            NIK : 3174051208920004
            Nama : BUDI SANTOSO
            Berlaku Hingga : SEUMUR HIDUP
        """.trimIndent()

        val result = OcrTextParser.parse(sample)

        assertEquals("KTP Elektronik", result.suggestedName)
        assertEquals("cat_ktp", result.suggestedCategoryId)
        assertEquals("3174051208920004", result.documentNumber)
        assertTrue(result.isLifetime)
        assertNull(result.expiryDateMillis)
        assertEquals("Budi Santoso", result.suggestedOwnerName)
    }

    @Test
    fun parsePasporSample_detectsNumberAndIndonesianDate() {
        val sample = """
            REPUBLIK INDONESIA
            PASPOR / PASSPORT
            No. Paspor: C1234567
            Nama Lengkap: SITI AMINAH
            Date of Expiry / Berlaku s/d: 17 Agustus 2030
        """.trimIndent()

        val result = OcrTextParser.parse(sample)

        assertEquals("Paspor RI", result.suggestedName)
        assertEquals("cat_paspor", result.suggestedCategoryId)
        assertEquals("C1234567", result.documentNumber)
        assertNotNull(result.expiryDateMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = result.expiryDateMillis!! }
        assertEquals(2030, cal.get(Calendar.YEAR))
        assertEquals(Calendar.AUGUST, cal.get(Calendar.MONTH))
        assertEquals(17, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals("Siti Aminah", result.suggestedOwnerName)
    }

    @Test
    fun parseSimSample_detectsNumericDashNumberAndSlashDate() {
        val sample = """
            SURAT IZIN MENGEMUDI
            SIM C
            No. SIM: 1234-9876-000456
            Berlaku Hingga: 25/11/2028
        """.trimIndent()

        val result = OcrTextParser.parse(sample)

        assertEquals("SIM", result.suggestedName)
        assertEquals("cat_sim", result.suggestedCategoryId)
        assertEquals("1234-9876-000456", result.documentNumber)
        assertNotNull(result.expiryDateMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = result.expiryDateMillis!! }
        assertEquals(2028, cal.get(Calendar.YEAR))
        assertEquals(Calendar.NOVEMBER, cal.get(Calendar.MONTH))
        assertEquals(25, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun parseAndNormalizeIndexedText_preservesFullTextCleanly() {
        val raw = "   Polis   Asuransi   Jiwa  \n\n   Nomor Polis : POL-998877   \n   RS Harapan Kita  "
        val normalized = OcrTextParser.normalizeIndexedText(raw)
        assertEquals("Polis Asuransi Jiwa\nNomor Polis : POL-998877\nRS Harapan Kita", normalized)

        val result = OcrTextParser.parse(raw)
        assertTrue(result.fullText.contains("RS Harapan Kita"))
        assertEquals("cat_asuransi", result.suggestedCategoryId)
    }

    @Test
    fun parseNoisyKtp_repairsSpacedNikAndOcrLetterConfusions() {
        val sample = """
            PROVINSI JAWA BARAT
            KOTA BANDUNG
            NIK : 3174 O512 0892 OOO4
            Nama : BUD1 SANT0S0
            Tempat/Tgl Lahir : BANDUNG, 12-08-1992
            Jenis Kelamin : LAKI-LAKI
            Alamat : JL MERDEKA NO 10
            Berlaku Hingga : SEUMUR HIOUP
            18-04-2021
        """.trimIndent()

        val result = OcrTextParser.parse(sample)

        assertEquals("cat_ktp", result.suggestedCategoryId)
        assertEquals("3174051208920004", result.documentNumber)
        assertEquals("Budi Santoso", result.suggestedOwnerName)
        assertTrue(result.isLifetime)
        assertNull(result.expiryDateMillis)
    }

    @Test
    fun parseKtpSplitLinesAndAdjacentLabels_ignoresStopwordsAndBirthDate() {
        val sample = """
            PROVINSI JAWA TIMUR
            KARTU TANDA PENDUDUK
            NIK
            3578046503940001
            Nama
            Tempat/Tgl Lahir : SURABAYA, 25-03-1994
            Agama : ISLAM
            Kewarganegaraan : WNI
            20-05-2020
        """.trimIndent()

        val result = OcrTextParser.parse(sample)

        assertEquals("cat_ktp", result.suggestedCategoryId)
        assertEquals("3578046503940001", result.documentNumber)
        assertNull(result.suggestedOwnerName)
        assertNull(result.expiryDateMillis)
    }
}
