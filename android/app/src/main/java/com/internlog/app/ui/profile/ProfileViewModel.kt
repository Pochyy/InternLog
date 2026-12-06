package com.internlog.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.AuthRepository
import com.internlog.app.data.ProfileRepository
import com.internlog.app.data.UserProfileUpdateRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = true,
    val isSavingProfile: Boolean = false,
    val isChangingPassword: Boolean = false,
    val fullName: String = "",
    val email: String = "",
    val studentIdNumber: String = "",
    val contactNumber: String = "",
    val academicProgram: String = "",
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val error: String? = null,
    val message: String? = null
)

class ProfileViewModel(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            profileRepository.getUserProfile()
                .onSuccess { data ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            fullName = data.user.fullName,
                            email = data.user.email,
                            studentIdNumber = data.user.studentIdNumber.orEmpty(),
                            contactNumber = data.user.contactNumber.orEmpty(),
                            academicProgram = data.user.academicProgram.orEmpty()
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Unable to load your profile."
                        )
                    }
                }
        }
    }

    fun onFullNameChange(value: String) {
        _state.update { it.copy(fullName = value, error = null, message = null) }
    }

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value, error = null, message = null) }
    }

    fun onStudentIdChange(value: String) {
        _state.update { it.copy(studentIdNumber = value, error = null, message = null) }
    }

    fun onContactNumberChange(value: String) {
        _state.update { it.copy(contactNumber = value, error = null, message = null) }
    }

    fun onAcademicProgramChange(value: String) {
        _state.update { it.copy(academicProgram = value, error = null, message = null) }
    }

    fun onCurrentPasswordChange(value: String) {
        _state.update { it.copy(currentPassword = value, error = null, message = null) }
    }

    fun onNewPasswordChange(value: String) {
        _state.update { it.copy(newPassword = value, error = null, message = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _state.update { it.copy(confirmPassword = value, error = null, message = null) }
    }

    fun saveProfile() {
        val current = _state.value
        if (current.isSavingProfile) return

        val validationError = when {
            current.fullName.trim().length < 2 -> "Full name must be at least 2 characters long."
            !current.email.trim().contains("@") -> "Enter a valid email address."
            else -> null
        }

        if (validationError != null) {
            _state.update { it.copy(error = validationError) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSavingProfile = true, error = null, message = null) }

            profileRepository.updateUserProfile(
                UserProfileUpdateRequest(
                    fullName = current.fullName.trim(),
                    email = current.email.trim().lowercase(),
                    studentIdNumber = current.studentIdNumber.trim().ifBlank { null },
                    contactNumber = current.contactNumber.trim().ifBlank { null },
                    academicProgram = current.academicProgram.trim().ifBlank { null }
                )
            )
                .onSuccess { user ->
                    _state.update {
                        it.copy(
                            isSavingProfile = false,
                            fullName = user.fullName,
                            email = user.email,
                            message = "Student profile updated."
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSavingProfile = false,
                            error = error.message ?: "Unable to update your profile."
                        )
                    }
                }
        }
    }

    fun changePassword() {
        val current = _state.value
        if (current.isChangingPassword) return

        val validationError = when {
            current.currentPassword.isBlank() -> "Enter your current password."
            current.newPassword.length < 6 -> "New password must be at least 6 characters long."
            current.newPassword != current.confirmPassword -> "New passwords do not match."
            else -> null
        }

        if (validationError != null) {
            _state.update { it.copy(error = validationError) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isChangingPassword = true, error = null, message = null) }

            authRepository.changePassword(
                currentPassword = current.currentPassword,
                newPassword = current.newPassword,
                confirmPassword = current.confirmPassword
            )
                .onSuccess {
                    _state.update {
                        it.copy(
                            isChangingPassword = false,
                            currentPassword = "",
                            newPassword = "",
                            confirmPassword = "",
                            message = "Password changed. Your session token was refreshed."
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isChangingPassword = false,
                            error = error.message ?: "Unable to change your password."
                        )
                    }
                }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onLoggedOut()
        }
    }
}
