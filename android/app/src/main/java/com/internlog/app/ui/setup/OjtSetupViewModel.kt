package com.internlog.app.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.ProfileRepository
import com.internlog.app.data.ProfileUpsertRequest
import com.internlog.app.ui.isValidDateInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val VALID_WORKING_DAYS = listOf(
    "Monday",
    "Tuesday",
    "Wednesday",
    "Thursday",
    "Friday",
    "Saturday",
    "Sunday"
)

private val DEFAULT_WORKING_DAYS = setOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday")

data class OjtSetupUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val companyName: String = "",
    val requiredHours: String = "486",
    val startDate: String = "",
    val workingDays: Set<String> = DEFAULT_WORKING_DAYS,
    val existingProfile: Boolean = false,
    val error: String? = null
)

class OjtSetupViewModel(private val profileRepository: ProfileRepository) : ViewModel() {
    private val _state = MutableStateFlow(OjtSetupUiState())
    val state: StateFlow<OjtSetupUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            profileRepository.getProfile()
                .onSuccess { data ->
                    val profile = data.ojtProfile
                    val workingDays = profile?.workingDays
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        ?.toSet()

                    _state.update { current ->
                        current.copy(
                            isLoading = false,
                            companyName = profile?.companyName ?: current.companyName,
                            requiredHours = profile?.requiredHours?.let { hours ->
                                if (hours % 1.0 == 0.0) hours.toInt().toString() else hours.toString()
                            } ?: current.requiredHours,
                            startDate = profile?.startDate ?: current.startDate,
                            workingDays = if (workingDays.isNullOrEmpty()) {
                                current.workingDays
                            } else {
                                workingDays
                            },
                            existingProfile = profile != null
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Unable to load your OJT profile."
                        )
                    }
                }
        }
    }

    fun onCompanyNameChange(value: String) {
        _state.update { it.copy(companyName = value, error = null) }
    }

    fun onRequiredHoursChange(value: String) {
        _state.update { it.copy(requiredHours = value, error = null) }
    }

    fun onStartDateChange(value: String) {
        _state.update { it.copy(startDate = value, error = null) }
    }

    fun toggleWorkingDay(day: String) {
        _state.update { current ->
            val next = if (current.workingDays.contains(day)) {
                current.workingDays - day
            } else {
                current.workingDays + day
            }
            current.copy(workingDays = next, error = null)
        }
    }

    fun save(onSaved: () -> Unit) {
        val current = _state.value
        if (current.isSaving) return

        val company = current.companyName.trim()
        val hours = current.requiredHours.trim().toDoubleOrNull()
        val startDate = current.startDate.trim()

        val validationError = when {
            company.length < 2 -> "Host company name must be at least 2 characters long."
            hours == null || hours <= 0 || hours > 2000 ->
                "Required hours must be a number between 1 and 2000."
            !isValidDateInput(startDate) -> "Start date must use YYYY-MM-DD."
            current.workingDays.isEmpty() -> "Select at least one working day."
            else -> null
        }

        if (validationError != null) {
            _state.update { it.copy(error = validationError) }
            return
        }

        val workingDays = VALID_WORKING_DAYS.filter { current.workingDays.contains(it) }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }

            profileRepository.saveProfile(
                ProfileUpsertRequest(
                    companyName = company,
                    requiredHours = hours!!,
                    startDate = startDate,
                    workingDays = workingDays.joinToString(",")
                )
            )
                .onSuccess {
                    _state.update { state -> state.copy(isSaving = false, existingProfile = true) }
                    onSaved()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = error.message ?: "Unable to save your OJT profile."
                        )
                    }
                }
        }
    }
}
