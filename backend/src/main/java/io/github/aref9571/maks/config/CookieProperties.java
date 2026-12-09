package io.github.aref9571.maks.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "maks.cookie")
public record CookieProperties(boolean secure) {}
