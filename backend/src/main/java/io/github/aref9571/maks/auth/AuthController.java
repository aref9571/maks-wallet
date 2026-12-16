package io.github.aref9571.maks.auth;

import io.github.aref9571.maks.common.error.ApiException;
import io.github.aref9571.maks.common.error.ErrorCode;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshCookieFactory refreshCookieFactory;
    private static final String CSRF_HEADER = "X-Requested-With";
    private static final String CSRF_HEADER_VALUE = "maks";

    public AuthController(AuthService authService, RefreshCookieFactory refreshCookieFactory) {
        this.authService = authService;
        this.refreshCookieFactory = refreshCookieFactory;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return withRefreshCookie(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            @RequestHeader(name = CSRF_HEADER, required = false) String csrfHeader,
            @CookieValue(name = RefreshCookieFactory.COOKIE_NAME, required = false)
                    String rawRefreshToken) {
        requireCsrfHeader(csrfHeader);
        return withRefreshCookie(authService.refresh(rawRefreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(name = CSRF_HEADER, required = false) String csrfHeader,
            @CookieValue(name = RefreshCookieFactory.COOKIE_NAME, required = false)
                    String rawRefreshToken) {
        requireCsrfHeader(csrfHeader);
        authService.logout(rawRefreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookieFactory.expire().toString())
                .build();
    }

    private ResponseEntity<LoginResponse> withRefreshCookie(LoginResult result) {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshCookieFactory.create(result.refreshToken()).toString())
                .body(result.response());
    }

    private static void requireCsrfHeader(String csrfHeader) {
        if (!CSRF_HEADER_VALUE.equals(csrfHeader)) {
            throw new ApiException(
                    ErrorCode.MISSING_CSRF_HEADER, "The X-Requested-With header is required");
        }
    }
}
