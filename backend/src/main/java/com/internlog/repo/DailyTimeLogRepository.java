package com.internlog.repo;

import com.internlog.domain.DailyTimeLog;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DailyTimeLogRepository extends JpaRepository<DailyTimeLog, String> {
    boolean existsByUserUserIdAndLogDateLessThan(String userId, String logDate);
    Optional<DailyTimeLog> findByUserUserIdAndLogDate(String userId, String logDate);
    Optional<DailyTimeLog> findByLogIdAndUserUserId(String logId, String userId);
    Optional<DailyTimeLog> findFirstByUserUserIdAndStatusOrderByLogDateDescCreatedAtDesc(String userId, String status);
    Page<DailyTimeLog> findByUserUserIdOrderByLogDateDescCreatedAtDesc(String userId, Pageable pageable);
    Page<DailyTimeLog> findByUserUserIdAndLogDateBetweenOrderByLogDateDescCreatedAtDesc(String userId, String from, String to, Pageable pageable);
    List<DailyTimeLog> findByUserUserIdAndStatusAndLogDateBetweenOrderByLogDateAsc(String userId, String status, String from, String to);
    boolean existsByUserUserIdAndLogDateAndStatus(String userId, String logDate, String status);
    long countByUserUserIdAndStatus(String userId, String status);
    long countByUserUserIdAndStatusAndLogDateBetween(String userId, String status, String from, String to);

    @Query("select coalesce(sum(l.renderedMinutes), 0) from DailyTimeLog l where l.user.userId = :userId and l.status = 'completed'")
    long sumCompletedMinutes(@Param("userId") String userId);

    @Query("select coalesce(sum(l.renderedMinutes), 0) from DailyTimeLog l where l.user.userId = :userId and l.logDate between :from and :to")
    long sumRenderedMinutesBetween(@Param("userId") String userId, @Param("from") String from, @Param("to") String to);
}
