package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ExamResultDetail
import com.example.data.model.ExamResultSummary
import com.example.data.repository.ExamRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val history: List<ExamResultSummary> = emptyList(),
    val averageAccuracy: Double = 0.0,
    val bestAccuracy: Double = 0.0,
    val compareIds: List<Long> = emptyList(),
    val showCompareDialog: Boolean = false
)

class HistoryViewModel(
    private val examRepository: ExamRepository
) : ViewModel() {

    private val compareSelection = MutableStateFlow<Pair<List<Long>, Boolean>>(emptyList<Long>() to false)

    val uiState: StateFlow<HistoryUiState> = combine(
        examRepository.allHistory,
        compareSelection
    ) { list, (selectedIds, showDialog) ->
        val valid = list.map { it.id }.toSet()
        val kept = selectedIds.filter { it in valid }
        HistoryUiState(
            history = list,
            averageAccuracy = if (list.isEmpty()) 0.0 else list.map { it.accuracyPercent }.average(),
            bestAccuracy = list.maxOfOrNull { it.accuracyPercent } ?: 0.0,
            compareIds = kept,
            showCompareDialog = showDialog && kept.size == 2
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HistoryUiState())

    private val _selectedResult = MutableStateFlow<ExamResultDetail?>(null)
    val selectedResult: StateFlow<ExamResultDetail?> = _selectedResult.asStateFlow()

    private val _isLoadingDetail = MutableStateFlow(false)
    val isLoadingDetail: StateFlow<Boolean> = _isLoadingDetail.asStateFlow()

    fun loadExamDetail(examId: Long) {
        viewModelScope.launch {
            _isLoadingDetail.value = true
            _selectedResult.value = examRepository.getExamDetail(examId)
            _isLoadingDetail.value = false
        }
    }

    fun toggleCompare(examId: Long) {
        compareSelection.update { (ids, show) ->
            val updated = ids.toMutableList()
            if (examId in updated) {
                updated.remove(examId)
            } else {
                if (updated.size >= 2) updated.removeAt(0)
                updated.add(examId)
            }
            updated to (show && updated.size == 2)
        }
    }

    fun openCompareDialog() {
        compareSelection.update { (ids, _) ->
            ids to (ids.size == 2)
        }
    }

    fun dismissCompareDialog() {
        compareSelection.update { (ids, _) -> ids to false }
    }

    fun clearCompareSelection() {
        compareSelection.value = emptyList<Long>() to false
    }

    fun deleteExam(examId: Long) {
        viewModelScope.launch {
            examRepository.deleteExam(examId)
        }
    }
}
