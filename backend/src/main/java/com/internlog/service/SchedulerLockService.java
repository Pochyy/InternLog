package com.internlog.service;

import com.internlog.common.DateTimeUtils;
import com.internlog.domain.SchedulerLock;
import com.internlog.repo.SchedulerLockRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SchedulerLockService {
    private final SchedulerLockRepository locks;
    private final String ownerId = UUID.randomUUID().toString();

    public SchedulerLockService(SchedulerLockRepository locks) {
        this.locks = locks;
    }

    @Transactional
    public boolean acquire(String lockKey, int ttlMinutes) {
        String now = DateTimeUtils.nowIso();
        locks.deleteByExpiresAtBefore(now);

        Optional<SchedulerLock> existing = locks.findById(lockKey);
        if (existing.isPresent()) {
            if (existing.get().getExpiresAt().compareTo(now) > 0) return false;
            locks.delete(existing.get());
        }

        SchedulerLock lock = new SchedulerLock();
        lock.setLockKey(lockKey);
        lock.setOwnerId(ownerId);
        lock.setAcquiredAt(now);
        lock.setExpiresAt(Instant.now().plus(Math.max(1, ttlMinutes), ChronoUnit.MINUTES).toString());
        try {
            locks.saveAndFlush(lock);
            return true;
        } catch (DataIntegrityViolationException error) {
            return false;
        }
    }

    @Transactional
    public void release(String lockKey) {
        locks.findByLockKeyAndOwnerId(lockKey, ownerId).ifPresent(locks::delete);
    }

    @Transactional
    public void cleanupExpired() {
        locks.deleteByExpiresAtBefore(DateTimeUtils.nowIso());
    }
}
