package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aref9571.maks.user.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptPolicyTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final LoginAttemptPolicy policy = new LoginAttemptPolicy(clock);

    @Test
    void fourFailuresDoNotLockTheAccount() {
        User user = newUser();

        for (int i = 0; i < 4; i++) {
            user.recordFailedLogin();
            policy.lockIfLimitReached(user);
        }

        assertThat(policy.isLocked(user)).isFalse();
    }

    @Test
    void fifthFailureLocksTheAccountForFifteenMinutes() {
        User user = newUser();

        for (int i = 0; i < 5; i++) {
            user.recordFailedLogin();
            policy.lockIfLimitReached(user);
        }

        assertThat(policy.isLocked(user)).isTrue();
        assertThat(user.lockedUntil()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
    }

    @Test
    void accountIsUnlockedAtTheExactUnlockMoment() {
        User user = newUser();
        for (int i = 0; i < 5; i++) {
            user.recordFailedLogin();
            policy.lockIfLimitReached(user);
        }
        Clock atUnlock = Clock.fixed(NOW.plus(Duration.ofMinutes(15)), ZoneOffset.UTC);

        boolean locked = new LoginAttemptPolicy(atUnlock).isLocked(user);

        assertThat(locked).isFalse();
    }

    @Test
    void successResetsTheFailureCount() {
        User user = newUser();
        for (int i = 0; i < 4; i++) {
            user.recordFailedLogin();
            policy.lockIfLimitReached(user);
        }

        policy.recordSuccess(user);
        for (int i = 0; i < 4; i++) {
            user.recordFailedLogin();
            policy.lockIfLimitReached(user);
        }

        assertThat(policy.isLocked(user)).isFalse();
    }

    private User newUser() {
        return User.register("anna@example.com", "hash", "Anna", clock);
    }
}
