package com.internlog.app.data

class ReportRepository(private val api: ApiService) {
    suspend fun weeks(): Result<WeeksData> =
        safeApiCall { api.reportWeeks() }.mapSuspend { it.requireData() }

    suspend fun detail(weekStart: String): Result<WeeklyDetailDto> =
        safeApiCall { api.weeklyReport(weekStart) }.mapSuspend { it.requireData() }

    suspend fun summarize(weekStart: String): Result<SummarizeData> =
        safeApiCall { api.summarizeWeekly(SummarizeRequest(weekStart)) }
            .mapSuspend { it.requireData() }

    suspend fun save(weekStart: String, summary: String): Result<SavedReportDto> =
        safeApiCall { api.saveWeeklyReport(SaveWeeklyReportRequest(weekStart, summary)) }
            .mapSuspend { it.requireData().report }

    suspend fun update(reportId: String, summary: String): Result<SavedReportDto> =
        safeApiCall { api.updateWeeklyReport(reportId, UpdateWeeklyReportRequest(summary)) }
            .mapSuspend { it.requireData().report }

    suspend fun downloadPdf(reportId: String): Result<ByteArray> =
        safeBinaryCall { api.downloadWeeklyPdf(reportId) }
}
