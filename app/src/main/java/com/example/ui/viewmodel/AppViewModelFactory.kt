package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.AppContainer

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(MainViewModel::class.java) ->
                MainViewModel(
                    container.questionRepository,
                    container.examRepository,
                    container.settingsRepository
                ) as T
            modelClass.isAssignableFrom(ScannerViewModel::class.java) ->
                ScannerViewModel(
                    container.ocrService,
                    container.aiClient,
                    container.questionRepository
                ) as T
            modelClass.isAssignableFrom(QuestionsViewModel::class.java) ->
                QuestionsViewModel(container.questionRepository) as T
            modelClass.isAssignableFrom(ExamViewModel::class.java) ->
                ExamViewModel(
                    container.questionRepository,
                    container.examRepository,
                    container.settingsRepository
                ) as T
            modelClass.isAssignableFrom(HistoryViewModel::class.java) ->
                HistoryViewModel(container.examRepository) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(
                    container.settingsRepository,
                    container.questionRepository,
                    container.examRepository,
                    container.aiClient
                ) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
