package com.macrotracker.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DaySessionEntity::class,
        MealEntity::class,
        MealItemEntity::class,
        FavoriteMealEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MacroTrackerDatabase : RoomDatabase() {
    abstract fun daySessionDao(): DaySessionDao
    abstract fun mealDao(): MealDao
    abstract fun favoriteMealDao(): FavoriteMealDao

    companion object {
        @Volatile
        private var INSTANCE: MacroTrackerDatabase? = null

        fun getInstance(context: Context): MacroTrackerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MacroTrackerDatabase::class.java,
                    "macro_tracker.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
