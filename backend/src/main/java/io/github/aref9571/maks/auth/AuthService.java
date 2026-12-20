package io.github.aref9571.maks.auth;

import io.github.aref9571.maks.common.error.AccountLockedException;
import io.github.aref9571.maks.common.error.ApiException;
import io.github.aref9571.maks.common.error.ErrorCode;
import io.github.aref9571.maks.user.User;
import io.github.aref9571.maks.user.UserRepository;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final TokenService tokenService;
    private final String dummyPasswordHash;
    private final RefreshTokenService refreshTokenService;
    private final LoginAttemptPolicy loginAttemptPolicy;
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            Clock clock,
            TokenService tokenService,
            RefreshTokenService refreshTokenService,
            LoginAttemptPolicy loginAttemptPolicy) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
        this.loginAttemptPolicy = loginAttemptPolicy;
        this.dummyPasswordHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw emailAlreadyRegistered();
        }
        String passwordHash = passwordEncoder.encode(request.password());
        User user = User.register(email, passwordHash, request.fullName().trim(), clock);
        try {
            return toResponse(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw emailAlreadyRegistered();
        }
    }

    public LoginResult login(LoginRequest request) {
        String email = request.email().toLowerCase(Locale.ROOT);
        Optional<User> found = userRepository.findByEmail(email);
        if (found.isPresent() && loginAttemptPolicy.isLocked(found.get())) {
            throw new AccountLockedException(
                    found.get().lockedUntil(), "Too many failed logins. Try again later.");
        }
        String hashToCheck = found.map(User::passwordHash).orElse(dummyPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hashToCheck);
        if (found.isEmpty() || !passwordMatches) {
            found.ifPresent(this::recordFailedLogin);
            log.warn("Login failed for {}", EmailMasker.maskEmail(email));
            throw new ApiException(
                    ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect.");
        }
        User user = found.get();
        loginAttemptPolicy.recordSuccess(user);
        userRepository.save(user);
        log.info("Login succeeded for user {}", user.id());
        LoginResponse loginResponse = toLoginResponse(user);
        String refreshToken = refreshTokenService.issue(user.id(), UUID.randomUUID());
        return new LoginResult(loginResponse, refreshToken);
    }

    private void recordFailedLogin(User user) {
        userRepository.incrementFailedLoginAttempts(user.id());
        User current = userRepository.findById(user.id()).orElseThrow();
        loginAttemptPolicy.lockIfLimitReached(current);
        if (loginAttemptPolicy.isLocked(current)) {
            userRepository.save(current);
            log.warn("Account of user {} locked until {}", current.id(), current.lockedUntil());
        }
    }

    public LoginResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw invalidRefreshToken();
        }
        RotatedToken rotated = refreshTokenService.rotate(rawRefreshToken);
        User user =
                userRepository
                        .findById(rotated.userId())
                        .orElseThrow(AuthService::invalidRefreshToken);
        return new LoginResult(toLoginResponse(user), rotated.rawToken());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        refreshTokenService.revokeFamilyOf(rawRefreshToken);
    }

    private LoginResponse toLoginResponse(User user) {
        return new LoginResponse(
                tokenService.createAccessToken(user),
                "Bearer",
                tokenService.accessTokenLifeTimeSeconds(),
                toResponse(user));
    }

    private static ApiException invalidRefreshToken() {
        return new ApiException(
                ErrorCode.INVALID_REFRESH_TOKEN, "Refresh token is invalid or expired.");
    }

    private static ApiException emailAlreadyRegistered() {
        return new ApiException(
                ErrorCode.EMAIL_ALREADY_REGISTERED, "An account with this email already exists.");
    }

    private static UserResponse toResponse(User user) {
        return new UserResponse(
                user.id(), user.email(), user.fullName(), user.role().name(), user.createdAt());
    }
}
