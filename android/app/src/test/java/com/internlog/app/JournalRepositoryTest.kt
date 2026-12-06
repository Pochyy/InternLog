package com.internlog.app

import com.internlog.app.data.AiPolishData
import com.internlog.app.data.AiPolishRequest
import com.internlog.app.data.ApiClient
import com.internlog.app.data.ApiService
import com.internlog.app.data.InMemorySessionStore
import com.internlog.app.data.JournalRepository
import com.internlog.app.data.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class JournalRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: JournalRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        val sessionManager = SessionManager(
            InMemorySessionStore("test-token"),
            CoroutineScope(Dispatchers.Unconfined)
        )
        val api: ApiService = ApiClient.create(
            baseUrl = server.url("/api/").toString(),
            tokenProvider = { sessionManager.currentToken },
            onUnauthorized = {},
            logRequests = false
        )
        repository = JournalRepository(api)
        runBlocking { sessionManager.load() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun aiPolishReturnsUnpersistedDraftWithoutSaving() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":true,"message":"AI draft generated. Review and edit it before saving.","data":{"draft":"Polished draft for the day.","model":"gemini-test","persisted":false}}"""
                )
        )

        val result = repository.aiPolish(
            AiPolishRequest(
                rawNotes = "Worked on API validation and added regression tests.",
                entryDate = "2026-12-05"
            )
        )

        val data: AiPolishData = result.getOrThrow()
        assertTrue(result.isSuccess)
        assertEquals("Polished draft for the day.", data.draft)
        assertFalse(data.persisted)
        assertEquals(1, server.requestCount)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/journals/ai-polish", request.path)
        assertEquals("Bearer test-token", request.getHeader("Authorization"))
    }

    @Test
    fun duplicateJournalDateSurfacesConflictMessage() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":false,"message":"A journal entry already exists for this date. Edit the existing entry instead."}"""
                )
        )

        val result = repository.create(
            com.internlog.app.data.JournalRequest(
                entryDate = "2026-12-05",
                rawNotes = "Worked on the onboarding checklist and environment setup."
            )
        )

        assertTrue(result.isFailure)
        assertEquals(
            "A journal entry already exists for this date. Edit the existing entry instead.",
            result.exceptionOrNull()?.message
        )
    }
}
