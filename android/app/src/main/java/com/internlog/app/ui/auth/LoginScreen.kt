package com.internlog.app.ui.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import android.app.Activity
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    factory: ViewModelProvider.Factory,
    onLoggedIn: () -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: () -> Unit
) {
    val viewModel: LoginViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    val activityContext = LocalContext.current as? Activity
    val scope = rememberCoroutineScope()

    LoginContent(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onTogglePassword = viewModel::toggleShowPassword,
        onSubmit = { viewModel.submit(onLoggedIn) },
        onRegister = onRegister,
        onForgotPassword = onForgotPassword,
        onGoogleSignIn = if (state.googleAvailable && activityContext != null) {
            {
                scope.launch {
                    GoogleSignInClient.requestIdToken(activityContext)
                        .onSuccess { token -> viewModel.onGoogleIdToken(token, onLoggedIn) }
                        .onFailure { error ->
                            viewModel.reportGoogleError(
                                error.message ?: "Google sign-in failed. Please try again."
                            )
                        }
                }
            }
        } else {
            null
        }
    )
}

@Composable
fun LoginContent(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onSubmit: () -> Unit,
    onRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    onGoogleSignIn: (() -> Unit)? = null
) {
    AuthScaffold(
        title = "Welcome Back",
        subtitle = "Sign in to continue tracking your OJT hours."
    ) {
        ErrorBanner(state.error)

        OutlinedTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = { Text("Email Address") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_email")
        )
        Spacer(modifier = Modifier.height(12.dp))

        AuthPasswordField(
            value = state.password,
            onValueChange = onPasswordChange,
            visible = state.showPassword,
            onToggleVisibility = onTogglePassword,
            testTag = "login_password"
        )
        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onSubmit,
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("login_submit")
        ) {
            Text(if (state.isLoading) "Signing In..." else "Sign In")
        }

        if (state.googleAvailable && onGoogleSignIn != null) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onGoogleSignIn,
                enabled = !state.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("login_google")
            ) {
                Text("Continue with Google")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onForgotPassword) {
            Text("Forgot your password?")
        }
        TextButton(onClick = onRegister) {
            Text("New to InternLog? Create an account")
        }
    }
}
