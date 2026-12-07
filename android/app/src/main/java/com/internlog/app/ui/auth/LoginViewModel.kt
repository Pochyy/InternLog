package com.internlog.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.BuildConfig
import com.internlog.app.data.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val showPassword: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val googleAvailable: Boolean =
        BuildConfig.GOOGLE_ANDROID_CLIENT_ID.isNotBlank() &&
            BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()
)

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value, error = null) }
    }

    fun onPasswordChange(value: String) {
        _state.update { it.copy(password = value, error = null) }
    }

    fun toggleShowPassword() {
        _state.update { it.copy(showPassword = !it.showPassword) }
    }

    fun onGoogleIdToken(idToken: String, onSuccess: () -> Unit) {
        if (_state.value.isLoading) return

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            authRepository.signInWithGoogle(idToken)
                .onSuccess {
                    _state.update { state -> state.copy(isLoading = false) }
                    onSuccess()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Google sign-in failed. Please try again."
                        )
                    }
                }
        }
    }

    fun reportGoogleError(message: String) {
        _state.update { it.copy(isLoading = false, error = message) }
    }

    fun submit(onSuccess: () -> Unit) {
        val current = _state.value
        if (current.isLoading) return

        if (current.email.isBlank() || current.password.isBlank()) {
            _state.update { it.copy(error = "Enter your email address and password.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            authRepository.login(current.email, current.password)
                .onSuccess {
                    _state.update { state -> state.copy(isLoading = false) }
                    onSuccess()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Sign-in failed. Please try again."
                        )
                    }
                }
        }
    }
}
