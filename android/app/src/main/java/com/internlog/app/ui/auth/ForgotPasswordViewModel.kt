package com.internlog.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.AuthRepository
import com.internlog.app.data.DevResetDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForgotPasswordUiState(
    val email: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val devReset: DevResetDto? = null
)

class ForgotPasswordViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(ForgotPasswordUiState())
    val state: StateFlow<ForgotPasswordUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value, error = null) }
    }

    fun submit() {
        val current = _state.value
        if (current.isLoading) return

        if (current.email.isBlank()) {
            _state.update { it.copy(error = "Enter your registered email address.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, devReset = null) }

            authRepository.forgotPassword(current.email)
                .onSuccess { data ->
                    _state.update {
                        it.copy(isLoading = false, devReset = data.devReset, error = null)
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Unable to start password recovery."
                        )
                    }
                }
        }
    }
}
