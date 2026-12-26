package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ExamEngine
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.ExamSetupDraft
import com.example.ui.viewmodel.ExamViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamSetupScreen(
    draft: ExamSetupDraft,
    availableCount: Int,
    viewModel: ExamViewModel,
    onBack: () -> Unit,
    onOpenScanner: () -> Unit,
    onExamStarted: () -> Unit,
    onAutoSubmitted: (Long) -> Unit
) {
    BackHandler { onBack() }

    val statusColors = LocalStatusColors.current
    val maxQuestions = if (draft.useSelectedOnly && draft.preselectedIds.isNotEmpty()) {
        draft.preselectedIds.size
    } else {
        availableCount
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configure Exam", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (availableCount <= 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Rounded.LibraryBooks,
                    title = "No questions saved yet",
                    message = "Scan a page and save MCQs to My Questions before starting an exam.",
                    actionLabel = "Scan New Page",
                    onAction = onOpenScanner
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { viewModel.updateSetupTitle(it) },
                        label = { Text("Exam Title") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_setup_title_input")
                    )
                }

                if (draft.preselectedIds.isNotEmpty()) {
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
                                Text("Question Pool", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilterChip(
                                        selected = draft.useSelectedOnly,
                                        onClick = { viewModel.updateUseSelectedOnly(true) },
                                        label = { Text("Selected (${draft.preselectedIds.size})") }
                                    )
                                    FilterChip(
                                        selected = !draft.useSelectedOnly,
                                        onClick = { viewModel.updateUseSelectedOnly(false) },
                                        label = { Text("All Random ($availableCount)") }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            val clampedCount = draft.questionCount.coerceIn(1, maxQuestions.coerceAtLeast(1))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Number of Questions", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "$clampedCount / $maxQuestions",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (maxQuestions > 1) {
                                Slider(
                                    value = clampedCount.toFloat(),
                                    onValueChange = { viewModel.updateSetupQuestionCount(it.toInt()) },
                                    valueRange = 1f..maxQuestions.toFloat(),
                                    steps = (maxQuestions - 2).coerceAtLeast(0),
                                    modifier = Modifier.testTag("exam_setup_count_slider")
                                )
                            } else {
                                Text(
                                    text = "Only 1 question available in selected pool.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Exam Duration", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${draft.durationMinutes} min",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = draft.durationMinutes.toFloat(),
                                onValueChange = { viewModel.updateSetupDuration(it.toInt()) },
                                valueRange = 1f..120f,
                                modifier = Modifier.testTag("exam_setup_duration_slider")
                            )
                        }
                    }
                }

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
                            Text("Marking Scheme", style = MaterialTheme.typography.titleMedium)

                            Text("Marks per Correct Answer", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1.0, 2.0, 4.0).forEach { marks ->
                                    FilterChip(
                                        selected = draft.marksPerCorrect == marks,
                                        onClick = { viewModel.updateSetupMarks(marks) },
                                        label = { Text("+${ExamEngine.formatScore(marks)}") }
                                    )
                                }
                            }

                            Text("Negative Marking (Wrong Answer)", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0.0, 0.25, 0.5, 1.0).forEach { neg ->
                                    FilterChip(
                                        selected = draft.negativeMarking == neg,
                                        onClick = { viewModel.updateSetupNegative(neg) },
                                        label = {
                                            Text(if (neg == 0.0) "None" else "-${ExamEngine.formatScore(neg)}")
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Unanswered = 0 marks",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = if (draft.unansweredGetsZero) {
                                            "Skipped questions do not lose marks."
                                        } else {
                                            "Skipped questions deduct -${ExamEngine.formatScore(draft.negativeMarking)} mark(s)."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = draft.unansweredGetsZero,
                                    onCheckedChange = { viewModel.updateSetupUnansweredZero(it) },
                                    modifier = Modifier.testTag("exam_setup_unanswered_switch")
                                )
                            }
                        }
                    }
                }

                // Summary strip
                item {
                    val totalQ = draft.questionCount.coerceIn(1, maxQuestions.coerceAtLeast(1))
                    val totalMarks = ExamEngine.roundTwoDecimals(totalQ * draft.marksPerCorrect)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$totalQ Questions · ${draft.durationMinutes} min",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Total: ${ExamEngine.formatScore(totalMarks)} marks",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                draft.errorMessage?.let { err ->
                    item {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColors.error
                        )
                    }
                }

                item {
                    Button(
                        onClick = {
                            viewModel.startExam(
                                onStarted = onExamStarted,
                                onAutoSubmitted = onAutoSubmitted
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("exam_setup_begin_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Begin Exam", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}
