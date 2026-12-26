package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AiConnectionState
import com.example.data.model.ExamDefaults
import com.example.domain.ExamEngine
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.TestYourselfLogo
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    themeMode: AppThemeMode,
    examDefaults: ExamDefaults,
    questionCount: Int,
    historyCount: Int,
    connectionState: AiConnectionState,
    feedbackMessage: String?,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showClearQuestionsDialog by remember { mutableStateOf(false) }

    var draftCount by remember(examDefaults) { mutableIntStateOf(examDefaults.questionCount) }
    var draftDuration by remember(examDefaults) { mutableIntStateOf(examDefaults.durationMinutes) }
    var draftMarks by remember(examDefaults) { mutableDoubleStateOf(examDefaults.marksPerCorrect) }
    var draftNegative by remember(examDefaults) { mutableDoubleStateOf(examDefaults.negativeMarking) }
    var draftUnansweredZero by remember(examDefaults) { mutableStateOf(examDefaults.unansweredGetsZero) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Customize themes, default exam rules, and local data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            AnimatedVisibility(visible = feedbackMessage != null) {
                feedbackMessage?.let { msg ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = statusColors.successContainer,
                        border = BorderStroke(1.dp, statusColors.success.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.success,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearFeedback() }) {
                                Text("OK", color = statusColors.success)
                            }
                        }
                    }
                }
            }
        }

        // Theme Selector (3 dark themes)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    AppThemeMode.entries.forEach { mode ->
                        val selected = mode == themeMode
                        Surface(
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("theme_option_${mode.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Theme swatch preview
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(mode.previewBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(mode.previewAccent)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected theme",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Default Exam Settings
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Default Exam Settings", style = MaterialTheme.typography.titleMedium)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Default Questions", style = MaterialTheme.typography.bodyMedium)
                        Text("$draftCount", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = draftCount.toFloat(),
                        onValueChange = { draftCount = it.toInt() },
                        valueRange = 1f..50f
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Default Duration", style = MaterialTheme.typography.bodyMedium)
                        Text("$draftDuration min", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = draftDuration.toFloat(),
                        onValueChange = { draftDuration = it.toInt() },
                        valueRange = 1f..120f
                    )

                    Text("Default Marks per Correct", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1.0, 2.0, 4.0).forEach { m ->
                            FilterChip(
                                selected = draftMarks == m,
                                onClick = { draftMarks = m },
                                label = { Text("+${ExamEngine.formatScore(m)}") }
                            )
                        }
                    }

                    Text("Default Negative Marking", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.0, 0.25, 0.5, 1.0).forEach { n ->
                            FilterChip(
                                selected = draftNegative == n,
                                onClick = { draftNegative = n },
                                label = { Text(if (n == 0.0) "None" else "-${ExamEngine.formatScore(n)}") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Unanswered = 0 marks", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = draftUnansweredZero,
                            onCheckedChange = { draftUnansweredZero = it }
                        )
                    }

                    Button(
                        onClick = {
                            viewModel.updateExamDefaults(
                                ExamDefaults(
                                    questionCount = draftCount,
                                    durationMinutes = draftDuration,
                                    marksPerCorrect = draftMarks,
                                    negativeMarking = draftNegative,
                                    unansweredGetsZero = draftUnansweredZero
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_save_defaults_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text("Save Exam Defaults")
                    }
                }
            }
        }

        // AI Connection Status
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("AI Connection Status", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Provider: OpenRouter via Cloudflare Worker\nEndpoint: ${viewModel.endpointHost}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val (statusText, statusColor, statusIcon) = when (connectionState) {
                        AiConnectionState.Idle -> Triple("Not checked yet", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Refresh)
                        AiConnectionState.Checking -> Triple("Checking connection...", MaterialTheme.colorScheme.primary, Icons.Rounded.Refresh)
                        is AiConnectionState.Connected -> Triple(connectionState.message, statusColors.success, Icons.Rounded.CloudDone)
                        is AiConnectionState.RateLimited -> Triple(connectionState.message, statusColors.warning, Icons.Rounded.WarningAmber)
                        is AiConnectionState.Offline -> Triple(connectionState.message, statusColors.error, Icons.Rounded.CloudOff)
                        is AiConnectionState.Error -> Triple(connectionState.message, statusColors.error, Icons.Rounded.CloudOff)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (connectionState is AiConnectionState.Checking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.checkAiConnection() },
                        enabled = connectionState !is AiConnectionState.Checking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_ai_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check AI Connection")
                    }
                }
            }
        }

        // Data Management
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Local Data", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { showClearHistoryDialog = true },
                        enabled = historyCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_clear_history_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = statusColors.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Exam History ($historyCount)", color = if (historyCount > 0) statusColors.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(
                        onClick = { showClearQuestionsDialog = true },
                        enabled = questionCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_clear_questions_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = statusColors.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Saved Questions ($questionCount)", color = if (questionCount > 0) statusColors.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // App Information
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TestYourselfLogo(size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Test Yourself",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · Offline-first Room storage",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "No accounts, no cloud sync, no embedded API keys.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showClearHistoryDialog) {
        ConfirmActionDialog(
            title = "Clear all exam history?",
            message = "All $historyCount saved exam records and answer reviews will be permanently deleted from this device.",
            confirmLabel = "Clear History",
            isDestructive = true,
            onConfirm = {
                viewModel.clearExamHistory()
                showClearHistoryDialog = false
            },
            onDismiss = { showClearHistoryDialog = false }
        )
    }

    if (showClearQuestionsDialog) {
        ConfirmActionDialog(
            title = "Clear all saved questions?",
            message = "All $questionCount saved MCQs will be permanently removed from this device.",
            confirmLabel = "Clear Questions",
            isDestructive = true,
            onConfirm = {
                viewModel.clearSavedQuestions()
                showClearQuestionsDialog = false
            },
            onDismiss = { showClearQuestionsDialog = false }
        )
    }
}
