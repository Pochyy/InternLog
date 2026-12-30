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
@Table(name = "weekly_reports", uniqueConstraints = @UniqueConstraint(name = "uk_reports_user_week", columnNames = {"user_id", "week_start"}))
@Getter
@Setter
@NoArgsConstructor
public class WeeklyReport {
    @Id
    @Column(name = "report_id", length = 36)
    private String reportId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = "week_start", nullable = false, length = 10)
    private String weekStart;

    @Column(name = "week_end", nullable = false, length = 10)
    private String weekEnd;

    @Column(name = "total_minutes", nullable = false)
    private int totalMinutes = 0;

    @Column(nullable = false, length = 5000)
    private String summary;

    @Column(name = "created_at", nullable = false, length = 40)
    private String createdAt;

    @Column(name = "updated_at", nullable = false, length = 40)
    private String updatedAt;

    @Column(name = "source_fingerprint", length = 64)
    private String sourceFingerprint;
}
