package com.internlog.repo;

import com.internlog.domain.NotificationLog;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, String> {
    Optional<NotificationLog> findByUserUserIdAndNotificationTypeAndReferenceDate(
            String userId, String notificationType, String referenceDate);
}
