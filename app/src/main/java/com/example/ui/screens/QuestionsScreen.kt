package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AnswerOption
import com.example.data.model.Difficulty
import com.example.data.model.SavedQuestion
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TopicBadge
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.QuestionsUiState
import com.example.ui.viewmodel.QuestionsViewModel

@Composable
fun QuestionsScreen(
    state: QuestionsUiState,
    viewModel: QuestionsViewModel,
    onStartExamWithSelected: (Set<Long>) -> Unit,
    onOpenScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalStatusColors.current
    var editingQuestion by remember { mutableStateOf<SavedQuestion?>(null) }
    var deletingQuestion by remember { mutableStateOf<SavedQuestion?>(null) }
    var showDeleteSelectedDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Header + Search + Filters
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Questions",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.allQuestions.size} saved offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.filteredQuestions.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            val allFilteredIds = state.filteredQuestions.map { it.id }.toSet()
                            if (state.selectedIds.containsAll(allFilteredIds)) {
                                viewModel.clearSelection()
                            } else {
                                viewModel.selectAllFiltered()
                            }
                        },
                        modifier = Modifier.testTag("questions_select_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val allSelected = state.filteredQuestions.all { it.id in state.selectedIds }
                        Text(if (allSelected) "Clear" else "Select All")
                    }
                }
            }

            if (state.allQuestions.isNotEmpty()) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    placeholder = { Text("Search questions, options, topics...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.cd_search)
                        )
                    },
                    trailingIcon = if (state.searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search)
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("questions_search_input")
                )

                // Difficulty & Topic Filter Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Difficulty.entries.forEach { diff ->
                        FilterChip(
                            selected = state.selectedDifficulty == diff,
                            onClick = { viewModel.selectDifficulty(diff) },
                            label = { Text(diff.label) },
                            modifier = Modifier.testTag("filter_diff_${diff.key}")
                        )
                    }
                    state.topics.forEach { topic ->
                        FilterChip(
                            selected = state.selectedTopic.equals(topic, ignoreCase = true),
                            onClick = { viewModel.selectTopic(topic) },
                            label = { Text(topic, maxLines = 1) }
                        )
                    }
                }
            }

            AnimatedVisibility(visible = state.selectedIds.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${state.selectedIds.size} selected",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { showDeleteSelectedDialog = true },
                            modifier = Modifier.testTag("questions_delete_selected_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete selected",
                                tint = statusColors.error
                            )
                        }
                        Button(
                            onClick = { onStartExamWithSelected(state.selectedIds) },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.testTag("questions_start_exam_selected_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Exam")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.feedbackMessage != null) {
                state.feedbackMessage?.let { msg ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.clearFeedback() }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Question List
        if (state.allQuestions.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyStateView(
                    icon = Icons.Rounded.LibraryBooks,
                    title = "Your library is empty",
                    message = "Scan a textbook page or note to extract text and save MCQs for offline exam practice.",
                    actionLabel = "Scan New Page",
                    actionTestTag = "questions_empty_scan_button",
                    onAction = onOpenScanner
                )
            }
        } else if (state.filteredQuestions.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyStateView(
                    icon = Icons.Rounded.Search,
                    title = "No matching questions",
                    message = "Try adjusting your search query or clearing the active filters."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.filteredQuestions, key = { it.id }) { q ->
                    SavedQuestionCard(
                        question = q,
                        isSelected = q.id in state.selectedIds,
                        onToggleSelect = { viewModel.toggleSelect(q.id) },
                        onEdit = { editingQuestion = q },
                        onDelete = { deletingQuestion = q }
                    )
                }
            }
        }
    }

    editingQuestion?.let { q ->
        McqEditorDialog(
            title = "Edit Saved Question",
            initialQuestion = q.question,
            initialA = q.optionA,
            initialB = q.optionB,
            initialC = q.optionC,
            initialD = q.optionD,
            initialCorrect = q.correctAnswer,
            initialExplanation = q.explanation,
            initialDifficulty = q.difficulty,
            initialTopic = q.topic,
            onDismiss = { editingQuestion = null },
            onSave = { qt, a, b, c, d, ans, exp, diff, topic ->
                viewModel.updateQuestion(
                    q.copy(
                        question = qt,
                        optionA = a,
                        optionB = b,
                        optionC = c,
                        optionD = d,
                        correctAnswer = ans,
                        explanation = exp,
                        difficulty = diff,
                        topic = topic
                    )
                )
                editingQuestion = null
            }
        )
    }

    deletingQuestion?.let { q ->
        ConfirmActionDialog(
            title = "Delete question?",
            message = "This question will be permanently removed from your local library.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteQuestion(q.id)
                deletingQuestion = null
            },
            onDismiss = { deletingQuestion = null }
        )
    }

    if (showDeleteSelectedDialog) {
        ConfirmActionDialog(
            title = "Delete ${state.selectedIds.size} selected question(s)?",
            message = "They will be permanently removed from your offline library.",
            confirmLabel = "Delete All",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteSelected()
                showDeleteSelectedDialog = false
            },
            onDismiss = { showDeleteSelectedDialog = false }
        )
    }
}

@Composable
private fun SavedQuestionCard(
    question: SavedQuestion,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_question_card_${question.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() }
                )
                DifficultyBadge(question.difficulty)
                Spacer(modifier = Modifier.width(6.dp))
                TopicBadge(question.topic, modifier = Modifier.weight(1f, fill = false))
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse details" else "Expand details"
                    )
                }
            }

            Text(
                text = question.question,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnswerOption.entries.forEach { opt ->
                        val isCorrect = opt == question.correctAnswer
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isCorrect) {
                                statusColors.successContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = opt.key,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCorrect) statusColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = question.optionText(opt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCorrect) statusColors.success else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCorrect) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Correct option",
                                        tint = statusColors.success,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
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
                                text = question.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (question.sourceReference.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Source: ${question.sourceReference}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = statusColors.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
