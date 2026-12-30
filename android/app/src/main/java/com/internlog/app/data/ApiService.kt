package com.internlog.app.data

import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Mirrors the backend contracts exactly; the base URL always ends with /api/.
 */
interface ApiService {
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<ApiEnvelope<AuthData>>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<ApiEnvelope<AuthData>>

    @POST("auth/logout")
    suspend fun logout(): Response<ApiEnvelope<JsonElement>>

    @GET("auth/me")
    suspend fun me(): Response<ApiEnvelope<MeData>>

    @PUT("auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): Response<ApiEnvelope<TokenData>>

    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body body: ForgotPasswordRequest): Response<ApiEnvelope<ForgotPasswordData>>

    @POST("auth/resend-verification")
    suspend fun resendVerification(): Response<ApiEnvelope<JsonElement>>

    @POST("auth/verify-email")
    suspend fun verifyEmail(@Body body: VerifyEmailRequest): Response<ApiEnvelope<AuthData>>

    @POST("auth/request-email-change")
    suspend fun requestEmailChange(@Body body: EmailChangeRequest): Response<ApiEnvelope<JsonElement>>

    @POST("auth/enable-password")
    suspend fun enablePassword(@Body body: EnablePasswordRequest): Response<ApiEnvelope<AuthData>>

    @POST("auth/google/link")
    suspend fun linkGoogle(@Body body: GoogleSignInRequest): Response<ApiEnvelope<AuthData>>

    @GET("auth/verify-reset-token")
    suspend fun verifyResetToken(@Query("token") token: String): Response<ApiEnvelope<ResetTokenData>>

    @POST("auth/reset-password")
    suspend fun resetPassword(@Body body: ResetPasswordRequest): Response<ApiEnvelope<JsonElement>>

    @GET("auth/google/url")
    suspend fun googleUrl(): Response<ApiEnvelope<GoogleUrlData>>

    @POST("auth/google")
    suspend fun googleSignIn(@Body body: GoogleSignInRequest): Response<ApiEnvelope<AuthData>>

    @GET("profile")
    suspend fun getProfile(): Response<ApiEnvelope<ProfileData>>

    @PUT("profile")
    suspend fun upsertProfile(@Body body: ProfileUpsertRequest): Response<ApiEnvelope<ProfileData>>

    @GET("users/profile")
    suspend fun getUserProfile(): Response<ApiEnvelope<UserProfileData>>

    @PUT("users/profile")
    suspend fun updateUserProfile(@Body body: UserProfileUpdateRequest): Response<ApiEnvelope<UserUpdateData>>

    @GET("logs/today")
    suspend fun todayLog(): Response<ApiEnvelope<TodayData>>

    @GET("logs/summary")
    suspend fun logSummary(): Response<ApiEnvelope<MetricsDto>>

    @GET("logs")
    suspend fun listLogs(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("page") page: Int? = null,
        @Query("limit") limit: Int? = null
    ): Response<ApiEnvelope<LogsData>>

    @POST("logs/time-in")
    suspend fun timeIn(@Body body: TimeInRequest): Response<ApiEnvelope<LogMutationData>>

    @PUT("logs/{logId}/time-out")
    suspend fun timeOut(
        @Path("logId") logId: String,
        @Body body: TimeOutRequest
    ): Response<ApiEnvelope<LogMutationData>>

    @PUT("logs/{logId}")
    suspend fun updateLog(
        @Path("logId") logId: String,
        @Body body: UpdateLogRequest
    ): Response<ApiEnvelope<LogMutationData>>

    @DELETE("logs/{logId}")
    suspend fun deleteLog(@Path("logId") logId: String): Response<ApiEnvelope<LogMutationData>>

    @GET("journals")
    suspend fun listJournals(
        @Query("q") query: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("page") page: Int? = null,
        @Query("limit") limit: Int? = null
    ): Response<ApiEnvelope<JournalsData>>

    @GET("journals/{journalId}")
    suspend fun getJournal(@Path("journalId") journalId: String): Response<ApiEnvelope<JournalData>>

    @POST("journals")
    suspend fun createJournal(@Body body: JournalRequest): Response<ApiEnvelope<JournalData>>

    @PUT("journals/{journalId}")
    suspend fun updateJournal(
        @Path("journalId") journalId: String,
        @Body body: JournalRequest
    ): Response<ApiEnvelope<JournalData>>

    @DELETE("journals/{journalId}")
    suspend fun deleteJournal(@Path("journalId") journalId: String): Response<ApiEnvelope<JsonElement>>

    @POST("journals/ai-polish")
    suspend fun aiPolish(@Body body: AiPolishRequest): Response<ApiEnvelope<AiPolishData>>

    @GET("reports/weeks")
    suspend fun reportWeeks(): Response<ApiEnvelope<WeeksData>>

    @GET("reports/weekly")
    suspend fun weeklyReport(@Query("week_start") weekStart: String): Response<ApiEnvelope<WeeklyDetailDto>>

    @POST("reports/weekly/summarize")
    suspend fun summarizeWeekly(@Body body: SummarizeRequest): Response<ApiEnvelope<SummarizeData>>

    @POST("reports/weekly")
    suspend fun saveWeeklyReport(@Body body: SaveWeeklyReportRequest): Response<ApiEnvelope<ReportData>>

    @PUT("reports/weekly/{reportId}")
    suspend fun updateWeeklyReport(
        @Path("reportId") reportId: String,
        @Body body: UpdateWeeklyReportRequest
    ): Response<ApiEnvelope<ReportData>>

    @Streaming
    @GET("reports/weekly/{reportId}/pdf")
    suspend fun downloadWeeklyPdf(@Path("reportId") reportId: String): Response<ResponseBody>
}
