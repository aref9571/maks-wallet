package io.github.aref9571.maks.auth;

import java.util.UUID;

public record RotatedToken(UUID userId, String rawToken) {}
