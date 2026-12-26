package com.example.data.repository

import com.example.data.local.db.CategoryDao
import com.example.data.local.db.CategoryEntity
import com.example.data.local.db.QuestionDao
import com.example.data.local.db.QuestionEntity
import com.example.data.model.AnswerOption
import com.example.data.model.Difficulty
import com.example.data.model.McqDraft
import com.example.data.model.SavedQuestion
import com.example.data.ocr.OcrTextProcessor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SaveQuestionsResult(
    val savedCount: Int,
    val duplicateCount: Int,
    val invalidCount: Int
)

class QuestionRepository(
    private val questionDao: QuestionDao,
    private val categoryDao: CategoryDao
) {
    val allQuestions: Flow<List<SavedQuestion>> =
        questionDao.observeAllQuestions().map { list -> list.map { it.toDomain() } }

    val questionCount: Flow<Int> = questionDao.observeQuestionCount()

    val topics: Flow<List<String>> = questionDao.observeTopics()

    suspend fun getAllQuestionsOnce(): List<SavedQuestion> =
        questionDao.getAllQuestionsOnce().map { it.toDomain() }

    suspend fun getAllNormalizedHashes(): Set<String> =
        questionDao.getAllHashes().toSet()

    suspend fun saveDrafts(drafts: List<McqDraft>): SaveQuestionsResult {
        var saved = 0
        var duplicates = 0
        var invalid = 0

        for (draft in drafts) {
            if (!draft.isValid()) {
                invalid++
                continue
            }
            val hash = OcrTextProcessor.normalizeForDuplicateCheck(draft.question)
            if (hash.isEmpty()) {
                invalid++
                continue
            }
            val entity = QuestionEntity(
                question = draft.question.trim(),
                optionA = draft.optionA.trim(),
                optionB = draft.optionB.trim(),
                optionC = draft.optionC.trim(),
                optionD = draft.optionD.trim(),
                correctAnswer = draft.correctAnswer.key,
                explanation = draft.explanation.trim(),
                difficulty = draft.difficulty.key,
                topic = draft.topic.trim().ifBlank { "General" },
                sourceReference = draft.sourceReference.trim().ifBlank { "Scanned page" },
                sourceText = draft.sourceText,
                normalizedHash = hash
            )
            val rowId = questionDao.insertIgnore(entity)
            if (rowId == -1L) {
                duplicates++
            } else {
                saved++
                categoryDao.insertIgnore(CategoryEntity(name = entity.topic))
            }
        }
        return SaveQuestionsResult(savedCount = saved, duplicateCount = duplicates, invalidCount = invalid)
    }

    suspend fun updateQuestion(question: SavedQuestion): Boolean {
        val opts = listOf(question.optionA, question.optionB, question.optionC, question.optionD)
            .map { it.trim() }
        if (question.question.isBlank() || question.explanation.isBlank()) return false
        if (opts.any { it.isBlank() } || opts.map { it.lowercase() }.distinct().size != 4) return false

        val hash = OcrTextProcessor.normalizeForDuplicateCheck(question.question)
        val existing = questionDao.getById(question.id) ?: return false
        if (hash != existing.normalizedHash && questionDao.existsByHash(hash)) {
            return false
        }

        val topic = question.topic.trim().ifBlank { "General" }
        questionDao.update(
            existing.copy(
                question = question.question.trim(),
                optionA = opts[0],
                optionB = opts[1],
                optionC = opts[2],
                optionD = opts[3],
                correctAnswer = question.correctAnswer.key,
                explanation = question.explanation.trim(),
                difficulty = question.difficulty.key,
                topic = topic,
                sourceReference = question.sourceReference.trim().ifBlank { "Scanned page" },
                normalizedHash = hash
            )
        )
        categoryDao.insertIgnore(CategoryEntity(name = topic))
        return true
    }

    suspend fun deleteQuestion(id: Long) = questionDao.deleteById(id)

    suspend fun deleteQuestions(ids: Set<Long>) {
        if (ids.isNotEmpty()) {
            questionDao.deleteByIds(ids.toList())
        }
    }

    suspend fun clearAllQuestions() {
        questionDao.clearAll()
        categoryDao.clearAll()
    }

    private fun QuestionEntity.toDomain(): SavedQuestion = SavedQuestion(
        id = id,
        question = question,
        optionA = optionA,
        optionB = optionB,
        optionC = optionC,
        optionD = optionD,
        correctAnswer = AnswerOption.fromString(correctAnswer) ?: AnswerOption.A,
        explanation = explanation,
        difficulty = Difficulty.fromString(difficulty),
        topic = topic,
        sourceReference = sourceReference,
        sourceText = sourceText,
        normalizedHash = normalizedHash,
        createdAt = createdAt
    )
}
