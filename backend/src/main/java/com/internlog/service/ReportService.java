package com.internlog.service;

import com.internlog.common.ApiException;
import com.internlog.common.DateTimeUtils;
import com.internlog.common.TextUtils;
import com.internlog.config.AppProperties;
import com.internlog.domain.DailyTimeLog;
import com.internlog.domain.JournalEntry;
import com.internlog.domain.OjtProfile;
import com.internlog.domain.User;
import com.internlog.domain.WeeklyReport;
import com.internlog.dto.Dtos;
import com.internlog.repo.DailyTimeLogRepository;
import com.internlog.repo.JournalEntryRepository;
import com.internlog.repo.OjtProfileRepository;
import com.internlog.repo.UserRepository;
import com.internlog.repo.WeeklyReportRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    public record SaveResult(Dtos.SavedReportDto report, boolean created) {
    }

    public record PdfResult(byte[] bytes, String weekStart) {
    }

    private final UserRepository users;
    private final OjtProfileRepository profiles;
    private final DailyTimeLogRepository logs;
    private final JournalEntryRepository journals;
    private final WeeklyReportRepository reports;
    private final GeminiService geminiService;
    private final PdfService pdfService;
    private final AppProperties properties;

    public ReportService(UserRepository users, OjtProfileRepository profiles, DailyTimeLogRepository logs,
                         JournalEntryRepository journals, WeeklyReportRepository reports,
                         GeminiService geminiService, PdfService pdfService, AppProperties properties) {
        this.users = users;
        this.profiles = profiles;
        this.logs = logs;
        this.journals = journals;
        this.reports = reports;
        this.geminiService = geminiService;
        this.pdfService = pdfService;
        this.properties = properties;
    }

    public Dtos.WeeksResponse listWeeks(String userId, int page, int limit) {
        WeekContext context = weekContext(userId, null);
        List<Dtos.WeekDto> weeks = new ArrayList<>();
        String cursor = context.firstWeekStart;
        int number = 1;
        while (cursor.compareTo(context.currentWeekStart) <= 0) {
            String end = DateTimeUtils.addDays(cursor, 6);
            int minutes = (int) logs.sumRenderedMinutesBetween(userId, cursor, end);
            Optional<WeeklyReport> saved = reports.findByUserUserIdAndWeekStart(userId, cursor);
            weeks.add(new Dtos.WeekDto(number, cursor, end, minutes,
                    DateTimeUtils.minutesToHours(minutes), saved.isPresent(),
                    saved.map(WeeklyReport::getReportId).orElse(null)));
            cursor = DateTimeUtils.addDays(cursor, 7);
            number++;
        }

        long total = weeks.size();
        int from = Math.min((page - 1) * limit, weeks.size());
        int to = Math.min(from + limit, weeks.size());
        return new Dtos.WeeksResponse(new ArrayList<>(weeks.subList(from, to)),
                context.currentWeekStart, Dtos.Pagination.of(page, limit, total));
    }

    @Transactional
    public Dtos.WeeklyDetailDto detail(String userId, String weekStart) {
        users.lockById(userId).orElseThrow();
        return materialize(userId, weekStart);
    }

    private Dtos.WeeklyDetailDto materialize(String userId, String weekStart) {
        WeekContext week = weekContext(userId, weekStart);
        List<DailyTimeLog> logRows = logs.findByUserUserIdAndStatusAndLogDateBetweenOrderByLogDateAsc(
                userId, "completed", week.weekStart, week.weekEnd);
        List<JournalEntry> journalRows = journals.search(userId, null, week.weekStart, week.weekEnd,
                        org.springframework.data.domain.PageRequest.of(0, 200)).getContent();
        journalRows = journalRows.stream()
                .sorted(Comparator.comparing(JournalEntry::getEntryDate))
                .toList();

        Map<String, DailyTimeLog> logsByDate = new LinkedHashMap<>();
        for (DailyTimeLog log : logRows) logsByDate.put(log.getLogDate(), log);
        Map<String, JournalEntry> journalsByDate = new LinkedHashMap<>();
        for (JournalEntry journal : journalRows) journalsByDate.put(journal.getEntryDate(), journal);

        List<String> dates = new ArrayList<>();
        for (String date : logsByDate.keySet()) if (!dates.contains(date)) dates.add(date);
        for (String date : journalsByDate.keySet()) if (!dates.contains(date)) dates.add(date);
        dates.sort(String::compareTo);

        List<Dtos.DailyRowDto> dailyRows = new ArrayList<>();
        for (String date : dates) {
            DailyTimeLog log = logsByDate.get(date);
            JournalEntry journal = journalsByDate.get(date);
            dailyRows.add(new Dtos.DailyRowDto(
                    date,
                    DateTimeUtils.dayName(date),
                    log == null ? null : log.getLogId(),
                    log == null ? null : log.getTimeIn(),
                    log == null ? null : log.getTimeOut(),
                    log == null ? null : log.getBreakMinutes(),
                    log == null ? null : log.getRenderedMinutes(),
                    log == null ? null : DateTimeUtils.minutesToHours(log.getRenderedMinutes()),
                    log == null ? null : log.getStatus(),
                    journal == null ? null : journal.getJournalId(),
                    journal == null ? null : excerpt(journal)));
        }

        List<Dtos.JournalExcerptDto> excerpts = journalRows.stream()
                .map(journal -> new Dtos.JournalExcerptDto(
                        journal.getJournalId(), journal.getEntryDate(), excerpt(journal), journal.isAiAssisted()))
                .toList();

        WeeklyReport saved = reports.findByUserUserIdAndWeekStart(userId, week.weekStart).orElse(null);
        User user = users.findById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "User account not found."));
        int totalMinutes = logRows.stream().mapToInt(DailyTimeLog::getRenderedMinutes).sum();
        Dtos.StudentDto student = new Dtos.StudentDto(user.getFullName(), user.getEmail(),
                user.getStudentIdNumber(), user.getAcademicProgram());
        Dtos.WeeklyProfileDto profile = new Dtos.WeeklyProfileDto(week.profile.getCompanyName(), week.profile.getRequiredHours(),
                week.profile.getStartDate(), week.profile.getWorkingDays());
        String revision = fingerprint(week, dailyRows, journalRows, student, profile);

        return new Dtos.WeeklyDetailDto(
                week.weekNumber,
                week.weekStart,
                week.weekEnd,
                totalMinutes,
                DateTimeUtils.minutesToHours(totalMinutes),
                dailyRows,
                excerpts,
                serialize(saved),
                student, profile, revision, saved != null && !revision.equals(saved.getSourceFingerprint()));
    }

    public Dtos.SummarizeResponse summarize(String userId, String weekStart) {
        Dtos.WeeklyDetailDto detail = materialize(userId, weekStart);
        if (detail.dailyRows().isEmpty() && detail.journalExcerpts().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "No completed time logs or journal entries were found for this week.");
        }
        GeminiService.GeminiResult result = geminiService.summarizeWeeklyReport(
                userId, detail.weekStart(), detail.weekEnd(), detail.dailyRows(), detail.journalExcerpts());
        return new Dtos.SummarizeResponse(result.draft(), result.model(), false,
                detail.weekStart(), detail.weekEnd(), detail.sourceRevision());
    }

    @Transactional
    public SaveResult save(String userId, String weekStart, String summary, String sourceRevision) {
        users.lockById(userId).orElseThrow();
        Dtos.WeeklyDetailDto detail = materialize(userId, weekStart);
        requireRevision(detail, sourceRevision);
        String text = normalizeSummary(summary);
        String now = DateTimeUtils.nowIso();
        Optional<WeeklyReport> existing = reports.findByUserUserIdAndWeekStart(userId, weekStart);
        boolean created = existing.isEmpty();
        WeeklyReport report = existing.orElseGet(() -> {
            WeeklyReport value = new WeeklyReport();
            value.setReportId(UUID.randomUUID().toString());
            value.setUser(users.getReferenceById(userId));
            value.setWeekStart(detail.weekStart());
            value.setCreatedAt(now);
            return value;
        });
        report.setWeekEnd(detail.weekEnd());
        report.setTotalMinutes(detail.totalMinutes());
        report.setSummary(text);
        report.setSourceFingerprint(detail.sourceRevision());
        report.setUpdatedAt(now);
        reports.save(report);
        return new SaveResult(serialize(report), created);
    }

    @Transactional
    public Dtos.SavedReportDto update(String userId, String reportId, String summary, String requestedWeekStart, String sourceRevision) {
        users.lockById(userId).orElseThrow();
        WeeklyReport report = reports.findByReportIdAndUserUserId(reportId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Weekly report not found."));
        if (requestedWeekStart != null && !requestedWeekStart.isBlank()
                && !requestedWeekStart.trim().equals(report.getWeekStart())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The report week cannot be changed.");
        }
        var detail = materialize(userId, report.getWeekStart());
        requireRevision(detail, sourceRevision);
        report.setSummary(normalizeSummary(summary));
        report.setTotalMinutes(detail.totalMinutes());
        report.setWeekEnd(detail.weekEnd());
        report.setSourceFingerprint(detail.sourceRevision());
        report.setUpdatedAt(DateTimeUtils.nowIso());
        reports.save(report);
        return serialize(report);
    }

    @Transactional
    public PdfResult pdf(String userId, String reportId) {
        users.lockById(userId).orElseThrow();
        WeeklyReport report = reports.findByReportIdAndUserUserId(reportId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Weekly report not found."));
        Dtos.WeeklyDetailDto detail = materialize(userId, report.getWeekStart());
        if (detail.stale()) throw new ApiException(HttpStatus.CONFLICT, "Report needs review. Refresh the week and save again before exporting.");
        return new PdfResult(pdfService.render(detail), report.getWeekStart());
    }

    private void requireRevision(Dtos.WeeklyDetailDto detail, String revision) {
        if (!detail.sourceRevision().equals(revision))
            throw new ApiException(HttpStatus.CONFLICT, "Source records changed. Refresh the week, review your draft and save again.");
    }

    private String fingerprint(WeekContext week, List<Dtos.DailyRowDto> rows, List<JournalEntry> journals,
                               Dtos.StudentDto student, Dtos.WeeklyProfileDto profile) {
        try {
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var root = mapper.createObjectNode();
            root.put("version", 1);
            root.put("week", week.weekStart);
            root.put("number", week.weekNumber);
            root.set("rows", mapper.valueToTree(rows));
            root.set("student", mapper.valueToTree(student));
            root.set("profile", mapper.valueToTree(profile));
            var entries = root.putArray("journals");
            for (JournalEntry journal : journals) {
                var entry = entries.addObject();
                entry.put("id", journal.getJournalId()); entry.put("date", journal.getEntryDate());
                entry.put("raw", journal.getRawNotes()); entry.put("polished", journal.getPolishedContent());
                entry.put("skills", journal.getSkillsLearned()); entry.put("challenges", journal.getChallengesEncountered());
                entry.put("ai", journal.isAiAssisted());
            }
            return com.internlog.common.TokenHash.sha256(mapper.writeValueAsString(root));
        } catch (com.fasterxml.jackson.core.JsonProcessingException error) {
            throw new IllegalStateException("Unable to fingerprint report sources", error);
        }
    }
    private WeekContext weekContext(String userId, String requestedWeekStart) {
        OjtProfile profile = profiles.findByUserUserId(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Please configure your OJT profile before generating weekly reports."));
        String today = DateTimeUtils.today(properties.getTimezone());
        String firstWeekStart = DateTimeUtils.weekStart(profile.getStartDate());
        String currentWeekStart = DateTimeUtils.weekStart(today);

        if (requestedWeekStart == null) {
            return new WeekContext(profile, firstWeekStart, currentWeekStart, null, null, 0);
        }
        if (!DateTimeUtils.isValidDate(requestedWeekStart)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Week start must be a valid calendar date in YYYY-MM-DD format.");
        }
        if (!requestedWeekStart.equals(DateTimeUtils.weekStart(requestedWeekStart))) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Week start must be a Monday in YYYY-MM-DD format.");
        }
        if (requestedWeekStart.compareTo(firstWeekStart) < 0
                || requestedWeekStart.compareTo(currentWeekStart) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The requested week must fall within your OJT period.");
        }
        long days = ChronoUnit.DAYS.between(LocalDate.parse(firstWeekStart),
                LocalDate.parse(requestedWeekStart));
        int weekNumber = (int) (days / 7) + 1;
        return new WeekContext(profile, firstWeekStart, currentWeekStart,
                requestedWeekStart, DateTimeUtils.addDays(requestedWeekStart, 6), weekNumber);
    }

    private String normalizeSummary(String summary) {
        String text = summary == null ? "" : summary.trim();
        if (text.isEmpty() || text.length() > 5000) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Summary must be between 1 and 5,000 characters long.");
        }
        return text;
    }

    private String excerpt(JournalEntry journal) {
        String value = journal.getPolishedContent() == null || journal.getPolishedContent().isBlank()
                ? journal.getRawNotes() : journal.getPolishedContent();
        return TextUtils.excerpt(value, 400);
    }

    private Dtos.SavedReportDto serialize(WeeklyReport report) {
        if (report == null) return null;
        return new Dtos.SavedReportDto(report.getReportId(), report.getWeekStart(), report.getWeekEnd(),
                report.getTotalMinutes(), report.getSummary(), report.getCreatedAt(), report.getUpdatedAt());
    }

    private record WeekContext(OjtProfile profile, String firstWeekStart, String currentWeekStart,
                               String weekStart, String weekEnd, int weekNumber) {
    }
}
