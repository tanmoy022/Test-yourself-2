package com.example

import android.content.Context
import com.example.data.local.db.AppDatabase
import com.example.data.local.prefs.UserPreferencesDataStore
import com.example.data.ocr.CompositeOcrService
import com.example.data.ocr.OcrService
import com.example.data.remote.AiQuestionClient
import com.example.data.remote.OpenRouterClient
import com.example.data.repository.ExamRepository
import com.example.data.repository.QuestionRepository
import com.example.data.repository.SettingsRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    val preferences: UserPreferencesDataStore by lazy { UserPreferencesDataStore(appContext) }

    val questionRepository: QuestionRepository by lazy {
        QuestionRepository(database.questionDao(), database.categoryDao())
    }
    val examRepository: ExamRepository by lazy {
        ExamRepository(database.examHistoryDao())
    }
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(preferences, database.examSettingsDao())
    }

    val ocrService: OcrService by lazy { CompositeOcrService(appContext) }
    val aiClient: AiQuestionClient by lazy { OpenRouterClient() }
}
