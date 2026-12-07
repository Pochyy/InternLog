package com.internlog.app.ui.timelogs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.LogDto
import com.internlog.app.data.LogRepository
import com.internlog.app.data.MetricsDto
import com.internlog.app.data.TodayData
import com.internlog.app.ui.isValidDateInput
import com.internlog.app.ui.isValidTimeInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TimeLogsUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val isSaving: Boolean = false,
    val today: TodayData? = null,
    val logs: List<LogDto> = emptyList(),
    val summary: MetricsDto? = null,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val from: String = "",
    val to: String = "",
    val logDate: String = "",
    val timeIn: String = "08:00",
    val timeOut: String = "17:00",
    val breakMinutes: String = "60",
    val error: String? = null,
    val message: String? = null
)

class TimeLogsViewModel(private val logRepository: LogRepository) : ViewModel() {
    private val _state = MutableStateFlow(TimeLogsUiState())
    val state: StateFlow<TimeLogsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            val from = _state.value.from.trim().ifBlank { null }
            val to = _state.value.to.trim().ifBlank { null }

            val todayResult = logRepository.today()
            val logsResult = logRepository.list(from = from, to = to, page = 1, limit = 50)
            val summaryResult = logRepository.summary()

            _state.update { current ->
                val date = todayResult.getOrNull()?.date
                current.copy(
                    isLoading = false,
                    today = todayResult.getOrNull() ?: current.today,
                    logs = logsResult.getOrNull()?.logs ?: current.logs,
                    page = 1,
                    hasMore = logsResult.getOrNull()?.pagination?.hasMore ?: false,
                    summary = summaryResult.getOrNull() ?: current.summary,
                    logDate = if (current.logDate.isBlank() && date != null) date else current.logDate,
                    error = todayResult.exceptionOrNull()?.message
                        ?: logsResult.exceptionOrNull()?.message
                )
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (!current.hasMore || current.isLoadingMore || current.isLoading) return

        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true, error = null) }
            val nextPage = current.page + 1
            val from = current.from.trim().ifBlank { null }
            val to = current.to.trim().ifBlank { null }

            val result = logRepository.list(from = from, to = to, page = nextPage, limit = 50)

            result.onSuccess { data ->
                _state.update { state ->
                    state.copy(
                        isLoadingMore = false,
                        logs = state.logs + data.logs,
                        page = nextPage,
                        hasMore = data.pagination?.hasMore ?: false
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(isLoadingMore = false, error = error.message) }
            }
        }
    }

    fun onLogDateChange(value: String) {
        _state.update { it.copy(logDate = value, error = null) }
    }

    fun onTimeInChange(value: String) {
        _state.update { it.copy(timeIn = value, error = null) }
    }

    fun onTimeOutChange(value: String) {
        _state.update { it.copy(timeOut = value, error = null) }
    }

    fun onBreakMinutesChange(value: String) {
        _state.update { it.copy(breakMinutes = value, error = null) }
    }

    fun onFromChange(value: String) {
        _state.update { it.copy(from = value, error = null) }
    }

    fun onToChange(value: String) {
        _state.update { it.copy(to = value, error = null) }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null, error = null) }
    }

    fun submitTimeIn() {
        val current = _state.value
        if (current.isSaving) return

        val breakMinutes = current.breakMinutes.trim().toIntOrNull()
        val validationError = when {
            !isValidDateInput(current.logDate) -> "Log date must use YYYY-MM-DD."
            !isValidTimeInput(current.timeIn) -> "Time In must use 24-hour HH:MM."
            breakMinutes == null || breakMinutes !in 0..480 ->
                "Break minutes must be between 0 and 480."
            else -> null
        }

        if (validationError != null) {
            _state.update { it.copy(error = validationError) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, message = null) }

            logRepository.timeIn(
                logDate = current.logDate.trim(),
                timeIn = current.timeIn.trim(),
                breakMinutes = breakMinutes!!
            )
                .onSuccess { data ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            message = "Time In recorded.",
                            summary = data.metrics ?: it.summary
                        )
                    }
                    refresh()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = error.message ?: "Unable to record Time In."
                        )
                    }
                }
        }
    }

    fun submitTimeOut() {
        val current = _state.value
        if (current.isSaving) return

        val activeSession = current.today?.activeSession
        if (activeSession == null) {
            _state.update { it.copy(error = "There is no active session to complete.") }
            return
        }

        if (!isValidTimeInput(current.timeOut)) {
            _state.update { it.copy(error = "Time Out must use 24-hour HH:MM.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, message = null) }

            logRepository.timeOut(activeSession.logId, current.timeOut.trim())
                .onSuccess { data ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            message = "Time Out recorded.",
                            summary = data.metrics ?: it.summary
                        )
                    }
                    refresh()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = error.message ?: "Unable to record Time Out."
                        )
                    }
                }
        }
    }

    fun updateLog(
        logId: String,
        logDate: String,
        timeIn: String,
        timeOut: String?,
        breakMinutes: String
    ) {
        val parsedBreak = breakMinutes.trim().toIntOrNull()
        val validationError = when {
            !isValidDateInput(logDate) -> "Log date must use YYYY-MM-DD."
            !isValidTimeInput(timeIn) -> "Time In must use 24-hour HH:MM."
            timeOut != null && !isValidTimeInput(timeOut) -> "Time Out must use 24-hour HH:MM."
            parsedBreak == null || parsedBreak !in 0..480 ->
                "Break minutes must be between 0 and 480."
            else -> null
        }

        if (validationError != null) {
            _state.update { it.copy(error = validationError) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, message = null) }

            logRepository.update(
                logId = logId,
                request = com.internlog.app.data.UpdateLogRequest(
                    logDate = logDate.trim(),
                    timeIn = timeIn.trim(),
                    timeOut = timeOut?.trim()?.ifBlank { null },
                    breakMinutes = parsedBreak!!
                )
            )
                .onSuccess {
                    _state.update { state ->
                        state.copy(isSaving = false, message = "Time log updated.")
                    }
                    refresh()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = error.message ?: "Unable to update the time log."
                        )
                    }
                }
        }
    }

    fun deleteLog(logId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, message = null) }

            logRepository.delete(logId)
                .onSuccess {
                    _state.update { state ->
                        state.copy(isSaving = false, message = "Time log deleted.")
                    }
                    refresh()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = error.message ?: "Unable to delete the time log."
                        )
                    }
                }
        }
    }
}
