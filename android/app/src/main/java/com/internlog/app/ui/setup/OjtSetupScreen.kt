package com.internlog.app.ui.setup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.internlog.app.ui.auth.ErrorBanner

@Composable
fun OjtSetupScreen(
    factory: ViewModelProvider.Factory,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val viewModel: OjtSetupViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    OjtSetupContent(
        state = state,
        onCompanyNameChange = viewModel::onCompanyNameChange,
        onRequiredHoursChange = viewModel::onRequiredHoursChange,
        onStartDateChange = viewModel::onStartDateChange,
        onToggleWorkingDay = viewModel::toggleWorkingDay,
        onSave = { viewModel.save(onSaved) },
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OjtSetupContent(
    state: OjtSetupUiState,
    onCompanyNameChange: (String) -> Unit,
    onRequiredHoursChange: (String) -> Unit,
    onStartDateChange: (String) -> Unit,
    onToggleWorkingDay: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state.existingProfile) "Edit OJT Setup" else "OJT Setup",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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

            if (state.isLoading) {
                CircularProgressIndicator()
                return@Column
            }

            Text(
                text = "Placement details",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "These values drive your progress metrics, weekly reports, and reminders.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = state.companyName,
                onValueChange = onCompanyNameChange,
                label = { Text("Host Company") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ojt_company")
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.requiredHours,
                onValueChange = onRequiredHoursChange,
                label = { Text("Total Required Hours") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ojt_hours")
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.startDate,
                onValueChange = onStartDateChange,
                label = { Text("Official Start Date (YYYY-MM-DD)") },
                singleLine = true,
                placeholder = { Text("2026-11-02") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ojt_start_date")
            )
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Working days",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))

            VALID_WORKING_DAYS.forEach { day ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ojt_day_$day"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.workingDays.contains(day),
                        onCheckedChange = { onToggleWorkingDay(day) }
                    )
                    Text(day, style = MaterialTheme.typography.bodyLarge)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ojt_save")
            ) {
                Text(if (state.isSaving) "Saving..." else "Save OJT Profile")
            }
        }
    }
}
