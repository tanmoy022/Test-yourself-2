package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.db.AppDatabase
import com.example.data.local.prefs.UserPreferencesDataStore
import com.example.data.model.ActiveExamState
import com.example.data.model.AnswerOption
import com.example.data.model.Difficulty
import com.example.data.model.ExamDefaults
import com.example.data.model.McqDraft
import com.example.data.repository.ExamRepository
import com.example.data.repository.QuestionRepository
import com.example.data.repository.SettingsRepository
import com.example.domain.ExamEngine
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalDatabaseAndPrefsRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var questionRepository: QuestionRepository
    private lateinit var examRepository: ExamRepository
    private lateinit var tempPrefsFile: File
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        questionRepository = QuestionRepository(database.questionDao(), database.categoryDao())
        examRepository = ExamRepository(database.examHistoryDao())

        tempPrefsFile = File.createTempFile("test_yourself_prefs_", ".preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { tempPrefsFile }
        )
        val prefs = UserPreferencesDataStore(dataStore)
        settingsRepository = SettingsRepository(prefs, database.examSettingsDao())
    }

    @After
    fun tearDown() {
        database.close()
        tempPrefsFile.delete()
    }

    private fun draft(question: String, topic: String = "GK"): McqDraft = McqDraft(
        localId = question,
        question = question,
        optionA = "Alpha",
        optionB = "Beta",
        optionC = "Gamma",
        optionD = "Delta",
        correctAnswer = AnswerOption.A,
        explanation = "Alpha is correct per source.",
        difficulty = Difficulty.MEDIUM,
        topic = topic,
        sourceReference = "Page 1",
        sourceText = "Alpha source text"
    )

    @Test
    fun saveQuestions_preventsDuplicatesAndWorksOffline() = runTest {
        val save1 = questionRepository.saveDrafts(
            listOf(
                draft("What is the SI unit of force?", "Physics"),
                draft("What is the SI unit of force?!", "Physics"), // duplicate normalized
                draft("What is the capital of Japan?", "Geography")
            )
        )
        assertEquals(2, save1.savedCount)
        assertEquals(1, save1.duplicateCount)
        assertEquals(0, save1.invalidCount)

        val offlineList = questionRepository.getAllQuestionsOnce()
        assertEquals(2, offlineList.size)

        // Delete one question
        questionRepository.deleteQuestion(offlineList.first().id)
        assertEquals(1, questionRepository.getAllQuestionsOnce().size)
    }

    @Test
    fun saveAndLoadExamHistoryWithAnswersAndDelete() = runTest {
        questionRepository.saveDrafts(
            listOf(
                draft("Question one for history?", "Science"),
                draft("Question two for history?", "Science")
            )
        )
        val savedQuestions = questionRepository.getAllQuestionsOnce()
        val state = ActiveExamState(
            title = "Science Mock",
            questions = savedQuestions,
            answers = mapOf(savedQuestions[0].id to AnswerOption.A),
            marksPerCorrect = 1.0,
            negativeMarking = 0.25,
            unansweredGetsZero = true,
            totalDurationSeconds = 300,
            remainingSeconds = 200,
            startedAtMillis = 1000L,
            deadlineElapsedMillis = 301_000L
        )
        val evaluated = ExamEngine.evaluateExam(state, completedAtMillis = 101_000L)
        val examId = examRepository.saveExamResult(evaluated)
        assertTrue(examId > 0)

        val loaded = examRepository.getExamDetail(examId)
        assertNotNull(loaded)
        assertEquals("Science Mock", loaded?.summary?.title)
        assertEquals(2, loaded?.answers?.size)
        assertEquals(1, loaded?.summary?.correctCount)
        assertEquals(1, loaded?.summary?.unansweredCount)

        examRepository.deleteExam(examId)
        assertNull(examRepository.getExamDetail(examId))
    }

    @Test
    fun themeAndExamDefaultsPersistOffline() = runTest {
        // Default theme must be Black + White
        assertEquals(AppThemeMode.BLACK_WHITE, settingsRepository.themeMode.first())

        settingsRepository.setThemeMode(AppThemeMode.BLACK_LAVENDER)
        assertEquals(AppThemeMode.BLACK_LAVENDER, settingsRepository.themeMode.first())

        settingsRepository.setThemeMode(AppThemeMode.DARK_BABY_PINK)
        assertEquals(AppThemeMode.DARK_BABY_PINK, settingsRepository.themeMode.first())

        val customDefaults = ExamDefaults(
            questionCount = 20,
            durationMinutes = 25,
            marksPerCorrect = 2.0,
            negativeMarking = 0.5,
            unansweredGetsZero = false
        )
        settingsRepository.saveExamDefaults(customDefaults)
        assertEquals(customDefaults, settingsRepository.examDefaults.first())

        // Also synced to Room exam_settings table
        val roomRow = database.examSettingsDao().getSettingsOnce()
        assertNotNull(roomRow)
        assertEquals(20, roomRow?.questionCount)
        assertEquals(25, roomRow?.durationMinutes)
        assertEquals(AppThemeMode.DARK_BABY_PINK.id, roomRow?.themeId)
    }
}
