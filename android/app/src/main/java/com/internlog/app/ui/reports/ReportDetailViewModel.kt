package com.internlog.app.ui.reports

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.internlog.app.data.ReportPdfStore
import com.internlog.app.data.ReportRepository
import com.internlog.app.data.WeeklyDetailDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReportDetailUiState(
    val weekStart: String = "",
    val isLoading: Boolean = true,
    val isPolishing: Boolean = false,
    val isSaving: Boolean = false,
    val isDownloading: Boolean = false,
    val detail: WeeklyDetailDto? = null,
    val summary: String = "",
    val aiDraftNotice: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

class ReportDetailViewModel(
    private val reportRepository: ReportRepository,
    private val pdfStore: ReportPdfStore
) : ViewModel() {
    private val _state = MutableStateFlow(ReportDetailUiState())
    val state: StateFlow<ReportDetailUiState> = _state.asStateFlow()

    private var initialized = false

    fun initialize(weekStart: String) {
        if (initialized && _state.value.weekStart == weekStart) return
        initialized = true
        load(weekStart)
    }

    fun load(weekStart: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, weekStart = weekStart, error = null) }

            reportRepository.detail(weekStart)
                .onSuccess { detail ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            detail = detail,
                            summary = detail.savedReport?.summary.orEmpty(),
                            aiDraftNotice = false
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message ?: "Unable to load the weekly report."
                        )
                    }
                }
        }
    }

    fun refreshSources() {
        val current = _state.value
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            reportRepository.detail(current.weekStart)
                .onSuccess { detail -> _state.update { it.copy(detail = detail, isLoading = false, error = null, message = "Sources refreshed. Review your draft before saving.") } }
                .onFailure { error -> _state.update { it.copy(isLoading = false, error = error.message) } }
        }
    }

    fun onSummaryChange(value: String) {
        _state.update { it.copy(summary = value) }
    }

    fun generateAiSummary() {
        val current = _state.value
        if (current.isPolishing || current.weekStart.isBlank()) return

        viewModelScope.launch {
            _state.update { it.copy(isPolishing = true, error = null, message = null) }

            reportRepository.summarize(current.weekStart)
                .onSuccess { data ->
                    if (data.sourceRevision != current.detail?.sourceRevision) {
                        _state.update { it.copy(isPolishing = false, error = "Source records changed. Refresh and review before generating again.") }
                        return@onSuccess
                    }
                    _state.update {
                        it.copy(
                            isPolishing = false,
                            summary = data.draft,
                            aiDraftNotice = true
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isPolishing = false,
                            error = error.message ?: "Unable to generate an AI summary."
                        )
                    }
                }
        }
    }

    fun saveSummary() {
        val current = _state.value
        if (current.isSaving || current.weekStart.isBlank()) return

        val summary = current.summary.trim()
        if (summary.isEmpty()) {
            _state.update { it.copy(error = "Write a summary before saving the report.") }
            return
        }

        val savedReport = current.detail?.savedReport

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, message = null) }

            val result = savedReport?.let { report ->
                reportRepository.update(report.reportId, summary, current.detail?.sourceRevision.orEmpty())
            } ?: reportRepository.save(current.weekStart, summary, current.detail?.sourceRevision.orEmpty())

            result
                .onSuccess { report ->
                    _state.update { state ->
                        state.copy(
                            isSaving = false,
                            detail = state.detail?.copy(savedReport = report, stale = false),
                            summary = report.summary,
                            aiDraftNotice = false,
                            message = "Weekly report saved."
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = error.message ?: "Unable to save the weekly report."
                        )
                    }
                }
        }
    }

    fun downloadPdf(onReady: (Intent) -> Unit) {
        val current = _state.value
        val reportId = current.detail?.savedReport?.reportId

        if (reportId == null) {
            _state.update { it.copy(error = "Save the summary before downloading the PDF.") }
            return
        }

        if (current.isDownloading) return

        viewModelScope.launch {
            _state.update { it.copy(isDownloading = true, error = null, message = null) }

            reportRepository.downloadPdf(reportId)
                .onSuccess { bytes ->
                    try {
                        val file = pdfStore.save(current.weekStart, bytes)
                        val intent = pdfStore.shareIntent(file)
                        _state.update {
                            it.copy(
                                isDownloading = false,
                                message = "PDF ready. Choose an app to share it."
                            )
                        }
                        onReady(intent)
                    } catch (error: Exception) {
                        _state.update {
                            it.copy(
                                isDownloading = false,
                                error = "Unable to prepare the PDF for sharing."
                            )
                        }
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isDownloading = false,
                            error = error.message ?: "Unable to download the PDF."
                        )
                    }
                }
        }
    }
}
