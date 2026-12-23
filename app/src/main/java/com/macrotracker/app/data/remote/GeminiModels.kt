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
