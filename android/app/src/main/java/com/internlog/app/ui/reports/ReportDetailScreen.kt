package com.internlog.app.ui.reports

import android.content.Intent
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.internlog.app.ui.auth.ErrorBanner
import com.internlog.app.ui.formatHours

data class ReportDetailActions(
    val onRefreshSources: () -> Unit = {},
    val onSummaryChange: (String) -> Unit = {},
    val onGenerateAiSummary: () -> Unit = {},
    val onSaveSummary: () -> Unit = {},
    val onDownloadPdf: () -> Unit = {},
    val onBack: () -> Unit = {}
)

@Composable
fun ReportDetailScreen(
    factory: ViewModelProvider.Factory,
    weekStart: String,
    onBack: () -> Unit
) {
    val viewModel: ReportDetailViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(weekStart) {
        viewModel.initialize(weekStart)
    }

    ReportDetailContent(
        state = state,
        actions = ReportDetailActions(
            onRefreshSources = viewModel::refreshSources,
            onSummaryChange = viewModel::onSummaryChange,
            onGenerateAiSummary = viewModel::generateAiSummary,
            onSaveSummary = viewModel::saveSummary,
            onDownloadPdf = {
                viewModel.downloadPdf { intent: Intent ->
                    context.startActivity(Intent.createChooser(intent, "Share weekly report"))
                }
            },
            onBack = onBack
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDetailContent(
    state: ReportDetailUiState,
    actions: ReportDetailActions
) {
    val detail = state.detail
    val savedReport = detail?.savedReport

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = detail?.let { "Week ${it.weekNumber}" } ?: "Weekly Report",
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
            if (detail?.stale == true) Text("Saved report needs review before PDF export.")
            TextButton(onClick = actions.onRefreshSources) { Text("Refresh sources (keep draft)") }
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

            if (detail == null) {
                Text("Weekly report unavailable.")
                return@Column
            }

            Text(
                text = "${detail.weekStart} to ${detail.weekEnd}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${formatHours(detail.totalHours)} rendered hours",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Daily Logs",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (detail.dailyRows.isEmpty()) {
                        Text(
                            text = "No completed time logs or journal entries for this week.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        detail.dailyRows.forEach { row ->
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    text = "${row.date} (${row.day ?: "-"})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "In ${row.timeIn ?: "-"} · Out ${row.timeOut ?: "-"} · " +
                                        "Break ${row.breakMinutes ?: 0} min · " +
                                        "${row.hours ?: "-"} h",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Weekly Summary",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    if (state.aiDraftNotice) {
                        Text(
                            text = "AI draft — review and edit before saving. Nothing is saved yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    OutlinedTextField(
                        value = state.summary,
                        onValueChange = actions.onSummaryChange,
                        label = { Text("Summary") },
                        minLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("report_summary")
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = actions.onGenerateAiSummary,
                        enabled = !state.isPolishing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("report_ai")
                    ) {
                        Text(
                            if (state.isPolishing) "Generating AI Summary..." else "Generate AI Summary"
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = actions.onSaveSummary,
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("report_save")
                    ) {
                        Text(if (state.isSaving) "Saving..." else "Save Summary")
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = actions.onDownloadPdf,
                        enabled = savedReport != null && detail?.stale != true && !state.isDownloading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_download")
                    ) {
                        Text(if (state.isDownloading) "Preparing PDF..." else "Download / Share PDF")
                    }

                    if (savedReport == null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Save the summary before downloading the PDF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Daily Journal Excerpts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    if (detail.journalExcerpts.isEmpty()) {
                        Text(
                            text = "No journal entries for this week.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        detail.journalExcerpts.forEach { entry ->
                            Text(
                                text = entry.entryDate,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = entry.excerpt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (savedReport != null) {
                        "Saved report: ${savedReport.reportId}"
                    } else {
                        "This week has no saved report yet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
