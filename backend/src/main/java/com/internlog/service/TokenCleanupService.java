package com.internlog.service;

import com.internlog.common.DateTimeUtils;
import com.internlog.repo.RevokedTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TokenCleanupService {
    private static final Logger log = LoggerFactory.getLogger(TokenCleanupService.class);
    private final RevokedTokenRepository revokedTokens;

    public TokenCleanupService(RevokedTokenRepository revokedTokens) {
        this.revokedTokens = revokedTokens;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        cleanup();
    }

    @Scheduled(fixedDelay = 6 * 60 * 60 * 1000L, initialDelay = 60_000L)
    @Transactional
    public void cleanup() {
        long removed = revokedTokens.deleteByExpiresAtBefore(DateTimeUtils.nowIso());
        if (removed > 0) {
            log.info("Removed {} expired revoked tokens", removed);
        }
    }
}
