package com.macrotracker.app.data.backup

import android.content.Context
import android.net.Uri
import com.macrotracker.app.data.local.DaySessionWithMeals
import com.macrotracker.app.data.local.FavoriteMealEntity
import com.macrotracker.app.domain.UserSettings
import com.macrotracker.app.domain.formatMacro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class BackupManager(private val context: Context) {

    fun buildDocument(
        settings: UserSettings,
        sessions: List<DaySessionWithMeals>,
        favorites: List<FavoriteMealEntity>,
        exportedAt: Long = System.currentTimeMillis()
    ): BackupDocument {
        return BackupDocument(
            schemaVersion = BackupDocument.CURRENT_SCHEMA_VERSION,
            exportedAt = exportedAt,
            settings = BackupSettings(
                geminiModel = settings.geminiModel,
                defaultCalorieTarget = settings.defaultCalorieTarget,
                defaultProteinTarget = settings.defaultProteinTarget,
                defaultGoalMode = settings.defaultGoalMode.name,
                themeMode = settings.themeMode.name,
                photoRetentionDays = settings.photoRetentionDays
            ),
            daySessions = sessions.map { s ->
                BackupDaySession(
                    startedAt = s.session.startedAt,
                    endedAt = s.session.endedAt,
                    calorieTarget = s.session.calorieTarget,
                    proteinTarget = s.session.proteinTarget,
                    goalMode = s.session.goalMode,
                    notes = s.session.notes,
                    meals = s.sortedMeals.map { m ->
                        BackupMeal(
                            title = m.meal.title,
                            mealTag = m.meal.mealTag,
                            loggedAt = m.meal.loggedAt,
                            userPrompt = m.meal.userPrompt,
                            aiSummary = m.meal.aiSummary,
                            photoPaths = m.meal.decodePhotoPaths(),
                            chatHistory = m.meal.decodeChatHistory(),
                            items = m.sortedItems.map { item ->
                                BackupMealItem(
                                    name = item.name,
                                    quantityLabel = item.quantityLabel,
                                    calories = item.calories,
                                    proteinGrams = item.proteinGrams,
                                    carbsGrams = item.carbsGrams,
                                    fatGrams = item.fatGrams,
                                    sortOrder = item.sortOrder
                                )
                            }
                        )
                    }
                )
            },
            favorites = favorites.map { fav ->
                BackupFavorite(
                    title = fav.title,
                    mealTag = fav.mealTag,
                    items = fav.decodeItems(),
                    createdAt = fav.createdAt,
                    lastUsedAt = fav.lastUsedAt,
                    useCount = fav.useCount
                )
            }
        )
    }

    suspend fun exportJsonToUri(uri: Uri, document: BackupDocument): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonText = serializeToJson(document)
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(jsonText.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Unable to open output stream for backup.")
            }
        }

    suspend fun importJsonFromUri(uri: Uri): Result<BackupDocument> =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: throw IllegalStateException("Unable to read selected backup file.")
                deserializeFromJson(text)
            }
        }

    suspend fun exportCsvToUri(
        uri: Uri,
        sessions: List<DaySessionWithMeals>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csvText = generateCsv(sessions)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(csvText.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Unable to open output stream for CSV export.")
        }
    }

    companion object {
        private val backupJson = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        private val isoFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME

        fun serializeToJson(document: BackupDocument): String =
            backupJson.encodeToString(document)

        fun deserializeFromJson(text: String): BackupDocument =
            backupJson.decodeFromString<BackupDocument>(text)

        fun generateCsv(
            sessions: List<DaySessionWithMeals>,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): String {
            val sb = StringBuilder()
            sb.appendLine(
                "DayStart,DayEnd,GoalMode,CalorieTarget,ProteinTarget,MealTime,MealTitle,MealTag,ItemName,Quantity,Calories,ProteinG,CarbsG,FatG"
            )
            val orderedSessions = sessions.sortedBy { it.session.startedAt }
            orderedSessions.forEach { sessionWithMeals ->
                val s = sessionWithMeals.session
                val dayStart = Instant.ofEpochMilli(s.startedAt).atZone(zoneId).format(isoFormatter)
                val dayEnd = s.endedAt?.let {
                    Instant.ofEpochMilli(it).atZone(zoneId).format(isoFormatter)
                } ?: "ACTIVE"

                if (sessionWithMeals.meals.isEmpty()) {
                    sb.appendLine(
                        listOf(
                            dayStart, dayEnd, s.goalMode, s.calorieTarget.toString(),
                            s.proteinTarget.toString(), "", "", "", "", "", "0", "0", "0", "0"
                        ).joinToString(",") { escapeCsv(it) }
                    )
                } else {
                    sessionWithMeals.sortedMeals.forEach { mealWithItems ->
                        val mealTime = Instant.ofEpochMilli(mealWithItems.meal.loggedAt)
                            .atZone(zoneId).format(isoFormatter)
                        val tag = mealWithItems.meal.mealTag.orEmpty()
                        if (mealWithItems.items.isEmpty()) {
                            sb.appendLine(
                                listOf(
                                    dayStart, dayEnd, s.goalMode, s.calorieTarget.toString(),
                                    s.proteinTarget.toString(), mealTime, mealWithItems.meal.title,
                                    tag, "", "", "0", "0", "0", "0"
                                ).joinToString(",") { escapeCsv(it) }
                            )
                        } else {
                            mealWithItems.sortedItems.forEach { item ->
                                sb.appendLine(
                                    listOf(
                                        dayStart,
                                        dayEnd,
                                        s.goalMode,
                                        s.calorieTarget.toString(),
                                        s.proteinTarget.toString(),
                                        mealTime,
                                        mealWithItems.meal.title,
                                        tag,
                                        item.name,
                                        item.quantityLabel,
                                        formatMacro(item.calories),
                                        formatMacro(item.proteinGrams),
                                        formatMacro(item.carbsGrams),
                                        formatMacro(item.fatGrams)
                                    ).joinToString(",") { escapeCsv(it) }
                                )
                            }
                        }
                    }
                }
            }
            return sb.toString()
        }

        internal fun escapeCsv(value: String): String {
            val needsQuotes = value.contains(',') || value.contains('"') ||
                value.contains('\n') || value.contains('\r')
            return if (needsQuotes) {
                "\"${value.replace("\"", "\"\"")}\""
            } else {
                value
            }
        }
    }
}
