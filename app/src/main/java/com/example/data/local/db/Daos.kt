package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface QuestionDao {
    @Query("SELECT * FROM questions ORDER BY createdAt DESC, id DESC")
    fun observeAllQuestions(): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions ORDER BY createdAt DESC, id DESC")
    suspend fun getAllQuestionsOnce(): List<QuestionEntity>

    @Query("SELECT COUNT(*) FROM questions")
    fun observeQuestionCount(): Flow<Int>

    @Query("SELECT DISTINCT topic FROM questions WHERE topic != '' ORDER BY topic ASC")
    fun observeTopics(): Flow<List<String>>

    @Query("SELECT normalizedHash FROM questions")
    suspend fun getAllHashes(): List<String>

    @Query("SELECT EXISTS(SELECT 1 FROM questions WHERE normalizedHash = :hash)")
    suspend fun existsByHash(hash: String): Boolean

    @Query("SELECT * FROM questions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): QuestionEntity?

    @Query("SELECT * FROM questions WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<QuestionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(question: QuestionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(questions: List<QuestionEntity>): List<Long>

    @Update
    suspend fun update(question: QuestionEntity)

    @Query("DELETE FROM questions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM questions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM questions")
    suspend fun clearAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(category: CategoryEntity): Long

    @Query("DELETE FROM categories")
    suspend fun clearAll()
}

@Dao
interface ExamHistoryDao {
    @Query("SELECT * FROM exam_history ORDER BY completedAt DESC, id DESC")
    fun observeAllHistory(): Flow<List<ExamHistoryEntity>>

    @Query("SELECT COUNT(*) FROM exam_history")
    fun observeHistoryCount(): Flow<Int>

    @Query("SELECT * FROM exam_history ORDER BY completedAt DESC, id DESC LIMIT 1")
    fun observeLatestExam(): Flow<ExamHistoryEntity?>

    @Query("SELECT * FROM exam_history WHERE id = :examId LIMIT 1")
    suspend fun getHistoryById(examId: Long): ExamHistoryEntity?

    @Query("SELECT * FROM exam_answers WHERE examId = :examId ORDER BY id ASC")
    suspend fun getAnswersForExam(examId: Long): List<ExamAnswerEntity>

    @Insert
    suspend fun insertHistory(history: ExamHistoryEntity): Long

    @Insert
    suspend fun insertAnswers(answers: List<ExamAnswerEntity>)

    @Query("DELETE FROM exam_history WHERE id = :examId")
    suspend fun deleteById(examId: Long)

    @Query("DELETE FROM exam_history")
    suspend fun clearAllHistory()
}

@Dao
interface ExamSettingsDao {
    @Query("SELECT * FROM exam_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<ExamSettingsEntity?>

    @Query("SELECT * FROM exam_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): ExamSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: ExamSettingsEntity)
}
