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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AnswerOption
import com.example.data.model.Difficulty
import com.example.data.model.McqDraft
import com.example.ui.components.DifficultyBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TopicBadge
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.ScannerUiState
import com.example.ui.viewmodel.ScannerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewQuestionsScreen(
    state: ScannerUiState,
    viewModel: ScannerViewModel,
    onBack: () -> Unit,
    onSavedNavigateToLibrary: () -> Unit
) {
    BackHandler { onBack() }

    val statusColors = LocalStatusColors.current
    var editingDraft by remember { mutableStateOf<McqDraft?>(null) }
    val selectedCount = state.reviewDrafts.count { it.isSelected }
    val allSelected = state.reviewDrafts.isNotEmpty() && selectedCount == state.reviewDrafts.size

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Review Generated MCQs",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "$selectedCount of ${state.reviewDrafts.size} selected to save",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (state.reviewDrafts.isNotEmpty()) {
                        TextButton(
                            onClick = { viewModel.selectAllDrafts(!allSelected) },
                            modifier = Modifier.testTag("review_select_all_button")
                        ) {
                            Text(if (allSelected) "None" else "All")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (state.reviewDrafts.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                viewModel.saveSelectedDrafts { result ->
                                    if (result.savedCount > 0) {
                                        onSavedNavigateToLibrary()
                                    }
                                }
                            },
                            enabled = selectedCount > 0 && !state.isSavingDrafts,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("review_save_selected_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            if (state.isSavingDrafts) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Saving...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save $selectedCount Question${if (selectedCount == 1) "" else "s"}")
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (state.reviewDrafts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "No drafts to review",
                    message = state.infoMessage ?: "Scan a page and generate MCQs to review and save them here.",
                    actionLabel = "Back to Scanner",
                    onAction = onBack
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.skippedInvalidCount > 0 || state.skippedDuplicateCount > 0) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = statusColors.warningContainer,
                            border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = statusColors.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Validation filtered out ${state.skippedInvalidCount} invalid and ${state.skippedDuplicateCount} duplicate item(s).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusColors.warning
                                )
                            }
                        }
                    }
                }

                itemsIndexed(state.reviewDrafts, key = { _, item -> item.localId }) { index, draft ->
                    DraftMcqCard(
                        index = index + 1,
                        draft = draft,
                        onToggleSelect = { viewModel.toggleDraftSelected(draft.localId) },
                        onEdit = { editingDraft = draft },
                        onRegenerate = { viewModel.regenerateDraft(draft.localId) },
                        onDelete = { viewModel.deleteDraft(draft.localId) }
                    )
                }
            }
        }
    }

    editingDraft?.let { draft ->
        McqEditorDialog(
            title = "Edit Question",
            initialQuestion = draft.question,
            initialA = draft.optionA,
            initialB = draft.optionB,
            initialC = draft.optionC,
            initialD = draft.optionD,
            initialCorrect = draft.correctAnswer,
            initialExplanation = draft.explanation,
            initialDifficulty = draft.difficulty,
            initialTopic = draft.topic,
            onDismiss = { editingDraft = null },
            onSave = { q, a, b, c, d, ans, exp, diff, topic ->
                viewModel.updateDraft(
                    viewModel.createDraftEdit(draft, q, a, b, c, d, ans, exp, diff, topic)
                )
                editingDraft = null
            }
        )
    }
}

@Composable
private fun DraftMcqCard(
    index: Int,
    draft: McqDraft,
    onToggleSelect: () -> Unit,
    onEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColors = LocalStatusColors.current
    val valid = draft.isValid()

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (draft.isSelected) 1.5.dp else 1.dp,
            color = if (draft.isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = draft.isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.testTag("draft_checkbox_$index")
                )
                Text(
                    text = "Q$index",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                DifficultyBadge(draft.difficulty)
                Spacer(modifier = Modifier.width(6.dp))
                TopicBadge(draft.topic, modifier = Modifier.weight(1f, fill = false))
            }

            if (draft.isDuplicateInLibrary) {
                Text(
                    text = "Already exists in My Questions (duplicate skipped on save).",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColors.warning
                )
            }
            if (!valid) {
                Text(
                    text = "Incomplete or duplicate options — tap Edit to fix before saving.",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColors.error
                )
            }

            Text(
                text = draft.question,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnswerOption.entries.forEach { option ->
                    val isCorrect = option == draft.correctAnswer
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCorrect) {
                            statusColors.successContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (isCorrect) {
                            BorderStroke(1.dp, statusColors.success.copy(alpha = 0.5f))
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = option.key,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isCorrect) statusColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = draft.optionText(option),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isCorrect) statusColors.success else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCorrect) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Correct answer",
                                    tint = statusColors.success,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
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
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = draft.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            draft.regenerationError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("draft_edit_$index")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onRegenerate,
                    enabled = !draft.isRegenerating,
                    modifier = Modifier.testTag("draft_regen_$index")
                ) {
                    if (draft.isRegenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_regenerate),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("draft_delete_$index")
                ) {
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

@Composable
fun McqEditorDialog(
    title: String,
    initialQuestion: String,
    initialA: String,
    initialB: String,
    initialC: String,
    initialD: String,
    initialCorrect: AnswerOption,
    initialExplanation: String,
    initialDifficulty: Difficulty,
    initialTopic: String,
    onDismiss: () -> Unit,
    onSave: (
        question: String,
        optionA: String,
        optionB: String,
        optionC: String,
        optionD: String,
        correctAnswer: AnswerOption,
        explanation: String,
        difficulty: Difficulty,
        topic: String
    ) -> Unit
) {
    var question by remember { mutableStateOf(initialQuestion) }
    var optA by remember { mutableStateOf(initialA) }
    var optB by remember { mutableStateOf(initialB) }
    var optC by remember { mutableStateOf(initialC) }
    var optD by remember { mutableStateOf(initialD) }
    var correct by remember { mutableStateOf(initialCorrect) }
    var explanation by remember { mutableStateOf(initialExplanation) }
    var difficulty by remember { mutableStateOf(initialDifficulty) }
    var topic by remember { mutableStateOf(initialTopic) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it; validationError = null },
                    label = { Text("Question") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = optA,
                    onValueChange = { optA = it; validationError = null },
                    label = { Text("Option A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = optB,
                    onValueChange = { optB = it; validationError = null },
                    label = { Text("Option B") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = optC,
                    onValueChange = { optC = it; validationError = null },
                    label = { Text("Option C") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = optD,
                    onValueChange = { optD = it; validationError = null },
                    label = { Text("Option D") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Correct Answer", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnswerOption.entries.forEach { opt ->
                        FilterChip(
                            selected = correct == opt,
                            onClick = { correct = opt },
                            label = { Text(opt.key) }
                        )
                    }
                }
                Text("Difficulty", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Difficulty.entries.forEach { diff ->
                        FilterChip(
                            selected = difficulty == diff,
                            onClick = { difficulty = diff },
                            label = { Text(diff.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it; validationError = null },
                    label = { Text("Explanation") },
                    modifier = Modifier.fillMaxWidth()
                )
                validationError?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalStatusColors.current.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val opts = listOf(optA, optB, optC, optD).map { it.trim() }
                    when {
                        question.isBlank() -> validationError = "Question cannot be empty."
                        opts.any { it.isBlank() } -> validationError = "All four options are required."
                        opts.map { it.lowercase() }.distinct().size != 4 ->
                            validationError = "All four options must be distinct."
                        explanation.isBlank() -> validationError = "Explanation is required."
                        else -> onSave(question, optA, optB, optC, optD, correct, explanation, difficulty, topic)
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
