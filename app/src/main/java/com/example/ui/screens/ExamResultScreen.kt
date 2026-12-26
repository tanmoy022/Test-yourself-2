package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExamAnswerDetail
import com.example.data.model.ExamResultDetail
import com.example.data.model.QuestionAnswerStatus
import com.example.domain.ExamEngine
import com.example.ui.components.AnswerStatusBadge
import com.example.ui.components.DifficultyBadge
import com.example.ui.theme.LocalStatusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamResultScreen(
    result: ExamResultDetail?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onTakeAnotherExam: () -> Unit
) {
    BackHandler { onBack() }

    val statusColors = LocalStatusColors.current
    var filterStatus by remember { mutableStateOf<QuestionAnswerStatus?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Exam Results", style = MaterialTheme.typography.titleLarge) },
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
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            result == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Exam result not found.", style = MaterialTheme.typography.bodyLarge)
                }
            }
            else -> {
                val summary = result.summary
                val filteredAnswers = if (filterStatus == null) {
                    result.answers
                } else {
                    result.answers.filter { it.status == filterStatus }
                }
                val accent = when {
                    summary.accuracyPercent >= 70.0 -> statusColors.success
                    summary.accuracyPercent >= 45.0 -> statusColors.warning
                    else -> statusColors.error
                }
                val dateLabel = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
                    .format(Date(summary.completedAt))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Summary Hero with Circular Accuracy Gauge
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("result_summary_card"),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(92.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val stroke = 10.dp.toPx()
                                            drawArc(
                                                color = trackColor,
                                                startAngle = -90f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                                            )
                                            drawArc(
                                                color = accent,
                                                startAngle = -90f,
                                                sweepAngle = (summary.accuracyPercent / 100.0 * 360.0).toFloat()
                                                    .coerceIn(0f, 360f),
                                                useCenter = false,
                                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                                            )
                                        }
                                        Text(
                                            text = "${ExamEngine.formatScore(summary.accuracyPercent)}%",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = accent
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = summary.resultGrade,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = accent
                                        )
                                        Text(
                                            text = summary.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (summary.autoSubmitted) {
                                            Text(
                                                text = "Auto-submitted when time expired",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColors.warning
                                            )
                                        }
                                    }
                                }

                                // Complete metrics breakdown
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    ResultMetric("Obtained", "${ExamEngine.formatScore(summary.obtainedMarks)} / ${ExamEngine.formatScore(summary.totalMarks)}")
                                    ResultMetric("Questions", summary.totalQuestions.toString())
                                    ResultMetric("Time", ExamEngine.formatDuration(summary.timeTakenSeconds))
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CountPill("Correct", summary.correctCount, statusColors.success, statusColors.successContainer, Modifier.weight(1f))
                                    CountPill("Wrong", summary.incorrectCount, statusColors.error, statusColors.errorContainer, Modifier.weight(1f))
                                    CountPill("Skipped", summary.unansweredCount, statusColors.warning, statusColors.warningContainer, Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Quick navigation actions
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onGoHome,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("result_home_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Home")
                            }
                            Button(
                                onClick = onTakeAnotherExam,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("result_retake_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Exam")
                            }
                        }
                    }

                    // Review Filter
                    item {
                        Text(
                            text = "Question-by-Question Review",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = filterStatus == null,
                                onClick = { filterStatus = null },
                                label = { Text("All (${result.answers.size})") }
                            )
                            FilterChip(
                                selected = filterStatus == QuestionAnswerStatus.CORRECT,
                                onClick = { filterStatus = QuestionAnswerStatus.CORRECT },
                                label = { Text("Correct") }
                            )
                            FilterChip(
                                selected = filterStatus == QuestionAnswerStatus.INCORRECT,
                                onClick = { filterStatus = QuestionAnswerStatus.INCORRECT },
                                label = { Text("Wrong") }
                            )
                            FilterChip(
                                selected = filterStatus == QuestionAnswerStatus.UNANSWERED,
                                onClick = { filterStatus = QuestionAnswerStatus.UNANSWERED },
                                label = { Text("Skipped") }
                            )
                        }
                    }

                    itemsIndexed(filteredAnswers) { index, answer ->
                        ReviewAnswerCard(index = index + 1, answer = answer)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CountPill(
    label: String,
    count: Int,
    fg: androidx.compose.ui.graphics.Color,
    bg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
private fun ReviewAnswerCard(index: Int, answer: ExamAnswerDetail) {
    val statusColors = LocalStatusColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Q$index",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    AnswerStatusBadge(answer.status)
                    DifficultyBadge(answer.difficulty)
                }
                Text(
                    text = (if (answer.marksAwarded > 0) "+" else "") + ExamEngine.formatScore(answer.marksAwarded),
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        answer.marksAwarded > 0 -> statusColors.success
                        answer.marksAwarded < 0 -> statusColors.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Text(
                text = answer.questionText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Your answer: ${
                        answer.selectedOption?.let { "${it.key}) ${answer.optionText(it)}" } ?: "Not answered"
                    }",
                    style = MaterialTheme.typography.bodyMedium,
                    color = when (answer.status) {
                        QuestionAnswerStatus.CORRECT -> statusColors.success
                        QuestionAnswerStatus.INCORRECT -> statusColors.error
                        QuestionAnswerStatus.UNANSWERED -> statusColors.warning
                    }
                )
                Text(
                    text = "Correct answer: ${answer.correctOption.key}) ${answer.optionText(answer.correctOption)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColors.success
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Explanation",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = answer.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
