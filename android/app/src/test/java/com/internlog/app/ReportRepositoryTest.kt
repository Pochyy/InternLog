package com.internlog.app

import com.internlog.app.data.ApiClient
import com.internlog.app.data.ApiService
import com.internlog.app.data.InMemorySessionStore
import com.internlog.app.data.ReportRepository
import com.internlog.app.data.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReportRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: ReportRepository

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
        repository = ReportRepository(api)
        runBlocking { sessionManager.load() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun pdfDownloadReturnsPdfBytes() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/pdf")
                .setBody(Buffer().write("%PDF-1.4 weekly report".toByteArray()))
        )

        val result = repository.downloadPdf("report-1")
        val bytes = result.getOrThrow()

        assertTrue(result.isSuccess)
        assertEquals("%PDF", String(bytes.copyOfRange(0, 4)))

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/reports/weekly/report-1/pdf", request.path)
    }

    @Test
    fun saveUsesPostWhenNoReportExists() = runTest {
        server.enqueue(reportResponse("report-new", "First summary"))

        repository.save("2026-11-02", "First summary")

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/reports/weekly", request.path)
    }

    @Test
    fun updateUsesPutWhenReportExists() = runTest {
        server.enqueue(reportResponse("report-1", "Updated summary"))

        repository.update("report-1", "Updated summary")

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/api/reports/weekly/report-1", request.path)
    }

    private fun reportResponse(reportId: String, summary: String): MockResponse {
        return MockResponse()
            .setResponseCode(200)
            .setHeader("Content-Type", "application/json")
            .setBody(
                """{"success":true,"data":{"report":{"report_id":"$reportId","week_start":"2026-11-02","week_end":"2026-11-08","total_minutes":960,"summary":"$summary","created_at":"2026-11-09T00:00:00.000Z","updated_at":"2026-11-09T00:00:00.000Z"}}}"""
            )
    }
}
