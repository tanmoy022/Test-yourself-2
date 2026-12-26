package com.example

import com.example.data.model.ActiveExamState
import com.example.data.model.AnswerOption
import com.example.data.model.Difficulty
import com.example.data.model.ExamConfig
import com.example.data.model.QuestionAnswerStatus
import com.example.data.model.SavedQuestion
import com.example.domain.ExamEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ExamEngineTest {

    private fun sampleQuestion(id: Long, correct: AnswerOption = AnswerOption.A): SavedQuestion =
        SavedQuestion(
            id = id,
            question = "Sample question $id?",
            optionA = "Opt A$id",
            optionB = "Opt B$id",
            optionC = "Opt C$id",
            optionD = "Opt D$id",
            correctAnswer = correct,
            explanation = "Explanation $id",
            difficulty = Difficulty.MEDIUM,
            topic = "General",
            sourceReference = "Page $id",
            sourceText = "Source $id",
            normalizedHash = "sample question $id",
            createdAt = id
        )

    @Test
    fun selectQuestions_neverReturnsDuplicatesAndRespectsCount() {
        val pool = (1L..10L).map { sampleQuestion(it) } + sampleQuestion(1L) // duplicate id
        val config = ExamConfig(
            title = "Quiz",
            questionCount = 5,
            durationMinutes = 10,
            marksPerCorrect = 1.0,
            negativeMarking = 0.25,
            unansweredGetsZero = true
        )

        val chosen = ExamEngine.selectQuestions(pool, config, Random(42))
        assertEquals(5, chosen.size)
        assertEquals(5, chosen.map { it.id }.distinct().size)
    }

    @Test
    fun selectQuestions_honorsSelectedOnlyPool() {
        val pool = (1L..6L).map { sampleQuestion(it) }
        val config = ExamConfig(
            title = "Targeted",
            questionCount = 10,
            durationMinutes = 5,
            marksPerCorrect = 1.0,
            negativeMarking = 0.0,
            unansweredGetsZero = true,
            selectedQuestionIds = setOf(2L, 4L),
            useSelectedOnly = true
        )

        val chosen = ExamEngine.selectQuestions(pool, config, Random(7))
        assertEquals(setOf(2L, 4L), chosen.map { it.id }.toSet())
    }

    @Test
    fun answerSelectionAndMarkForReview_lockedAfterSubmit() {
        val q1 = sampleQuestion(1L)
        val initial = ActiveExamState(
            title = "Exam",
            questions = listOf(q1),
            marksPerCorrect = 1.0,
            negativeMarking = 0.25,
            unansweredGetsZero = true,
            totalDurationSeconds = 60,
            remainingSeconds = 60,
            startedAtMillis = 0L,
            deadlineElapsedMillis = 60_000L
        )

        val answered = ExamEngine.selectAnswer(initial, 1L, AnswerOption.B)
        assertEquals(AnswerOption.B, answered.answers[1L])

        val marked = ExamEngine.toggleMarkForReview(answered, 1L)
        assertTrue(1L in marked.markedForReview)

        val locked = marked.copy(isSubmitted = true)
        val afterEdit = ExamEngine.selectAnswer(locked, 1L, AnswerOption.C)
        assertEquals(AnswerOption.B, afterEdit.answers[1L])
        val afterUnmark = ExamEngine.toggleMarkForReview(locked, 1L)
        assertTrue(1L in afterUnmark.markedForReview)
    }

    @Test
    fun timerAndAutoSubmitExpirationCheck() {
        val state = ActiveExamState(
            title = "Timed",
            questions = listOf(sampleQuestion(1L)),
            marksPerCorrect = 1.0,
            negativeMarking = 0.0,
            unansweredGetsZero = true,
            totalDurationSeconds = 120,
            remainingSeconds = 120,
            startedAtMillis = 1_000L,
            deadlineElapsedMillis = 121_000L
        )

        val midpoint = ExamEngine.updateRemainingTime(state, 61_000L)
        assertEquals(60L, midpoint.remainingSeconds)
        assertFalse(ExamEngine.isTimeExpired(midpoint, 61_000L))
        assertTrue(ExamEngine.isTimeExpired(midpoint, 121_000L))

        val autoResult = ExamEngine.evaluateExam(midpoint, completedAtMillis = 121_000L, autoSubmitted = true)
        assertTrue(autoResult.summary.autoSubmitted)
        assertEquals(120L, autoResult.summary.timeTakenSeconds)
    }

    @Test
    fun evaluateExam_calculatesNegativeMarkingAndUnansweredZeroRule() {
        val q1 = sampleQuestion(1L, AnswerOption.A) // correct
        val q2 = sampleQuestion(2L, AnswerOption.B) // wrong
        val q3 = sampleQuestion(3L, AnswerOption.C) // unanswered
        val q4 = sampleQuestion(4L, AnswerOption.D) // correct

        val baseState = ActiveExamState(
            title = "Neg Mark Test",
            questions = listOf(q1, q2, q3, q4),
            answers = mapOf(1L to AnswerOption.A, 2L to AnswerOption.A, 4L to AnswerOption.D),
            marksPerCorrect = 2.0,
            negativeMarking = 0.5,
            unansweredGetsZero = true,
            totalDurationSeconds = 300,
            remainingSeconds = 180,
            startedAtMillis = 10_000L,
            deadlineElapsedMillis = 310_000L
        )

        val zeroRuleResult = ExamEngine.evaluateExam(baseState, completedAtMillis = 130_000L)
        assertEquals(4, zeroRuleResult.summary.totalQuestions)
        assertEquals(2, zeroRuleResult.summary.correctCount)
        assertEquals(1, zeroRuleResult.summary.incorrectCount)
        assertEquals(1, zeroRuleResult.summary.unansweredCount)
        assertEquals(8.0, zeroRuleResult.summary.totalMarks, 0.001)
        assertEquals(3.5, zeroRuleResult.summary.obtainedMarks, 0.001) // 2+2 - 0.5 + 0
        assertEquals(50.0, zeroRuleResult.summary.accuracyPercent, 0.001)
        assertEquals(120L, zeroRuleResult.summary.timeTakenSeconds)
        assertEquals(QuestionAnswerStatus.UNANSWERED, zeroRuleResult.answers[2].status)

        val penalizeSkipped = ExamEngine.evaluateExam(
            baseState.copy(unansweredGetsZero = false),
            completedAtMillis = 130_000L
        )
        assertEquals(3.0, penalizeSkipped.summary.obtainedMarks, 0.001) // 2+2 - 0.5 - 0.5
    }

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:45", ExamEngine.formatDuration(45))
        assertEquals("02:05", ExamEngine.formatDuration(125))
        assertEquals("1:01:05", ExamEngine.formatDuration(3665))
    }
}
