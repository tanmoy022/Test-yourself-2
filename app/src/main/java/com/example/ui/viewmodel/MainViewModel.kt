package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ExamDefaults
import com.example.data.model.ExamResultSummary
import com.example.data.repository.ExamRepository
import com.example.data.repository.QuestionRepository
import com.example.data.repository.SettingsRepository
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val totalQuestions: Int = 0,
    val totalExams: Int = 0,
    val latestExam: ExamResultSummary? = null,
    val averageAccuracy: Double = 0.0
)

class MainViewModel(
    questionRepository: QuestionRepository,
    examRepository: ExamRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val themeMode: StateFlow<AppThemeMode> = settingsRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.BLACK_WHITE)

    val examDefaults: StateFlow<ExamDefaults> = settingsRepository.examDefaults
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExamDefaults())

    val homeState: StateFlow<HomeUiState> = combine(
        questionRepository.questionCount,
        examRepository.allHistory
    ) { qCount, history ->
        val avg = if (history.isEmpty()) 0.0 else history.map { it.accuracyPercent }.average()
        HomeUiState(
            totalQuestions = qCount,
            totalExams = history.size,
            latestExam = history.firstOrNull(),
            averageAccuracy = avg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())
}
