package com.internlog.service;

import com.internlog.common.DateTimeUtils;
import com.internlog.config.AppProperties;
import com.internlog.domain.OjtProfile;
import com.internlog.dto.Dtos.MetricsDto;
import com.internlog.repo.DailyTimeLogRepository;
import com.internlog.repo.OjtProfileRepository;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MetricsService {
    private final OjtProfileRepository profiles;
    private final DailyTimeLogRepository logs;
    private final AppProperties properties;

    public MetricsService(OjtProfileRepository profiles, DailyTimeLogRepository logs, AppProperties properties) {
        this.profiles = profiles;
        this.logs = logs;
        this.properties = properties;
    }

    public MetricsDto getMetrics(String userId) {
        Optional<OjtProfile> profile = profiles.findByUserUserId(userId);
        if (profile.isEmpty()) {
            return new MetricsDto(false, 0, 0, 0, 0, null, 0, 0, null);
        }

        long minutes = logs.sumCompletedMinutes(userId);
        long completedDays = logs.countByUserUserIdAndStatus(userId, "completed");
        double renderedHours = DateTimeUtils.minutesToHours(minutes);
        double requiredHours = profile.get().getRequiredHours();
        double remainingHours = Math.max(0, Math.round((requiredHours - renderedHours) * 100.0) / 100.0);
        double percentage = requiredHours > 0
                ? Math.min(100, Math.round((renderedHours / requiredHours) * 1000.0) / 10.0)
                : 0;
        double averageDailyHours = completedDays > 0
                ? Math.round((renderedHours / completedDays) * 100.0) / 100.0
                : 8;
        String today = DateTimeUtils.today(properties.getTimezone());
        String forecast = computeEstimatedCompletionDate(
                profile.get().getStartDate(),
                requiredHours,
                minutes / 60.0,
                completedDays > 0 ? minutes / (60.0 * completedDays) : 8.0,
                profile.get().getWorkingDays(),
                today, logs.existsByUserUserIdAndLogDateAndStatus(userId, today, "completed"));

        return new MetricsDto(
                true,
                requiredHours,
                renderedHours,
                remainingHours,
                percentage,
                forecast,
                (int) completedDays,
                averageDailyHours,
                null);
    }

    public String computeEstimatedCompletionDate(
            String startDate,
            double requiredHours,
            double renderedHours,
            double averageDailyHours,
            String workingDays,
            String today) {
        return computeEstimatedCompletionDate(startDate, requiredHours, renderedHours, averageDailyHours, workingDays, today, false);
    }

    public String computeEstimatedCompletionDate(String startDate, double requiredHours, double renderedHours,
            double averageDailyHours, String workingDays, String today, boolean todayCompleted) {
        double remaining = requiredHours - renderedHours;
        if (!Double.isFinite(remaining) || remaining <= 0) return today;

        List<String> activeDays = normalizeWorkingDays(workingDays);
        if (activeDays.isEmpty()) return null;

        double dailyHours = Double.isFinite(averageDailyHours) && averageDailyHours > 0
                ? Math.min(averageDailyHours, 24)
                : 8;
        LocalDate cursor = startDate != null && startDate.compareTo(today) > 0
                ? LocalDate.parse(startDate)
                : LocalDate.parse(today).plusDays(todayCompleted ? 1 : 0);
        double remainingHours = remaining;
        int safety = 0;

        while (remainingHours > 0 && safety < 1500) {
            if (isWorkingDay(cursor.toString(), activeDays)) {
                remainingHours -= dailyHours;
                if (remainingHours <= 0) return cursor.toString();
            }
            cursor = cursor.plusDays(1);
            safety++;
        }
        return null;
    }

    public List<String> normalizeWorkingDays(String workingDays) {
        if (workingDays == null) return List.of();
        return Arrays.stream(workingDays.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
    }

    public boolean isWorkingDay(String date, List<String> workingDays) {
        return workingDays.contains(DateTimeUtils.dayName(date));
    }

    @Transactional
    public MetricsDto recalculateProfileCache(String userId) {
        Optional<OjtProfile> profile = profiles.findByUserUserId(userId);
        if (profile.isEmpty()) return getMetrics(userId);

        MetricsDto metrics = getMetrics(userId);
        profile.get().setRenderedHours(metrics.renderedHours());
        profile.get().setEstimatedCompletionDate(metrics.estimatedCompletionDate());
        profile.get().setUpdatedAt(DateTimeUtils.nowIso());
        profiles.save(profile.get());
        return metrics;
    }
}
