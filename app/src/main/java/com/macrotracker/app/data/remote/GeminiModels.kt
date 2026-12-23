package com.macrotracker.app.data.remote

import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.MealTag
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class GeminiAnalysisItem(
    val name: String = "Food item",
    val quantityLabel: String = "1 serving",
    val calories: Double = 0.0,
    val proteinGrams: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0
)

@Serializable
data class GeminiAnalysisPayload(
    val mealTitle: String = "Meal",
    val suggestedTag: String? = null,
    val assistantReply: String = "",
    val items: List<GeminiAnalysisItem> = emptyList()
)

data class GeminiAnalysisResult(
    val mealTitle: String,
    val suggestedTag: MealTag?,
    val assistantReply: String,
    val items: List<EditableMealItem>
)

@Serializable
internal data class GeminiApiErrorEnvelope(
    val error: GeminiApiErrorBody? = null
)

@Serializable
internal data class GeminiApiErrorBody(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null
)

@Serializable
internal data class GeminiModelsListResponse(
    val models: List<GeminiModelInfo> = emptyList()
)

@Serializable
internal data class GeminiModelInfo(
    val name: String = "",
    val supportedGenerationMethods: List<String> = emptyList()
)

@Serializable
internal data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate> = emptyList()
)

@Serializable
internal data class GeminiCandidate(
    val content: GeminiResponseContent? = null,
    val finishReason: String? = null
)

@Serializable
internal data class GeminiResponseContent(
    val parts: List<GeminiResponsePart> = emptyList()
)

@Serializable
internal data class GeminiResponsePart(
    val text: String? = null,
    @SerialName("thought") val thought: Boolean? = null
)

object GeminiResponseParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseAnalysis(rawText: String): GeminiAnalysisResult {
        val cleaned = extractJsonObject(rawText)
        val payload = json.decodeFromString<GeminiAnalysisPayload>(cleaned)

        val safeItems = payload.items.map { item ->
            EditableMealItem(
                localId = UUID.randomUUID().toString(),
                name = item.name.trim().ifBlank { "Food item" },
                quantityLabel = item.quantityLabel.trim().ifBlank { "1 serving" },
                calories = sanitize(item.calories),
                proteinGrams = sanitize(item.proteinGrams),
                carbsGrams = sanitize(item.carbsGrams),
                fatGrams = sanitize(item.fatGrams)
            )
        }

        val tag = payload.suggestedTag
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            ?.let { MealTag.fromStored(it) }

        return GeminiAnalysisResult(
            mealTitle = payload.mealTitle.trim().ifBlank { "Meal" },
            suggestedTag = tag,
            assistantReply = payload.assistantReply.trim()
                .ifBlank { "Estimated ${safeItems.size} item(s). Tap any item to edit or adjust portion sizes." },
            items = safeItems
        )
    }

    internal fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val withoutFences = if (trimmed.startsWith("```")) {
            trimmed
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        } else {
            trimmed
        }

        val start = withoutFences.indexOf('{')
        val end = withoutFences.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            withoutFences.substring(start, end + 1)
        } else {
            withoutFences
        }
    }

    private fun sanitize(value: Double): Double =
        if (value.isFinite() && value >= 0.0) value else 0.0
}

class GeminiException(message: String, cause: Throwable? = null) : Exception(message, cause)

object GeminiModelFilter {
    val DEFAULT_MODELS: List<String> = listOf(
        "gemini-2.5-flash",
        "gemini-flash-latest",
        "gemini-2.5-flash-lite",
        "gemini-flash-lite-latest"
    )

    private val FLASH_MODEL_REGEX = Regex(
        """^gemini-(?:flash(?:-lite)?-latest|(\d+)(?:\.(\d+))?-flash(?:-lite)?(?:-preview)?)$""",
        RegexOption.IGNORE_CASE
    )

    private data class ParsedFlashModel(
        val id: String,
        val major: Int?,
        val minor: Int,
        val isLite: Boolean,
        val isPreview: Boolean,
        val isLatestAlias: Boolean
    )

    fun isSupportedFlashModel(modelName: String): Boolean {
        val parsed = parse(modelName) ?: return false
        return parsed.isLatestAlias || isModernVersion(parsed)
    }

    internal fun filterAndSort(models: List<GeminiModelInfo>): List<String> {
        val parsed = models
            .filter { it.supportedGenerationMethods.contains("generateContent") }
            .mapNotNull { parse(it.name) }
            .distinctBy { it.id }

        val modern = parsed.filter { it.isLatestAlias || isModernVersion(it) }
        val preferred = modern.ifEmpty { parsed }

        val candidateIds = preferred.map { it.id }.toSet()
        val deduplicated = preferred.filterNot { item ->
            item.isPreview && candidateIds.contains(item.id.removeSuffix("-preview"))
        }

        return sortParsed(deduplicated).map { it.id }
    }

    fun mergeWithDefaults(currentModel: String?): List<String> {
        val combined = buildList {
            addAll(DEFAULT_MODELS)
            val cleanCurrent = currentModel?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanCurrent != null && isSupportedFlashModel(cleanCurrent)) {
                add(cleanCurrent)
            }
        }
        val parsed = combined
            .mapNotNull(::parse)
            .distinctBy { it.id }
        return sortParsed(parsed).map { it.id }
    }

    private fun parse(rawModelName: String): ParsedFlashModel? {
        val normalized = rawModelName.trim().lowercase().removePrefix("models/")
        val match = FLASH_MODEL_REGEX.matchEntire(normalized) ?: return null
        val major = match.groupValues[1].toIntOrNull()
        val minor = match.groupValues[2].toIntOrNull() ?: 0
        return ParsedFlashModel(
            id = normalized,
            major = major,
            minor = minor,
            isLite = normalized.contains("-flash-lite"),
            isPreview = normalized.endsWith("-preview"),
            isLatestAlias = normalized.endsWith("-latest")
        )
    }

    private fun isModernVersion(parsed: ParsedFlashModel): Boolean {
        val major = parsed.major ?: return false
        return major > 2 || (major == 2 && parsed.minor >= 5)
    }

    private fun sortParsed(models: List<ParsedFlashModel>): List<ParsedFlashModel> =
        models.sortedWith(
            compareBy<ParsedFlashModel> { it.isLite }
                .thenBy { it.isLatestAlias }
                .thenByDescending { it.major ?: -1 }
                .thenByDescending { it.minor }
                .thenBy { it.isPreview }
                .thenBy { it.id }
        )
}
