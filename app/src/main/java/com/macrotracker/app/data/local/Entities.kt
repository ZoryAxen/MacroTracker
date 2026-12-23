package com.macrotracker.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.macrotracker.app.domain.ChatTurn
import com.macrotracker.app.domain.DaySummary
import com.macrotracker.app.domain.EditableMealItem
import com.macrotracker.app.domain.GoalMode
import com.macrotracker.app.domain.MacroTotals
import com.macrotracker.app.domain.MealTag
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val LocalDbJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
}

@Entity(tableName = "day_sessions")
data class DaySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAt: Long,
    val endedAt: Long? = null,
    val calorieTarget: Int,
    val proteinTarget: Int,
    val goalMode: String = GoalMode.CUT.name,
    val notes: String = ""
)

@Entity(
    tableName = "meals",
    foreignKeys = [
        ForeignKey(
            entity = DaySessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["daySessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["daySessionId"])]
)
data class MealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val daySessionId: Long,
    val title: String,
    val mealTag: String? = null,
    val loggedAt: Long,
    val userPrompt: String = "",
    val aiSummary: String = "",
    val photoPathsJson: String = "[]",
    val chatHistoryJson: String = "[]"
) {
    fun decodePhotoPaths(): List<String> = runCatching {
        LocalDbJson.decodeFromString<List<String>>(photoPathsJson)
    }.getOrDefault(emptyList())

    fun decodeChatHistory(): List<ChatTurn> = runCatching {
        LocalDbJson.decodeFromString<List<ChatTurn>>(chatHistoryJson)
    }.getOrDefault(emptyList())

    companion object {
        fun encodePhotoPaths(paths: List<String>): String =
            LocalDbJson.encodeToString(paths)

        fun encodeChatHistory(history: List<ChatTurn>): String =
            LocalDbJson.encodeToString(history)
    }
}

@Entity(
    tableName = "meal_items",
    foreignKeys = [
        ForeignKey(
            entity = MealEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["mealId"])]
)
data class MealItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mealId: Long,
    val name: String,
    val quantityLabel: String = "1 serving",
    val calories: Double = 0.0,
    val proteinGrams: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0,
    val sortOrder: Int = 0
)

@Entity(tableName = "favorite_meals")
data class FavoriteMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val mealTag: String? = null,
    val itemsJson: String = "[]",
    val createdAt: Long,
    val lastUsedAt: Long? = null,
    val useCount: Int = 0
) {
    fun decodeItems(): List<EditableMealItem> = runCatching {
        LocalDbJson.decodeFromString<List<EditableMealItem>>(itemsJson)
    }.getOrDefault(emptyList())

    val totals: MacroTotals
        get() = decodeItems().fold(MacroTotals()) { acc, item ->
            acc + MacroTotals(
                calories = item.calories,
                proteinGrams = item.proteinGrams,
                carbsGrams = item.carbsGrams,
                fatGrams = item.fatGrams
            )
        }

    companion object {
        fun encodeItems(items: List<EditableMealItem>): String =
            LocalDbJson.encodeToString(items)
    }
}

data class MealWithItems(
    @Embedded val meal: MealEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "mealId"
    )
    val items: List<MealItemEntity>
) {
    val sortedItems: List<MealItemEntity>
        get() = items.sortedBy { it.sortOrder }

    val totals: MacroTotals
        get() = items.fold(MacroTotals()) { acc, item ->
            acc + MacroTotals(
                calories = item.calories,
                proteinGrams = item.proteinGrams,
                carbsGrams = item.carbsGrams,
                fatGrams = item.fatGrams
            )
        }

    val tag: MealTag?
        get() = MealTag.fromStored(meal.mealTag)
}

data class DaySessionWithMeals(
    @Embedded val session: DaySessionEntity,
    @Relation(
        entity = MealEntity::class,
        parentColumn = "id",
        entityColumn = "daySessionId"
    )
    val meals: List<MealWithItems>
) {
    val sortedMeals: List<MealWithItems>
        get() = meals.sortedBy { it.meal.loggedAt }

    val totals: MacroTotals
        get() = meals.fold(MacroTotals()) { acc, m -> acc + m.totals }

    val totalCalories: Double get() = totals.calories
    val totalProtein: Double get() = totals.proteinGrams
    val totalCarbs: Double get() = totals.carbsGrams
    val totalFat: Double get() = totals.fatGrams

    fun toSummary(): DaySummary = DaySummary(
        id = session.id,
        startedAt = session.startedAt,
        endedAt = session.endedAt,
        calorieTarget = session.calorieTarget,
        proteinTarget = session.proteinTarget,
        goalMode = GoalMode.fromStored(session.goalMode),
        mealCount = meals.size,
        totals = totals
    )
}
