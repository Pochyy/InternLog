package com.internlog.app.ui.journals

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.internlog.app.ui.auth.ErrorBanner

data class JournalEditorActions(
    val onEntryDateChange: (String) -> Unit = {},
    val onRawNotesChange: (String) -> Unit = {},
    val onSkillsLearnedChange: (String) -> Unit = {},
    val onChallengesEncounteredChange: (String) -> Unit = {},
    val onPolishedContentChange: (String) -> Unit = {},
    val onAiDraftChange: (String) -> Unit = {},
    val onGenerateAiDraft: () -> Unit = {},
    val onUseDraft: () -> Unit = {},
    val onDiscardDraft: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onBack: () -> Unit = {}
)

@Composable
fun JournalEditorScreen(
    factory: ViewModelProvider.Factory,
    journalId: String?,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit
) {
    val viewModel: JournalEditorViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(journalId) {
        viewModel.initialize(journalId)
    }

    JournalEditorContent(
        state = state,
        actions = JournalEditorActions(
            onEntryDateChange = viewModel::onEntryDateChange,
            onRawNotesChange = viewModel::onRawNotesChange,
            onSkillsLearnedChange = viewModel::onSkillsLearnedChange,
            onChallengesEncounteredChange = viewModel::onChallengesEncounteredChange,
            onPolishedContentChange = viewModel::onPolishedContentChange,
            onAiDraftChange = viewModel::onAiDraftChange,
            onGenerateAiDraft = viewModel::generateAiDraft,
            onUseDraft = viewModel::useDraft,
            onDiscardDraft = viewModel::discardDraft,
            onSave = { viewModel.save(onSaved) },
            onDelete = { viewModel.delete(onDeleted) },
            onBack = onBack
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalEditorContent(
    state: JournalEditorUiState,
    actions: JournalEditorActions
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val isEditing = state.journalId != null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (isEditing) "Edit Journal Entry" else "New Journal Entry",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete journal entry")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            ErrorBanner(state.error)

            if (state.isLoading) {
                CircularProgressIndicator()
                return@Column
            }

            OutlinedTextField(
                value = state.entryDate,
                onValueChange = actions.onEntryDateChange,
                label = { Text("Journal Date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_date")
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.rawNotes,
                onValueChange = actions.onRawNotesChange,
                label = { Text("Raw Notes") },
                minLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_raw_notes")
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.skillsLearned,
                onValueChange = actions.onSkillsLearnedChange,
                label = { Text("Skills Learned") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.challengesEncountered,
                onValueChange = actions.onChallengesEncounteredChange,
                label = { Text("Challenges Encountered") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.polishedContent,
                onValueChange = actions.onPolishedContentChange,
                label = { Text("Journal Entry") },
                minLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_polished")
            )
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "AI Draft",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = actions.onGenerateAiDraft,
                enabled = !state.isPolishing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("journal_ai")
            ) {
                Text(if (state.isPolishing) "Generating AI Draft..." else "Generate AI Draft")
            }
            Spacer(modifier = Modifier.height(8.dp))

            state.aiDraft?.let { draft ->
                OutlinedTextField(
                    value = draft,
                    onValueChange = actions.onAiDraftChange,
                    label = { Text("AI Draft (not saved)") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_ai_draft")
                )
                Row {
                    TextButton(onClick = actions.onUseDraft) {
                        Text("Use Draft")
                    }
                    TextButton(onClick = actions.onDiscardDraft) {
                        Text("Discard Draft")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = actions.onSave,
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("journal_save")
            ) {
                Text(if (state.isSaving) "Saving..." else "Save Journal")
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete journal entry?") },
            text = { Text("This removes the entry for ${state.entryDate}. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        actions.onDelete()
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
