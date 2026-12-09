package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aref9571.maks.config.CookieProperties;
import io.github.aref9571.maks.config.RefreshTokenProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

class RefreshCookieFactoryTest {

    private final RefreshTokenProperties tokenProperties =
            new RefreshTokenProperties(Duration.ofDays(7));

    @Test
    void buildsTheCookieWithEverySecurityAttribute() {
        RefreshCookieFactory factory =
                new RefreshCookieFactory(tokenProperties, new CookieProperties(true));

        ResponseCookie cookie = factory.create("raw-token-value");

        assertThat(cookie.getName()).isEqualTo("refresh_token");
        assertThat(cookie.getValue()).isEqualTo("raw-token-value");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofDays(7));
        assertThat(cookie.getDomain()).isNull();
    }

    @Test
    void leavesSecureOffWhenTheSettingSaysSo() {
        RefreshCookieFactory factory =
                new RefreshCookieFactory(tokenProperties, new CookieProperties(false));

        assertThat(factory.create("raw-token-value").isSecure()).isFalse();
    }
}
