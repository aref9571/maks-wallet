package io.github.aref9571.maks.user;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id private UUID id;

    private String email;

    private String passwordHash;

    private String fullName;

    @Enumerated(EnumType.STRING)
    private Role role;

    private boolean enabled;

    private Instant createdAt;

    private Instant updatedAt;

    private int failedLoginAttempts;

    private Instant lockedUntil;

    protected User() {}

    public static User register(String email, String passwordHash, String fullName, Clock clock) {
        return create(email, passwordHash, fullName, Role.USER, clock);
    }

    public static User registerAdmin(
            String email, String passwordHash, String fullName, Clock clock) {
        return create(email, passwordHash, fullName, Role.ADMIN, clock);
    }

    public void changeFullName(String newFullName, Clock clock) {
        this.fullName = newFullName;
        this.updatedAt = clock.instant();
    }

    public int failedLoginAttempts() {
        return failedLoginAttempts;
    }

    public Instant lockedUntil() {
        return lockedUntil;
    }

    public boolean isLockedAt(Instant moment) {
        return lockedUntil != null && moment.isBefore(lockedUntil);
    }

    public void recordFailedLogin() {
        failedLoginAttempts++;
    }

    public void lockUntil(Instant unLockMoment) {
        this.lockedUntil = unLockMoment;
        this.failedLoginAttempts = 0;
    }

    public void recordSuccessfulLogin() {
        failedLoginAttempts = 0;
        lockedUntil = null;
    }

    public UUID id() {
        return id;
    }

    public String email() {
        return email;
    }

    public String fullName() {
        return fullName;
    }

    public Role role() {
        return role;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public String passwordHash() {
        return passwordHash;
    }

    private static User create(
            String email, String passwordHash, String fullName, Role role, Clock clock) {
        User user = new User();
        user.id = UUID.randomUUID();
        user.email = email;
        user.passwordHash = passwordHash;
        user.fullName = fullName;
        user.role = role;
        user.enabled = true;
        Instant now = clock.instant();
        user.createdAt = now;
        user.updatedAt = now;
        return user;
    }
}
