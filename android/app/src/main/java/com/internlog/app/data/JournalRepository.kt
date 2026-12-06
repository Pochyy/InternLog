package com.internlog.app.data

class JournalRepository(private val api: ApiService) {
    suspend fun list(
        query: String? = null,
        from: String? = null,
        to: String? = null
    ): Result<List<JournalDto>> = safeApiCall {
        api.listJournals(query = query, from = from, to = to)
    }.mapSuspend { it.requireData().journals }

    suspend fun get(journalId: String): Result<JournalDto> =
        safeApiCall { api.getJournal(journalId) }.mapSuspend { it.requireData().journal }

    suspend fun create(request: JournalRequest): Result<JournalDto> =
        safeApiCall { api.createJournal(request) }.mapSuspend { it.requireData().journal }

    suspend fun update(journalId: String, request: JournalRequest): Result<JournalDto> =
        safeApiCall { api.updateJournal(journalId, request) }.mapSuspend { it.requireData().journal }

    suspend fun delete(journalId: String): Result<String?> =
        safeApiCall { api.deleteJournal(journalId) }.map { it.message }

    suspend fun aiPolish(request: AiPolishRequest): Result<AiPolishData> =
        safeApiCall { api.aiPolish(request) }.mapSuspend { it.requireData() }
}
