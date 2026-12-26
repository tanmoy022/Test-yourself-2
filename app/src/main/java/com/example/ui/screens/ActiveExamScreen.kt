package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ActiveExamState
import com.example.data.model.AnswerOption
import com.example.domain.ExamEngine
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.TopicBadge
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.ExamViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveExamScreen(
    state: ActiveExamState?,
    viewModel: ExamViewModel,
    onSubmitted: (Long) -> Unit,
    onExitWithoutSaving: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    var showSubmitDialog by remember { mutableStateOf(false) }
    var showNavigatorDialog by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    BackHandler { showExitDialog = true }

    if (state == null || state.questions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Preparing exam...", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    val currentQ = state.questions[state.currentIndex.coerceIn(state.questions.lastIndex.let { 0..it })]
    val selectedOption = state.answers[currentQ.id]
    val isMarked = currentQ.id in state.markedForReview
    val answeredCount = state.answers.size
    val unansweredCount = (state.questions.size - answeredCount).coerceAtLeast(0)
    val isLowTime = state.remainingSeconds <= 60L
    val progress = (state.currentIndex + 1).toFloat() / state.questions.size.toFloat()

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = state.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Question ${state.currentIndex + 1} of ${state.questions.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        // Countdown timer pill
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isLowTime) {
                                statusColors.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isLowTime) statusColors.error.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("exam_timer_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Remaining time",
                                    tint = if (isLowTime) statusColors.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = ExamEngine.formatDuration(state.remainingSeconds),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLowTime) statusColors.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        IconButton(
                            onClick = { showNavigatorDialog = true },
                            modifier = Modifier.testTag("exam_navigator_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = "Open question navigator"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { viewModel.previousQuestion() },
                        enabled = state.currentIndex > 0 && !state.isSubmitted,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("exam_prev_button"),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null)
                        Text("Prev")
                    }

                    Button(
                        onClick = { showSubmitDialog = true },
                        enabled = !state.isSubmitted,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("exam_submit_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text(
                            text = if (state.currentIndex == state.questions.lastIndex) {
                                "Submit Exam"
                            } else {
                                "Submit ($answeredCount/${state.questions.size})"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.nextQuestion() },
                        enabled = state.currentIndex < state.questions.lastIndex && !state.isSubmitted,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("exam_next_button"),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text("Next")
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Meta badges + Mark for review toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DifficultyBadge(currentQ.difficulty)
                    TopicBadge(currentQ.topic)
                }
                Surface(
                    onClick = { viewModel.toggleMarkForReview(currentQ.id) },
                    enabled = !state.isSubmitted,
                    shape = RoundedCornerShape(8.dp),
                    color = if (isMarked) statusColors.warningContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isMarked) statusColors.warning else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.testTag("exam_mark_review_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isMarked) Icons.Rounded.Flag else Icons.Outlined.Flag,
                            contentDescription = stringResource(R.string.cd_mark_review),
                            tint = if (isMarked) statusColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isMarked) "Marked" else "Review",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMarked) statusColors.warning else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Question Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = currentQ.question,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(20.dp)
                )
            }

            // Selectable Options (NEVER reveal correct answer during active exam!)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AnswerOption.entries.forEach { opt ->
                    val isSelected = selectedOption == opt
                    Surface(
                        onClick = { viewModel.selectAnswer(currentQ.id, opt) },
                        enabled = !state.isSubmitted,
                        shape = MaterialTheme.shapes.large,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_option_${opt.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected option ${opt.key}",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = opt.key,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Text(
                                text = currentQ.optionText(opt),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Compact inline status legend
            Text(
                text = "$answeredCount answered · $unansweredCount unanswered · ${state.markedForReview.size} marked",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }

    if (showSubmitDialog) {
        ConfirmActionDialog(
            title = "Submit Exam?",
            message = "Answered: $answeredCount\nUnanswered: $unansweredCount\nMarked for Review: ${state.markedForReview.size}\n\nAnswers cannot be changed after submission.",
            confirmLabel = "Submit Now",
            onConfirm = {
                showSubmitDialog = false
                viewModel.submitExam(autoSubmitted = false, onSubmitted = onSubmitted)
            },
            onDismiss = { showSubmitDialog = false }
        )
    }

    if (showExitDialog) {
        ConfirmActionDialog(
            title = "Leave Active Exam?",
            message = "Leaving now will discard your current attempt without saving.",
            confirmLabel = "Leave Exam",
            isDestructive = true,
            onConfirm = {
                showExitDialog = false
                viewModel.abandonActiveExam()
                onExitWithoutSaving()
            },
            onDismiss = { showExitDialog = false }
        )
    }

    if (showNavigatorDialog) {
        AlertDialog(
            onDismissRequest = { showNavigatorDialog = false },
            title = { Text("Question Navigator") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegendDot(MaterialTheme.colorScheme.primary, "Answered")
                        LegendDot(statusColors.warning, "Marked")
                        LegendDot(MaterialTheme.colorScheme.outlineVariant, "Unanswered")
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(260.dp)
                    ) {
                        itemsIndexed(state.questions) { idx, q ->
                            val isAns = state.answers.containsKey(q.id)
                            val isMk = q.id in state.markedForReview
                            val isCurrent = idx == state.currentIndex
                            val bg = when {
                                isMk -> statusColors.warningContainer
                                isAns -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                            val border = when {
                                isCurrent -> MaterialTheme.colorScheme.primary
                                isMk -> statusColors.warning
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            val fg = when {
                                isMk -> statusColors.warning
                                isAns -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = bg,
                                border = BorderStroke(if (isCurrent) 2.dp else 1.dp, border),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        viewModel.goToQuestion(idx)
                                        showNavigatorDialog = false
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNavigatorDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}
