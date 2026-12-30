package com.internlog.service;

import com.internlog.common.ApiException;
import com.internlog.common.DateTimeUtils;
import com.internlog.config.AppProperties;
import com.internlog.domain.DailyTimeLog;
import com.internlog.domain.OjtProfile;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.repo.DailyTimeLogRepository;
import com.internlog.repo.OjtProfileRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LogService {
    private final com.internlog.repo.UserRepository users;
    private final DailyTimeLogRepository logs;
    private final OjtProfileRepository profiles;
    private final MetricsService metricsService;
    private final AppProperties properties;

    public LogService(com.internlog.repo.UserRepository users, DailyTimeLogRepository logs, OjtProfileRepository profiles,
                      MetricsService metricsService, AppProperties properties) {
        this.users = users; this.logs = logs;
        this.profiles = profiles;
        this.metricsService = metricsService;
        this.properties = properties;
    }

    public Dtos.TodayResponse today(User user) {
        String date = DateTimeUtils.today(properties.getTimezone());
        DailyTimeLog log = logs.findByUserUserIdAndLogDate(user.getUserId(), date).orElse(null);
        DailyTimeLog active = activeSession(user.getUserId());
        return new Dtos.TodayResponse(date, serialize(log), serialize(active),
                profiles.findByUserUserId(user.getUserId()).isPresent());
    }

    public Dtos.MetricsDto summary(User user) {
        return withActive(metricsService.getMetrics(user.getUserId()), user.getUserId());
    }

    public Dtos.LogsResponse list(User user, String from, String to, int page, int limit) {
        if (from != null && !from.isBlank() && !DateTimeUtils.isValidDate(from)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The from filter must be a valid date in YYYY-MM-DD format.");
        }
        if (to != null && !to.isBlank() && !DateTimeUtils.isValidDate(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The to filter must be a valid date in YYYY-MM-DD format.");
        }
        if (from != null && to != null && !from.isBlank() && !to.isBlank() && from.compareTo(to) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The from date cannot be later than the to date.");
        }

        PageRequest pageable = PageRequest.of(page - 1, limit);
        Page<DailyTimeLog> result;
        long filteredMinutes;
        if ((from == null || from.isBlank()) && (to == null || to.isBlank())) {
            result = logs.findByUserUserIdOrderByLogDateDescCreatedAtDesc(user.getUserId(), pageable);
            filteredMinutes = logs.sumRenderedMinutesBetween(user.getUserId(), "0000-00-00", "9999-99-99");
        } else {
            String fromDate = from == null || from.isBlank() ? "0000-00-00" : from;
            String toDate = to == null || to.isBlank() ? "9999-99-99" : to;
            result = logs.findByUserUserIdAndLogDateBetweenOrderByLogDateDescCreatedAtDesc(
                    user.getUserId(), fromDate, toDate, pageable);
            filteredMinutes = logs.sumRenderedMinutesBetween(user.getUserId(), fromDate, toDate);
        }

        List<Dtos.LogDto> items = result.getContent().stream().map(this::serialize).toList();
        return new Dtos.LogsResponse(items, withActive(metricsService.getMetrics(user.getUserId()), user.getUserId()),
                DateTimeUtils.minutesToHours(filteredMinutes),
                Dtos.Pagination.of(page, limit, result.getTotalElements()));
    }

    @Transactional
    public Dtos.LogMutationResponse timeIn(User user, Dtos.TimeInRequest request) {
        users.lockById(user.getUserId()).orElseThrow();
        OjtProfile profile = profiles.findByUserUserId(user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Please configure your OJT profile before logging training hours."));
        String date = request.logDate();
        if (!DateTimeUtils.isValidDate(date)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Please provide a valid calendar date in YYYY-MM-DD format.");
        }
        String today = DateTimeUtils.today(properties.getTimezone());
        if (date.compareTo(today) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Future dates cannot be logged.");
        }
        if (profile.getStartDate() != null && date.compareTo(profile.getStartDate()) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Time logs cannot be dated before your official OJT start date (" + profile.getStartDate() + ").");
        }
        if (!DateTimeUtils.isValidTime(request.timeIn())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Time In must be a valid 24-hour time in HH:MM format.");
        }
        int breakMinutes = request.breakMinutes() == null ? 60 : request.breakMinutes();
        if (breakMinutes < 0 || breakMinutes > 480) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Break minutes must be a whole number between 0 and 480.");
        }

        DailyTimeLog active = activeSession(user.getUserId());
        if (active != null) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "You have an unfinished session for " + active.getLogDate()
                            + ". Complete or delete it before starting a new one.");
        }
        if (logs.findByUserUserIdAndLogDate(user.getUserId(), date).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "A time log already exists for this date. Edit the existing log instead.");
        }

        String now = DateTimeUtils.nowIso();
        DailyTimeLog log = new DailyTimeLog();
        log.setLogId(UUID.randomUUID().toString());
        log.setUser(user);
        log.setLogDate(date);
        log.setTimeIn(request.timeIn());
        log.setBreakMinutes(breakMinutes);
        log.setRenderedMinutes(0);
        log.setStatus("in_progress");
        log.setCreatedAt(now);
        log.setUpdatedAt(now);
        logs.save(log);

        return new Dtos.LogMutationResponse(serialize(log), metricsService.getMetrics(user.getUserId()));
    }

    @Transactional
    public Dtos.LogMutationResponse timeOut(User user, String logId, Dtos.TimeOutRequest request) {
        users.lockById(user.getUserId()).orElseThrow();
        DailyTimeLog log = ownedLog(user, logId);
        if ("completed".equals(log.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This time log is already completed. Edit it instead.");
        }
        if (!DateTimeUtils.isValidTime(request.timeOut())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Time Out must be a valid 24-hour time in HH:MM format.");
        }
        int inMinutes = DateTimeUtils.timeToMinutes(log.getTimeIn());
        int outMinutes = DateTimeUtils.timeToMinutes(request.timeOut());
        int shiftMinutes = outMinutes - inMinutes;
        int renderedMinutes = shiftMinutes - log.getBreakMinutes();
        if (shiftMinutes <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Time Out must be later than Time In on the same calendar day.");
        }
        if (renderedMinutes <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The break must be shorter than the total shift so rendered hours are greater than zero.");
        }
        if (shiftMinutes > 960) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A single time log cannot exceed 16 hours.");
        }

        log.setTimeOut(request.timeOut());
        log.setRenderedMinutes(renderedMinutes);
        log.setStatus("completed");
        log.setUpdatedAt(DateTimeUtils.nowIso());
        logs.save(log);
        metricsService.recalculateProfileCache(user.getUserId());
        return new Dtos.LogMutationResponse(serialize(log), metricsService.getMetrics(user.getUserId()));
    }

    @Transactional
    public Dtos.LogMutationResponse update(User user, String logId, Dtos.UpdateLogRequest request) {
        users.lockById(user.getUserId()).orElseThrow();
        DailyTimeLog log = ownedLog(user, logId);
        OjtProfile profile = profiles.findByUserUserId(user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "Please configure your OJT profile before changing training hours."));

        if (!DateTimeUtils.isValidDate(request.logDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Please provide a valid calendar date in YYYY-MM-DD format.");
        }
        String today = DateTimeUtils.today(properties.getTimezone());
        if (request.logDate().compareTo(today) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Future dates cannot be logged.");
        }
        if (profile.getStartDate() != null && request.logDate().compareTo(profile.getStartDate()) < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Time logs cannot be dated before your official OJT start date (" + profile.getStartDate() + ").");
        }
        if (!request.logDate().equals(log.getLogDate())) {
            Optional<DailyTimeLog> duplicate = logs.findByUserUserIdAndLogDate(user.getUserId(), request.logDate());
            if (duplicate.isPresent() && !duplicate.get().getLogId().equals(logId)) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "A time log already exists for this date. Edit the existing log instead.");
            }
        }
        if (!DateTimeUtils.isValidTime(request.timeIn())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Time In must be a valid 24-hour time in HH:MM format.");
        }
        int breakMinutes = request.breakMinutes() == null ? log.getBreakMinutes() : request.breakMinutes();
        if (breakMinutes < 0 || breakMinutes > 480) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Break minutes must be a whole number between 0 and 480.");
        }

        String timeOut = request.timeOut() == null || request.timeOut().isBlank()
                ? null : request.timeOut().trim();
        if ("completed".equals(log.getStatus()) && timeOut == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "A completed time log cannot be changed back to an in-progress session.");
        }

        int renderedMinutes = 0;
        String status = "in_progress";
        if (timeOut != null) {
            if (!DateTimeUtils.isValidTime(timeOut)) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Time Out must be a valid 24-hour time in HH:MM format.");
            }
            int inMinutes = DateTimeUtils.timeToMinutes(request.timeIn());
            int outMinutes = DateTimeUtils.timeToMinutes(timeOut);
            int shiftMinutes = outMinutes - inMinutes;
            renderedMinutes = shiftMinutes - breakMinutes;
            if (shiftMinutes <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Time Out must be later than Time In on the same calendar day.");
            }
            if (renderedMinutes <= 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "The break must be shorter than the total shift so rendered hours are greater than zero.");
            }
            if (shiftMinutes > 960) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "A single time log cannot exceed 16 hours.");
            }
            status = "completed";
        }

        log.setLogDate(request.logDate());
        log.setTimeIn(request.timeIn());
        log.setTimeOut(timeOut);
        log.setBreakMinutes(breakMinutes);
        log.setRenderedMinutes(renderedMinutes);
        log.setStatus(status);
        log.setUpdatedAt(DateTimeUtils.nowIso());
        logs.save(log);
        metricsService.recalculateProfileCache(user.getUserId());
        return new Dtos.LogMutationResponse(serialize(log), metricsService.getMetrics(user.getUserId()));
    }

    @Transactional
    public Dtos.LogMutationResponse delete(User user, String logId) {
        users.lockById(user.getUserId()).orElseThrow();
        DailyTimeLog log = ownedLog(user, logId);
        logs.delete(log);
        metricsService.recalculateProfileCache(user.getUserId());
        return new Dtos.LogMutationResponse(null, metricsService.getMetrics(user.getUserId()));
    }

    private DailyTimeLog ownedLog(User user, String logId) {
        return logs.findByLogIdAndUserUserId(logId, user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Time log not found."));
    }

    private DailyTimeLog activeSession(String userId) {
        return logs.findFirstByUserUserIdAndStatusOrderByLogDateDescCreatedAtDesc(userId, "in_progress")
                .orElse(null);
    }

    private Dtos.MetricsDto withActive(Dtos.MetricsDto metrics, String userId) {
        return new Dtos.MetricsDto(metrics.profileConfigured(), metrics.requiredHours(),
                metrics.renderedHours(), metrics.remainingHours(), metrics.completionPercentage(),
                metrics.estimatedCompletionDate(), metrics.completedDays(), metrics.averageDailyHours(),
                serialize(activeSession(userId)));
    }

    public Dtos.LogDto serialize(DailyTimeLog log) {
        if (log == null) return null;
        return new Dtos.LogDto(
                log.getLogId(),
                log.getUser().getUserId(),
                log.getLogDate(),
                log.getTimeIn(),
                log.getTimeOut(),
                log.getBreakMinutes(),
                log.getRenderedMinutes(),
                log.getStatus(),
                DateTimeUtils.minutesToHours(log.getRenderedMinutes()),
                log.getCreatedAt(),
                log.getUpdatedAt());
    }
}
