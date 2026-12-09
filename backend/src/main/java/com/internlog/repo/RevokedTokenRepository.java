package com.internlog.repo;

import com.internlog.domain.RevokedToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, String> {
    boolean existsByToken(String token);
    long deleteByExpiresAtBefore(String cutoff);
}
