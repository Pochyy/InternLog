package com.internlog.repo;

import com.internlog.domain.SchedulerLock;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SchedulerLockRepository extends JpaRepository<SchedulerLock, String> {
    Optional<SchedulerLock> findByLockKeyAndOwnerId(String lockKey, String ownerId);
    long deleteByExpiresAtBefore(String cutoff);
}
