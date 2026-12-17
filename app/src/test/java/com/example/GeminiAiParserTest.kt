package com.example

import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.remote.GeminiAiParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class GeminiAiParserTest {

    @Test
    fun parseDraftAnalysisJson_extractsFieldsAndValidatesCategory() {
        val json = """
            {
              "suggestedTitle": "KTP Erwan Novrian",
              "suggestedAlias": "Asli",
              "documentNumber": "3201012345670001",
              "expiryDateIso": "",
              "isLifetime": true,
              "suggestedCategoryId": "cat_ktp",
              "suggestedOwnerName": "Erwan Novrian",
              "suggestedNotes": "KTP Elektronik diterbitkan Kabupaten Bogor.",
              "searchTags": ["KTP", "NIK", "identitas", "ktp"]
            }
        """.trimIndent()

        val result = GeminiAiParser.parseDraftAnalysisJson(
            jsonString = json,
            validCategoryIds = setOf("cat_ktp", "cat_sim")
        )

        assertEquals("KTP Erwan Novrian", result.suggestedTitle)
        assertEquals("Asli", result.suggestedAlias)
        assertEquals("3201012345670001", result.documentNumber)
        assertTrue(result.isLifetime)
        assertNull(result.expiryDateMillis)
        assertEquals("cat_ktp", result.suggestedCategoryId)
        assertEquals("Erwan Novrian", result.suggestedOwnerName)
        assertEquals(listOf("ktp", "nik", "identitas"), result.searchTags)
    }

    @Test
    fun parseDraftAnalysisJson_parsesIsoExpiryDateWhenNotLifetime() {
        val json = """
            {
              "suggestedTitle": "SIM C Erwan",
              "suggestedAlias": "",
              "documentNumber": "1234-5678-000999",
              "expiryDateIso": "2029-08-17",
              "isLifetime": false,
              "suggestedCategoryId": "unknown_cat",
              "suggestedOwnerName": "Erwan",
              "suggestedNotes": "SIM C berlaku sampai 2029.",
              "searchTags": ["sim c", "berkendara"]
            }
        """.trimIndent()

        val result = GeminiAiParser.parseDraftAnalysisJson(
            jsonString = json,
            validCategoryIds = setOf("cat_ktp", "cat_sim")
        )

        assertFalse(result.isLifetime)
        assertNull(result.suggestedCategoryId)
        assertNotNull(result.expiryDateMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = result.expiryDateMillis!! }
        assertEquals(2029, cal.get(Calendar.YEAR))
        assertEquals(Calendar.AUGUST, cal.get(Calendar.MONTH))
        assertEquals(17, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun mergeAiTagsIntoOcrText_replacesOldAiTagsLineWithoutDuplicating() {
        val first = GeminiAiParser.mergeAiTagsIntoOcrText("Teks OCR asli", listOf("ktp", "nik"))
        assertEquals("Teks OCR asli\n[Tag AI]: ktp, nik", first)

        val updated = GeminiAiParser.mergeAiTagsIntoOcrText(first, listOf("identitas", "bogor"))
        assertEquals("Teks OCR asli\n[Tag AI]: identitas, bogor", updated)
        assertEquals("Teks OCR asli", GeminiAiParser.stripAiTags(updated))
        assertEquals("", GeminiAiParser.stripAiTags("[Tag AI]: hanya, tag"))
    }

    @Test
    fun parseSmartSearchAndChecklist_filtersToValidDocumentIds() {
        val docs = listOf(
            DocumentEntity(
                id = "doc_ktp",
                name = "KTP Erwan",
                categoryId = "cat_ktp",
                mimeType = "image/jpeg"
            ),
            DocumentEntity(
                id = "doc_ijazah",
                name = "Ijazah S1",
                categoryId = "cat_ijazah",
                mimeType = "application/pdf"
            )
        )
        val searchJson = """
            {
              "matchedDocumentIds": ["doc_ktp", "non_existent", "doc_ktp"],
              "explanation": "Dokumen identitas ditemukan."
            }
        """.trimIndent()
        val searchRes = GeminiAiParser.parseSmartSearchJson("identitas", searchJson, docs.map { it.id }.toSet())
        assertEquals(listOf("doc_ktp"), searchRes.matchedDocumentIds)

        val checklistJson = """
            {
              "purposeTitle": "Melamar Kerja",
              "readinessSummary": "2 berkas siap, 1 belum ada.",
              "availableItems": [
                {"requirementName": "KTP", "matchedDocumentId": "doc_ktp", "statusNote": "Berlaku"},
                {"requirementName": "Fake", "matchedDocumentId": "missing_id", "statusNote": "-"}
              ],
              "missingItems": [
                {"requirementName": "SKCK", "advice": "Buat atau unggah SKCK terbaru"}
              ]
            }
        """.trimIndent()
        val checklistRes = GeminiAiParser.parseChecklistJson(checklistJson, docs.associateBy { it.id })
        assertEquals(1, checklistRes.availableItems.size)
        assertEquals("KTP Erwan", checklistRes.availableItems.first().matchedDocumentName)
        assertEquals(1, checklistRes.missingItems.size)
        assertEquals("SKCK", checklistRes.missingItems.first().requirementName)
    }

    @Test
    fun buildSafeCatalogForPrompt_excludesSensitiveDocumentNumbers() {
        val doc = DocumentEntity(
            id = "doc_1",
            name = "KTP Erwan",
            categoryId = "cat_ktp",
            documentNumber = "3201999988887777",
            mimeType = "image/jpeg",
            notes = "Map biru"
        )
        val cat = CategoryEntity(
            id = "cat_ktp",
            name = "KTP",
            iconKey = "badge",
            colorHex = 0xFF000000,
            isDefault = true,
            sortOrder = 0
        )
        val catalog = GeminiAiParser.buildSafeCatalogForPrompt(listOf(doc), mapOf("cat_ktp" to cat))
        assertTrue(catalog.contains("KTP Erwan"))
        assertFalse(catalog.contains("3201999988887777"))
    }
}
