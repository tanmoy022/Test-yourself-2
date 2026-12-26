package com.example.ui.viewmodel

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActiveExamState
import com.example.data.model.AnswerOption
import com.example.data.model.ExamConfig
import com.example.data.model.ExamDefaults
import com.example.data.repository.ExamRepository
import com.example.data.repository.QuestionRepository
import com.example.data.repository.SettingsRepository
import com.example.domain.ExamEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExamSetupDraft(
    val title: String = "Practice Exam",
    val questionCount: Int = 10,
    val durationMinutes: Int = 10,
    val marksPerCorrect: Double = 1.0,
    val negativeMarking: Double = 0.25,
    val unansweredGetsZero: Boolean = true,
    val preselectedIds: Set<Long> = emptySet(),
    val useSelectedOnly: Boolean = false,
    val errorMessage: String? = null
)

class ExamViewModel(
    private val questionRepository: QuestionRepository,
    private val examRepository: ExamRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val availableQuestionCount: StateFlow<Int> = questionRepository.questionCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _setupDraft = MutableStateFlow(ExamSetupDraft())
    val setupDraft: StateFlow<ExamSetupDraft> = _setupDraft.asStateFlow()

    private val _activeExam = MutableStateFlow<ActiveExamState?>(null)
    val activeExam: StateFlow<ActiveExamState?> = _activeExam.asStateFlow()

    private var timerJob: Job? = null
    private var lastSubmittedExamId: Long? = null

    fun prepareSetup(preselectedIds: Set<Long> = emptySet()) {
        viewModelScope.launch {
            val defaults: ExamDefaults = settingsRepository.examDefaults.first()
            val totalAvailable = questionRepository.getAllQuestionsOnce().size
            val useSelected = preselectedIds.isNotEmpty()
            val maxCount = if (useSelected) preselectedIds.size else totalAvailable.coerceAtLeast(1)
            val initialCount = if (useSelected) preselectedIds.size else defaults.questionCount.coerceIn(1, maxCount)
            _setupDraft.value = ExamSetupDraft(
                title = if (useSelected) "Selected Questions Exam" else "Practice Exam",
                questionCount = initialCount,
                durationMinutes = defaults.durationMinutes,
                marksPerCorrect = defaults.marksPerCorrect,
                negativeMarking = defaults.negativeMarking,
                unansweredGetsZero = defaults.unansweredGetsZero,
                preselectedIds = preselectedIds,
                useSelectedOnly = useSelected,
                errorMessage = null
            )
        }
    }

    fun updateSetupTitle(title: String) = _setupDraft.update { it.copy(title = title, errorMessage = null) }
    fun updateSetupQuestionCount(count: Int) = _setupDraft.update { it.copy(questionCount = count.coerceAtLeast(1), errorMessage = null) }
    fun updateSetupDuration(minutes: Int) = _setupDraft.update { it.copy(durationMinutes = minutes.coerceIn(1, 300), errorMessage = null) }
    fun updateSetupMarks(marks: Double) = _setupDraft.update { it.copy(marksPerCorrect = marks.coerceAtLeast(0.25), errorMessage = null) }
    fun updateSetupNegative(neg: Double) = _setupDraft.update { it.copy(negativeMarking = neg.coerceAtLeast(0.0), errorMessage = null) }
    fun updateSetupUnansweredZero(zero: Boolean) = _setupDraft.update { it.copy(unansweredGetsZero = zero) }
    fun updateUseSelectedOnly(useSelected: Boolean) = _setupDraft.update { draft ->
        val nextCount = if (useSelected && draft.preselectedIds.isNotEmpty()) {
            draft.preselectedIds.size
        } else {
            draft.questionCount
        }
        draft.copy(useSelectedOnly = useSelected, questionCount = nextCount, errorMessage = null)
    }

    fun startExam(
        onStarted: () -> Unit,
        onAutoSubmitted: (Long) -> Unit
    ) {
        val draft = _setupDraft.value
        viewModelScope.launch {
            val allQuestions = questionRepository.getAllQuestionsOnce()
            if (allQuestions.isEmpty()) {
                _setupDraft.update {
                    it.copy(errorMessage = "No saved questions available. Scan a page and save MCQs first.")
                }
                return@launch
            }
            val config = ExamConfig(
                title = draft.title.trim().ifBlank { "Practice Exam" },
                questionCount = draft.questionCount,
                durationMinutes = draft.durationMinutes,
                marksPerCorrect = draft.marksPerCorrect,
                negativeMarking = draft.negativeMarking,
                unansweredGetsZero = draft.unansweredGetsZero,
                selectedQuestionIds = draft.preselectedIds,
                useSelectedOnly = draft.useSelectedOnly
            )
            val chosen = ExamEngine.selectQuestions(allQuestions, config)
            if (chosen.isEmpty()) {
                _setupDraft.update { it.copy(errorMessage = "Could not select questions for this exam.") }
                return@launch
            }

            val totalSeconds = (config.durationMinutes * 60L).coerceAtLeast(60L)
            val nowElapsed = SystemClock.elapsedRealtime()
            val startedAtWall = System.currentTimeMillis()
            lastSubmittedExamId = null

            _activeExam.value = ActiveExamState(
                title = config.title,
                questions = chosen,
                currentIndex = 0,
                answers = emptyMap(),
                markedForReview = emptySet(),
                marksPerCorrect = config.marksPerCorrect,
                negativeMarking = config.negativeMarking,
                unansweredGetsZero = config.unansweredGetsZero,
                totalDurationSeconds = totalSeconds,
                remainingSeconds = totalSeconds,
                startedAtMillis = startedAtWall,
                deadlineElapsedMillis = nowElapsed + (totalSeconds * 1000L)
            )
            startTimer(onAutoSubmitted)
            onStarted()
        }
    }

    private fun startTimer(onAutoSubmitted: (Long) -> Unit) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(250L)
                val current = _activeExam.value ?: break
                if (current.isSubmitted) break
                val now = SystemClock.elapsedRealtime()
                if (ExamEngine.isTimeExpired(current, now)) {
                    submitExam(autoSubmitted = true, onSubmitted = onAutoSubmitted)
                    break
                } else {
                    val updated = ExamEngine.updateRemainingTime(current, now)
                    if (updated.remainingSeconds != current.remainingSeconds) {
                        _activeExam.value = updated
                    }
                }
            }
        }
    }

    fun selectAnswer(questionId: Long, option: AnswerOption) {
        _activeExam.update { state ->
            if (state == null || state.isSubmitted) return@update state
            val next = if (state.answers[questionId] == option) null else option
            ExamEngine.selectAnswer(state, questionId, next)
        }
    }

    fun toggleMarkForReview(questionId: Long) {
        _activeExam.update { state ->
            if (state == null || state.isSubmitted) return@update state
            ExamEngine.toggleMarkForReview(state, questionId)
        }
    }

    fun goToQuestion(index: Int) {
        _activeExam.update { state ->
            if (state == null) return@update null
            state.copy(currentIndex = index.coerceIn(0, (state.questions.size - 1).coerceAtLeast(0)))
        }
    }

    fun nextQuestion() {
        val state = _activeExam.value ?: return
        goToQuestion(state.currentIndex + 1)
    }

    fun previousQuestion() {
        val state = _activeExam.value ?: return
        goToQuestion(state.currentIndex - 1)
    }

    fun submitExam(
        autoSubmitted: Boolean = false,
        onSubmitted: (Long) -> Unit
    ) {
        val current = _activeExam.value ?: return
        if (current.isSubmitted) {
            lastSubmittedExamId?.let(onSubmitted)
            return
        }
        timerJob?.cancel()
        val lockedState = current.copy(
            isSubmitted = true,
            autoSubmitted = autoSubmitted,
            remainingSeconds = if (autoSubmitted) 0L else current.remainingSeconds
        )
        _activeExam.value = lockedState

        viewModelScope.launch {
            val resultDetail = ExamEngine.evaluateExam(
                state = lockedState,
                completedAtMillis = System.currentTimeMillis(),
                autoSubmitted = autoSubmitted
            )
            val examId = examRepository.saveExamResult(resultDetail)
            lastSubmittedExamId = examId
            onSubmitted(examId)
        }
    }

    fun abandonActiveExam() {
        timerJob?.cancel()
        _activeExam.value = null
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
