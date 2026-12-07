package com.internlog.app.data

class LogRepository(private val api: ApiService) {
    suspend fun today(): Result<TodayData> =
        safeApiCall { api.todayLog() }.mapSuspend { it.requireData() }

    suspend fun summary(): Result<MetricsDto> =
        safeApiCall { api.logSummary() }.mapSuspend { it.requireData() }

    suspend fun list(
        from: String? = null,
        to: String? = null,
        page: Int = 1,
        limit: Int = 50
    ): Result<LogsData> =
        safeApiCall { api.listLogs(from = from, to = to, page = page, limit = limit) }
            .mapSuspend { it.requireData() }

    suspend fun timeIn(logDate: String, timeIn: String, breakMinutes: Int): Result<LogMutationData> =
        safeApiCall {
            api.timeIn(
                TimeInRequest(logDate = logDate, timeIn = timeIn, breakMinutes = breakMinutes)
            )
        }.mapSuspend { it.requireData() }

    suspend fun timeOut(logId: String, timeOut: String): Result<LogMutationData> =
        safeApiCall { api.timeOut(logId, TimeOutRequest(timeOut = timeOut)) }
            .mapSuspend { it.requireData() }

    suspend fun update(logId: String, request: UpdateLogRequest): Result<LogMutationData> =
        safeApiCall { api.updateLog(logId, request) }.mapSuspend { it.requireData() }

    suspend fun delete(logId: String): Result<String?> =
        safeApiCall { api.deleteLog(logId) }.map { it.message }
}
