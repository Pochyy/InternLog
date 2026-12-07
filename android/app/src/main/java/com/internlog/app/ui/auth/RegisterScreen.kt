package com.internlog.app.ui.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun RegisterScreen(
    factory: ViewModelProvider.Factory,
    onRegistered: () -> Unit,
    onBackToLogin: () -> Unit
) {
    val viewModel: RegisterViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    RegisterContent(
        state = state,
        onFullNameChange = viewModel::onFullNameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onTogglePassword = viewModel::toggleShowPassword,
        onSubmit = { viewModel.submit(onRegistered) },
        onBackToLogin = onBackToLogin
    )
}

@Composable
fun RegisterContent(
    state: RegisterUiState,
    onFullNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onBackToLogin: () -> Unit
) {
    AuthScaffold(
        title = "Create Your Account",
        subtitle = "Set up your OJT student workspace in a minute."
    ) {
        ErrorBanner(state.error)

        OutlinedTextField(
            value = state.fullName,
            onValueChange = onFullNameChange,
            label = { Text("Full Name") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("register_full_name")
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = { Text("Email Address") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("register_email")
        )
        Spacer(modifier = Modifier.height(12.dp))

        AuthPasswordField(
            value = state.password,
            onValueChange = onPasswordChange,
            visible = state.showPassword,
            onToggleVisibility = onTogglePassword,
            testTag = "register_password",
            label = "Password (minimum 6 characters)"
        )
        Spacer(modifier = Modifier.height(12.dp))

        AuthPasswordField(
            value = state.confirmPassword,
            onValueChange = onConfirmPasswordChange,
            visible = state.showPassword,
            onToggleVisibility = onTogglePassword,
            testTag = "register_confirm",
            label = "Confirm Password"
        )
        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onSubmit,
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("register_submit")
        ) {
            Text(if (state.isLoading) "Creating Account..." else "Create Account")
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onBackToLogin) {
            Text("Already have an account? Sign in")
        }
    }
}
