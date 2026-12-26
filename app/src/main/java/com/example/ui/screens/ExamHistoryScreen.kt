package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExamResultSummary
import com.example.domain.ExamEngine
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.HistoryUiState
import com.example.ui.viewmodel.HistoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExamHistoryScreen(
    state: HistoryUiState,
    viewModel: HistoryViewModel,
    onOpenResult: (Long) -> Unit,
    onStartExam: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current
    var deletingExam by remember { mutableStateOf<ExamResultSummary?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Exam History",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (state.history.isEmpty()) {
                    "Completed exams are saved locally for offline review."
                } else {
                    "${state.history.size} exam(s) · Tap to inspect results, select 2 to compare."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = state.compareIds.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.compareIds.size == 1) "Select 1 more exam to compare" else "2 exams selected",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearCompareSelection() }) {
                            Text("Clear")
                        }
                        Button(
                            onClick = { viewModel.openCompareDialog() },
                            enabled = state.compareIds.size == 2,
                            modifier = Modifier.testTag("history_compare_button")
                        ) {
                            Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compare")
                        }
                    }
                }
            }
        }

        if (state.history.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyStateView(
                    icon = Icons.Rounded.History,
                    title = "No exam history yet",
                    message = "Complete your first exam to track scores, accuracy trends, and side-by-side comparisons.",
                    actionLabel = "Start an Exam",
                    onAction = onStartExam
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Performance Comparison Chart
                item {
                    PerformanceChartCard(
                        history = state.history.take(8).reversed(),
                        averageAccuracy = state.averageAccuracy,
                        bestAccuracy = state.bestAccuracy
                    )
                }

                items(state.history, key = { it.id }) { exam ->
                    val isChecked = exam.id in state.compareIds
                    HistoryItemCard(
                        exam = exam,
                        isChecked = isChecked,
                        showCheckbox = state.history.size >= 2,
                        onToggleCompare = { viewModel.toggleCompare(exam.id) },
                        onOpen = { onOpenResult(exam.id) },
                        onDelete = { deletingExam = exam }
                    )
                }
            }
        }
    }

    deletingExam?.let { exam ->
        ConfirmActionDialog(
            title = "Delete exam record?",
            message = "Remove \"${exam.title}\" and its saved answers from history?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteExam(exam.id)
                deletingExam = null
            },
            onDismiss = { deletingExam = null }
        )
    }

    if (state.showCompareDialog && state.compareIds.size == 2) {
        val first = state.history.firstOrNull { it.id == state.compareIds[0] }
        val second = state.history.firstOrNull { it.id == state.compareIds[1] }
        if (first != null && second != null) {
            CompareExamsDialog(
                first = first,
                second = second,
                onDismiss = { viewModel.dismissCompareDialog() }
            )
        }
    }
}

@Composable
private fun PerformanceChartCard(
    history: List<ExamResultSummary>,
    averageAccuracy: Double,
    bestAccuracy: Double
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Accuracy Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Last ${history.size} exam(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Avg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${ExamEngine.formatScore(averageAccuracy)}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Best", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${ExamEngine.formatScore(bestAccuracy)}%", style = MaterialTheme.typography.labelLarge, color = LocalStatusColors.current.success)
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            ) {
                if (history.isEmpty()) return@Canvas
                val slotWidth = size.width / history.size.coerceAtLeast(1)
                val barWidth = (slotWidth * 0.56f).coerceIn(10f, 44f)
                history.forEachIndexed { idx, exam ->
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    val fraction = (exam.accuracyPercent / 100.0).toFloat().coerceIn(0.04f, 1f)
                    val barH = size.height * fraction
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - barH),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryItemCard(
    exam: ExamResultSummary,
    isChecked: Boolean,
    showCheckbox: Boolean,
    onToggleCompare: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    val accent = when {
        exam.accuracyPercent >= 70.0 -> statusColors.success
        exam.accuracyPercent >= 45.0 -> statusColors.warning
        else -> statusColors.error
    }
    val dateLabel = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
        .format(Date(exam.completedAt))

    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isChecked) 1.5.dp else 1.dp,
            color = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_item_card_${exam.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showCheckbox) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = { onToggleCompare() }
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = exam.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${exam.totalQuestions} Qs · Score ${ExamEngine.formatScore(exam.obtainedMarks)}/${ExamEngine.formatScore(exam.totalMarks)} · ${ExamEngine.formatDuration(exam.timeTakenSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "${ExamEngine.formatScore(exam.accuracyPercent)}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = statusColors.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CompareExamsDialog(
    first: ExamResultSummary,
    second: ExamResultSummary,
    onDismiss: () -> Unit
) {
    val accDelta = ExamEngine.roundTwoDecimals(second.accuracyPercent - first.accuracyPercent)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compare Exams") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("Metric", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                    Text(first.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(second.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
                CompareRow("Accuracy", "${ExamEngine.formatScore(first.accuracyPercent)}%", "${ExamEngine.formatScore(second.accuracyPercent)}%")
                CompareRow("Marks", "${ExamEngine.formatScore(first.obtainedMarks)}/${ExamEngine.formatScore(first.totalMarks)}", "${ExamEngine.formatScore(second.obtainedMarks)}/${ExamEngine.formatScore(second.totalMarks)}")
                CompareRow("Correct", first.correctCount.toString(), second.correctCount.toString())
                CompareRow("Wrong", first.incorrectCount.toString(), second.incorrectCount.toString())
                CompareRow("Skipped", first.unansweredCount.toString(), second.unansweredCount.toString())
                CompareRow("Time", ExamEngine.formatDuration(first.timeTakenSeconds), ExamEngine.formatDuration(second.timeTakenSeconds))
                Spacer(modifier = Modifier.height(4.dp))
                val deltaText = when {
                    accDelta > 0 -> "+${ExamEngine.formatScore(accDelta)}% accuracy change"
                    accDelta < 0 -> "${ExamEngine.formatScore(accDelta)}% accuracy change"
                    else -> "Identical accuracy"
                }
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        accDelta > 0 -> LocalStatusColors.current.success
                        accDelta < 0 -> LocalStatusColors.current.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun CompareRow(label: String, a: String, b: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(a, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(b, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
}
