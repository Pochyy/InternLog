package com.internlog.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ResetPasswordUiState(
    val token: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val showPassword: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

class ResetPasswordViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(ResetPasswordUiState())
    val state: StateFlow<ResetPasswordUiState> = _state.asStateFlow()

    fun applyInitialToken(token: String) {
        if (token.isBlank()) return
        _state.update { current ->
            if (current.token.isNotBlank()) current else current.copy(token = token)
        }
    }

    fun onTokenChange(value: String) {
        _state.update { it.copy(token = value, error = null) }
    }

    fun onNewPasswordChange(value: String) {
        _state.update { it.copy(newPassword = value, error = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _state.update { it.copy(confirmPassword = value, error = null) }
    }

    fun toggleShowPassword() {
        _state.update { it.copy(showPassword = !it.showPassword) }
    }

    fun submit(onSuccess: () -> Unit) {
        val current = _state.value
        if (current.isLoading) return

        if (current.token.isBlank()) {
            _state.update { it.copy(error = "Paste the recovery token from the reset link.") }
            return
        }
        if (current.newPassword.length < 6) {
            _state.update { it.copy(error = "New password must be at least 6 characters long.") }
            return
        }
        if (current.newPassword != current.confirmPassword) {
            _state.update { it.copy(error = "Passwords do not match.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            authRepository.resetPassword(
                token = current.token,
                newPassword = current.newPassword,
                confirmPassword = current.confirmPassword
            )
                .onSuccess { message ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            successMessage =
                                message ?: "Password reset successfully. Sign in with your new password."
                        )
                    }
                    onSuccess()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Unable to reset your password."
                        )
                    }
                }
        }
    }
}
