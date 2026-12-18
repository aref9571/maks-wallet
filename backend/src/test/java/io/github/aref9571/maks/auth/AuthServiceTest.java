package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.github.aref9571.maks.TestcontainersConfiguration;
import io.github.aref9571.maks.common.error.ApiException;
import io.github.aref9571.maks.common.error.ErrorCode;
import io.github.aref9571.maks.user.User;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
    TestcontainersConfiguration.class,
    AuthService.class,
    LoginAttemptPolicy.class,
    AuthServiceTest.TestBeans.class
})
class AuthServiceTest {

    @TestConfiguration
    static class TestBeans {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        }

        @Bean
        PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder(4);
        }
    }

    @Autowired private AuthService authService;

    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired private JdbcTemplate jdbcTemplate;

    @MockitoBean private TokenService tokenService;

    @MockitoBean private RefreshTokenService refreshTokenService;

    private ListAppender<ILoggingEvent> logEvents;

    @BeforeEach
    void captureAuthServiceLogs() {
        logEvents = new ListAppender<>();
        logEvents.start();
        ((Logger) LoggerFactory.getLogger(AuthService.class)).addAppender(logEvents);
    }

    @AfterEach
    void stopCapturingAuthServiceLogs() {
        ((Logger) LoggerFactory.getLogger(AuthService.class)).detachAppender(logEvents);
    }

    @Test
    void storesTrimmedLowerCaseEmailAndBcryptHash() {
        RegisterRequest request =
                new RegisterRequest(" Anna@Example.com ", "Anna Smith", "correct horse battery");

        UserResponse response = authService.register(request);

        String storedHash =
                jdbcTemplate.queryForObject(
                        "select password_hash from users where email = ?",
                        String.class,
                        "anna@example.com");
        assertThat(response.email()).isEqualTo("anna@example.com");
        assertThat(storedHash).isNotEqualTo("correct horse battery");
        assertThat(passwordEncoder.matches("correct horse battery", storedHash)).isTrue();
    }

    @Test
    void rejectsSecondRegistrationWithSameEmailInAnyCase() {
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));
        RegisterRequest duplicate =
                new RegisterRequest(" ANNA@example.com", "Anna Other", "another long password");

        assertThatThrownBy(() -> authService.register(duplicate))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception ->
                                assertThat(exception.errorCode())
                                        .isEqualTo(ErrorCode.EMAIL_ALREADY_REGISTERED));
    }

    @Test
    void logsInWithCorrectPasswordAndReturnsToken() {
        when(tokenService.createAccessToken(any(User.class))).thenReturn("token-value");
        when(tokenService.accessTokenLifeTimeSeconds()).thenReturn(900L);
        when(refreshTokenService.issue(any(), any())).thenReturn("raw-refresh-token");
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));

        LoginResult result =
                authService.login(new LoginRequest(" Anna@Example.com ", "correct horse battery"));
        LoginResponse response = result.response();

        assertThat(response.accessToken()).isEqualTo("token-value");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(900L);
        assertThat(response.user().email()).isEqualTo("anna@example.com");
        assertThat(result.refreshToken()).isEqualTo("raw-refresh-token");
    }

    @Test
    void rejectsWrongPasswordWithInvalidCredentials() {
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));

        assertInvalidCredentials(new LoginRequest("anna@example.com", "wrong password here"));
    }

    @Test
    void rejectsUnknownEmailWithTheSameInvalidCredentials() {
        assertInvalidCredentials(new LoginRequest("nobody@example.com", "wrong password here"));
    }

    @Test
    void locksTheAccountAfterFiveWrongPasswords() {
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));
        for (int i = 0; i < 5; i++) {
            assertInvalidCredentials(new LoginRequest("anna@example.com", "wrong password here"));
        }

        assertAccountLocked(new LoginRequest("anna@example.com", "correct horse battery"));
    }

    @Test
    void lockedAccountAnswersAccountLockedEvenForAWrongPassword() {
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));
        for (int i = 0; i < 5; i++) {
            assertInvalidCredentials(new LoginRequest("anna@example.com", "wrong password here"));
        }

        assertAccountLocked(new LoginRequest("anna@example.com", "wrong password here"));
    }

    @Test
    void successfulLoginResetsTheFailureCount() {
        when(tokenService.createAccessToken(any(User.class))).thenReturn("token-value");
        when(tokenService.accessTokenLifeTimeSeconds()).thenReturn(900L);
        when(refreshTokenService.issue(any(), any())).thenReturn("raw-refresh-token");
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));
        for (int i = 0; i < 4; i++) {
            assertInvalidCredentials(new LoginRequest("anna@example.com", "wrong password here"));
        }
        authService.login(new LoginRequest("anna@example.com", "correct horse battery"));

        for (int i = 0; i < 4; i++) {
            assertInvalidCredentials(new LoginRequest("anna@example.com", "wrong password here"));
        }

        LoginResult result =
                authService.login(new LoginRequest("anna@example.com", "correct horse battery"));
        assertThat(result.response().accessToken()).isEqualTo("token-value");
    }

    @Test
    void failedLoginLogsTheMaskedEmailAndNeverThePassword() {
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));

        assertInvalidCredentials(new LoginRequest("anna@example.com", "wrong password here"));

        assertThat(loggedMessages())
                .anySatisfy(message -> assertThat(message).contains("a***@example.com"))
                .noneSatisfy(message ->
                        assertThat(message)
                                .containsAnyOf("anna@example.com", "wrong password here"));
    }

    @Test
    void successfulLoginLogsTheUserIdAndNotTheEmail() {
        when(tokenService.createAccessToken(any(User.class))).thenReturn("token-value");
        when(tokenService.accessTokenLifeTimeSeconds()).thenReturn(900L);
        when(refreshTokenService.issue(any(), any())).thenReturn("raw-refresh-token");
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));

        LoginResult result =
                authService.login(new LoginRequest("anna@example.com", "correct horse battery"));

        String userId = result.response().user().id().toString();
        assertThat(loggedMessages())
                .anySatisfy(message -> assertThat(message).contains(userId))
                .noneSatisfy(message -> assertThat(message).contains("anna@example.com"));
    }

    @Test
    void lockoutIsLoggedAsAWarning() {
        authService.register(
                new RegisterRequest("anna@example.com", "Anna Smith", "correct horse battery"));

        for (int i = 0; i < 5; i++) {
            assertInvalidCredentials(new LoginRequest("anna@example.com", "wrong password here"));
        }

        assertThat(logEvents.list)
                .anySatisfy(event -> {
                    assertThat(event.getLevel()).isEqualTo(Level.WARN);
                    assertThat(event.getFormattedMessage()).contains("locked");
                });
    }

    private List<String> loggedMessages() {
        return logEvents.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }

    private void assertAccountLocked(LoginRequest request) {
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception ->
                                assertThat(exception.errorCode())
                                        .isEqualTo(ErrorCode.ACCOUNT_LOCKED));
    }

    private void assertInvalidCredentials(LoginRequest request) {
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        exception ->
                                assertThat(exception.errorCode())
                                        .isEqualTo(ErrorCode.INVALID_CREDENTIALS))
                .hasMessage("Email or password is incorrect.");
    }
}
