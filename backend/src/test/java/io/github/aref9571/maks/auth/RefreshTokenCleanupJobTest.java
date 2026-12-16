package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aref9571.maks.TestcontainersConfiguration;
import io.github.aref9571.maks.user.User;
import io.github.aref9571.maks.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class RefreshTokenCleanupJobTest {

    private static final Instant NOW = Instant.parse("2026-03-01T03:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Autowired private RefreshTokenRepository refreshTokenRepository;

    @Autowired private UserRepository userRepository;

    @Test
    void deletesOnlyTokensThatExpiredMoreThanThirtyDaysAgo() {
        User user =
                userRepository.saveAndFlush(
                        User.register("anna@example.com", "not-a-real-hash", "Anna Smith", CLOCK));
        RefreshToken old = saveToken(user, NOW.minus(Duration.ofDays(31)));
        RefreshToken recent = saveToken(user, NOW.minus(Duration.ofDays(29)));
        RefreshToken active = saveToken(user, NOW.plus(Duration.ofDays(3)));
        RefreshTokenCleanupJob job = new RefreshTokenCleanupJob(refreshTokenRepository, CLOCK);

        job.deleteOldTokens();

        assertThat(refreshTokenRepository.existsById(old.id())).isFalse();
        assertThat(refreshTokenRepository.existsById(recent.id())).isTrue();
        assertThat(refreshTokenRepository.existsById(active.id())).isTrue();
    }

    private RefreshToken saveToken(User user, Instant expiresAt) {
        String hash = TokenHasher.sha256Hex(UUID.randomUUID().toString());
        return refreshTokenRepository.saveAndFlush(
                RefreshToken.issue(
                        user.id(),
                        UUID.randomUUID(),
                        hash,
                        expiresAt,
                        expiresAt.minus(Duration.ofDays(7))));
    }
}
