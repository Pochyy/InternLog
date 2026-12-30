package com.internlog.app

import com.internlog.app.data.ApiClient
import com.internlog.app.data.ApiService
import com.internlog.app.data.InMemorySessionStore
import com.internlog.app.data.SessionManager
import com.internlog.app.data.safeApiCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApiClientTest {
    private lateinit var server: MockWebServer
    private lateinit var api: ApiService
    private lateinit var sessionManager: SessionManager

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        sessionManager = SessionManager(
            InMemorySessionStore(),
            CoroutineScope(Dispatchers.Unconfined)
        )
        api = ApiClient.create(
            baseUrl = server.url("/api").toString(),
            tokenProvider = { sessionManager.currentToken },
            onUnauthorized = {},
            logRequests = false
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun parsesSuccessEnvelopeIntoDtos() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":true,"data":{"user":{"user_id":"u1","full_name":"Student One","email":"one@test.edu.ph","role":"student","academic_program":"BSIT"},"ojt_profile":{"company_name":"Acme","required_hours":486,"rendered_hours":120,"start_date":"2026-11-02","working_days":"Monday,Tuesday"}}}"""
                )
        )

        val result = safeApiCall { api.me() }

        assertTrue(result.isSuccess)
        val data = result.getOrThrow().data
        assertEquals("Student One", data?.user?.fullName)
        assertEquals("BSIT", data?.user?.academicProgram)
        assertEquals(486.0, data?.ojtProfile?.requiredHours ?: 0.0, 0.001)
    }

    @Test
    fun publicLoginSkipsAuthorizationHeader() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":false,"message":"Invalid credentials."}""")
        )
        sessionManager.save("should-not-be-sent")

        api.login(
            com.internlog.app.data.LoginRequest("demo@test.edu.ph", "wrong")
        )

        val request = server.takeRequest()
        assertEquals("/api/auth/login", request.path)
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun authenticatedPathsAddBearerHeader() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":true,"data":{"user":{"user_id":"u1","full_name":"Student One","email":"one@test.edu.ph","role":"student"},"ojt_profile":null}}"""
                )
        )
        sessionManager.save("abc123")

        api.me()

        val request = server.takeRequest()
        assertEquals("/api/auth/me", request.path)
        assertEquals("Bearer abc123", request.getHeader("Authorization"))
    }
    @Test
    fun lateUnauthorizedPreservesRotatedSession() = runTest {
        sessionManager.save("old-token")
        sessionManager.save("new-token")
        sessionManager.onUnauthorized("old-token")
        assertEquals("new-token", sessionManager.currentToken)
        sessionManager.onUnauthorized("new-token")
        assertNull(sessionManager.currentToken)
    }
}
