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
    val isLoadingMore: Boolean = false,
    val journals: List<JournalDto> = emptyList(),
    val query: String = "",
    val from: String = "",
    val to: String = "",
    val page: Int = 1,
    val hasMore: Boolean = false,
    val error: String? = null
)

class JournalsViewModel(private val journalRepository: JournalRepository) : ViewModel() {
    private val _state = MutableStateFlow(JournalsUiState())
    val state: StateFlow<JournalsUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var loadJob: Job? = null

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            val current = _state.value
            val result = journalRepository.list(
                query = current.query.trim().ifBlank { null },
                from = current.from.trim().ifBlank { null },
                to = current.to.trim().ifBlank { null },
                page = 1,
                limit = 50
            )
            val data = result.getOrNull()

            _state.update { state ->
                state.copy(
                    isLoading = false,
                    journals = data?.journals ?: state.journals,
                    page = 1,
                    hasMore = data?.pagination?.hasMore ?: false,
                    error = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (!current.hasMore || current.isLoadingMore || current.isLoading) return

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true, error = null) }
            val nextPage = current.page + 1

            val result = journalRepository.list(
                query = current.query.trim().ifBlank { null },
                from = current.from.trim().ifBlank { null },
                to = current.to.trim().ifBlank { null },
                page = nextPage,
                limit = 50
            )

            result.onSuccess { data ->
                _state.update { state ->
                    state.copy(
                        isLoadingMore = false,
                        journals = state.journals + data.journals,
                        page = nextPage,
                        hasMore = data.pagination?.hasMore ?: false
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(isLoadingMore = false, error = error.message) }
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
