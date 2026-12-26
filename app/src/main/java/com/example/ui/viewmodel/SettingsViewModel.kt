package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiConnectionState
import com.example.data.model.ExamDefaults
import com.example.data.remote.AiQuestionClient
import com.example.data.repository.ExamRepository
import com.example.data.repository.QuestionRepository
import com.example.data.repository.SettingsRepository
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val questionRepository: QuestionRepository,
    private val examRepository: ExamRepository,
    private val aiClient: AiQuestionClient
) : ViewModel() {

    val endpointHost: String = aiClient.endpointHost

    val themeMode: StateFlow<AppThemeMode> = settingsRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.BLACK_WHITE)

    val examDefaults: StateFlow<ExamDefaults> = settingsRepository.examDefaults
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExamDefaults())

    val questionCount: StateFlow<Int> = questionRepository.questionCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val historyCount: StateFlow<Int> = examRepository.historyCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _connectionState = MutableStateFlow<AiConnectionState>(AiConnectionState.Idle)
    val connectionState: StateFlow<AiConnectionState> = _connectionState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun updateExamDefaults(defaults: ExamDefaults) {
        viewModelScope.launch {
            settingsRepository.saveExamDefaults(defaults)
            _feedbackMessage.value = "Default exam settings saved."
        }
    }

    fun checkAiConnection() {
        viewModelScope.launch {
            _connectionState.value = AiConnectionState.Checking
            _connectionState.value = aiClient.checkConnection()
        }
    }

    fun clearExamHistory() {
        viewModelScope.launch {
            examRepository.clearAllHistory()
            _feedbackMessage.value = "Exam history cleared."
        }
    }

    fun clearSavedQuestions() {
        viewModelScope.launch {
            questionRepository.clearAllQuestions()
            _feedbackMessage.value = "All saved questions cleared."
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
