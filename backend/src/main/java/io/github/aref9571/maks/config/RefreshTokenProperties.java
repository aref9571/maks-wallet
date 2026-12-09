package io.github.aref9571.maks.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "maks.refresh-token")
@Validated
public record RefreshTokenProperties(@NotNull Duration lifetime) {}
