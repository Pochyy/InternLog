package com.internlog.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.AuthRepository
import com.internlog.app.data.LogRepository
import com.internlog.app.data.MetricsDto
import com.internlog.app.data.TodayData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val userName: String = "",
    val metrics: MetricsDto? = null,
    val today: TodayData? = null,
    val error: String? = null
)

class DashboardViewModel(
    private val authRepository: AuthRepository,
    private val logRepository: LogRepository
) : ViewModel() {
    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.isRefreshing) return

        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true, error = null) }

            val meResult = authRepository.me()
            val summaryResult = logRepository.summary()
            val todayResult = logRepository.today()

            _state.update { current ->
                val error = meResult.exceptionOrNull()?.message
                    ?: summaryResult.exceptionOrNull()?.message

                current.copy(
                    isLoading = false,
                    isRefreshing = false,
                    userName = meResult.getOrNull()?.user?.fullName ?: current.userName,
                    metrics = summaryResult.getOrNull() ?: current.metrics,
                    today = todayResult.getOrNull() ?: current.today,
                    error = error
                )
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
