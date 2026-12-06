package com.internlog.app.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.ReportRepository
import com.internlog.app.data.WeekDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReportsUiState(
    val isLoading: Boolean = true,
    val weeks: List<WeekDto> = emptyList(),
    val error: String? = null
)

class ReportsViewModel(private val reportRepository: ReportRepository) : ViewModel() {
    private val _state = MutableStateFlow(ReportsUiState())
    val state: StateFlow<ReportsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            reportRepository.weeks()
                .onSuccess { data ->
                    _state.update { it.copy(isLoading = false, weeks = data.weeks) }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Unable to load weekly reports."
                        )
                    }
                }
        }
    }
}
