package com.internlog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "notification_logs", uniqueConstraints = @UniqueConstraint(name = "uk_notifications_user_type_date", columnNames = {"user_id", "notification_type", "reference_date"}))
@Getter
@Setter
@NoArgsConstructor
public class NotificationLog {
    @Id
    @Column(name = "notification_id", length = 36)
    private String notificationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = "notification_type", nullable = false, length = 50)
    private String notificationType;

    @Column(name = "reference_date", nullable = false, length = 10)
    private String referenceDate;

    @Column(name = "sent_at", length = 40)
    private String sentAt;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "provider_message_id", length = 255)
    private String providerMessageId;

    @Column(name = "error_message", length = 500)
    private String errorMessage;
    @Column(name = "attempt_count")
    private Integer attemptCount;
    @Column(name = "claim_id", length = 36)
    private String claimId;
    @Column(name = "claim_expires_at", length = 40)
    private String claimExpiresAt;
    @Column(name = "next_attempt_at", length = 40)
    private String nextAttemptAt;
}
