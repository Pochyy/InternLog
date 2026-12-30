package com.internlog.app.ui.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.internlog.app.data.AuthRepository
import com.internlog.app.data.UserDto
import kotlinx.coroutines.launch

@Composable
fun AccountSecurityScreen(repository: AuthRepository, onVerified: () -> Unit, onLogout: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var user by remember { mutableStateOf<UserDto?>(null) }
    var code by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true; error = null; notice = null
            try { action() } catch (e: Exception) { error = e.message ?: "Request failed." }
            finally { busy = false }
        }
    }
    LaunchedEffect(Unit) {
        busy = true
        repository.me().onSuccess { user = it.user }.onFailure { error = it.message }
        busy = false
    }
    AuthScaffold(title = "Account security", subtitle = "Verify your email before accessing your internship records.") {
        ErrorBanner(error)
        notice?.let { Text(it) }
        user?.let { record ->
            Text("Email: ${record.email}")
            if (!record.emailVerified) Button(enabled = !busy, onClick = { runAction {
                repository.resendVerification().getOrThrow(); notice = "Check email; wait one minute before resending."
            } }) { Text("Resend code") }
            OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Emailed code") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && code.isNotBlank(), onClick = { runAction {
                repository.verifyEmail(code).getOrThrow(); code = ""; onVerified()
            } }) { Text("Verify email") }
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("New email address") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && email.isNotBlank(), onClick = { runAction {
                repository.requestEmailChange(email).getOrThrow(); notice = "Check the new address and enter its code above."
            } }) { Text("Request email change") }
            if (record.emailVerified) {
                if (!record.googleLinked) Button(enabled = !busy, onClick = { runAction {
                    val token = GoogleSignInClient.requestIdToken(context).getOrThrow()
                    user = repository.linkGoogle(token).getOrThrow().user; notice = "Google linked."
                } }) { Text("Link Google") }
                if (record.googleLinked && record.passwordState != "ENABLED") {
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Optional new password") }, visualTransformation = PasswordVisualTransformation())
                    Button(enabled = !busy && password.length >= 6, onClick = { runAction {
                        user = repository.enablePassword(password).getOrThrow().user; password = ""; notice = "Password login enabled."
                    } }) { Text("Enable password") }
                }
                TextButton(onClick = onVerified) { Text("Return to dashboard") }
            }
        }
        if (user == null) TextButton(enabled = !busy, onClick = { runAction { user = repository.me().getOrThrow().user } }) { Text("Retry loading account") }
        TextButton(onClick = onLogout) { Text("Sign out") }
    }
}