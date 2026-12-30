package com.internlog.app.ui.journals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.AiPolishRequest
import com.internlog.app.data.JournalRepository
import com.internlog.app.data.JournalRequest
import com.internlog.app.ui.isValidDateInput
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JournalEditorUiState(
    val journalId: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isPolishing: Boolean = false,
    val entryDate: String = "",
    val rawNotes: String = "",
    val skillsLearned: String = "",
    val challengesEncountered: String = "",
    val polishedContent: String = "",
    val aiAssisted: Boolean = false,
    val aiDraft: String? = null,
    val error: String? = null
)

class JournalEditorViewModel(private val journalRepository: JournalRepository) : ViewModel() {
    private val _state = MutableStateFlow(JournalEditorUiState())
    val state: StateFlow<JournalEditorUiState> = _state.asStateFlow()

    private var initialized = false

    fun initialize(journalId: String?) {
        if (initialized) return
        initialized = true

        if (journalId.isNullOrBlank()) {
            _state.update { it.copy(entryDate = LocalDate.now(java.time.ZoneId.of("Asia/Manila")).toString()) }
            return
        }

        load(journalId)
    }

    private fun load(journalId: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }

            journalRepository.get(journalId)
                .onSuccess { journal ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            journalId = journal.journalId,
                            entryDate = journal.entryDate,
                            rawNotes = journal.rawNotes,
                            skillsLearned = journal.skillsLearned.orEmpty(),
                            challengesEncountered = journal.challengesEncountered.orEmpty(),
                            polishedContent = journal.polishedContent.orEmpty(),
                            aiAssisted = journal.aiAssisted
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Unable to load the journal entry."
                        )
                    }
                }
        }
    }

    fun onEntryDateChange(value: String) {
        _state.update { it.copy(entryDate = value, error = null) }
    }

    fun onRawNotesChange(value: String) {
        _state.update { it.copy(rawNotes = value, error = null) }
    }

    fun onSkillsLearnedChange(value: String) {
        _state.update { it.copy(skillsLearned = value, error = null) }
    }

    fun onChallengesEncounteredChange(value: String) {
        _state.update { it.copy(challengesEncountered = value, error = null) }
    }

    fun onPolishedContentChange(value: String) {
        _state.update { it.copy(polishedContent = value, error = null) }
    }

    fun onAiDraftChange(value: String) {
        _state.update { it.copy(aiDraft = value) }
    }

    fun useDraft() {
        _state.update { current ->
            val draft = current.aiDraft ?: return@update current
            current.copy(
                polishedContent = draft,
                aiAssisted = true,
                aiDraft = null,
                error = null
            )
        }
    }

    fun discardDraft() {
        _state.update { it.copy(aiDraft = null) }
    }

    fun generateAiDraft() {
        val current = _state.value
        if (current.isPolishing) return

        if (current.rawNotes.trim().length < 10) {
            _state.update {
                it.copy(error = "Write at least 10 characters of raw notes before using AI.")
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isPolishing = true, error = null) }

            journalRepository.aiPolish(
                AiPolishRequest(
                    rawNotes = current.rawNotes.trim(),
                    skillsLearned = current.skillsLearned.trim().ifBlank { null },
                    challengesEncountered = current.challengesEncountered.trim().ifBlank { null },
                    entryDate = current.entryDate.trim().ifBlank { null }
                )
            )
                .onSuccess { data ->
                    _state.update {
                        it.copy(isPolishing = false, aiDraft = data.draft, error = null)
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isPolishing = false,
                            error = error.message ?: "Unable to generate an AI draft."
                        )
                    }
                }
        }
    }

    fun save(onSaved: () -> Unit) {
        val current = _state.value
        if (current.isSaving) return

        val validationError = when {
            !isValidDateInput(current.entryDate) -> "Journal date must use YYYY-MM-DD."
            current.rawNotes.trim().length < 10 -> "Raw notes must be at least 10 characters long."
            else -> null
        }

        if (validationError != null) {
            _state.update { it.copy(error = validationError) }
            return
        }

        val request = JournalRequest(
            entryDate = current.entryDate.trim(),
            rawNotes = current.rawNotes.trim(),
            skillsLearned = current.skillsLearned.trim().ifBlank { null },
            challengesEncountered = current.challengesEncountered.trim().ifBlank { null },
            polishedContent = current.polishedContent.trim().ifBlank { null },
            aiAssisted = current.aiAssisted
        )

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }

            val result = current.journalId?.let { id ->
                journalRepository.update(id, request)
            } ?: journalRepository.create(request)

            result
                .onSuccess { journal ->
                    _state.update {
                        it.copy(isSaving = false, journalId = journal.journalId)
                    }
                    onSaved()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = error.message ?: "Unable to save the journal entry."
                        )
                    }
                }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        val journalId = _state.value.journalId ?: return

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }

            journalRepository.delete(journalId)
                .onSuccess {
                    _state.update { it.copy(isSaving = false) }
                    onDeleted()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = error.message ?: "Unable to delete the journal entry."
                        )
                    }
                }
        }
    }
}
