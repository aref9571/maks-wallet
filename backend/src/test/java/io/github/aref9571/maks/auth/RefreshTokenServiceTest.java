package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aref9571.maks.TestcontainersConfiguration;
import io.github.aref9571.maks.common.error.ApiException;
import io.github.aref9571.maks.common.error.ErrorCode;
import io.github.aref9571.maks.config.RefreshTokenProperties;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
    TestcontainersConfiguration.class,
    RefreshTokenService.class,
    RefreshTokenServiceTest.TestBeans.class
})
class RefreshTokenServiceTest {

    @TestConfiguration
    static class TestBeans {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        }

        @Bean
        RefreshTokenProperties refreshTokenProperties() {
            return new RefreshTokenProperties(Duration.ofDays(7));
        }
    }

    @Autowired private RefreshTokenService refreshTokenService;

    @Autowired private RefreshTokenRepository refreshTokenRepository;

    @Autowired private UserRepository userRepository;

    @Autowired private Clock clock;

    @Autowired private RefreshTokenProperties properties;

    @Test
    void storesOnlyTheHashAndExpiresAfterSevenDays() {
        User user = saveUser();
        UUID familyId = UUID.randomUUID();

        String rawToken = refreshTokenService.issue(user.id(), familyId);

        assertThat(rawToken).hasSize(43);
        assertThat(refreshTokenRepository.findByTokenHash(rawToken)).isEmpty();
        RefreshToken stored =
                refreshTokenRepository
                        .findByTokenHash(TokenHasher.sha256Hex(rawToken))
                        .orElseThrow();
        assertThat(stored.userId()).isEqualTo(user.id());
        assertThat(stored.familyId()).isEqualTo(familyId);
        assertThat(stored.isExpired(Instant.parse("2026-01-07T23:59:59Z"))).isFalse();
        assertThat(stored.isExpired(Instant.parse("2026-01-08T00:00:00Z"))).isTrue();
    }

    @Test
    void rotateReturnsNewTokenInTheSameFamilyAndRevokesTheOldOne() {
        User user = saveUser();
        UUID familyId = UUID.randomUUID();
        String oldRawToken = refreshTokenService.issue(user.id(), familyId);

        RotatedToken rotated = refreshTokenService.rotate(oldRawToken);

        assertThat(rotated.userId()).isEqualTo(user.id());
        assertThat(rotated.rawToken()).isNotEqualTo(oldRawToken).hasSize(43);
        RefreshToken oldToken =
                refreshTokenRepository
                        .findByTokenHash(TokenHasher.sha256Hex(oldRawToken))
                        .orElseThrow();
        RefreshToken newToken =
                refreshTokenRepository
                        .findByTokenHash(TokenHasher.sha256Hex(rotated.rawToken()))
                        .orElseThrow();
        assertThat(oldToken.isRevoked()).isTrue();
        assertThat(newToken.isRevoked()).isFalse();
        assertThat(newToken.familyId()).isEqualTo(familyId);
    }

    @Test
    void rotateRejectsATokenThatWasAlreadyUsed() {
        User user = saveUser();
        String oldRawToken = refreshTokenService.issue(user.id(), UUID.randomUUID());
        refreshTokenService.rotate(oldRawToken);

        assertThatThrownBy(() -> refreshTokenService.rotate(oldRawToken))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception ->
                                assertThat(exception.errorCode())
                                        .isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN));
    }

    @Test
    void rotateRejectsAnUnknownToken() {
        assertThatThrownBy(() -> refreshTokenService.rotate("this-token-was-never-issued"))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception ->
                                assertThat(exception.errorCode())
                                        .isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN));
    }

    @Test
    void rotateRejectsAnExpiredToken() {
        User user = saveUser();
        String rawToken = refreshTokenService.issue(user.id(), UUID.randomUUID());
        Clock eightDaysLater = Clock.fixed(Instant.parse("2026-01-09T00:00:00Z"), ZoneOffset.UTC);
        RefreshTokenService laterService =
                new RefreshTokenService(refreshTokenRepository, properties, eightDaysLater);

        assertThatThrownBy(() -> laterService.rotate(rawToken))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception ->
                                assertThat(exception.errorCode())
                                        .isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN));
    }

    private User saveUser() {
        return userRepository.saveAndFlush(
                User.register("anna@example.com", "not-a-real-hash", "Anna Smith", clock));
    }
}
