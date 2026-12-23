package com.macrotracker.app.data.remote

import com.macrotracker.app.domain.ChatTurn
import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.formatCalories
import com.macrotracker.app.domain.formatMacro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class GeminiApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun analyzeMeal(
        apiKey: String,
        model: String,
        userMessage: String,
        imagesBase64: List<String>,
        priorChatHistory: List<ChatTurn>,
        currentItems: List<EditableMealItem>
    ): Result<GeminiAnalysisResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                throw GeminiException("Add your free Google AI Studio API key in Settings first.")
            }
            val cleanModel = model.trim().removePrefix("models/").ifBlank { "gemini-2.5-flash" }
            val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
            val url = "$BASE_URL/models/$cleanModel:generateContent?key=$encodedKey"

            val requestBody = buildAnalyzeRequestBody(
                userMessage = userMessage,
                imagesBase64 = imagesBase64,
                priorChatHistory = priorChatHistory,
                currentItems = currentItems
            )

            val request = Request.Builder()
                .url(url)
                .post(requestBody.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw GeminiException(formatHttpError(response.code, rawBody, cleanModel))
                }
                val parsedEnvelope = json.decodeFromString<GeminiGenerateResponse>(rawBody)
                val responseText = parsedEnvelope.candidates
                    .firstOrNull()
                    ?.content
                    ?.parts
                    ?.filter { it.thought != true }
                    ?.mapNotNull { it.text }
                    ?.joinToString("\n")
                    ?.trim()
                    .orEmpty()

                if (responseText.isBlank()) {
                    throw GeminiException("Gemini returned an empty response. Try adding a clearer description or photo.")
                }

                try {
                    GeminiResponseParser.parseAnalysis(responseText)
                } catch (e: Exception) {
                    throw GeminiException("Could not parse Gemini's nutrition estimate. Please try rephrasing or edit manually.", e)
                }
            }
        }.recoverCatching { throwable ->
            when (throwable) {
                is GeminiException -> throw throwable
                is IOException -> throw GeminiException("Network error. Check your connection, or log items manually offline.", throwable)
                else -> throw GeminiException(throwable.message ?: "Unexpected error calling Gemini API.", throwable)
            }
        }
    }

    suspend fun fetchAvailableModels(apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                throw GeminiException("Enter your API key first before fetching models.")
            }
            val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
            val url = "$BASE_URL/models?key=$encodedKey"
            val request = Request.Builder().url(url).get().build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw GeminiException(formatHttpError(response.code, rawBody, ""))
                }
                val decoded = json.decodeFromString<GeminiModelsListResponse>(rawBody)
                decoded.models
                    .filter { model ->
                        model.name.contains("gemini", ignoreCase = true) &&
                            model.supportedGenerationMethods.contains("generateContent")
                    }
                    .map { it.name.removePrefix("models/") }
                    .distinct()
                    .sortedWith(
                        compareByDescending<String> { it.contains("flash", ignoreCase = true) && !it.contains("lite", ignoreCase = true) }
                            .thenByDescending { it.contains("flash-lite", ignoreCase = true) }
                            .thenBy { it }
                    )
            }
        }.recoverCatching { throwable ->
            when (throwable) {
                is GeminiException -> throw throwable
                is IOException -> throw GeminiException("Network error while fetching models.", throwable)
                else -> throw GeminiException(throwable.message ?: "Failed to fetch models.", throwable)
            }
        }
    }

    suspend fun testConnection(apiKey: String, model: String): Result<String> = withContext(Dispatchers.IO) {
        fetchAvailableModels(apiKey).mapCatching { models ->
            val cleanModel = model.trim().removePrefix("models/")
            if (models.any { it.equals(cleanModel, ignoreCase = true) }) {
                "Connected! Model \"$cleanModel\" is available (${models.size} Gemini models found)."
            } else {
                "API key works (${models.size} models found), but \"$cleanModel\" wasn't listed. Pick one from Fetch Models."
            }
        }
    }

    private fun buildAnalyzeRequestBody(
        userMessage: String,
        imagesBase64: List<String>,
        priorChatHistory: List<ChatTurn>,
        currentItems: List<EditableMealItem>
    ): JsonObject {
        val currentStateNote = if (currentItems.isNotEmpty()) {
            val summary = currentItems.joinToString("\n") { item ->
                "- ${item.name} (${item.quantityLabel}): ${formatCalories(item.calories)} kcal, " +
                    "${formatMacro(item.proteinGrams)}g P, ${formatMacro(item.carbsGrams)}g C, ${formatMacro(item.fatGrams)}g F"
            }
            "\n\nCurrent meal breakdown (preserve unchanged items when user asks to refine):\n$summary"
        } else {
            ""
        }

        return buildJsonObject {
            putJsonObject("system_instruction") {
                putJsonArray("parts") {
                    addJsonObject {
                        put("text", SYSTEM_INSTRUCTION)
                    }
                }
            }

            putJsonArray("contents") {
                // Keep prior turns concise so free-tier token usage stays low.
                priorChatHistory.takeLast(8).forEach { turn ->
                    val normalizedRole = if (turn.role == "model") "model" else "user"
                    addJsonObject {
                        put("role", normalizedRole)
                        putJsonArray("parts") {
                            addJsonObject {
                                put("text", turn.text)
                            }
                        }
                    }
                }

                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        imagesBase64.forEach { base64 ->
                            addJsonObject {
                                putJsonObject("inline_data") {
                                    put("mime_type", "image/jpeg")
                                    put("data", base64)
                                }
                            }
                        }
                        val promptText = buildString {
                            if (userMessage.isNotBlank()) {
                                append(userMessage.trim())
                            } else if (imagesBase64.isNotEmpty()) {
                                append("Analyze the meal in these photo(s) and estimate itemized calories and macros.")
                            } else {
                                append("Estimate calories and macros for this meal.")
                            }
                            append(currentStateNote)
                        }
                        addJsonObject {
                            put("text", promptText)
                        }
                    }
                }
            }

            putJsonObject("generationConfig") {
                put("temperature", 0.2)
                put("responseMimeType", "application/json")
                putJsonObject("responseSchema") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("mealTitle") {
                            put("type", "STRING")
                            put("description", "Short descriptive title for the meal")
                        }
                        putJsonObject("suggestedTag") {
                            put("type", "STRING")
                            put("enum", buildJsonArray {
                                add("BREAKFAST")
                                add("LUNCH")
                                add("DINNER")
                                add("SNACK")
                            })
                        }
                        putJsonObject("assistantReply") {
                            put("type", "STRING")
                            put("description", "Brief friendly note summarizing estimates, assumptions, or changes made")
                        }
                        putJsonObject("items") {
                            put("type", "ARRAY")
                            putJsonObject("items") {
                                put("type", "OBJECT")
                                putJsonObject("properties") {
                                    putJsonObject("name") { put("type", "STRING") }
                                    putJsonObject("quantityLabel") { put("type", "STRING") }
                                    putJsonObject("calories") { put("type", "NUMBER") }
                                    putJsonObject("proteinGrams") { put("type", "NUMBER") }
                                    putJsonObject("carbsGrams") { put("type", "NUMBER") }
                                    putJsonObject("fatGrams") { put("type", "NUMBER") }
                                }
                                putJsonArray("required") {
                                    add("name")
                                    add("quantityLabel")
                                    add("calories")
                                    add("proteinGrams")
                                    add("carbsGrams")
                                    add("fatGrams")
                                }
                            }
                        }
                    }
                    putJsonArray("required") {
                        add("mealTitle")
                        add("assistantReply")
                        add("items")
                    }
                }
            }
        }
    }

    private fun formatHttpError(code: Int, rawBody: String, model: String): String {
        val apiMessage = runCatching {
            json.decodeFromString<GeminiApiErrorEnvelope>(rawBody).error?.message
        }.getOrNull()?.takeIf { it.isNotBlank() }

        return when (code) {
            400 -> if (apiMessage?.contains("API key", ignoreCase = true) == true) {
                "Invalid Gemini API key. Double-check your key in Settings."
            } else {
                apiMessage ?: "Invalid request sent to Gemini (HTTP 400)."
            }
            401, 403 -> "API key rejected or lacks permission (HTTP $code). Verify your key in Google AI Studio."
            404 -> "Model \"$model\" was not found. Tap \"Fetch Models\" in Settings to pick an available free-tier model."
            429 -> "Free-tier rate limit reached (HTTP 429). Wait a minute and try again, or switch to a Flash-Lite model in Settings."
            else -> apiMessage ?: "Gemini API error (HTTP $code)."
        }
    }

    companion object {
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"

        private val SYSTEM_INSTRUCTION = """
            You are a precise nutrition tracking assistant inside a personal Android macro tracker app.
            Prioritize accurate protein (grams) and calorie (kcal) estimates, and also provide carbs and fat (grams).
            If nutrition label photos are provided, read their exact serving values carefully.
            For plate/meal photos, estimate realistic portions and break the meal into clear individual food items.
            When the user asks to refine an existing meal (e.g., "ate half the rice", "add 1 scoop whey", "use chicken thigh instead"),
            return the FULL updated items list with unchanged items preserved.
            Always respond strictly matching the requested JSON schema. Do not include negative numbers.
        """.trimIndent()
    }
}
