package com.internlog.app.ui.journals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.JournalDto
import com.internlog.app.data.JournalRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JournalsUiState(
    val isLoading: Boolean = true,
    val journals: List<JournalDto> = emptyList(),
    val query: String = "",
    val from: String = "",
    val to: String = "",
    val error: String? = null
)

class JournalsViewModel(private val journalRepository: JournalRepository) : ViewModel() {
    private val _state = MutableStateFlow(JournalsUiState())
    val state: StateFlow<JournalsUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            val current = _state.value
            val result = journalRepository.list(
                query = current.query.trim().ifBlank { null },
                from = current.from.trim().ifBlank { null },
                to = current.to.trim().ifBlank { null }
            )

            _state.update { state ->
                state.copy(
                    isLoading = false,
                    journals = result.getOrNull() ?: state.journals,
                    error = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            load()
        }
    }

    fun onFromChange(value: String) {
        _state.update { it.copy(from = value) }
    }

    fun onToChange(value: String) {
        _state.update { it.copy(to = value) }
    }

    fun applyFilters() {
        searchJob?.cancel()
        load()
    }

    fun clearFilters() {
        searchJob?.cancel()
        _state.update { it.copy(query = "", from = "", to = "") }
        load()
    }
}
