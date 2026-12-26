package com.example.data.model

enum class Difficulty(val key: String, val label: String) {
    EASY("easy", "Easy"),
    MEDIUM("medium", "Medium"),
    HARD("hard", "Hard");

    companion object {
        fun fromString(raw: String?): Difficulty {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when {
                normalized.startsWith("easy") || normalized.startsWith("basic") -> EASY
                normalized.startsWith("hard") || normalized.startsWith("challeng") || normalized.startsWith("difficult") -> HARD
                else -> MEDIUM
            }
        }
    }
}

enum class AnswerOption(val key: String) {
    A("A"), B("B"), C("C"), D("D");

    companion object {
        fun fromString(raw: String?): AnswerOption? {
            val cleaned = raw?.trim()?.uppercase()?.removePrefix("OPTION ")?.trim() ?: return null
            if (cleaned.length == 1) {
                return entries.firstOrNull { it.key == cleaned }
            }
            val firstChar = cleaned.firstOrNull()?.toString() ?: return null
            if (cleaned.length >= 2 && (cleaned[1] == ')' || cleaned[1] == '.' || cleaned[1] == ':')) {
                return entries.firstOrNull { it.key == firstChar }
            }
            return null
        }
    }
}

data class McqDraft(
    val localId: String,
    val question: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctAnswer: AnswerOption,
    val explanation: String,
    val difficulty: Difficulty,
    val topic: String,
    val sourceReference: String,
    val sourceText: String,
    val isSelected: Boolean = true,
    val isDuplicateInLibrary: Boolean = false,
    val isRegenerating: Boolean = false,
    val regenerationError: String? = null
) {
    fun optionText(option: AnswerOption): String = when (option) {
        AnswerOption.A -> optionA
        AnswerOption.B -> optionB
        AnswerOption.C -> optionC
        AnswerOption.D -> optionD
    }

    fun isValid(): Boolean {
        if (question.isBlank() || explanation.isBlank()) return false
        val opts = listOf(optionA, optionB, optionC, optionD).map { it.trim() }
        if (opts.any { it.isBlank() }) return false
        if (opts.map { it.lowercase() }.distinct().size != 4) return false
        return true
    }
}

data class SavedQuestion(
    val id: Long,
    val question: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val correctAnswer: AnswerOption,
    val explanation: String,
    val difficulty: Difficulty,
    val topic: String,
    val sourceReference: String,
    val sourceText: String,
    val normalizedHash: String,
    val createdAt: Long
) {
    fun optionText(option: AnswerOption): String = when (option) {
        AnswerOption.A -> optionA
        AnswerOption.B -> optionB
        AnswerOption.C -> optionC
        AnswerOption.D -> optionD
    }
}

data class ExamDefaults(
    val questionCount: Int = 10,
    val durationMinutes: Int = 10,
    val marksPerCorrect: Double = 1.0,
    val negativeMarking: Double = 0.25,
    val unansweredGetsZero: Boolean = true
)

data class ExamConfig(
    val title: String,
    val questionCount: Int,
    val durationMinutes: Int,
    val marksPerCorrect: Double,
    val negativeMarking: Double,
    val unansweredGetsZero: Boolean,
    val selectedQuestionIds: Set<Long> = emptySet(),
    val useSelectedOnly: Boolean = false
)

enum class QuestionAnswerStatus {
    CORRECT, INCORRECT, UNANSWERED
}

data class ActiveExamState(
    val title: String,
    val questions: List<SavedQuestion>,
    val currentIndex: Int = 0,
    val answers: Map<Long, AnswerOption> = emptyMap(),
    val markedForReview: Set<Long> = emptySet(),
    val marksPerCorrect: Double,
    val negativeMarking: Double,
    val unansweredGetsZero: Boolean,
    val totalDurationSeconds: Long,
    val remainingSeconds: Long,
    val startedAtMillis: Long,
    val deadlineElapsedMillis: Long,
    val isSubmitted: Boolean = false,
    val autoSubmitted: Boolean = false
)

data class ExamAnswerDetail(
    val questionId: Long,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val optionD: String,
    val selectedOption: AnswerOption?,
    val correctOption: AnswerOption,
    val explanation: String,
    val difficulty: Difficulty,
    val topic: String,
    val status: QuestionAnswerStatus,
    val marksAwarded: Double
) {
    fun optionText(option: AnswerOption): String = when (option) {
        AnswerOption.A -> optionA
        AnswerOption.B -> optionB
        AnswerOption.C -> optionC
        AnswerOption.D -> optionD
    }
}

data class ExamResultSummary(
    val id: Long = 0,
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
    val autoSubmitted: Boolean = false
) {
    val resultGrade: String
        get() = when {
            accuracyPercent >= 85.0 -> "Excellent"
            accuracyPercent >= 70.0 -> "Strong"
            accuracyPercent >= 50.0 -> "Good Pass"
            accuracyPercent >= 35.0 -> "Needs Review"
            else -> "Keep Practicing"
        }
}

data class ExamResultDetail(
    val summary: ExamResultSummary,
    val answers: List<ExamAnswerDetail>
)

sealed interface AiConnectionState {
    data object Idle : AiConnectionState
    data object Checking : AiConnectionState
    data class Connected(val latencyMs: Long, val message: String) : AiConnectionState
    data class RateLimited(val message: String) : AiConnectionState
    data class Offline(val message: String) : AiConnectionState
    data class Error(val message: String) : AiConnectionState
}

data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isFullImage: Boolean
        get() = left <= 0.01f && top <= 0.01f && right >= 0.99f && bottom >= 0.99f
}

object AppRoutes {
    const val HOME = "home"
    const val SCANNER = "scanner"
    const val REVIEW = "review"
    const val QUESTIONS = "questions"
    const val EXAM_SETUP = "exam_setup"
    const val ACTIVE_EXAM = "active_exam"
    const val EXAM_RESULT = "exam_result"
    const val EXAM_HISTORY = "exam_history"
    const val SETTINGS = "settings"

    fun examResultRoute(examId: Long): String = "$EXAM_RESULT/$examId"
    const val EXAM_RESULT_PATTERN = "$EXAM_RESULT/{examId}"
    const val ARG_EXAM_ID = "examId"
}
