package com.internlog.app.ui.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun ResetPasswordScreen(
    factory: ViewModelProvider.Factory,
    initialToken: String,
    onResetComplete: () -> Unit,
    onBackToLogin: () -> Unit
) {
    val viewModel: ResetPasswordViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(initialToken) {
        viewModel.applyInitialToken(initialToken)
    }

    ResetPasswordContent(
        state = state,
        onTokenChange = viewModel::onTokenChange,
        onNewPasswordChange = viewModel::onNewPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onTogglePassword = viewModel::toggleShowPassword,
        onSubmit = { viewModel.submit(onResetComplete) },
        onBackToLogin = onBackToLogin
    )
}

@Composable
fun ResetPasswordContent(
    state: ResetPasswordUiState,
    onTokenChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onBackToLogin: () -> Unit
) {
    AuthScaffold(
        title = "Reset Password",
        subtitle = "Paste your recovery token and choose a new password."
    ) {
        ErrorBanner(state.error)

        OutlinedTextField(
            value = state.token,
            onValueChange = onTokenChange,
            label = { Text("Recovery Token") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reset_token")
        )
        Spacer(modifier = Modifier.height(12.dp))

        AuthPasswordField(
            value = state.newPassword,
            onValueChange = onNewPasswordChange,
            visible = state.showPassword,
            onToggleVisibility = onTogglePassword,
            testTag = "reset_password",
            label = "New Password (minimum 6 characters)"
        )
        Spacer(modifier = Modifier.height(12.dp))

        AuthPasswordField(
            value = state.confirmPassword,
            onValueChange = onConfirmPasswordChange,
            visible = state.showPassword,
            onToggleVisibility = onTogglePassword,
            testTag = "reset_confirm",
            label = "Confirm New Password"
        )
        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onSubmit,
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("reset_submit")
        ) {
            Text(if (state.isLoading) "Resetting..." else "Reset Password")
        }

        state.successMessage?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(message)
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onBackToLogin) {
            Text("Back to sign in")
        }
    }
}
