package com.example.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ExamDefaults
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "test_yourself_prefs"
)

class UserPreferencesDataStore(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.userPreferencesDataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_QUESTION_COUNT = intPreferencesKey("default_question_count")
        val DEFAULT_DURATION_MINUTES = intPreferencesKey("default_duration_minutes")
        val DEFAULT_MARKS_PER_CORRECT = doublePreferencesKey("default_marks_per_correct")
        val DEFAULT_NEGATIVE_MARKING = doublePreferencesKey("default_negative_marking")
        val DEFAULT_UNANSWERED_ZERO = booleanPreferencesKey("default_unanswered_zero")
    }

    val themeModeFlow: Flow<AppThemeMode> = dataStore.data.map { prefs ->
        AppThemeMode.fromId(prefs[Keys.THEME_MODE])
    }

    val examDefaultsFlow: Flow<ExamDefaults> = dataStore.data.map { prefs ->
        ExamDefaults(
            questionCount = (prefs[Keys.DEFAULT_QUESTION_COUNT] ?: 10).coerceIn(1, 200),
            durationMinutes = (prefs[Keys.DEFAULT_DURATION_MINUTES] ?: 10).coerceIn(1, 300),
            marksPerCorrect = (prefs[Keys.DEFAULT_MARKS_PER_CORRECT] ?: 1.0).coerceAtLeast(0.25),
            negativeMarking = (prefs[Keys.DEFAULT_NEGATIVE_MARKING] ?: 0.25).coerceAtLeast(0.0),
            unansweredGetsZero = prefs[Keys.DEFAULT_UNANSWERED_ZERO] ?: true
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.id
        }
    }

    suspend fun setExamDefaults(defaults: ExamDefaults) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_QUESTION_COUNT] = defaults.questionCount.coerceIn(1, 200)
            prefs[Keys.DEFAULT_DURATION_MINUTES] = defaults.durationMinutes.coerceIn(1, 300)
            prefs[Keys.DEFAULT_MARKS_PER_CORRECT] = defaults.marksPerCorrect.coerceAtLeast(0.25)
            prefs[Keys.DEFAULT_NEGATIVE_MARKING] = defaults.negativeMarking.coerceAtLeast(0.0)
            prefs[Keys.DEFAULT_UNANSWERED_ZERO] = defaults.unansweredGetsZero
        }
    }
}
