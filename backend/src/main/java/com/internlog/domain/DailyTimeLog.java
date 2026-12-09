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
@Table(name = "daily_time_logs", uniqueConstraints = @UniqueConstraint(name = "uk_logs_user_date", columnNames = {"user_id", "log_date"}))
@Getter
@Setter
@NoArgsConstructor
public class DailyTimeLog {
    @Id
    @Column(name = "log_id", length = 36)
    private String logId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = "log_date", nullable = false, length = 10)
    private String logDate;

    @Column(name = "time_in", nullable = false, length = 5)
    private String timeIn;

    @Column(name = "time_out", length = 5)
    private String timeOut;

    @Column(name = "break_minutes", nullable = false)
    private int breakMinutes = 60;

    @Column(name = "rendered_minutes", nullable = false)
    private int renderedMinutes = 0;

    @Column(nullable = false, length = 20)
    private String status = "in_progress";

    @Column(name = "created_at", nullable = false, length = 40)
    private String createdAt;

    @Column(name = "updated_at", nullable = false, length = 40)
    private String updatedAt;
}
