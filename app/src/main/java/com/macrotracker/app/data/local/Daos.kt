package com.macrotracker.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DaySessionDao {
    @Transaction
    @Query("SELECT * FROM day_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActiveSessionWithMeals(): Flow<DaySessionWithMeals?>

    @Query("SELECT * FROM day_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSession(): DaySessionEntity?

    @Transaction
    @Query("SELECT * FROM day_sessions ORDER BY startedAt DESC")
    fun observeAllSessionsWithMeals(): Flow<List<DaySessionWithMeals>>

    @Transaction
    @Query("SELECT * FROM day_sessions ORDER BY startedAt DESC")
    suspend fun getAllSessionsWithMealsOnce(): List<DaySessionWithMeals>

    @Transaction
    @Query("SELECT * FROM day_sessions WHERE id = :sessionId LIMIT 1")
    fun observeSessionWithMeals(sessionId: Long): Flow<DaySessionWithMeals?>

    @Transaction
    @Query("SELECT * FROM day_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionWithMealsOnce(sessionId: Long): DaySessionWithMeals?

    @Query("SELECT * FROM day_sessions WHERE endedAt IS NOT NULL ORDER BY endedAt DESC LIMIT 1")
    suspend fun getLastClosedSession(): DaySessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: DaySessionEntity): Long

    @Update
    suspend fun update(session: DaySessionEntity)

    @Query("DELETE FROM day_sessions WHERE id = :sessionId")
    suspend fun deleteById(sessionId: Long)

    @Query("DELETE FROM day_sessions")
    suspend fun deleteAll()
}

@Dao
interface MealDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeal(meal: MealEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<MealItemEntity>)

    @Update
    suspend fun updateMeal(meal: MealEntity)

    @Update
    suspend fun updateItem(item: MealItemEntity)

    @Query("DELETE FROM meal_items WHERE mealId = :mealId")
    suspend fun deleteItemsForMeal(mealId: Long)

    @Query("DELETE FROM meals WHERE id = :mealId")
    suspend fun deleteMealById(mealId: Long)

    @Query("DELETE FROM meal_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Transaction
    @Query("SELECT * FROM meals WHERE id = :mealId LIMIT 1")
    suspend fun getMealWithItems(mealId: Long): MealWithItems?

    @Query("SELECT * FROM meals WHERE loggedAt < :cutoffMillis AND photoPathsJson != '[]'")
    suspend fun getMealsOlderThan(cutoffMillis: Long): List<MealEntity>

    @Query("UPDATE meals SET photoPathsJson = '[]' WHERE id = :mealId")
    suspend fun clearPhotoPathsForMeal(mealId: Long)

    @Query("UPDATE meals SET photoPathsJson = '[]'")
    suspend fun clearAllPhotoPaths()

    @Transaction
    suspend fun insertMealWithItems(meal: MealEntity, items: List<MealItemEntity>): Long {
        val mealId = insertMeal(meal)
        if (items.isNotEmpty()) {
            insertItems(items.mapIndexed { idx, item ->
                item.copy(id = 0L, mealId = mealId, sortOrder = idx)
            })
        }
        return mealId
    }

    @Transaction
    suspend fun replaceMealWithItems(meal: MealEntity, items: List<MealItemEntity>) {
        updateMeal(meal)
        deleteItemsForMeal(meal.id)
        if (items.isNotEmpty()) {
            insertItems(items.mapIndexed { idx, item ->
                item.copy(id = 0L, mealId = meal.id, sortOrder = idx)
            })
        }
    }
}

@Dao
interface FavoriteMealDao {
    @Query("SELECT * FROM favorite_meals ORDER BY COALESCE(lastUsedAt, createdAt) DESC, useCount DESC")
    fun observeAll(): Flow<List<FavoriteMealEntity>>

    @Query("SELECT * FROM favorite_meals ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<FavoriteMealEntity>

    @Query("SELECT * FROM favorite_meals WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FavoriteMealEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteMealEntity): Long

    @Update
    suspend fun update(favorite: FavoriteMealEntity)

    @Query("DELETE FROM favorite_meals WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM favorite_meals")
    suspend fun deleteAll()

    @Query("UPDATE favorite_meals SET useCount = useCount + 1, lastUsedAt = :usedAt WHERE id = :id")
    suspend fun recordUse(id: Long, usedAt: Long)
}
