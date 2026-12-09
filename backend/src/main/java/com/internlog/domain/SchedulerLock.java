package com.internlog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "scheduler_locks")
@Getter
@Setter
@NoArgsConstructor
public class SchedulerLock {
    @Id
    @Column(name = "lock_key", length = 100)
    private String lockKey;

    @Column(name = "owner_id", nullable = false, length = 36)
    private String ownerId;

    @Column(name = "acquired_at", nullable = false, length = 40)
    private String acquiredAt;

    @Column(name = "expires_at", nullable = false, length = 40)
    private String expiresAt;
}
