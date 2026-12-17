package io.github.aref9571.maks.common.error;

import java.time.Instant;

public class AccountLockedException extends ApiException {

    private final Instant lockedUntil;

    public AccountLockedException(Instant lockedUntil, String detail) {
        super(ErrorCode.ACCOUNT_LOCKED, detail);
        this.lockedUntil = lockedUntil;
    }

    public Instant lockedUntil() {
        return lockedUntil;
    }
}
