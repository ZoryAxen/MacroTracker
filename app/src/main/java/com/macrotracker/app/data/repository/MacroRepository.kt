package com.macrotracker.app.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.macrotracker.app.data.backup.BackupDocument
import com.macrotracker.app.data.backup.BackupManager
import com.macrotracker.app.data.local.DaySessionEntity
import com.macrotracker.app.data.local.DaySessionWithMeals
import com.macrotracker.app.data.local.FavoriteMealEntity
import com.macrotracker.app.data.local.MacroTrackerDatabase
import com.macrotracker.app.data.local.MealEntity
import com.macrotracker.app.data.local.MealItemEntity
import com.macrotracker.app.data.local.MealWithItems
import com.macrotracker.app.data.media.PhotoStorageManager
import com.macrotracker.app.data.prefs.UserPreferencesRepository
import com.macrotracker.app.data.remote.GeminiAnalysisResult
import com.macrotracker.app.data.remote.GeminiApiClient
import com.macrotracker.app.domain.ChatTurn
import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.MealTag
import com.macrotracker.app.domain.ThemeMode
import com.macrotracker.app.domain.UserSettings
import com.macrotracker.app.domain.formatCompactNumber
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class MacroRepository(
    private val database: MacroTrackerDatabase,
    private val prefs: UserPreferencesRepository,
    val photoStorage: PhotoStorageManager,
    private val geminiClient: GeminiApiClient,
    private val backupManager: BackupManager
) {
    private val daySessionDao = database.daySessionDao()
    private val mealDao = database.mealDao()
    private val favoriteDao = database.favoriteMealDao()

    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow
    val activeDayFlow: Flow<DaySessionWithMeals?> = daySessionDao.observeActiveSessionWithMeals()
    val allSessionsFlow: Flow<List<DaySessionWithMeals>> = daySessionDao.observeAllSessionsWithMeals()
    val favoritesFlow: Flow<List<FavoriteMealEntity>> = favoriteDao.observeAll()

    fun observeSession(sessionId: Long): Flow<DaySessionWithMeals?> =
        daySessionDao.observeSessionWithMeals(sessionId)

    suspend fun getMealWithItems(mealId: Long): MealWithItems? = mealDao.getMealWithItems(mealId)

    suspend fun getSessionWithMeals(sessionId: Long): DaySessionWithMeals? =
        daySessionDao.getSessionWithMealsOnce(sessionId)

    suspend fun getSettings(): UserSettings = prefs.getSettings()

    // --- Day Sessions (Manual start/end, never midnight reset) ---

    suspend fun ensureActiveDaySession(): Long {
        val existing = daySessionDao.getActiveSession()
        if (existing != null) return existing.id
        val settings = prefs.getSettings()
        return daySessionDao.insert(
            DaySessionEntity(
                startedAt = System.currentTimeMillis(),
                endedAt = null,
                calorieTarget = settings.defaultCalorieTarget,
                proteinTarget = settings.defaultProteinTarget,
                goalMode = settings.defaultGoalMode.name
            )
        )
    }

    suspend fun startNewDay(): Long = database.withTransaction {
        val now = System.currentTimeMillis()
        val current = daySessionDao.getActiveSession()
        if (current != null) {
            daySessionDao.update(current.copy(endedAt = now))
        }
        val settings = prefs.getSettings()
        daySessionDao.insert(
            DaySessionEntity(
                startedAt = now,
                endedAt = null,
                calorieTarget = settings.defaultCalorieTarget,
                proteinTarget = settings.defaultProteinTarget,
                goalMode = settings.defaultGoalMode.name
            )
        )
    }

    suspend fun canReopenPreviousDay(): Boolean {
        val active = daySessionDao.getActiveSession() ?: return false
        val activeWithMeals = daySessionDao.getSessionWithMealsOnce(active.id) ?: return false
        if (activeWithMeals.meals.isNotEmpty()) return false
        return daySessionDao.getLastClosedSession() != null
    }

    suspend fun reopenPreviousDayIfEmpty(): Boolean = database.withTransaction {
        val active = daySessionDao.getActiveSession() ?: return@withTransaction false
        val activeWithMeals = daySessionDao.getSessionWithMealsOnce(active.id) ?: return@withTransaction false
        if (activeWithMeals.meals.isNotEmpty()) return@withTransaction false
        val previous = daySessionDao.getLastClosedSession() ?: return@withTransaction false
        daySessionDao.deleteById(active.id)
        daySessionDao.update(previous.copy(endedAt = null))
        true
    }

    suspend fun updateSessionTargets(
        sessionId: Long,
        calorieTarget: Int,
        proteinTarget: Int,
        goalMode: GoalMode
    ) {
        val session = daySessionDao.getSessionWithMealsOnce(sessionId)?.session ?: return
        daySessionDao.update(
            session.copy(
                calorieTarget = calorieTarget.coerceIn(500, 10000),
                proteinTarget = proteinTarget.coerceIn(20, 600),
                goalMode = goalMode.name
            )
        )
    }

    suspend fun updateActiveDayTargets(calorieTarget: Int, proteinTarget: Int, goalMode: GoalMode) {
        val active = daySessionDao.getActiveSession() ?: return
        daySessionDao.update(
            active.copy(
                calorieTarget = calorieTarget.coerceIn(500, 10000),
                proteinTarget = proteinTarget.coerceIn(20, 600),
                goalMode = goalMode.name
            )
        )
    }

    suspend fun deleteSession(sessionId: Long) {
        val session = daySessionDao.getSessionWithMealsOnce(sessionId) ?: return
        val photosToDelete = session.meals.flatMap { it.meal.decodePhotoPaths() }
        daySessionDao.deleteById(sessionId)
        photoStorage.deletePhotoFiles(photosToDelete)
        if (session.session.endedAt == null) {
            ensureActiveDaySession()
        }
    }

    // --- Meals & Items ---

    suspend fun saveNewMeal(
        daySessionId: Long?,
        title: String,
        mealTag: MealTag?,
        userPrompt: String,
        aiSummary: String,
        photoPaths: List<String>,
        chatHistory: List<ChatTurn>,
        items: List<EditableMealItem>,
        alsoSaveAsFavorite: Boolean = false
    ): Long {
        val targetSessionId = daySessionId ?: ensureActiveDaySession()
        val mealEntity = MealEntity(
            daySessionId = targetSessionId,
            title = title.trim().ifBlank { "Meal" },
            mealTag = mealTag?.name,
            loggedAt = System.currentTimeMillis(),
            userPrompt = userPrompt,
            aiSummary = aiSummary,
            photoPathsJson = MealEntity.encodePhotoPaths(photoPaths),
            chatHistoryJson = MealEntity.encodeChatHistory(chatHistory)
        )
        val itemEntities = items.mapIndexed { index, item ->
            MealItemEntity(
                mealId = 0L,
                name = item.name.trim().ifBlank { "Food item" },
                quantityLabel = item.quantityLabel.trim().ifBlank { "1 serving" },
                calories = item.calories.coerceAtLeast(0.0),
                proteinGrams = item.proteinGrams.coerceAtLeast(0.0),
                carbsGrams = item.carbsGrams.coerceAtLeast(0.0),
                fatGrams = item.fatGrams.coerceAtLeast(0.0),
                sortOrder = index
            )
        }
        val mealId = mealDao.insertMealWithItems(mealEntity, itemEntities)
        if (alsoSaveAsFavorite && items.isNotEmpty()) {
            favoriteDao.insert(
                FavoriteMealEntity(
                    title = mealEntity.title,
                    mealTag = mealEntity.mealTag,
                    itemsJson = FavoriteMealEntity.encodeItems(items),
                    createdAt = System.currentTimeMillis(),
                    lastUsedAt = System.currentTimeMillis(),
                    useCount = 1
                )
            )
        }
        return mealId
    }

    suspend fun updateExistingMeal(
        mealId: Long,
        title: String,
        mealTag: MealTag?,
        userPrompt: String,
        aiSummary: String,
        photoPaths: List<String>,
        chatHistory: List<ChatTurn>,
        items: List<EditableMealItem>,
        alsoSaveAsFavorite: Boolean = false
    ) {
        val existing = mealDao.getMealWithItems(mealId)?.meal ?: return
        val updatedMeal = existing.copy(
            title = title.trim().ifBlank { "Meal" },
            mealTag = mealTag?.name,
            userPrompt = userPrompt,
            aiSummary = aiSummary,
            photoPathsJson = MealEntity.encodePhotoPaths(photoPaths),
            chatHistoryJson = MealEntity.encodeChatHistory(chatHistory)
        )
        val itemEntities = items.mapIndexed { index, item ->
            MealItemEntity(
                mealId = mealId,
                name = item.name.trim().ifBlank { "Food item" },
                quantityLabel = item.quantityLabel.trim().ifBlank { "1 serving" },
                calories = item.calories.coerceAtLeast(0.0),
                proteinGrams = item.proteinGrams.coerceAtLeast(0.0),
                carbsGrams = item.carbsGrams.coerceAtLeast(0.0),
                fatGrams = item.fatGrams.coerceAtLeast(0.0),
                sortOrder = index
            )
        }
        val removedPhotos = existing.decodePhotoPaths() - photoPaths.toSet()
        mealDao.replaceMealWithItems(updatedMeal, itemEntities)
        if (removedPhotos.isNotEmpty()) {
            photoStorage.deletePhotoFiles(removedPhotos)
        }
        if (alsoSaveAsFavorite && items.isNotEmpty()) {
            favoriteDao.insert(
                FavoriteMealEntity(
                    title = updatedMeal.title,
                    mealTag = updatedMeal.mealTag,
                    itemsJson = FavoriteMealEntity.encodeItems(items),
                    createdAt = System.currentTimeMillis(),
                    lastUsedAt = System.currentTimeMillis(),
                    useCount = 1
                )
            )
        }
    }

    suspend fun deleteMeal(mealId: Long) {
        val existing = mealDao.getMealWithItems(mealId) ?: return
        val photos = existing.meal.decodePhotoPaths()
        mealDao.deleteMealById(mealId)
        photoStorage.deletePhotoFiles(photos)
    }

    suspend fun updateMealItem(item: MealItemEntity) {
        mealDao.updateItem(
            item.copy(
                name = item.name.trim().ifBlank { "Food item" },
                quantityLabel = item.quantityLabel.trim().ifBlank { "1 serving" },
                calories = item.calories.coerceAtLeast(0.0),
                proteinGrams = item.proteinGrams.coerceAtLeast(0.0),
                carbsGrams = item.carbsGrams.coerceAtLeast(0.0),
                fatGrams = item.fatGrams.coerceAtLeast(0.0)
            )
        )
    }

    suspend fun scaleMealItem(item: MealItemEntity, factor: Double) {
        val safe = if (factor.isFinite() && factor > 0.0) factor else 1.0
        val newLabel = if (item.quantityLabel.isBlank()) {
            "${formatCompactNumber(safe)}x serving"
        } else {
            "${item.quantityLabel} × ${formatCompactNumber(safe)}"
        }
        mealDao.updateItem(
            item.copy(
                quantityLabel = newLabel,
                calories = (item.calories * safe).coerceAtLeast(0.0),
                proteinGrams = (item.proteinGrams * safe).coerceAtLeast(0.0),
                carbsGrams = (item.carbsGrams * safe).coerceAtLeast(0.0),
                fatGrams = (item.fatGrams * safe).coerceAtLeast(0.0)
            )
        )
    }

    suspend fun deleteMealItem(itemId: Long) {
        mealDao.deleteItemById(itemId)
    }

    suspend fun logMealAgainToActiveDay(sourceMealId: Long): Long? {
        val source = mealDao.getMealWithItems(sourceMealId) ?: return null
        val activeId = ensureActiveDaySession()
        val copiedMeal = MealEntity(
            daySessionId = activeId,
            title = source.meal.title,
            mealTag = source.meal.mealTag,
            loggedAt = System.currentTimeMillis(),
            userPrompt = source.meal.userPrompt,
            aiSummary = source.meal.aiSummary,
            photoPathsJson = "[]", // Don't duplicate photo files on disk for re-logs
            chatHistoryJson = "[]"
        )
        val copiedItems = source.sortedItems.mapIndexed { idx, item ->
            item.copy(id = 0L, mealId = 0L, sortOrder = idx)
        }
        return mealDao.insertMealWithItems(copiedMeal, copiedItems)
    }

    // --- Favorites ---

    suspend fun saveMealAsFavorite(mealId: Long): Long? {
        val mealWithItems = mealDao.getMealWithItems(mealId) ?: return null
        val editableItems = mealWithItems.sortedItems.map { item ->
            EditableMealItem(
                localId = UUID.randomUUID().toString(),
                name = item.name,
                quantityLabel = item.quantityLabel,
                calories = item.calories,
                proteinGrams = item.proteinGrams,
                carbsGrams = item.carbsGrams,
                fatGrams = item.fatGrams
            )
        }
        return favoriteDao.insert(
            FavoriteMealEntity(
                title = mealWithItems.meal.title,
                mealTag = mealWithItems.meal.mealTag,
                itemsJson = FavoriteMealEntity.encodeItems(editableItems),
                createdAt = System.currentTimeMillis(),
                lastUsedAt = null,
                useCount = 0
            )
        )
    }

    suspend fun upsertFavorite(
        id: Long?,
        title: String,
        mealTag: MealTag?,
        items: List<EditableMealItem>
    ): Long {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "Saved Meal" }
        val existing = id?.let { favoriteDao.getById(it) }
        return if (existing != null) {
            favoriteDao.update(
                existing.copy(
                    title = cleanTitle,
                    mealTag = mealTag?.name,
                    itemsJson = FavoriteMealEntity.encodeItems(items)
                )
            )
            existing.id
        } else {
            favoriteDao.insert(
                FavoriteMealEntity(
                    title = cleanTitle,
                    mealTag = mealTag?.name,
                    itemsJson = FavoriteMealEntity.encodeItems(items),
                    createdAt = now
                )
            )
        }
    }

    suspend fun deleteFavorite(favoriteId: Long) {
        favoriteDao.deleteById(favoriteId)
    }

    suspend fun logFavoriteToActiveDay(favoriteId: Long): Long? {
        val favorite = favoriteDao.getById(favoriteId) ?: return null
        val activeId = ensureActiveDaySession()
        val now = System.currentTimeMillis()
        val meal = MealEntity(
            daySessionId = activeId,
            title = favorite.title,
            mealTag = favorite.mealTag,
            loggedAt = now,
            userPrompt = "",
            aiSummary = "Logged from Favorites (offline)",
            photoPathsJson = "[]",
            chatHistoryJson = "[]"
        )
        val items = favorite.decodeItems().mapIndexed { idx, item ->
            MealItemEntity(
                mealId = 0L,
                name = item.name,
                quantityLabel = item.quantityLabel,
                calories = item.calories,
                proteinGrams = item.proteinGrams,
                carbsGrams = item.carbsGrams,
                fatGrams = item.fatGrams,
                sortOrder = idx
            )
        }
        val mealId = mealDao.insertMealWithItems(meal, items)
        favoriteDao.recordUse(favoriteId, now)
        return mealId
    }

    // --- Gemini AI ---

    suspend fun analyzeMealWithGemini(
        userMessage: String,
        photoFileNames: List<String>,
        priorChatHistory: List<ChatTurn>,
        currentItems: List<EditableMealItem>,
        includePhotos: Boolean
    ): Result<GeminiAnalysisResult> {
        val settings = prefs.getSettings()
        val encodedPhotos = if (includePhotos && photoFileNames.isNotEmpty()) {
            photoFileNames.mapNotNull { fileName ->
                runCatching { photoStorage.encodeForGeminiBase64(fileName) }.getOrNull()
            }
        } else {
            emptyList()
        }
        return geminiClient.analyzeMeal(
            apiKey = settings.apiKey,
            model = settings.geminiModel,
            userMessage = userMessage,
            imagesBase64 = encodedPhotos,
            priorChatHistory = priorChatHistory,
            currentItems = currentItems
        )
    }

    suspend fun fetchAvailableGeminiModels(apiKeyOverride: String? = null): Result<List<String>> {
        val key = apiKeyOverride?.trim()?.takeIf { it.isNotBlank() } ?: prefs.getSettings().apiKey
        return geminiClient.fetchAvailableModels(key)
    }

    suspend fun testGeminiConnection(apiKeyOverride: String?, modelOverride: String?): Result<String> {
        val settings = prefs.getSettings()
        val key = apiKeyOverride?.trim()?.takeIf { it.isNotBlank() } ?: settings.apiKey
        val model = modelOverride?.trim()?.takeIf { it.isNotBlank() } ?: settings.geminiModel
        return geminiClient.testConnection(key, model)
    }

    // --- Preferences ---

    suspend fun saveApiKey(apiKey: String) = prefs.saveApiKey(apiKey)
    suspend fun saveGeminiModel(model: String) = prefs.saveGeminiModel(model)
    suspend fun saveDefaultTargets(calories: Int, protein: Int, goalMode: GoalMode) =
        prefs.saveDefaultTargets(calories, protein, goalMode)
    suspend fun saveThemeMode(themeMode: ThemeMode) = prefs.saveThemeMode(themeMode)
    suspend fun savePhotoRetentionDays(days: Int) = prefs.savePhotoRetentionDays(days)

    // --- Photo Storage Management ---

    suspend fun getPhotoStorageBytes(): Long = photoStorage.getStorageBytes()

    suspend fun clearAllMealPhotos() {
        mealDao.clearAllPhotoPaths()
        photoStorage.clearAllPhotos()
    }

    suspend fun pruneOldPhotosIfEnabled() {
        val retentionDays = prefs.getSettings().photoRetentionDays
        if (retentionDays <= 0) return
        val cutoffMillis = System.currentTimeMillis() - (retentionDays.toLong() * 86_400_000L)
        val oldMeals = mealDao.getMealsOlderThan(cutoffMillis)
        oldMeals.forEach { meal ->
            val paths = meal.decodePhotoPaths()
            if (paths.isNotEmpty()) {
                photoStorage.deletePhotoFiles(paths)
                mealDao.clearPhotoPathsForMeal(meal.id)
            }
        }
    }

    // --- Backup & Export ---

    suspend fun exportJsonBackup(uri: Uri): Result<Unit> {
        val settings = prefs.getSettings()
        val sessions = daySessionDao.getAllSessionsWithMealsOnce()
        val favorites = favoriteDao.getAllOnce()
        val doc = backupManager.buildDocument(settings, sessions, favorites)
        return backupManager.exportJsonToUri(uri, doc)
    }

    suspend fun importJsonBackup(uri: Uri): Result<BackupDocument> {
        val docResult = backupManager.importJsonFromUri(uri)
        val doc = docResult.getOrElse { return Result.failure(it) }

        return runCatching {
            database.withTransaction {
                daySessionDao.deleteAll()
                favoriteDao.deleteAll()

                doc.daySessions.forEach { session ->
                    val sessionId = daySessionDao.insert(
                        DaySessionEntity(
                            startedAt = session.startedAt,
                            endedAt = session.endedAt,
                            calorieTarget = session.calorieTarget,
                            proteinTarget = session.proteinTarget,
                            goalMode = session.goalMode,
                            notes = session.notes
                        )
                    )
                    session.meals.forEach { meal ->
                        val mealEntity = MealEntity(
                            daySessionId = sessionId,
                            title = meal.title,
                            mealTag = meal.mealTag,
                            loggedAt = meal.loggedAt,
                            userPrompt = meal.userPrompt,
                            aiSummary = meal.aiSummary,
                            photoPathsJson = MealEntity.encodePhotoPaths(meal.photoPaths),
                            chatHistoryJson = MealEntity.encodeChatHistory(meal.chatHistory)
                        )
                        val itemEntities = meal.items.mapIndexed { idx, item ->
                            MealItemEntity(
                                mealId = 0L,
                                name = item.name,
                                quantityLabel = item.quantityLabel,
                                calories = item.calories,
                                proteinGrams = item.proteinGrams,
                                carbsGrams = item.carbsGrams,
                                fatGrams = item.fatGrams,
                                sortOrder = idx
                            )
                        }
                        mealDao.insertMealWithItems(mealEntity, itemEntities)
                    }
                }

                doc.favorites.forEach { fav ->
                    favoriteDao.insert(
                        FavoriteMealEntity(
                            title = fav.title,
                            mealTag = fav.mealTag,
                            itemsJson = FavoriteMealEntity.encodeItems(fav.items),
                            createdAt = fav.createdAt,
                            lastUsedAt = fav.lastUsedAt,
                            useCount = fav.useCount
                        )
                    )
                }
            }

            // Restore non-sensitive preferences (NEVER touch the stored API key).
            prefs.saveGeminiModel(doc.settings.geminiModel)
            prefs.saveDefaultTargets(
                calories = doc.settings.defaultCalorieTarget,
                protein = doc.settings.defaultProteinTarget,
                goalMode = GoalMode.fromStored(doc.settings.defaultGoalMode)
            )
            prefs.saveThemeMode(ThemeMode.fromStored(doc.settings.themeMode))
            prefs.savePhotoRetentionDays(doc.settings.photoRetentionDays)

            ensureActiveDaySession()
            doc
        }
    }

    suspend fun exportCsv(uri: Uri): Result<Unit> {
        val sessions = daySessionDao.getAllSessionsWithMealsOnce()
        return backupManager.exportCsvToUri(uri, sessions)
    }
}
