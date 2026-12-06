package com.internlog.app

import com.internlog.app.data.ApiClient
import com.internlog.app.data.ApiException
import com.internlog.app.data.ApiService
import com.internlog.app.data.InMemorySessionStore
import com.internlog.app.data.LogRepository
import com.internlog.app.data.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LogRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: LogRepository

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
        repository = LogRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun timeInConflictSurfacesExistingSessionMessage() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(409)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":false,"message":"You have an unfinished session for 2026-12-01. Complete or delete it before starting a new one.","data":{"active_session":{"log_id":"log-1","log_date":"2026-12-01","time_in":"08:00","break_minutes":60,"rendered_minutes":0,"status":"in_progress"}}}"""
                )
        )

        val result = repository.timeIn("2026-12-02", "08:00", 60)
        val error = result.exceptionOrNull()

        assertTrue(result.isFailure)
        assertTrue(error is ApiException)
        assertEquals(409, (error as ApiException).statusCode)
        assertTrue(error.message!!.contains("unfinished session"))
    }

    @Test
    fun timeOutSuccessReturnsUpdatedMetrics() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":true,"message":"Time Out recorded successfully.","data":{"log":{"log_id":"log-1","log_date":"2026-12-05","time_in":"08:00","time_out":"17:00","break_minutes":60,"rendered_minutes":480,"status":"completed","hours_rendered":8},"metrics":{"profile_configured":true,"required_hours":486,"rendered_hours":8,"remaining_hours":478,"completion_percentage":1.6,"completed_days":1,"average_daily_hours":8,"estimated_completion_date":"2027-01-20"}}}"""
                )
        )

        val result = repository.timeOut("log-1", "17:00")
        val data = result.getOrThrow()

        assertTrue(result.isSuccess)
        assertEquals("completed", data.log?.status)
        assertEquals(8.0, data.metrics?.renderedHours ?: 0.0, 0.001)
        assertEquals(478.0, data.metrics?.remainingHours ?: 0.0, 0.001)
    }
}
