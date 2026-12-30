package com.internlog.repo;

import com.internlog.domain.WeeklyReport;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeeklyReportRepository extends JpaRepository<WeeklyReport, String> {
    boolean existsByUserUserIdAndWeekStartLessThan(String userId, String weekStart);
    Optional<WeeklyReport> findByUserUserIdAndWeekStart(String userId, String weekStart);
    Optional<WeeklyReport> findByReportIdAndUserUserId(String reportId, String userId);
    long countByUserUserId(String userId);
}
