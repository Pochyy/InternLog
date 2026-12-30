package com.internlog.app

import android.content.Context
import com.internlog.app.data.ApiClient
import com.internlog.app.data.ApiService
import com.internlog.app.data.AuthRepository
import com.internlog.app.data.DataStoreSessionStore
import com.internlog.app.data.JournalRepository
import com.internlog.app.data.LogRepository
import com.internlog.app.data.ProfileRepository
import com.internlog.app.data.ReportPdfStore
import com.internlog.app.data.ReportRepository
import com.internlog.app.data.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(private val context: Context) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val sessionManager = SessionManager(DataStoreSessionStore(context), applicationScope)

    private val api: ApiService by lazy {
        ApiClient.create(
            baseUrl = BuildConfig.API_BASE_URL,
            tokenProvider = { sessionManager.currentToken },
            onUnauthorized = { token -> sessionManager.onUnauthorized(token) },
            logRequests = BuildConfig.DEBUG
        )
    }

    val authRepository: AuthRepository by lazy { AuthRepository(api, sessionManager) }
    val profileRepository: ProfileRepository by lazy { ProfileRepository(api) }
    val logRepository: LogRepository by lazy { LogRepository(api) }
    val journalRepository: JournalRepository by lazy { JournalRepository(api) }
    val reportRepository: ReportRepository by lazy { ReportRepository(api) }
    val reportPdfStore: ReportPdfStore by lazy { ReportPdfStore(context) }
}
