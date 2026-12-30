package com.internlog.service;

import com.internlog.domain.NotificationLog;
import com.internlog.domain.User;
import com.internlog.repo.NotificationLogRepository;
import com.internlog.repo.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.UUID;

@Service
public class ReminderClaimService {
    public record Claim(String notificationId, String claimId, String email) {}
    private final NotificationLogRepository notifications;
    private final UserRepository users;
    public ReminderClaimService(NotificationLogRepository notifications, UserRepository users) {
        this.notifications = notifications; this.users = users;
    }

    @Transactional
    public Claim claim(String userId, String type, String referenceDate, Instant now) {
        User user = users.lockById(userId).orElseThrow();
        if (!Boolean.TRUE.equals(user.getEmailVerified())) return null;
        var existing = notifications.findByUserUserIdAndNotificationTypeAndReferenceDate(userId, type, referenceDate);
        NotificationLog record = existing.orElseGet(NotificationLog::new);
        if (existing.isPresent()) {
            String status = record.getStatus();
            if ("sending".equals(status)) {
                if (record.getClaimExpiresAt() == null || !Instant.parse(record.getClaimExpiresAt()).isAfter(now)) {
                    record.setStatus("unknown"); record.setErrorMessage("Previous delivery outcome unknown.");
                    notifications.save(record);
                }
                return null;
            }
            if ("pending".equals(status) && record.getAttemptCount() == null) {
                record.setStatus("unknown"); record.setErrorMessage("Legacy delivery outcome unknown.");
                notifications.save(record);
                return null;
            }
            if (!"retry".equals(status) || record.getAttemptCount() == null || record.getAttemptCount() >= 3
                    || record.getNextAttemptAt() == null || Instant.parse(record.getNextAttemptAt()).isAfter(now)) return null;
        } else {
            record.setNotificationId(UUID.randomUUID().toString());
            record.setUser(user); record.setNotificationType(type); record.setReferenceDate(referenceDate);
            record.setAttemptCount(0);
        }
        record.setStatus("sending");
        record.setAttemptCount(record.getAttemptCount() + 1);
        record.setClaimId(UUID.randomUUID().toString());
        record.setClaimExpiresAt(now.plusSeconds(300).toString());
        record.setNextAttemptAt(null);
        notifications.saveAndFlush(record);
        return new Claim(record.getNotificationId(), record.getClaimId(), user.getEmail());
    }

    @Transactional
    public void finish(String userId, Claim claim, EmailService.EmailResult result, Instant now) {
        users.lockById(userId).orElseThrow();
        NotificationLog record = notifications.findById(claim.notificationId()).orElseThrow();
        if (!"sending".equals(record.getStatus()) || !claim.claimId().equals(record.getClaimId())) return;
        record.setClaimExpiresAt(null);
        if (result != null && result.ok()) {
            record.setStatus("sent"); record.setSentAt(now.toString());
            record.setProviderMessageId(result.messageId()); record.setErrorMessage(null);
        } else if (result != null && result.statusCode() == 429 && record.getAttemptCount() < 3) {
            record.setStatus("retry");
            record.setErrorMessage("Provider rate limited the request.");
            record.setNextAttemptAt(now.plusSeconds(record.getAttemptCount() == 1 ? 900 : 2700).toString());
        } else if (result == null || result.statusCode() >= 500) {
            record.setStatus("unknown"); record.setErrorMessage("Provider acceptance could not be confirmed.");
        } else {
            record.setStatus("failed"); record.setErrorMessage("Provider did not accept the notification.");
        }
        notifications.save(record);
    }
}