package io.github.aref9571.maks.auth;

import io.github.aref9571.maks.config.CookieProperties;
import io.github.aref9571.maks.config.RefreshTokenProperties;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class RefreshCookieFactory {

    public static final String COOKIE_NAME = "refresh_token";
    private static final String COOKIE_PATH = "/api/auth";

    private final RefreshTokenProperties tokenProperties;
    private final CookieProperties cookieProperties;

    public RefreshCookieFactory(
            RefreshTokenProperties tokenProperties, CookieProperties cookieProperties) {
        this.cookieProperties = cookieProperties;
        this.tokenProperties = tokenProperties;
    }

    public ResponseCookie create(String rawToken) {
        return build(rawToken, tokenProperties.lifetime());
    }

    public ResponseCookie expire() {
        return build("", Duration.ZERO);
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
