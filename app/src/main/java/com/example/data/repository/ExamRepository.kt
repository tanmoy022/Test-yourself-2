package com.example.data.repository

import com.example.data.local.db.ExamAnswerEntity
import com.example.data.local.db.ExamHistoryDao
import com.example.data.local.db.ExamHistoryEntity
import com.example.data.model.AnswerOption
import com.example.data.model.Difficulty
import com.example.data.model.ExamAnswerDetail
import com.example.data.model.ExamResultDetail
import com.example.data.model.ExamResultSummary
import com.example.data.model.QuestionAnswerStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExamRepository(
    private val examHistoryDao: ExamHistoryDao
) {
    val allHistory: Flow<List<ExamResultSummary>> =
        examHistoryDao.observeAllHistory().map { list -> list.map { it.toSummary() } }

    val historyCount: Flow<Int> = examHistoryDao.observeHistoryCount()

    val latestExam: Flow<ExamResultSummary?> =
        examHistoryDao.observeLatestExam().map { it?.toSummary() }

    suspend fun saveExamResult(detail: ExamResultDetail): Long {
        val summary = detail.summary
        val examId = examHistoryDao.insertHistory(
            ExamHistoryEntity(
                title = summary.title,
                completedAt = summary.completedAt,
                totalQuestions = summary.totalQuestions,
                correctCount = summary.correctCount,
                incorrectCount = summary.incorrectCount,
                unansweredCount = summary.unansweredCount,
                totalMarks = summary.totalMarks,
                obtainedMarks = summary.obtainedMarks,
                accuracyPercent = summary.accuracyPercent,
                timeTakenSeconds = summary.timeTakenSeconds,
                marksPerCorrect = summary.marksPerCorrect,
                negativeMarking = summary.negativeMarking,
                unansweredGetsZero = summary.unansweredGetsZero,
                autoSubmitted = summary.autoSubmitted
            )
        )
        val answerEntities = detail.answers.map { ans ->
            ExamAnswerEntity(
                examId = examId,
                questionId = ans.questionId,
                questionText = ans.questionText,
                optionA = ans.optionA,
                optionB = ans.optionB,
                optionC = ans.optionC,
                optionD = ans.optionD,
                selectedOption = ans.selectedOption?.key,
                correctOption = ans.correctOption.key,
                explanation = ans.explanation,
                difficulty = ans.difficulty.key,
                topic = ans.topic,
                status = ans.status.name,
                marksAwarded = ans.marksAwarded
            )
        }
        examHistoryDao.insertAnswers(answerEntities)
        return examId
    }

    suspend fun getExamDetail(examId: Long): ExamResultDetail? {
        val history = examHistoryDao.getHistoryById(examId) ?: return null
        val answers = examHistoryDao.getAnswersForExam(examId).map { it.toDomain() }
        return ExamResultDetail(summary = history.toSummary(), answers = answers)
    }

    suspend fun deleteExam(examId: Long) = examHistoryDao.deleteById(examId)

    suspend fun clearAllHistory() = examHistoryDao.clearAllHistory()

    private fun ExamHistoryEntity.toSummary(): ExamResultSummary = ExamResultSummary(
        id = id,
        title = title,
        completedAt = completedAt,
        totalQuestions = totalQuestions,
        correctCount = correctCount,
        incorrectCount = incorrectCount,
        unansweredCount = unansweredCount,
        totalMarks = totalMarks,
        obtainedMarks = obtainedMarks,
        accuracyPercent = accuracyPercent,
        timeTakenSeconds = timeTakenSeconds,
        marksPerCorrect = marksPerCorrect,
        negativeMarking = negativeMarking,
        unansweredGetsZero = unansweredGetsZero,
        autoSubmitted = autoSubmitted
    )

    private fun ExamAnswerEntity.toDomain(): ExamAnswerDetail = ExamAnswerDetail(
        questionId = questionId,
        questionText = questionText,
        optionA = optionA,
        optionB = optionB,
        optionC = optionC,
        optionD = optionD,
        selectedOption = selectedOption?.let { AnswerOption.fromString(it) },
        correctOption = AnswerOption.fromString(correctOption) ?: AnswerOption.A,
        explanation = explanation,
        difficulty = Difficulty.fromString(difficulty),
        topic = topic,
        status = runCatching { QuestionAnswerStatus.valueOf(status) }
            .getOrDefault(QuestionAnswerStatus.UNANSWERED),
        marksAwarded = marksAwarded
    )
}
