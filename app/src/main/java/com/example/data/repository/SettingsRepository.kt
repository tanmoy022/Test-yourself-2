package com.example.data.repository

import com.example.data.local.db.ExamSettingsDao
import com.example.data.local.db.ExamSettingsEntity
import com.example.data.local.prefs.UserPreferencesDataStore
import com.example.data.model.ExamDefaults
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class SettingsRepository(
    private val preferences: UserPreferencesDataStore,
    private val examSettingsDao: ExamSettingsDao
) {
    val themeMode: Flow<AppThemeMode> = preferences.themeModeFlow
    val examDefaults: Flow<ExamDefaults> = preferences.examDefaultsFlow

    suspend fun setThemeMode(mode: AppThemeMode) {
        preferences.setThemeMode(mode)
        val current = examSettingsDao.getSettingsOnce() ?: ExamSettingsEntity()
        examSettingsDao.upsert(current.copy(themeId = mode.id))
    }

    suspend fun saveExamDefaults(defaults: ExamDefaults) {
        val safe = defaults.copy(
            questionCount = defaults.questionCount.coerceIn(1, 200),
            durationMinutes = defaults.durationMinutes.coerceIn(1, 300),
            marksPerCorrect = defaults.marksPerCorrect.coerceAtLeast(0.25),
            negativeMarking = defaults.negativeMarking.coerceAtLeast(0.0)
        )
        preferences.setExamDefaults(safe)
        val currentTheme = preferences.themeModeFlow.first()
        examSettingsDao.upsert(
            ExamSettingsEntity(
                id = 1,
                questionCount = safe.questionCount,
                durationMinutes = safe.durationMinutes,
                marksPerCorrect = safe.marksPerCorrect,
                negativeMarking = safe.negativeMarking,
                unansweredGetsZero = safe.unansweredGetsZero,
                themeId = currentTheme.id
            )
        )
    }
}
