package com.internlog.app.ui.timelogs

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.internlog.app.data.LogDto
import com.internlog.app.ui.auth.ErrorBanner

data class TimeLogsActions(
    val onLogDateChange: (String) -> Unit = {},
    val onTimeInChange: (String) -> Unit = {},
    val onBreakChange: (String) -> Unit = {},
    val onTimeOutChange: (String) -> Unit = {},
    val onSubmitTimeIn: () -> Unit = {},
    val onSubmitTimeOut: () -> Unit = {},
    val onFromChange: (String) -> Unit = {},
    val onToChange: (String) -> Unit = {},
    val onApplyFilters: () -> Unit = {},
    val onUpdateLog: (String, String, String, String?, String) -> Unit = { _, _, _, _, _ -> },
    val onDeleteLog: (LogDto) -> Unit = {},
    val onOpenOjtSetup: () -> Unit = {},
    val onLoadMore: () -> Unit = {}
)

@Composable
fun TimeLogsScreen(
    factory: ViewModelProvider.Factory,
    contentPadding: PaddingValues,
    onOpenOjtSetup: () -> Unit
) {
    val viewModel: TimeLogsViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    TimeLogsContent(
        state = state,
        contentPadding = contentPadding,
        actions = TimeLogsActions(
            onLogDateChange = viewModel::onLogDateChange,
            onTimeInChange = viewModel::onTimeInChange,
            onBreakChange = viewModel::onBreakMinutesChange,
            onTimeOutChange = viewModel::onTimeOutChange,
            onSubmitTimeIn = viewModel::submitTimeIn,
            onSubmitTimeOut = viewModel::submitTimeOut,
            onFromChange = viewModel::onFromChange,
            onToChange = viewModel::onToChange,
            onApplyFilters = viewModel::refresh,
            onUpdateLog = viewModel::updateLog,
            onDeleteLog = { log -> viewModel.deleteLog(log.logId) },
            onOpenOjtSetup = onOpenOjtSetup,
            onLoadMore = viewModel::loadMore
        )
    )
}

@Composable
fun TimeLogsContent(
    state: TimeLogsUiState,
    actions: TimeLogsActions,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    var editingLog by remember { mutableStateOf<LogDto?>(null) }
    var deletingLog by remember { mutableStateOf<LogDto?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        ErrorBanner(state.error)
        state.message?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (state.isLoading) {
            CircularProgressIndicator()
            return@Column
        }

        val profileConfigured = state.summary?.profileConfigured ?: true
        val today = state.today
        val activeSession = today?.activeSession

        if (!profileConfigured) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Configure your OJT profile first",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Time logs need your host company, required hours, and start date.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = actions.onOpenOjtSetup) {
                        Text("Open OJT Setup")
                    }
                }
            }
        } else if (activeSession != null) {
            SessionCard(
                title = "Active Session",
                subtitle = "Started ${activeSession.timeIn} on ${activeSession.logDate}."
            ) {
                OutlinedTextField(
                    value = state.timeOut,
                    onValueChange = actions.onTimeOutChange,
                    label = { Text("Time Out (HH:MM)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("time_out_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = actions.onSubmitTimeOut,
                    enabled = !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("time_out_button")
                ) {
                    Text(if (state.isSaving) "Saving..." else "Time Out")
                }
            }
        } else if (today?.log?.status == "completed") {
            SessionCard(
                title = "Today is Logged",
                subtitle = "${today.log.timeIn} to ${today.log.timeOut ?: "-"} · " +
                    "${today.log.hoursRendered} h rendered."
            ) {}
        } else {
            SessionCard(title = "Time In", subtitle = "Record today's shift start.") {
                OutlinedTextField(
                    value = state.logDate,
                    onValueChange = actions.onLogDateChange,
                    label = { Text("Log Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("time_log_date")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.timeIn,
                    onValueChange = actions.onTimeInChange,
                    label = { Text("Time In (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("time_in_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.breakMinutes,
                    onValueChange = actions.onBreakChange,
                    label = { Text("Break Minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("break_minutes_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = actions.onSubmitTimeIn,
                    enabled = !state.isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("time_in_button")
                ) {
                    Text(if (state.isSaving) "Saving..." else "Time In")
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Log History",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.from,
                onValueChange = actions.onFromChange,
                label = { Text("From") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_from")
            )
            OutlinedTextField(
                value = state.to,
                onValueChange = actions.onToChange,
                label = { Text("To") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("history_to")
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = actions.onApplyFilters) {
            Text("Apply Filters")
        }
        Spacer(modifier = Modifier.height(4.dp))

        if (state.logs.isEmpty()) {
            Text(
                text = "No time logs yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            state.logs.forEach { log ->
                LogHistoryRow(
                    log = log,
                    onEdit = { editingLog = log },
                    onDelete = { deletingLog = log }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (state.hasMore) {
                OutlinedButton(
                    onClick = actions.onLoadMore,
                    enabled = !state.isLoadingMore,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isLoadingMore) "Loading..." else "Load More Logs")
                }
            }
        }
    }

    editingLog?.let { log ->
        EditLogDialog(
            log = log,
            onDismiss = { editingLog = null },
            onConfirm = { date, timeIn, timeOut, breakMinutes ->
                actions.onUpdateLog(log.logId, date, timeIn, timeOut, breakMinutes)
                editingLog = null
            }
        )
    }

    deletingLog?.let { log ->
        AlertDialog(
            onDismissRequest = { deletingLog = null },
            title = { Text("Delete time log?") },
            text = { Text("Delete the time log for ${log.logDate}? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        actions.onDeleteLog(log)
                        deletingLog = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingLog = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SessionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun LogHistoryRow(log: LogDto, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.logDate,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (log.status == "completed") "Completed" else "In progress",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${log.timeIn} to ${log.timeOut ?: "-"} · ${log.hoursRendered} h · " +
                    "break ${log.breakMinutes} min",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row {
                TextButton(onClick = onEdit) {
                    Text("Edit")
                }
                TextButton(onClick = onDelete) {
                    Text("Delete")
                }
            }
        }
    }
}

@Composable
private fun EditLogDialog(
    log: LogDto,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String?, String) -> Unit
) {
    var logDate by remember(log.logId) { mutableStateOf(log.logDate) }
    var timeIn by remember(log.logId) { mutableStateOf(log.timeIn) }
    var timeOut by remember(log.logId) { mutableStateOf(log.timeOut ?: "") }
    var breakMinutes by remember(log.logId) { mutableStateOf(log.breakMinutes.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Time Log") },
        text = {
            Column {
                OutlinedTextField(
                    value = logDate,
                    onValueChange = { logDate = it },
                    label = { Text("Log Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = timeIn,
                    onValueChange = { timeIn = it },
                    label = { Text("Time In (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = timeOut,
                    onValueChange = { timeOut = it },
                    label = { Text("Time Out (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = breakMinutes,
                    onValueChange = { breakMinutes = it },
                    label = { Text("Break Minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(logDate, timeIn, timeOut.trim().ifBlank { null }, breakMinutes)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
