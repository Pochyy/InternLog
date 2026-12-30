package com.internlog.app

import com.internlog.app.data.*
import java.net.URI
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Opt-in JVM test against a separately started, disposable local-demo backend.
 * The usual unit-test suite skips this when no isolated URL/password are supplied.
 */
class BackendContractTest {
    @Test
    fun actualAndroidRepositoriesReadAndWriteWithIsolatedBackend() {
        val endpoint = System.getenv("INTERNLOG_ISOLATED_API")
        val password = System.getenv("INTERNLOG_ISOLATED_DEMO_PASSWORD")
        assumeTrue(!endpoint.isNullOrBlank() && !password.isNullOrBlank())
        val uri = URI(endpoint!!)
        require(uri.scheme == "http" && uri.host == "127.0.0.1" && uri.port > 0 && uri.port != 5000 && uri.path == "/api")
        val base = endpoint.trimEnd('/') + "/"

        runBlocking {
            val session = SessionManager(InMemorySessionStore(), CoroutineScope(Dispatchers.Unconfined))
            val api = ApiClient.create(base, { session.currentToken }, { session.onUnauthorized(it) }, false)
            val auth = AuthRepository(api, session)
            val logs = LogRepository(api)
            val journals = JournalRepository(api)
            val reports = ReportRepository(api)
            val profile = ProfileRepository(api)

            val login = auth.login("student.demo@example.invalid", password!!).getOrThrow()
            assertTrue(login.user.emailVerified)
            assertEquals(login.user.userId, auth.me().getOrThrow().user.userId)
            assertNotNull(profile.getProfile().getOrThrow().ojtProfile)

            val today = LocalDate.now(ZoneId.of("Asia/Manila"))
            val date = today.toString()
            val existing = logs.today().getOrThrow().log
            val attendance = if (existing == null) {
                val started = requireNotNull(logs.timeIn(date, "08:00", 60).getOrThrow().log)
                requireNotNull(logs.timeOut(started.logId, "17:00").getOrThrow().log)
            } else if (existing.status == "in_progress") {
                requireNotNull(logs.timeOut(existing.logId, "17:00").getOrThrow().log)
            } else existing
            assertEquals(480, attendance.renderedMinutes)
            assertEquals(409, (logs.timeIn(date, "08:00", 60).exceptionOrNull() as ApiException).statusCode)
            assertTrue(logs.list(from = date, to = date).getOrThrow().logs.any { it.logId == attendance.logId })

            val week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
            val before = reports.detail(week).getOrThrow()
            val previous = journals.list(from = date, to = date).getOrThrow().journals.firstOrNull()
            val request = JournalRequest(date, "Synthetic Android contract notes " + System.nanoTime())
            val entry = if (previous != null) journals.update(previous.journalId, request).getOrThrow()
                        else journals.create(request).getOrThrow()
            assertEquals(request.rawNotes, journals.get(entry.journalId).getOrThrow().rawNotes)

            val refreshed = reports.detail(week).getOrThrow()
            assertNotEquals(before.sourceRevision, refreshed.sourceRevision)
            if (before.savedReport != null) {
                assertTrue(refreshed.stale)
                assertEquals(409, (reports.downloadPdf(before.savedReport.reportId).exceptionOrNull() as ApiException).statusCode)
            }
            val saved = if (refreshed.savedReport == null) {
                reports.save(week, "Synthetic Android summary", refreshed.sourceRevision).getOrThrow()
            } else {
                reports.update(refreshed.savedReport.reportId, "Synthetic Android summary", refreshed.sourceRevision).getOrThrow()
            }
            val pdf = reports.downloadPdf(saved.reportId).getOrThrow()
            assertEquals("%PDF", String(pdf.copyOfRange(0, 4), Charsets.US_ASCII))

            val rejected = session.currentToken!!
            auth.logout().getOrThrow()
            assertNull(session.currentToken)
            val staleApi = ApiClient.create(base, { rejected }, {}, false)
            assertEquals(401, (LogRepository(staleApi).today().exceptionOrNull() as ApiException).statusCode)
        }
    }
}
