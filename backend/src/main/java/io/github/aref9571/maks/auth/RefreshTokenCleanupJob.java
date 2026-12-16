package io.github.aref9571.maks.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RefreshTokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanupJob.class);
    private static final Duration KEEP_AFTER_EXPIRY = Duration.ofDays(30);
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    public RefreshTokenCleanupJob(RefreshTokenRepository refreshTokenRepository, Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "UTC")
    @Transactional
    public void deleteOldTokens() {
        Instant cutoff = clock.instant().minus(KEEP_AFTER_EXPIRY);
        int deleted = refreshTokenRepository.deleteExpiredBefore(cutoff);
        log.info("Deleted {} refresh tokens that expired before {}", deleted, cutoff);
    }
}
