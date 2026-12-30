package com.internlog.service;

import com.internlog.common.ApiException;
import com.internlog.common.DateTimeUtils;
import com.internlog.domain.OjtProfile;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.repo.OjtProfileRepository;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {
    private static final List<String> VALID_DAYS = List.of(
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday");

    private final com.internlog.repo.UserRepository users;
    private final OjtProfileRepository profiles;
    private final MetricsService metricsService;
    private final com.internlog.repo.DailyTimeLogRepository logs;
    private final com.internlog.repo.WeeklyReportRepository reports;
    private final com.internlog.repo.JournalEntryRepository journals;

    public ProfileService(com.internlog.repo.UserRepository users, OjtProfileRepository profiles, MetricsService metricsService, com.internlog.repo.DailyTimeLogRepository logs, com.internlog.repo.WeeklyReportRepository reports, com.internlog.repo.JournalEntryRepository journals) {
        this.users = users; this.profiles = profiles;
        this.metricsService = metricsService; this.logs = logs; this.reports = reports; this.journals = journals;
    }

    public Dtos.ProfileResponse getProfile(String userId) {
        Dtos.MetricsDto metrics = metricsService.getMetrics(userId);
        return new Dtos.ProfileResponse(
                profiles.findByUserUserId(userId)
                        .map(profile -> toDto(profile, metrics))
                        .orElse(null),
                metrics);
    }

    @Transactional
    public Dtos.ProfileResponse upsertProfile(User user, Dtos.ProfileUpsertRequest request) {
        if (!DateTimeUtils.isValidDate(request.startDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Official Start Date must be a valid calendar date in YYYY-MM-DD format.");
        }

        List<String> days = Arrays.stream(request.workingDays().split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
        if (days.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please select at least one working day.");
        }
        for (String day : days) {
            if (!VALID_DAYS.contains(day)) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Invalid working day: " + day + ". Use full day names such as Monday or Friday.");
            }
        }

        users.lockById(user.getUserId()).orElseThrow();
        var existing = profiles.findByUserUserId(user.getUserId());
        if (existing.isPresent() && !request.startDate().equals(existing.get().getStartDate())) {
            if (logs.existsByUserUserIdAndLogDateLessThan(user.getUserId(), request.startDate())
                    || reports.existsByUserUserIdAndWeekStartLessThan(user.getUserId(), DateTimeUtils.weekStart(request.startDate()))
                    || (DateTimeUtils.weekStart(request.startDate()).compareTo(DateTimeUtils.weekStart(existing.get().getStartDate())) > 0
                        && journals.countByUserUserIdAndEntryDateBetween(user.getUserId(), DateTimeUtils.weekStart(existing.get().getStartDate()),
                            DateTimeUtils.addDays(DateTimeUtils.weekStart(request.startDate()), -1)) > 0)) {
                throw new ApiException(HttpStatus.CONFLICT, "Start date would invalidate existing attendance, report-eligible journals, or a saved report.");
            }
        }
        String now = DateTimeUtils.nowIso();
        OjtProfile profile = profiles.findByUserUserId(user.getUserId()).orElseGet(() -> {
            OjtProfile created = new OjtProfile();
            created.setProfileId(UUID.randomUUID().toString());
            created.setUser(user);
            created.setRenderedHours(0);
            return created;
        });
        profile.setCompanyName(request.companyName().trim());
        profile.setRequiredHours(request.requiredHours());
        profile.setStartDate(request.startDate());
        profile.setWorkingDays(String.join(",", days));
        profile.setUpdatedAt(now);
        profiles.save(profile);
        metricsService.recalculateProfileCache(user.getUserId());

        Dtos.MetricsDto metrics = metricsService.getMetrics(user.getUserId());
        return new Dtos.ProfileResponse(toDto(profile, metrics), metrics);
    }

    private Dtos.OjtProfileDto toDto(OjtProfile profile, Dtos.MetricsDto metrics) {
        return new Dtos.OjtProfileDto(
                profile.getProfileId(),
                profile.getUser().getUserId(),
                profile.getCompanyName(),
                profile.getRequiredHours(),
                metrics.renderedHours(),
                profile.getStartDate(),
                profile.getWorkingDays(),
                metrics.estimatedCompletionDate(),
                profile.getUpdatedAt());
    }
}
