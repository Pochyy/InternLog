package com.internlog.app.ui.journals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.internlog.app.ui.auth.ErrorBanner

data class JournalsActions(
    val onQueryChange: (String) -> Unit = {},
    val onFromChange: (String) -> Unit = {},
    val onToChange: (String) -> Unit = {},
    val onApplyFilters: () -> Unit = {},
    val onClearFilters: () -> Unit = {},
    val onNewEntry: () -> Unit = {},
    val onEditEntry: (String) -> Unit = {},
    val onLoadMore: () -> Unit = {}
)

@Composable
fun JournalsScreen(
    factory: ViewModelProvider.Factory,
    contentPadding: PaddingValues,
    onNewEntry: () -> Unit,
    onEditEntry: (String) -> Unit
) {
    val viewModel: JournalsViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.load()
        onPauseOrDispose { }
    }

    JournalsContent(
        state = state,
        contentPadding = contentPadding,
        actions = JournalsActions(
            onQueryChange = viewModel::onQueryChange,
            onFromChange = viewModel::onFromChange,
            onToChange = viewModel::onToChange,
            onApplyFilters = viewModel::applyFilters,
            onClearFilters = viewModel::clearFilters,
            onNewEntry = onNewEntry,
            onEditEntry = onEditEntry,
            onLoadMore = viewModel::loadMore
        )
    )
}

@Composable
fun JournalsContent(
    state: JournalsUiState,
    actions: JournalsActions,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        ErrorBanner(state.error)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Text(
                text = "Daily Journals",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Button(onClick = actions.onNewEntry, modifier = Modifier.testTag("journal_new")) {
                Text("New Entry")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = state.query,
            onValueChange = actions.onQueryChange,
            label = { Text("Search journals") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("journal_search")
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.from,
                onValueChange = actions.onFromChange,
                label = { Text("From") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("journal_from")
            )
            OutlinedTextField(
                value = state.to,
                onValueChange = actions.onToChange,
                label = { Text("To") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("journal_to")
            )
        }
        Row {
            TextButton(onClick = actions.onApplyFilters) {
                Text("Apply Filters")
            }
            TextButton(onClick = actions.onClearFilters) {
                Text("Clear")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (state.isLoading) {
            CircularProgressIndicator()
            return@Column
        }

        if (state.journals.isEmpty()) {
            Text(
                text = "No journal entries yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        state.journals.forEach { journal ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = journal.entryDate,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (journal.aiAssisted) {
                            Text(
                                text = "AI-assisted",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = excerpt(journal.polishedContent ?: journal.rawNotes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(onClick = { actions.onEditEntry(journal.journalId) }) {
                        Text("Open Entry")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (state.hasMore) {
            OutlinedButton(
                onClick = actions.onLoadMore,
                enabled = !state.isLoadingMore,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isLoadingMore) "Loading..." else "Load More Entries")
            }
        }
    }
}

private fun excerpt(text: String, maxLength: Int = 180): String {
    val normalized = text.replace(Regex("\\s+"), " ").trim()
    return if (normalized.length <= maxLength) {
        normalized
    } else {
        normalized.take(maxLength).trimEnd() + "..."
    }
}
