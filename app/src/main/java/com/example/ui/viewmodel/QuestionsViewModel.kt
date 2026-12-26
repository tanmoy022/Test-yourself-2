package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Difficulty
import com.example.data.model.SavedQuestion
import com.example.data.repository.QuestionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuestionsUiState(
    val allQuestions: List<SavedQuestion> = emptyList(),
    val filteredQuestions: List<SavedQuestion> = emptyList(),
    val topics: List<String> = emptyList(),
    val searchQuery: String = "",
    val selectedTopic: String? = null,
    val selectedDifficulty: Difficulty? = null,
    val selectedIds: Set<Long> = emptySet(),
    val feedbackMessage: String? = null
)

private data class QuestionFilterState(
    val query: String = "",
    val topic: String? = null,
    val difficulty: Difficulty? = null,
    val selectedIds: Set<Long> = emptySet(),
    val feedback: String? = null
)

class QuestionsViewModel(
    private val questionRepository: QuestionRepository
) : ViewModel() {

    private val filterState = MutableStateFlow(QuestionFilterState())

    val uiState: StateFlow<QuestionsUiState> = combine(
        questionRepository.allQuestions,
        questionRepository.topics,
        filterState
    ) { all, topics, filter ->
        val validIds = all.map { it.id }.toSet()
        val activeSelection = filter.selectedIds.intersect(validIds)
        val query = filter.query.trim().lowercase()
        val filtered = all.filter { q ->
            val matchesTopic = filter.topic == null || q.topic.equals(filter.topic, ignoreCase = true)
            val matchesDiff = filter.difficulty == null || q.difficulty == filter.difficulty
            val matchesQuery = query.isEmpty() ||
                q.question.lowercase().contains(query) ||
                q.optionA.lowercase().contains(query) ||
                q.optionB.lowercase().contains(query) ||
                q.optionC.lowercase().contains(query) ||
                q.optionD.lowercase().contains(query) ||
                q.topic.lowercase().contains(query) ||
                q.sourceReference.lowercase().contains(query)
            matchesTopic && matchesDiff && matchesQuery
        }
        QuestionsUiState(
            allQuestions = all,
            filteredQuestions = filtered,
            topics = topics,
            searchQuery = filter.query,
            selectedTopic = filter.topic,
            selectedDifficulty = filter.difficulty,
            selectedIds = activeSelection,
            feedbackMessage = filter.feedback
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), QuestionsUiState())

    fun updateSearchQuery(query: String) {
        filterState.update { it.copy(query = query) }
    }

    fun selectTopic(topic: String?) {
        filterState.update {
            it.copy(topic = if (it.topic == topic) null else topic)
        }
    }

    fun selectDifficulty(difficulty: Difficulty?) {
        filterState.update {
            it.copy(difficulty = if (it.difficulty == difficulty) null else difficulty)
        }
    }

    fun toggleSelect(id: Long) {
        filterState.update { state ->
            val updated = state.selectedIds.toMutableSet()
            if (!updated.add(id)) updated.remove(id)
            state.copy(selectedIds = updated)
        }
    }

    fun selectAllFiltered() {
        val ids = uiState.value.filteredQuestions.map { it.id }.toSet()
        filterState.update { it.copy(selectedIds = ids) }
    }

    fun clearSelection() {
        filterState.update { it.copy(selectedIds = emptySet()) }
    }

    fun clearFeedback() {
        filterState.update { it.copy(feedback = null) }
    }

    fun updateQuestion(question: SavedQuestion) {
        viewModelScope.launch {
            val ok = questionRepository.updateQuestion(question)
            filterState.update {
                it.copy(
                    feedback = if (ok) {
                        "Question updated."
                    } else {
                        "Could not update question (check all 4 distinct options, explanation, and duplicates)."
                    }
                )
            }
        }
    }

    fun deleteQuestion(id: Long) {
        viewModelScope.launch {
            questionRepository.deleteQuestion(id)
            filterState.update {
                it.copy(
                    selectedIds = it.selectedIds - id,
                    feedback = "Question deleted."
                )
            }
        }
    }

    fun deleteSelected() {
        val ids = uiState.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            questionRepository.deleteQuestions(ids)
            filterState.update {
                it.copy(
                    selectedIds = emptySet(),
                    feedback = "Deleted ${ids.size} question(s)."
                )
            }
        }
    }
}
