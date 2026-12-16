package io.github.aref9571.maks.auth;

import io.github.aref9571.maks.common.error.ApiException;
import io.github.aref9571.maks.common.error.ErrorCode;
import io.github.aref9571.maks.config.RefreshTokenProperties;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    private static final int TOKEN_BYTES = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenProperties properties,
            Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public String issue(UUID userId, UUID familyId) {
        String rawToken = generateRawToken();
        saveNewToken(userId, familyId, rawToken, clock.instant());
        return rawToken;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public RotatedToken rotate(String rawToken) {
        Instant now = clock.instant();
        RefreshToken oldToken =
                refreshTokenRepository
                        .findByTokenHash(TokenHasher.sha256Hex(rawToken))
                        .orElseThrow(RefreshTokenService::invalidRefreshToken);
        if (oldToken.isRevoked()) {
            int revoked = refreshTokenRepository.revokeFamily(oldToken.familyId(), now);
            log.warn(
                    "Refresh token reuse detected, family {} revoked ({} active tokens)",
                    oldToken.familyId(),
                    revoked);
            throw invalidRefreshToken();
        }
        if (oldToken.isExpired(now)) {
            throw invalidRefreshToken();
        }
        String newRawToken = generateRawToken();
        RefreshToken newToken =
                saveNewToken(oldToken.userId(), oldToken.familyId(), newRawToken, now);
        oldToken.revoke(newToken.id(), now);
        return new RotatedToken(oldToken.userId(), newRawToken);
    }

    @Transactional
    public void revokeFamilyOf(String rawToken) {
        refreshTokenRepository
                .findByTokenHash(TokenHasher.sha256Hex(rawToken))
                .ifPresent(token ->
                        refreshTokenRepository.revokeFamily(token.familyId(), clock.instant()));
    }

    private String generateRawToken() {
        byte[] randomBytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private RefreshToken saveNewToken(UUID userId, UUID familyId, String rawToken, Instant now) {
        RefreshToken token =
                RefreshToken.issue(
                        userId,
                        familyId,
                        TokenHasher.sha256Hex(rawToken),
                        now.plus(properties.lifetime()),
                        now);
        refreshTokenRepository.save(token);
        return token;
    }

    private static ApiException invalidRefreshToken() {
        return new ApiException(
                ErrorCode.INVALID_REFRESH_TOKEN, "Refresh token is invalid or expired.");
    }
}
