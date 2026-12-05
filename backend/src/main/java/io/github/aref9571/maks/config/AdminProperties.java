package io.github.aref9571.maks.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "maks.admin")
public record AdminProperties(String bootstrapEmail, String bootstrapPassword) {}
