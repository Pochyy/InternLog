package com.internlog.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(
    @SerialName("full_name") val fullName: String,
    val email: String,
    val password: String,
    @SerialName("confirm_password") val confirmPassword: String
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class ChangePasswordRequest(
    @SerialName("current_password") val currentPassword: String,
    @SerialName("new_password") val newPassword: String,
    @SerialName("confirm_password") val confirmPassword: String
)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ResetPasswordRequest(
    val token: String,
    @SerialName("new_password") val newPassword: String,
    @SerialName("confirm_password") val confirmPassword: String
)

@Serializable
data class GoogleSignInRequest(
    val code: String? = null,
    @SerialName("id_token") val idToken: String? = null,
    val state: String? = null
)

@Serializable
data class ProfileUpsertRequest(
    @SerialName("company_name") val companyName: String,
    @SerialName("required_hours") val requiredHours: Double,
    @SerialName("start_date") val startDate: String,
    @SerialName("working_days") val workingDays: String
)

@Serializable
data class UserProfileUpdateRequest(
    @SerialName("full_name") val fullName: String,
    val email: String,
    @SerialName("student_id_number") val studentIdNumber: String? = null,
    @SerialName("contact_number") val contactNumber: String? = null,
    @SerialName("academic_program") val academicProgram: String? = null
)

@Serializable
data class TimeInRequest(
    @SerialName("log_date") val logDate: String,
    @SerialName("time_in") val timeIn: String,
    @SerialName("break_minutes") val breakMinutes: Int = 60
)

@Serializable
data class TimeOutRequest(
    @SerialName("time_out") val timeOut: String
)

@Serializable
data class UpdateLogRequest(
    @SerialName("log_date") val logDate: String,
    @SerialName("time_in") val timeIn: String,
    @SerialName("time_out") val timeOut: String? = null,
    @SerialName("break_minutes") val breakMinutes: Int
)

@Serializable
data class JournalRequest(
    @SerialName("entry_date") val entryDate: String,
    @SerialName("raw_notes") val rawNotes: String,
    @SerialName("skills_learned") val skillsLearned: String? = null,
    @SerialName("challenges_encountered") val challengesEncountered: String? = null,
    @SerialName("polished_content") val polishedContent: String? = null,
    @SerialName("ai_assisted") val aiAssisted: Boolean = false
)

@Serializable
data class AiPolishRequest(
    @SerialName("raw_notes") val rawNotes: String,
    @SerialName("skills_learned") val skillsLearned: String? = null,
    @SerialName("challenges_encountered") val challengesEncountered: String? = null,
    @SerialName("entry_date") val entryDate: String? = null
)

@Serializable
data class SummarizeRequest(
    @SerialName("week_start") val weekStart: String
)

@Serializable
data class SaveWeeklyReportRequest(
    @SerialName("week_start") val weekStart: String,
    val summary: String,
    @SerialName("source_revision") val sourceRevision: String = ""
)

@Serializable
data class UpdateWeeklyReportRequest(val summary: String, @SerialName("source_revision") val sourceRevision: String = "")

@Serializable
data class UserDto(
    @SerialName("user_id") val userId: String,
    @SerialName("full_name") val fullName: String,
    val email: String,
    val role: String = "student",
    @SerialName("profile_picture_url") val profilePictureUrl: String? = null,
    @SerialName("student_id_number") val studentIdNumber: String? = null,
    @SerialName("contact_number") val contactNumber: String? = null,
    @SerialName("academic_program") val academicProgram: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("last_login_at") val lastLoginAt: String? = null,
    @SerialName("email_verified") val emailVerified: Boolean = false,
    @SerialName("password_state") val passwordState: String = "UNKNOWN",
    @SerialName("google_linked") val googleLinked: Boolean = false
)

@Serializable
data class OjtProfileDto(
    @SerialName("profile_id") val profileId: String? = null,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("company_name") val companyName: String? = null,
    @SerialName("required_hours") val requiredHours: Double? = null,
    @SerialName("rendered_hours") val renderedHours: Double? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("working_days") val workingDays: String? = null,
    @SerialName("estimated_completion_date") val estimatedCompletionDate: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class AuthData(
    val token: String,
    val user: UserDto,
    @SerialName("ojt_profile") val ojtProfile: OjtProfileDto? = null
)

@Serializable
data class TokenData(val token: String)

@Serializable
data class MeData(
    val user: UserDto,
    @SerialName("ojt_profile") val ojtProfile: OjtProfileDto? = null
)

@Serializable
data class ForgotPasswordData(val message: String = "If eligible, check your email for a recovery code.")
@Serializable
data class VerifyEmailRequest(val code: String)
@Serializable
data class EmailChangeRequest(val email: String)
@Serializable
data class EnablePasswordRequest(val password: String)
@Serializable
data class ResetTokenData(
    val email: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null
)

@Serializable
data class GoogleUrlData(
    val url: String,
    val state: String,
    @SerialName("redirect_uri") val redirectUri: String? = null
)

@Serializable
data class LogDto(
    @SerialName("log_id") val logId: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("log_date") val logDate: String,
    @SerialName("time_in") val timeIn: String,
    @SerialName("time_out") val timeOut: String? = null,
    @SerialName("break_minutes") val breakMinutes: Int = 0,
    @SerialName("rendered_minutes") val renderedMinutes: Int = 0,
    val status: String = "in_progress",
    @SerialName("hours_rendered") val hoursRendered: Double = 0.0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class MetricsDto(
    @SerialName("profile_configured") val profileConfigured: Boolean = false,
    @SerialName("required_hours") val requiredHours: Double = 0.0,
    @SerialName("rendered_hours") val renderedHours: Double = 0.0,
    @SerialName("remaining_hours") val remainingHours: Double = 0.0,
    @SerialName("completion_percentage") val completionPercentage: Double = 0.0,
    @SerialName("estimated_completion_date") val estimatedCompletionDate: String? = null,
    @SerialName("completed_days") val completedDays: Int = 0,
    @SerialName("average_daily_hours") val averageDailyHours: Double = 0.0,
    @SerialName("active_session") val activeSession: LogDto? = null
)

@Serializable
data class TodayData(
    val date: String,
    val log: LogDto? = null,
    @SerialName("active_session") val activeSession: LogDto? = null,
    @SerialName("profile_configured") val profileConfigured: Boolean = false
)

@Serializable
data class PaginationDto(
    val page: Int = 1,
    val limit: Int = 50,
    val total: Int = 0,
    @SerialName("total_pages") val totalPages: Int = 1,
    @SerialName("has_more") val hasMore: Boolean = false
)

@Serializable
data class LogsData(
    val logs: List<LogDto> = emptyList(),
    val summary: MetricsDto? = null,
    @SerialName("filtered_hours") val filteredHours: Double = 0.0,
    val pagination: PaginationDto? = null
)

@Serializable
data class LogMutationData(
    val log: LogDto? = null,
    val metrics: MetricsDto? = null
)

@Serializable
data class JournalDto(
    @SerialName("journal_id") val journalId: String,
    @SerialName("entry_date") val entryDate: String,
    @SerialName("raw_notes") val rawNotes: String = "",
    @SerialName("polished_content") val polishedContent: String? = null,
    @SerialName("skills_learned") val skillsLearned: String? = null,
    @SerialName("challenges_encountered") val challengesEncountered: String? = null,
    @SerialName("ai_assisted") val aiAssisted: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class JournalsData(
    val journals: List<JournalDto> = emptyList(),
    val pagination: PaginationDto? = null
)

@Serializable
data class JournalData(val journal: JournalDto)

@Serializable
data class AiPolishData(
    val draft: String,
    val model: String? = null,
    val persisted: Boolean = false
)

@Serializable
data class ProfileData(
    @SerialName("ojt_profile") val ojtProfile: OjtProfileDto? = null,
    val metrics: MetricsDto? = null
)

@Serializable
data class UserProfileData(
    val user: UserDto,
    @SerialName("ojt_profile") val ojtProfile: OjtProfileDto? = null
)

@Serializable
data class UserUpdateData(val user: UserDto)

@Serializable
data class WeekDto(
    @SerialName("week_number") val weekNumber: Int,
    @SerialName("week_start") val weekStart: String,
    @SerialName("week_end") val weekEnd: String,
    @SerialName("total_minutes") val totalMinutes: Int = 0,
    @SerialName("total_hours") val totalHours: Double = 0.0,
    @SerialName("has_saved_report") val hasSavedReport: Boolean = false,
    @SerialName("report_id") val reportId: String? = null
)

@Serializable
data class WeeksData(
    val weeks: List<WeekDto> = emptyList(),
    @SerialName("current_week_start") val currentWeekStart: String? = null
)

@Serializable
data class DailyRowDto(
    val date: String,
    val day: String? = null,
    @SerialName("log_id") val logId: String? = null,
    @SerialName("time_in") val timeIn: String? = null,
    @SerialName("time_out") val timeOut: String? = null,
    @SerialName("break_minutes") val breakMinutes: Int? = null,
    @SerialName("rendered_minutes") val renderedMinutes: Int? = null,
    val hours: Double? = null,
    val status: String? = null,
    @SerialName("journal_id") val journalId: String? = null,
    @SerialName("journal_excerpt") val journalExcerpt: String? = null
)

@Serializable
data class JournalExcerptDto(
    @SerialName("journal_id") val journalId: String,
    @SerialName("entry_date") val entryDate: String,
    val excerpt: String = "",
    @SerialName("ai_assisted") val aiAssisted: Boolean = false
)

@Serializable
data class SavedReportDto(
    @SerialName("report_id") val reportId: String,
    @SerialName("week_start") val weekStart: String,
    @SerialName("week_end") val weekEnd: String,
    @SerialName("total_minutes") val totalMinutes: Int = 0,
    val summary: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class WeeklyStudentDto(
    @SerialName("full_name") val fullName: String? = null,
    val email: String? = null,
    @SerialName("student_id_number") val studentIdNumber: String? = null,
    @SerialName("academic_program") val academicProgram: String? = null
)

@Serializable
data class WeeklyProfileDto(
    @SerialName("company_name") val companyName: String? = null,
    @SerialName("required_hours") val requiredHours: Double? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("working_days") val workingDays: String? = null
)

@Serializable
data class WeeklyDetailDto(
    @SerialName("week_number") val weekNumber: Int,
    @SerialName("week_start") val weekStart: String,
    @SerialName("week_end") val weekEnd: String,
    @SerialName("total_minutes") val totalMinutes: Int = 0,
    @SerialName("total_hours") val totalHours: Double = 0.0,
    @SerialName("daily_rows") val dailyRows: List<DailyRowDto> = emptyList(),
    @SerialName("journal_excerpts") val journalExcerpts: List<JournalExcerptDto> = emptyList(),
    @SerialName("saved_report") val savedReport: SavedReportDto? = null,
    val student: WeeklyStudentDto? = null,
    @SerialName("ojt_profile") val ojtProfile: WeeklyProfileDto? = null,
    @SerialName("source_revision") val sourceRevision: String = "",
    val stale: Boolean = false
)

@Serializable
data class SummarizeData(
    val draft: String,
    val model: String? = null,
    val persisted: Boolean = false,
    @SerialName("week_start") val weekStart: String? = null,
    @SerialName("week_end") val weekEnd: String? = null,
    @SerialName("source_revision") val sourceRevision: String = ""
)

@Serializable
data class ReportData(val report: SavedReportDto)
