package com.example

import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.data.local.entity.SyncStatus
import com.example.data.remote.DriveFileDto
import com.example.data.remote.DriveMetadataSyncCodec
import com.example.data.remote.DriveVaultMetadataIndex
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveMetadataSyncCodecTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun roundTripIndex_preservesFullDocumentNumberLongNotesAndSubcategories() {
        val longNotes = buildString {
            append("Map biru rak atas lemari kamar tidur utama. ")
            append("Sudah dilegalisir kelurahan tanggal 12 Januari 2026 untuk keperluan perpanjangan paspor dan pengajuan visa keluarga tahun ini.")
        }
        assertTrue(longNotes.toByteArray(Charsets.UTF_8).size > 96)

        val parentCat = CategoryEntity(
            id = "cat_ktp",
            name = "KTP",
            iconKey = "badge",
            colorHex = 0xFF2DD4A8,
            isDefault = true,
            sortOrder = 1,
            showTimeline = true
        )
        val subCat = CategoryEntity(
            id = "cat_sub_1",
            name = "Keluarga",
            iconKey = "folder",
            colorHex = 0xFF38BDF8,
            isDefault = false,
            sortOrder = 2,
            parentCategoryId = "cat_ktp"
        )
        val doc = DocumentEntity(
            id = "doc_1",
            driveFileId = "drive_abc",
            name = "KTP Ayah",
            categoryId = "cat_sub_1",
            documentNumber = "3174012345670009",
            mimeType = "application/pdf",
            fileSizeBytes = 12345L,
            modifiedTimeMillis = 1_700_000_000_000L,
            driveModifiedTimeMillis = 1_700_000_000_000L,
            syncStatus = SyncStatus.SYNCED,
            ownerTag = "Ayah",
            notes = longNotes,
            sortOrder = 4,
            alias = "KTP Utama"
        )

        val index = DriveMetadataSyncCodec.buildIndex(
            categories = listOf(parentCat, subCat),
            documents = listOf(doc),
            updatedAtMillis = 1_700_000_001_000L
        )
        val decoded = json.decodeFromString<DriveVaultMetadataIndex>(json.encodeToString(index))
        val remoteDto = DriveFileDto(
            id = "drive_abc",
            name = "KTP Ayah",
            mimeType = "application/pdf",
            modifiedTime = "2023-11-14T22:13:20.000Z",
            appProperties = mapOf(
                "arzipkuId" to "doc_1",
                "notes" to longNotes.take(40) // Simulate truncated appProperties
            )
        )

        val restored = DriveMetadataSyncCodec.createNewLocalDocumentFromRemote(
            remote = remoteDto,
            meta = decoded.documents.first()
        )

        assertEquals("3174012345670009", restored.documentNumber)
        assertEquals(longNotes, restored.notes)
        assertEquals("Ayah", restored.ownerTag)
        assertEquals("KTP Utama", restored.alias)
        assertEquals(4, restored.sortOrder)
        assertEquals("cat_sub_1", restored.categoryId)
        assertEquals("cat_ktp", decoded.categories.first { it.id == "cat_sub_1" }.parentCategoryId)
    }

    @Test
    fun mergeRemoteIntoExistingDocument_doesNotOverwriteFullLocalNotesWithTruncatedAppProps() {
        val fullLocalNotes = "Catatan lengkap yang panjangnya lebih dari 96 byte agar tidak terpotong saat sinkronisasi Google Drive berlangsung."
        val local = DocumentEntity(
            id = "doc_1",
            driveFileId = "drive_1",
            name = "Paspor",
            categoryId = "cat_paspor",
            documentNumber = "X1234567",
            mimeType = "application/pdf",
            modifiedTimeMillis = 1_700_000_000_000L,
            driveModifiedTimeMillis = 1_700_000_000_000L,
            syncStatus = SyncStatus.SYNCED,
            notes = fullLocalNotes
        )
        val remoteNewerWithoutManifest = DriveFileDto(
            id = "drive_1",
            name = "Paspor",
            modifiedTime = "2025-01-01T00:00:00.000Z",
            appProperties = mapOf(
                "notes" to "Catatan lengkap yang panjangnya lebih dari 96"
            )
        )

        val merged = DriveMetadataSyncCodec.mergeRemoteIntoExistingDocument(
            local = local,
            remote = remoteNewerWithoutManifest,
            meta = null
        )

        assertNotNull(merged)
        assertEquals(fullLocalNotes, merged!!.notes)
        assertEquals("X1234567", merged.documentNumber)
    }

    @Test
    fun hasIndexChanged_ignoresTimestampAndDetectsMetadataEdits() {
        val doc = DocumentEntity(
            id = "doc_1",
            driveFileId = "drive_1",
            name = "SIM C",
            categoryId = "cat_sim",
            documentNumber = "900112233445",
            mimeType = "image/jpeg",
            notes = "Dompet hitam"
        )
        val cat = CategoryEntity(
            id = "cat_sim",
            name = "SIM",
            iconKey = "car",
            colorHex = 0xFF38BDF8,
            isDefault = true,
            sortOrder = 2
        )
        val remote = DriveMetadataSyncCodec.buildIndex(
            categories = listOf(cat),
            documents = listOf(doc),
            updatedAtMillis = 100L
        )

        assertFalse(DriveMetadataSyncCodec.hasIndexChanged(remote, listOf(cat), listOf(doc)))
        assertTrue(
            DriveMetadataSyncCodec.hasIndexChanged(
                remote,
                listOf(cat),
                listOf(doc.copy(documentNumber = "900112233999"))
            )
        )
        assertNull(
            DriveMetadataSyncCodec.mergeRemoteIntoExistingDocument(
                local = doc.copy(syncStatus = SyncStatus.PENDING_UPDATE),
                remote = DriveFileDto(id = "drive_1", name = "SIM C"),
                meta = remote.documents.first()
            )
        )
    }

    @Test
    fun isMetadataIndexFile_identifiesManifestByTypeOrName() {
        assertTrue(
            DriveMetadataSyncCodec.isMetadataIndexFile(
                DriveFileDto(
                    id = "meta_1",
                    name = DriveMetadataSyncCodec.METADATA_INDEX_FILENAME
                )
            )
        )
        assertTrue(
            DriveMetadataSyncCodec.isMetadataIndexFile(
                DriveFileDto(
                    id = "meta_2",
                    name = "anything.json",
                    appProperties = mapOf("arzipkuType" to DriveMetadataSyncCodec.METADATA_INDEX_TYPE)
                )
            )
        )
        assertFalse(
            DriveMetadataSyncCodec.isMetadataIndexFile(
                DriveFileDto(id = "doc_file", name = "KTP.pdf")
            )
        )
    }
}
