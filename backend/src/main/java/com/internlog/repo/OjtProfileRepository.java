package com.internlog.repo;

import com.internlog.domain.OjtProfile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OjtProfileRepository extends JpaRepository<OjtProfile, String> {
    Optional<OjtProfile> findByUserUserId(String userId);
    boolean existsByUserUserId(String userId);
}
