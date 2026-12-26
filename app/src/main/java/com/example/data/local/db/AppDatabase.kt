package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        QuestionEntity::class,
        CategoryEntity::class,
        ExamHistoryEntity::class,
        ExamAnswerEntity::class,
        ExamSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun questionDao(): QuestionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun examHistoryDao(): ExamHistoryDao
    abstract fun examSettingsDao(): ExamSettingsDao

    companion object {
        private const val DB_NAME = "test_yourself.db"

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            ).build()
    }
}
