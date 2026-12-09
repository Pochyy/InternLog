package com.internlog.repo;

import com.internlog.domain.PasswordResetToken;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, String> {
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update PasswordResetToken p set p.usedAt = :usedAt where p.user.userId = :userId and p.usedAt is null")
    int markUnusedAsUsed(@Param("userId") String userId, @Param("usedAt") String usedAt);
}
