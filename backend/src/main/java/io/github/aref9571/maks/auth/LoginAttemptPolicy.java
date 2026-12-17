package io.github.aref9571.maks.auth;

import io.github.aref9571.maks.user.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class LoginAttemptPolicy {
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCKED_DURATION = Duration.ofMinutes(15);

    private final Clock clock;

    public LoginAttemptPolicy(Clock clock) {
        this.clock = clock;
    }

    public boolean isLocked(User user) {
        return user.isLockedAt(clock.instant());
    }

    public void recordFailure(User user) {
        user.recordFailedLogin();
        if (user.failedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
            Instant unlockMoment = clock.instant().plus(LOCKED_DURATION);
            user.lockUntil(unlockMoment);
        }
    }

    public void recordSuccess(User user) {
        user.recordSuccessfulLogin();
    }
}
