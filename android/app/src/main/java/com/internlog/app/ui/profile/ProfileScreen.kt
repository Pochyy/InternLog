package com.internlog.app.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.internlog.app.ui.auth.ErrorBanner

data class ProfileActions(
    val onAccountSecurity: () -> Unit = {},
    val onFullNameChange: (String) -> Unit = {},
    val onEmailChange: (String) -> Unit = {},
    val onStudentIdChange: (String) -> Unit = {},
    val onContactNumberChange: (String) -> Unit = {},
    val onAcademicProgramChange: (String) -> Unit = {},
    val onSaveProfile: () -> Unit = {},
    val onCurrentPasswordChange: (String) -> Unit = {},
    val onNewPasswordChange: (String) -> Unit = {},
    val onConfirmPasswordChange: (String) -> Unit = {},
    val onChangePassword: () -> Unit = {},
    val onLogout: () -> Unit = {}
)

@Composable
fun ProfileScreen(
    factory: ViewModelProvider.Factory,
    contentPadding: PaddingValues,
    onAccountSecurity: () -> Unit = {},
    onLoggedOut: () -> Unit
) {
    val viewModel: ProfileViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    ProfileContent(
        state = state,
        contentPadding = contentPadding,
        actions = ProfileActions(
            onAccountSecurity = onAccountSecurity,
            onFullNameChange = viewModel::onFullNameChange,
            onEmailChange = viewModel::onEmailChange,
            onStudentIdChange = viewModel::onStudentIdChange,
            onContactNumberChange = viewModel::onContactNumberChange,
            onAcademicProgramChange = viewModel::onAcademicProgramChange,
            onSaveProfile = viewModel::saveProfile,
            onCurrentPasswordChange = viewModel::onCurrentPasswordChange,
            onNewPasswordChange = viewModel::onNewPasswordChange,
            onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
            onChangePassword = viewModel::changePassword,
            onLogout = { viewModel.logout(onLoggedOut) }
        )
    )
}

@Composable
fun ProfileContent(
    state: ProfileUiState,
    actions: ProfileActions,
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

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Student Profile",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.fullName,
                    onValueChange = actions.onFullNameChange,
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_full_name")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.email,
                    readOnly = true,
                    onValueChange = actions.onEmailChange,
                    label = { Text("Email Address") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.studentIdNumber,
                    onValueChange = actions.onStudentIdChange,
                    label = { Text("Student ID Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.contactNumber,
                    onValueChange = actions.onContactNumberChange,
                    label = { Text("Contact Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.academicProgram,
                    onValueChange = actions.onAcademicProgramChange,
                    label = { Text("Academic Program") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = actions.onSaveProfile,
                    enabled = !state.isSavingProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_save")
                ) {
                    Text(if (state.isSavingProfile) "Saving..." else "Save Profile")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Button(onClick = actions.onAccountSecurity) { Text("Manage email and Google linking") }
                Text(
                    text = "Change Password",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Changing your password refreshes your session token automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = state.currentPassword,
                    onValueChange = actions.onCurrentPasswordChange,
                    label = { Text("Current Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_current")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.newPassword,
                    onValueChange = actions.onNewPasswordChange,
                    label = { Text("New Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_new")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = state.confirmPassword,
                    onValueChange = actions.onConfirmPasswordChange,
                    label = { Text("Confirm New Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_confirm")
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = actions.onChangePassword,
                    enabled = !state.isChangingPassword,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_save")
                ) {
                    Text(if (state.isChangingPassword) "Updating..." else "Change Password")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = actions.onLogout,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_logout")
        ) {
            Text("Logout")
        }
    }
}
