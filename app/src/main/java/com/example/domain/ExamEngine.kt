package com.example.domain

import com.example.data.model.ActiveExamState
import com.example.data.model.AnswerOption
import com.example.data.model.ExamAnswerDetail
import com.example.data.model.ExamConfig
import com.example.data.model.ExamResultDetail
import com.example.data.model.ExamResultSummary
import com.example.data.model.QuestionAnswerStatus
import com.example.data.model.SavedQuestion
import kotlin.math.roundToLong
import kotlin.random.Random

object ExamEngine {

    /**
     * Selects unique questions without duplicates.
     * Uses exact selected IDs if requested, otherwise picks randomly up to requested count.
     */
    fun selectQuestions(
        allQuestions: List<SavedQuestion>,
        config: ExamConfig,
        random: Random = Random.Default
    ): List<SavedQuestion> {
        val uniquePool = allQuestions.distinctBy { it.id }
        if (uniquePool.isEmpty()) return emptyList()

        val candidatePool = if (config.useSelectedOnly && config.selectedQuestionIds.isNotEmpty()) {
            uniquePool.filter { it.id in config.selectedQuestionIds }
        } else {
            uniquePool
        }
        if (candidatePool.isEmpty()) return emptyList()

        val targetCount = config.questionCount.coerceIn(1, candidatePool.size)
        return candidatePool.shuffled(random).take(targetCount)
    }

    fun selectAnswer(
        state: ActiveExamState,
        questionId: Long,
        option: AnswerOption?
    ): ActiveExamState {
        if (state.isSubmitted) return state
        val updated = state.answers.toMutableMap()
        if (option == null) {
            updated.remove(questionId)
        } else {
            updated[questionId] = option
        }
        return state.copy(answers = updated)
    }

    fun toggleMarkForReview(state: ActiveExamState, questionId: Long): ActiveExamState {
        if (state.isSubmitted) return state
        val updated = state.markedForReview.toMutableSet()
        if (!updated.add(questionId)) {
            updated.remove(questionId)
        }
        return state.copy(markedForReview = updated)
    }

    fun updateRemainingTime(state: ActiveExamState, nowElapsedMillis: Long): ActiveExamState {
        if (state.isSubmitted) return state
        val remainingMs = (state.deadlineElapsedMillis - nowElapsedMillis).coerceAtLeast(0L)
        val remainingSeconds = ((remainingMs + 999L) / 1000L).coerceAtMost(state.totalDurationSeconds)
        return state.copy(remainingSeconds = remainingSeconds)
    }

    fun isTimeExpired(state: ActiveExamState, nowElapsedMillis: Long): Boolean {
        return !state.isSubmitted && nowElapsedMillis >= state.deadlineElapsedMillis
    }

    fun evaluateExam(
        state: ActiveExamState,
        completedAtMillis: Long = System.currentTimeMillis(),
        autoSubmitted: Boolean = false
    ): ExamResultDetail {
        val elapsedSeconds = ((completedAtMillis - state.startedAtMillis) / 1000L)
            .coerceIn(0L, state.totalDurationSeconds)
        val timeTakenSeconds = if (autoSubmitted) state.totalDurationSeconds else elapsedSeconds

        var correct = 0
        var incorrect = 0
        var unanswered = 0
        var obtained = 0.0

        val answerDetails = state.questions.map { q ->
            val selected = state.answers[q.id]
            val status: QuestionAnswerStatus
            val marks: Double
            when {
                selected == null -> {
                    unanswered++
                    status = QuestionAnswerStatus.UNANSWERED
                    marks = if (state.unansweredGetsZero) 0.0 else -state.negativeMarking
                }
                selected == q.correctAnswer -> {
                    correct++
                    status = QuestionAnswerStatus.CORRECT
                    marks = state.marksPerCorrect
                }
                else -> {
                    incorrect++
                    status = QuestionAnswerStatus.INCORRECT
                    marks = -state.negativeMarking
                }
            }
            obtained += marks
            ExamAnswerDetail(
                questionId = q.id,
                questionText = q.question,
                optionA = q.optionA,
                optionB = q.optionB,
                optionC = q.optionC,
                optionD = q.optionD,
                selectedOption = selected,
                correctOption = q.correctAnswer,
                explanation = q.explanation,
                difficulty = q.difficulty,
                topic = q.topic,
                status = status,
                marksAwarded = roundTwoDecimals(marks)
            )
        }

        val totalQuestions = state.questions.size
        val totalMarks = roundTwoDecimals(totalQuestions * state.marksPerCorrect)
        val accuracy = if (totalQuestions == 0) {
            0.0
        } else {
            roundTwoDecimals((correct.toDouble() / totalQuestions.toDouble()) * 100.0)
        }

        val summary = ExamResultSummary(
            title = state.title.ifBlank { "Practice Exam" },
            completedAt = completedAtMillis,
            totalQuestions = totalQuestions,
            correctCount = correct,
            incorrectCount = incorrect,
            unansweredCount = unanswered,
            totalMarks = totalMarks,
            obtainedMarks = roundTwoDecimals(obtained),
            accuracyPercent = accuracy,
            timeTakenSeconds = timeTakenSeconds,
            marksPerCorrect = state.marksPerCorrect,
            negativeMarking = state.negativeMarking,
            unansweredGetsZero = state.unansweredGetsZero,
            autoSubmitted = autoSubmitted
        )

        return ExamResultDetail(summary = summary, answers = answerDetails)
    }

    fun roundTwoDecimals(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, secs)
        } else {
            "%02d:%02d".format(minutes, secs)
        }
    }

    fun formatScore(value: Double): String {
        val rounded = roundTwoDecimals(value)
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            "%.2f".format(rounded).trimEnd('0').trimEnd('.')
        }
    }
}
