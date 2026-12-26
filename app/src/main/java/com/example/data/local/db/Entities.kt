package com.example.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "questions",
    indices = [
        Index(value = ["normalizedHash"], unique = true),
        Index(value = ["topic"]),
        Index(value = ["difficulty"])
    ]
)
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctAnswer: String,
    val explanation: String,
    val difficulty: String,
    val topic: String,
    val sourceReference: String,
    val sourceText: String,
    val normalizedHash: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "exam_history")
data class ExamHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val completedAt: Long,
    val totalQuestions: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unansweredCount: Int,
    val totalMarks: Double,
    val obtainedMarks: Double,
    val accuracyPercent: Double,
    val timeTakenSeconds: Long,
    val marksPerCorrect: Double,
    val negativeMarking: Double,
    val unansweredGetsZero: Boolean,
    val autoSubmitted: Boolean
)

@Entity(
    tableName = "exam_answers",
    foreignKeys = [
        ForeignKey(
            entity = ExamHistoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["examId"])]
)
data class ExamAnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val examId: Long,
    val questionId: Long,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val selectedOption: String?,
    val correctOption: String,
    val explanation: String,
    val difficulty: String,
    val topic: String,
    val status: String,
    val marksAwarded: Double
)

@Entity(tableName = "exam_settings")
data class ExamSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val questionCount: Int = 10,
    val durationMinutes: Int = 10,
    val marksPerCorrect: Double = 1.0,
    val negativeMarking: Double = 0.25,
    val unansweredGetsZero: Boolean = true,
    val themeId: String = "black_white"
)
