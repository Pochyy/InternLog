package com.internlog.app

import com.internlog.app.data.ApiClient
import com.internlog.app.data.ApiService
import com.internlog.app.data.AuthRepository
import com.internlog.app.data.InMemorySessionStore
import com.internlog.app.data.SessionManager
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

class AuthRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var authRepository: AuthRepository
    private lateinit var sessionManager: SessionManager
    private var unauthorizedCount = 0

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        sessionManager = SessionManager(
            InMemorySessionStore(),
            CoroutineScope(Dispatchers.Unconfined)
        )
        unauthorizedCount = 0

        val api: ApiService = ApiClient.create(
            baseUrl = server.url("/api/").toString(),
            tokenProvider = { sessionManager.currentToken },
            onUnauthorized = { unauthorizedCount += 1 },
            logRequests = false
        )
        authRepository = AuthRepository(api, sessionManager)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun loginSuccessStoresTokenAndReturnsUser() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":true,"message":"Login successful.","data":{"token":"jwt-123","user":{"user_id":"u1","full_name":"Demo Student","email":"demo@test.edu.ph","role":"student"},"ojt_profile":null}}"""
                )
        )

        val result = authRepository.login("demo@test.edu.ph", "Password123!")

        assertTrue(result.isSuccess)
        assertEquals("jwt-123", result.getOrThrow().token)
        assertEquals("Demo Student", result.getOrThrow().user.fullName)
        assertEquals("jwt-123", sessionManager.currentToken)

        val request = server.takeRequest()
        assertEquals("/api/auth/login", request.path)
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun loginFailureSurfacesServerMessage() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":false,"message":"Invalid email or password. Please check your credentials and try again."}"""
                )
        )

        val result = authRepository.login("demo@test.edu.ph", "wrong")

        assertTrue(result.isFailure)
        assertEquals(
            "Invalid email or password. Please check your credentials and try again.",
            result.exceptionOrNull()?.message
        )
        assertNull(sessionManager.currentToken)
    }

    @Test
    fun registerSuccessStoresSession() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":true,"message":"Account created successfully.","data":{"token":"jwt-register","user":{"user_id":"u2","full_name":"New Student","email":"new@test.edu.ph","role":"student"},"ojt_profile":null}}"""
                )
        )

        val result = authRepository.register(
            fullName = "New Student",
            email = "new@test.edu.ph",
            password = "Password123!",
            confirmPassword = "Password123!"
        )

        assertTrue(result.isSuccess)
        assertEquals("jwt-register", sessionManager.currentToken)
        val request = server.takeRequest()
        assertEquals("/api/auth/register", request.path)
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun authenticatedRequestSendsBearerAndReportsUnauthorized() = runTest {
        sessionManager.save("existing-jwt")
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":false,"message":"Invalid or expired session."}""")
        )

        val result = authRepository.me()

        assertTrue(result.isFailure)
        assertEquals(1, unauthorizedCount)
        val request = server.takeRequest()
        assertEquals("Bearer existing-jwt", request.getHeader("Authorization"))
    }

    @Test
    fun logoutClearsSessionEvenWhenTheCallFails() = runTest {
        sessionManager.save("jwt-session")
        server.enqueue(
            MockResponse()
                .setResponseCode(500)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"success":false,"message":"Server error."}""")
        )

        val result = authRepository.logout()

        assertTrue(result.isFailure)
        assertNull(sessionManager.currentToken)
        assertEquals("jwt-session", server.takeRequest().getHeader("Authorization")?.removePrefix("Bearer "))
    }

    @Test
    fun googleSignInPostsIdTokenAndStoresSession() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(
                    """{"success":true,"message":"Google sign-in successful.","data":{"token":"jwt-google","user":{"user_id":"g1","full_name":"Google Student","email":"google@test.edu.ph","role":"student"},"ojt_profile":null}}"""
                )
        )

        val result = authRepository.signInWithGoogle("test-id-token")

        assertTrue(result.isSuccess)
        assertEquals("jwt-google", sessionManager.currentToken)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/auth/google", request.path)
        assertNull(request.getHeader("Authorization"))
        assertTrue(request.body.readUtf8().contains("\"id_token\":\"test-id-token\""))
    }
}
