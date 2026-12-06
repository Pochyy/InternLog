package com.internlog.app.ui.dashboard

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.internlog.app.data.MetricsDto
import com.internlog.app.ui.auth.ErrorBanner

@Composable
fun DashboardScreen(
    factory: ViewModelProvider.Factory,
    contentPadding: PaddingValues,
    onOpenOjtSetup: () -> Unit
) {
    val viewModel: DashboardViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    DashboardContent(
        state = state,
        contentPadding = contentPadding,
        onRefresh = viewModel::refresh,
        onOpenOjtSetup = onOpenOjtSetup
    )
}

@Composable
fun DashboardContent(
    state: DashboardUiState,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onRefresh: () -> Unit = {},
    onOpenOjtSetup: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        ErrorBanner(state.error)

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Hi, ${state.userName.ifBlank { "Student" }}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onRefresh, modifier = Modifier.testTag("dashboard_refresh")) {
                Text(if (state.isRefreshing) "Refreshing..." else "Refresh")
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Here is your OJT progress at a glance.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        val metrics = state.metrics ?: MetricsDto()

        if (!metrics.profileConfigured) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Set up your OJT profile",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add your host company, required hours, official start date, and working days to start tracking.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onOpenOjtSetup,
                        modifier = Modifier.testTag("dashboard_setup_cta")
                    ) {
                        Text("Configure OJT Profile")
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                label = "Rendered",
                value = "${metrics.renderedHours} h",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "Required",
                value = "${metrics.requiredHours} h",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                label = "Remaining",
                value = "${metrics.remainingHours} h",
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                label = "Completed days",
                value = metrics.completedDays.toString(),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "OJT Progress",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = {
                        (metrics.completionPercentage / 100.0)
                            .toFloat()
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${metrics.completionPercentage}% complete",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Forecast completion: " +
                        (metrics.estimatedCompletionDate ?: "Not enough data"),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Average daily hours: ${metrics.averageDailyHours}",
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(
                    onClick = onOpenOjtSetup,
                    modifier = Modifier.testTag("dashboard_edit_setup")
                ) {
                    Text(
                        if (metrics.profileConfigured) "Edit OJT Setup" else "Configure OJT Setup"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = todayStatus(state),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun todayStatus(state: DashboardUiState): String {
    val today = state.today ?: return "No time log loaded yet."
    val active = today.activeSession

    if (active != null) {
        return "Session in progress since ${active.timeIn}."
    }

    val log = today.log
    if (log != null && log.status == "completed") {
        return "Logged ${log.timeIn} to ${log.timeOut ?: "-"} (${log.hoursRendered} h)."
    }

    return "No time log for ${today.date} yet."
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
