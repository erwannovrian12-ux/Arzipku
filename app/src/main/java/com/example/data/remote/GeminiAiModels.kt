package com.example.data.remote

import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DocumentEntity
import com.example.util.Formatters
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.util.Calendar
import java.util.Locale

data class AiDocumentDraftAnalysis(
    val suggestedTitle: String = "",
    val suggestedAlias: String = "",
    val documentNumber: String = "",
    val expiryDateMillis: Long? = null,
    val isLifetime: Boolean = false,
    val suggestedCategoryId: String? = null,
    val suggestedOwnerName: String = "",
    val suggestedNotes: String = "",
    val searchTags: List<String> = emptyList()
)

enum class AiSummaryMode {
    SUMMARY,
    TRANSLATE_ID
}

sealed interface AiTextUiState {
    data object Idle : AiTextUiState
    data object Loading : AiTextUiState
    data class Streaming(val mode: AiSummaryMode, val text: String) : AiTextUiState
    data class Success(val mode: AiSummaryMode, val text: String) : AiTextUiState
    data class Error(val mode: AiSummaryMode, val message: String) : AiTextUiState
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class AiSmartSearchResult(
    val query: String = "",
    val matchedDocumentIds: List<String> = emptyList(),
    val explanation: String = ""
)

data class AiChecklistAvailableItem(
    val requirementName: String,
    val matchedDocumentId: String,
    val matchedDocumentName: String,
    val statusNote: String
)

data class AiChecklistMissingItem(
    val requirementName: String,
    val advice: String
)

data class AiChecklistResult(
    val purposeTitle: String = "",
    val readinessSummary: String = "",
    val availableItems: List<AiChecklistAvailableItem> = emptyList(),
    val missingItems: List<AiChecklistMissingItem> = emptyList()
)

object GeminiAiParser {
    private const val AI_TAGS_PREFIX = "[Tag AI]:"
    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun JsonObject.optStr(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.optBool(key: String): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: false

    private fun JsonObject.optArr(key: String): JsonArray? =
        this[key] as? JsonArray

    fun parseDraftAnalysisJson(
        jsonString: String,
        validCategoryIds: Set<String>
    ): AiDocumentDraftAnalysis {
        val obj = jsonParser.parseToJsonElement(jsonString).jsonObject
        val rawCategory = obj.optStr("suggestedCategoryId")
        val resolvedCategory = rawCategory.takeIf { it in validCategoryIds }
        val isLifetime = obj.optBool("isLifetime")
        val isoDate = obj.optStr("expiryDateIso")
        val expiryMillis = if (isLifetime) null else parseIsoDateToMillis(isoDate)

        val tagsArray = obj.optArr("searchTags")
        val tags = buildList {
            tagsArray?.forEach { element ->
                val tag = (element as? JsonPrimitive)?.contentOrNull
                    ?.trim()
                    ?.lowercase(Locale.ROOT)
                    .orEmpty()
                if (tag.isNotBlank() && tag !in this) {
                    add(tag)
                }
            }
        }.take(10)

        return AiDocumentDraftAnalysis(
            suggestedTitle = obj.optStr("suggestedTitle").take(80),
            suggestedAlias = obj.optStr("suggestedAlias").take(40),
            documentNumber = obj.optStr("documentNumber").take(60),
            expiryDateMillis = expiryMillis,
            isLifetime = isLifetime,
            suggestedCategoryId = resolvedCategory,
            suggestedOwnerName = obj.optStr("suggestedOwnerName").take(60),
            suggestedNotes = obj.optStr("suggestedNotes").take(400),
            searchTags = tags
        )
    }

    fun parseSmartSearchJson(
        query: String,
        jsonString: String,
        validDocumentIds: Set<String>
    ): AiSmartSearchResult {
        val obj = jsonParser.parseToJsonElement(jsonString).jsonObject
        val arr = obj.optArr("matchedDocumentIds")
        val matched = buildList {
            arr?.forEach { element ->
                val id = (element as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (id in validDocumentIds && id !in this) {
                    add(id)
                }
            }
        }
        return AiSmartSearchResult(
            query = query,
            matchedDocumentIds = matched,
            explanation = obj.optStr("explanation")
        )
    }

    fun parseChecklistJson(
        jsonString: String,
        documentsById: Map<String, DocumentEntity>
    ): AiChecklistResult {
        val obj = jsonParser.parseToJsonElement(jsonString).jsonObject
        val availArr = obj.optArr("availableItems")
        val available = buildList {
            availArr?.forEach { element ->
                val item = element as? JsonObject ?: return@forEach
                val docId = item.optStr("matchedDocumentId")
                val doc = documentsById[docId] ?: return@forEach
                val req = item.optStr("requirementName").ifBlank { doc.name }
                val note = item.optStr("statusNote")
                add(
                    AiChecklistAvailableItem(
                        requirementName = req,
                        matchedDocumentId = doc.id,
                        matchedDocumentName = doc.name,
                        statusNote = note
                    )
                )
            }
        }
        val missingArr = obj.optArr("missingItems")
        val missing = buildList {
            missingArr?.forEach { element ->
                val item = element as? JsonObject ?: return@forEach
                val req = item.optStr("requirementName")
                if (req.isBlank()) return@forEach
                val advice = item.optStr("advice")
                add(AiChecklistMissingItem(requirementName = req, advice = advice))
            }
        }
        return AiChecklistResult(
            purposeTitle = obj.optStr("purposeTitle"),
            readinessSummary = obj.optStr("readinessSummary"),
            availableItems = available,
            missingItems = missing
        )
    }

    fun parseIsoDateToMillis(isoDate: String): Long? {
        val match = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(isoDate.trim()) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        if (year !in 1950..2100 || month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance().apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return runCatching { cal.timeInMillis }.getOrNull()
    }

    fun stripAiTags(ocrText: String): String {
        return ocrText
            .lines()
            .filterNot { it.trim().startsWith(AI_TAGS_PREFIX, ignoreCase = true) }
            .joinToString("\n")
            .trim()
    }

    fun mergeAiTagsIntoOcrText(existingOcrText: String, tags: List<String>): String {
        val cleanTags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val linesWithoutOldTags = stripAiTags(existingOcrText)
        if (cleanTags.isEmpty()) return linesWithoutOldTags
        val tagLine = "$AI_TAGS_PREFIX ${cleanTags.joinToString(", ")}"
        return if (linesWithoutOldTags.isBlank()) {
            tagLine
        } else {
            "$linesWithoutOldTags\n$tagLine"
        }
    }

    fun buildSafeCatalogForPrompt(
        documents: List<DocumentEntity>,
        categoryMap: Map<String, CategoryEntity>
    ): String {
        return documents.take(80).joinToString("\n") { doc ->
            val cat = categoryMap[doc.categoryId]?.name ?: "Lainnya"
            val expiry = if (doc.expiryDateMillis != null) {
                Formatters.expiryStatusLabel(doc.expiryDateMillis)
            } else {
                "Seumur hidup"
            }
            val tagsPreview = doc.ocrText
                .lines()
                .firstOrNull { it.trim().startsWith(AI_TAGS_PREFIX, ignoreCase = true) }
                .orEmpty()
                .take(120)
            val snippet = stripAiTags(doc.ocrText)
                .replace('\n', ' ')
                .replace(Regex("""\s+"""), " ")
                .trim()
                .take(100)
            buildString {
                append("- id=\"${doc.id}\"")
                append(" | nama=\"${doc.name}\"")
                if (doc.alias.isNotBlank()) append(" | alias=\"${doc.alias}\"")
                append(" | kategori=\"$cat\"")
                if (doc.ownerTag.isNotBlank()) append(" | pemilik=\"${doc.ownerTag}\"")
                append(" | berlaku=\"$expiry\"")
                if (doc.notes.isNotBlank()) append(" | catatan=\"${doc.notes.take(100)}\"")
                if (tagsPreview.isNotBlank()) append(" | $tagsPreview")
                else if (snippet.isNotBlank()) append(" | teks=\"$snippet\"")
            }
        }
    }
}
