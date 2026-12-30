package com.internlog.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class Dtos {
    private Dtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Full Name is required.")
            @Size(min = 2, max = 100, message = "Full Name must be between 2 and 100 characters long.")
            String fullName,
            @NotBlank(message = "Email Address is required.")
            @Email(message = "Please provide a valid email address.")
            String email,
            @NotBlank(message = "Password is required.")
            @Size(min = 6, message = "Password must be at least 6 characters long.")
            String password,
            String confirmPassword) {
    }

    public record LoginRequest(
            @NotBlank(message = "Please provide both email and password.")
            @Email(message = "Please provide a valid email address.")
            String email,
            @NotBlank(message = "Please provide both email and password.")
            String password) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password, new password, and password confirmation are all required.")
            String currentPassword,
            @NotBlank(message = "Current password, new password, and password confirmation are all required.")
            @Size(min = 6, message = "New password must be at least 6 characters long.")
            String newPassword,
            @NotBlank(message = "Current password, new password, and password confirmation are all required.")
            String confirmPassword) {
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Please enter your registered email address.")
            @Email(message = "Please enter a valid email address.")
            String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "Recovery token, new password, and password confirmation are all required.")
            String token,
            @NotBlank(message = "Recovery token, new password, and password confirmation are all required.")
            @Size(min = 6, message = "New password must be at least 6 characters long.")
            String newPassword,
            @NotBlank(message = "Recovery token, new password, and password confirmation are all required.")
            String confirmPassword) {
    }

    public record GoogleAuthRequest(String code, String idToken, String state) {
    }

    public record UserDto(
            String userId,
            String fullName,
            String email,
            String role,
            String profilePictureUrl,
            String studentIdNumber,
            String contactNumber,
            String academicProgram,
            String createdAt,
            String updatedAt,
            String lastLoginAt, boolean emailVerified, String passwordState, boolean googleLinked) {
    }

    public record OjtProfileDto(
            String profileId,
            String userId,
            String companyName,
            double requiredHours,
            double renderedHours,
            String startDate,
            String workingDays,
            String estimatedCompletionDate,
            String updatedAt) {
    }

    public record AuthResponse(String token, UserDto user, OjtProfileDto ojtProfile) {
    }

    public record MeResponse(UserDto user, OjtProfileDto ojtProfile) {
    }

    public record TokenData(String token) {
    }

    public record ForgotPasswordData(String message) {}
    public record VerifyEmailRequest(@NotBlank String code) {}
    public record EmailChangeRequest(@NotBlank @Email @Size(max = 255) String email) {}
    public record EnablePasswordRequest(@NotBlank @Size(min = 6) String password) {}
    public record ResetTokenData(String email, String fullName, String expiresAt) {
    }

    public record GoogleUrlResponse(String url, String state, String redirectUri) {
    }

    public record ProfileUpsertRequest(
            @NotBlank(message = "Company Name, Total Required Hours, Official Start Date, and Working Days are all required.")
            @Size(min = 2, message = "Host Company Name must be at least 2 characters long.")
            String companyName,
            @NotNull(message = "Company Name, Total Required Hours, Official Start Date, and Working Days are all required.")
            @DecimalMin(value = "1.0", message = "Total Required Hours must be a positive number between 1 and 2000.")
            @DecimalMax(value = "2000.0", message = "Total Required Hours must be a positive number between 1 and 2000.")
            Double requiredHours,
            @NotBlank(message = "Company Name, Total Required Hours, Official Start Date, and Working Days are all required.")
            @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "Official Start Date must be a valid calendar date in YYYY-MM-DD format.")
            String startDate,
            @NotBlank(message = "Company Name, Total Required Hours, Official Start Date, and Working Days are all required.")
            String workingDays) {
    }

    public record UserProfileUpdateRequest(
            @NotBlank(message = "Full Name and Email Address are required.")
            @Size(min = 2, max = 100, message = "Full Name must be between 2 and 100 characters long.")
            String fullName,
            @NotBlank(message = "Full Name and Email Address are required.")
            @Email(message = "Please provide a valid email address.")
            String email,
            @Size(max = 30, message = "Student ID Number must be 4-30 characters using letters, numbers, or hyphens.")
            String studentIdNumber,
            @Size(max = 20, message = "Contact Number must be 7-20 digits and may include +, -, spaces, or parentheses.")
            String contactNumber,
            @Size(max = 120, message = "Academic Program / Department must be between 2 and 120 characters long.")
            String academicProgram,
            @Size(max = 500, message = "Profile Picture URL must be a valid http:// or https:// web address.")
            String profilePictureUrl) {
    }

    public record ProfileResponse(OjtProfileDto ojtProfile, MetricsDto metrics) {
    }

    public record UserProfileResponse(UserDto user, OjtProfileDto ojtProfile) {
    }

    public record UserUpdateResponse(UserDto user) {
    }

    public record MetricsDto(
            boolean profileConfigured,
            double requiredHours,
            double renderedHours,
            double remainingHours,
            double completionPercentage,
            String estimatedCompletionDate,
            int completedDays,
            double averageDailyHours,
            LogDto activeSession) {
    }

    public record LogDto(
            String logId,
            String userId,
            String logDate,
            String timeIn,
            String timeOut,
            int breakMinutes,
            int renderedMinutes,
            String status,
            double hoursRendered,
            String createdAt,
            String updatedAt) {
    }

    public record TodayResponse(String date, LogDto log, LogDto activeSession, boolean profileConfigured) {
    }

    public record LogsResponse(List<LogDto> logs, MetricsDto summary, double filteredHours, Pagination pagination) {
    }

    public record LogMutationResponse(LogDto log, MetricsDto metrics) {
    }

    public record TimeInRequest(
            @NotBlank(message = "Please provide a valid calendar date in YYYY-MM-DD format.")
            String logDate,
            @NotBlank(message = "Time In must be a valid 24-hour time in HH:MM format.")
            String timeIn,
            @Min(value = 0, message = "Break minutes must be a whole number between 0 and 480.")
            @Max(value = 480, message = "Break minutes must be a whole number between 0 and 480.")
            Integer breakMinutes) {
    }

    public record TimeOutRequest(
            @NotBlank(message = "Time Out must be a valid 24-hour time in HH:MM format.")
            String timeOut) {
    }

    public record UpdateLogRequest(
            @NotBlank(message = "Please provide a valid calendar date in YYYY-MM-DD format.")
            String logDate,
            @NotBlank(message = "Time In must be a valid 24-hour time in HH:MM format.")
            String timeIn,
            String timeOut,
            @NotNull(message = "Break minutes must be a whole number between 0 and 480.")
            @Min(value = 0, message = "Break minutes must be a whole number between 0 and 480.")
            @Max(value = 480, message = "Break minutes must be a whole number between 0 and 480.")
            Integer breakMinutes) {
    }

    public record JournalDto(
            String journalId,
            String entryDate,
            String rawNotes,
            String polishedContent,
            String skillsLearned,
            String challengesEncountered,
            boolean aiAssisted,
            String createdAt,
            String updatedAt) {
    }

    public record JournalsResponse(List<JournalDto> journals, Pagination pagination) {
    }

    public record JournalResponse(JournalDto journal) {
    }

    public record JournalRequest(
            @NotBlank(message = "Journal date must be a valid calendar date in YYYY-MM-DD format.")
            String entryDate,
            @NotBlank(message = "Raw notes must be between 10 and 10,000 characters long.")
            @Size(min = 10, max = 10000, message = "Raw notes must be between 10 and 10,000 characters long.")
            String rawNotes,
            @Size(max = 15000, message = "Polished content must be 15,000 characters or fewer.")
            String polishedContent,
            @Size(max = 3000, message = "Skills learned must be 3,000 characters or fewer.")
            String skillsLearned,
            @Size(max = 3000, message = "Challenges encountered must be 3,000 characters or fewer.")
            String challengesEncountered,
            Boolean aiAssisted) {
    }

    public record AiPolishRequest(
            @NotBlank(message = "Raw notes must be between 10 and 10,000 characters long.")
            @Size(min = 10, max = 10000, message = "Raw notes must be between 10 and 10,000 characters long.")
            String rawNotes,
            @Size(max = 3000, message = "Skills learned must be 3,000 characters or fewer.")
            String skillsLearned,
            @Size(max = 3000, message = "Challenges encountered must be 3,000 characters or fewer.")
            String challengesEncountered,
            String entryDate) {
    }

    public record AiPolishResponse(String draft, String model, boolean persisted) {
    }

    public record Pagination(int page, int limit, long total, int totalPages, boolean hasMore) {
        public static Pagination of(int page, int limit, long total) {
            int pages = Math.max(1, (int) Math.ceil(total / (double) limit));
            return new Pagination(page, limit, total, pages, page < pages);
        }
    }

    public record WeekDto(
            int weekNumber,
            String weekStart,
            String weekEnd,
            int totalMinutes,
            double totalHours,
            boolean hasSavedReport,
            String reportId) {
    }

    public record WeeksResponse(List<WeekDto> weeks, String currentWeekStart, Pagination pagination) {
    }

    public record DailyRowDto(
            String date,
            String day,
            String logId,
            String timeIn,
            String timeOut,
            Integer breakMinutes,
            Integer renderedMinutes,
            Double hours,
            String status,
            String journalId,
            String journalExcerpt) {
    }

    public record JournalExcerptDto(String journalId, String entryDate, String excerpt, boolean aiAssisted) {
    }

    public record SavedReportDto(
            String reportId,
            String weekStart,
            String weekEnd,
            int totalMinutes,
            String summary,
            String createdAt,
            String updatedAt) {
    }

    public record StudentDto(String fullName, String email, String studentIdNumber, String academicProgram) {
    }

    public record WeeklyProfileDto(String companyName, double requiredHours, String startDate, String workingDays) {
    }

    public record WeeklyDetailDto(
            int weekNumber,
            String weekStart,
            String weekEnd,
            int totalMinutes,
            double totalHours,
            List<DailyRowDto> dailyRows,
            List<JournalExcerptDto> journalExcerpts,
            SavedReportDto savedReport,
            StudentDto student,
            WeeklyProfileDto ojtProfile, String sourceRevision, boolean stale) {
    }

    public record SummarizeRequest(@NotBlank(message = "week_start is required in YYYY-MM-DD format.") String weekStart) {
    }

    public record SaveWeeklyRequest(
            @NotBlank(message = "week_start is required in YYYY-MM-DD format.") String weekStart,
            @NotBlank(message = "Summary must be between 1 and 5,000 characters long.")
            @Size(max = 5000, message = "Summary must be between 1 and 5,000 characters long.")
            String summary, @NotBlank String sourceRevision) {
    }

    public record UpdateWeeklyRequest(
            @NotBlank(message = "Summary must be between 1 and 5,000 characters long.")
            @Size(max = 5000, message = "Summary must be between 1 and 5,000 characters long.")
            String summary,
            String weekStart, @NotBlank String sourceRevision) {
    }

    public record SummarizeResponse(String draft, String model, boolean persisted, String weekStart, String weekEnd, String sourceRevision) {
    }

    public record ReportResponse(SavedReportDto report) {
    }
}
