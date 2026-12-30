package com.internlog.service;

import com.internlog.common.DateTimeUtils;
import com.internlog.common.TextUtils;
import com.internlog.config.AppProperties;
import com.internlog.domain.DailyTimeLog;
import com.internlog.domain.NotificationLog;
import com.internlog.domain.OjtProfile;
import com.internlog.domain.User;
import com.internlog.repo.DailyTimeLogRepository;
import com.internlog.repo.JournalEntryRepository;
import com.internlog.repo.NotificationLogRepository;
import com.internlog.repo.OjtProfileRepository;
import com.internlog.repo.UserRepository;
import com.internlog.repo.WeeklyReportRepository;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class ReminderService {
    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);
    private static final String UNLOGGED_DAY = "unlogged_day";
    private static final String PENDING_WEEKLY_REPORT = "pending_weekly_report";

    private final UserRepository users;
    private final OjtProfileRepository profiles;
    private final DailyTimeLogRepository logs;
    private final JournalEntryRepository journals;
    private final WeeklyReportRepository reports;
    private final EmailService emailService;
    private final MetricsService metricsService;
    private final ReminderClaimService claims;
    private final AppProperties properties;

    public ReminderService(UserRepository users, OjtProfileRepository profiles, DailyTimeLogRepository logs,
                           JournalEntryRepository journals, WeeklyReportRepository reports,
                           EmailService emailService,
                           MetricsService metricsService,
                           AppProperties properties, ReminderClaimService claims) {
        this.users = users;
        this.profiles = profiles;
        this.logs = logs;
        this.journals = journals;
        this.reports = reports;
        this.emailService = emailService;
        this.metricsService = metricsService;

        this.properties = properties; this.claims = claims;
    }

    @Scheduled(fixedDelay = 15 * 60 * 1000L, initialDelay = 60_000L)
    public void tick() {
        AppProperties.Reminders reminders = properties.getReminders();
        if (!reminders.isEnabled()) return;

        ZonedDateTime now = ZonedDateTime.now(ZoneId.of(properties.getTimezone()));
        String date = now.toLocalDate().toString();
        if (now.getHour() < reminders.getHour()) return;
        // A fresh eligibility scan permits same-day retries. Per-notification claims are authoritative.
        try {
            Map<String, Object> result = runReminders(null, date, false);
            log.info("Reminder run {} enabled={} unlogged={} weekly={}", date,
                    result.get("enabled"), counts(result.get("unlogged")), counts(result.get("weekly")));
        } catch (Exception error) {
            log.error("Reminder scan failed; eligible records will be reconsidered on the next tick.");
        }
    }
    @SuppressWarnings("unchecked")
    private String counts(Object value) {
        if (!(value instanceof Map<?, ?> map)) return "0/0/0";
        return map.get("sent") + "/" + map.get("skipped") + "/" + map.get("failed");
    }

    public Map<String, Object> runReminders(String userId, String today, boolean force) {
        String date = today == null || today.isBlank()
                ? DateTimeUtils.today(properties.getTimezone()) : today;
        if (!properties.getReminders().isEnabled()) {
            Map<String, Object> disabled = new LinkedHashMap<>();
            disabled.put("enabled", false);
            disabled.put("skipped", true);
            disabled.put("reason", "disabled");
            disabled.put("today", date);
            disabled.put("unlogged", emptySummary());
            disabled.put("weekly", emptySummary());
            return disabled;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enabled", true);
        result.put("today", date);
        result.put("unlogged", runUnloggedDayReminders(date, userId));
        result.put("weekly", runPendingWeeklyReportReminders(date, userId, force));
        return result;
    }

    public Map<String, Object> runUnloggedDayReminders(String today, String userId) {
        String date = today == null || today.isBlank()
                ? DateTimeUtils.today(properties.getTimezone()) : today;
        String dayName = DateTimeUtils.dayName(date);
        List<StudentRow> rows = studentRows(userId, true);
        Summary summary = new Summary(rows.size());

        for (StudentRow row : rows) {
            OjtProfile profile = row.profile();
            if (date.compareTo(profile.getStartDate()) < 0) {
                summary.skip(row.user(), "before_ojt_start");
                continue;
            }
            List<String> workingDays = metricsService.normalizeWorkingDays(profile.getWorkingDays());
            if (!metricsService.isWorkingDay(date, workingDays)) {
                summary.skip(row.user(), "not_working_day");
                continue;
            }
            var metrics = metricsService.getMetrics(row.user().getUserId());
            if (metrics.requiredHours() > 0 && metrics.renderedHours() >= metrics.requiredHours()) {
                summary.skip(row.user(), "hours_complete");
                continue;
            }
            if (logs.existsByUserUserIdAndLogDateAndStatus(row.user().getUserId(), date, "completed")) {
                summary.skip(row.user(), "already_logged");
                continue;
            }
            deliver(summary, row.user(), UNLOGGED_DAY, date,
                    unloggedEmail(row.user(), date, dayName));
        }

        return summary.toMap();
    }

    public Map<String, Object> runPendingWeeklyReportReminders(String referenceDate, String userId, boolean force) {
        String date = referenceDate == null || referenceDate.isBlank()
                ? DateTimeUtils.today(properties.getTimezone()) : referenceDate;
        String weeklyDay = properties.getReminders().getWeeklyDay();
        if (!force && !DateTimeUtils.dayName(date).equalsIgnoreCase(weeklyDay)) {
            Summary skipped = new Summary(0);
            skipped.skippedReason = "not_weekly_check_day";
            return skipped.toMap();
        }

        String weekStart = DateTimeUtils.weekStart(date);
        String weekEnd = DateTimeUtils.addDays(weekStart, 6);
        List<StudentRow> rows = studentRows(userId, false);
        Summary summary = new Summary(rows.size());

        for (StudentRow row : rows) {
            if (row.profile() == null) {
                summary.skip(row.user(), "no_profile");
                continue;
            }
            OjtProfile profile = row.profile();
            if (weekStart.compareTo(DateTimeUtils.weekStart(profile.getStartDate())) < 0) {
                summary.skip(row.user(), "before_ojt_start");
                continue;
            }
            var metrics = metricsService.getMetrics(row.user().getUserId());
            if (metrics.requiredHours() > 0 && metrics.renderedHours() >= metrics.requiredHours()) {
                summary.skip(row.user(), "hours_complete");
                continue;
            }
            long completedLogs = logs.countByUserUserIdAndStatusAndLogDateBetween(
                    row.user().getUserId(), "completed", weekStart, weekEnd);
            long journalCount = journals.countByUserUserIdAndEntryDateBetween(
                    row.user().getUserId(), weekStart, weekEnd);
            if (completedLogs == 0 && journalCount == 0) {
                summary.skip(row.user(), "no_week_entries");
                continue;
            }
            if (reports.findByUserUserIdAndWeekStart(row.user().getUserId(), weekStart).isPresent()) {
                summary.skip(row.user(), "report_saved");
                continue;
            }
            deliver(summary, row.user(), PENDING_WEEKLY_REPORT, weekStart,
                    weeklyEmail(row.user(), weekStart, weekEnd));
        }

        return summary.toMap();
    }

    private void deliver(Summary summary, User user, String type, String referenceDate, EmailContent email) {
        ReminderClaimService.Claim claim = claims.claim(user.getUserId(), type, referenceDate, java.time.Instant.now());
        if (claim == null) { summary.skip(user, "not_eligible_or_already_claimed"); return; }
        EmailService.EmailResult result;
        try {
            result = emailService.sendEmail(claim.email(), email.subject(), email.text(), email.html());
        } catch (RuntimeException ex) {
            result = null;
        }
        claims.finish(user.getUserId(), claim, result, java.time.Instant.now());
        if (result != null && result.ok()) summary.sent(user);
        else summary.failed(user, "Email acceptance not confirmed.");
    }
    private List<StudentRow> studentRows(String userId, boolean requireProfile) {
        List<StudentRow> rows = new ArrayList<>();
        for (User user : users.findByRole("student")) {
            if (!Boolean.TRUE.equals(user.getEmailVerified())) continue;
            if (userId != null && !userId.isBlank() && !userId.equals(user.getUserId())) continue;
            Optional<OjtProfile> profile = profiles.findByUserUserId(user.getUserId());
            if (requireProfile && profile.isEmpty()) continue;
            rows.add(new StudentRow(user, profile.orElse(null)));
        }
        return rows;
    }

    private EmailContent unloggedEmail(User user, String date, String dayName) {
        String name = user.getFullName() == null ? "Student" : user.getFullName().trim();
        String link = properties.getReminders().getAppBaseUrl().replaceAll("/+$", "") + "/time-logs";
        String subject = "InternLog reminder: log your hours for " + date;
        String text = "Hi " + name + ",\n\nNo completed time log was found for " + date + " (" + dayName
                + ").\nLog your hours here: " + link + "\n\n— InternLog";
        String html = "<p>Hi " + TextUtils.escapeHtml(name) + ",</p>"
                + "<p>No completed time log was found for " + TextUtils.escapeHtml(date)
                + " (" + TextUtils.escapeHtml(dayName) + ").</p>"
                + "<p><a href=\"" + TextUtils.escapeHtml(link) + "\">Open Time Logs</a></p>"
                + "<p>— InternLog</p>";
        return new EmailContent(subject, text, html);
    }

    private EmailContent weeklyEmail(User user, String weekStart, String weekEnd) {
        String name = user.getFullName() == null ? "Student" : user.getFullName().trim();
        String link = properties.getReminders().getAppBaseUrl().replaceAll("/+$", "") + "/reports";
        String subject = "InternLog reminder: weekly report for " + weekStart + " to " + weekEnd + " is pending";
        String text = "Hi " + name + ",\n\nYour weekly report for " + weekStart + " to " + weekEnd
                + " has not been saved yet.\nCompile and save it here: " + link + "\n\n— InternLog";
        String html = "<p>Hi " + TextUtils.escapeHtml(name) + ",</p>"
                + "<p>Your weekly report for " + TextUtils.escapeHtml(weekStart) + " to "
                + TextUtils.escapeHtml(weekEnd) + " has not been saved yet.</p>"
                + "<p><a href=\"" + TextUtils.escapeHtml(link) + "\">Open Weekly Reports</a></p>"
                + "<p>— InternLog</p>";
        return new EmailContent(subject, text, html);
    }

    private Map<String, Object> emptySummary() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("candidates", 0);
        map.put("sent", 0);
        map.put("skipped", 0);
        map.put("failed", 0);
        map.put("results", List.of());
        return map;
    }

    private record StudentRow(User user, OjtProfile profile) {
    }

    private record EmailContent(String subject, String text, String html) {
    }

    private static final class Summary {
        private final int candidates;
        private int sent;
        private int skipped;
        private int failed;
        private String skippedReason;
        private final List<Map<String, Object>> results = new ArrayList<>();

        private Summary(int candidates) {
            this.candidates = candidates;
        }

        private void sent(User user) {
            sent++;
            results.add(Map.of("user_id", user.getUserId(), "status", "sent"));
        }

        private void skip(User user, String reason) {
            skipped++;
            results.add(Map.of("user_id", user.getUserId(), "status", "skipped", "reason", reason));
        }

        private void failed(User user, String error) {
            failed++;
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("user_id", user.getUserId());
            result.put("status", "failed");
            result.put("error", error == null ? "Email failed." : error);
            results.add(result);
        }

        private Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            if (skippedReason != null) map.put("reason", skippedReason);
            map.put("candidates", candidates);
            map.put("sent", sent);
            map.put("skipped", skipped);
            map.put("failed", failed);
            map.put("results", results);
            return map;
        }
    }
}
