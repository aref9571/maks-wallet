# Security notes: authentication (state after Day 22)

This document describes what the Maks API protects, who could attack it, and which
controls exist today. It covers authentication only. Money-related risks are added when
the ledger and transfers exist.

## What we protect

- User credentials: the password and the refresh token.
- Personal data: the email address and the full name.
- Later, and most important: money correctness. Nothing in this document replaces the
  ledger rules that come in Phase 3.

## Who attacks and where they enter

| Attacker | Entry point |
|---|---|
| Anonymous person on the internet | `POST /api/auth/register`, `POST /api/auth/login`, guessing passwords or emails |
| A customer who wants more than they own | Any endpoint with another user's data, `/api/admin/**` |
| A malicious website the user visits | The browser: it can send the refresh cookie to our server |
| Someone who steals a token | Network, browser, or a leaked log |

## Controls in place

| Risk | Control | Proven by |
|---|---|---|
| Weak password storage | BCrypt with strength 12; passwords of 10 to 128 characters | `AuthServiceTest` (stores a BCrypt hash, never the password) |
| Guessing passwords | 5 failed logins lock the account for 15 minutes (HTTP 429, code `ACCOUNT_LOCKED`); the failure counter is incremented in one atomic database UPDATE | `LoginAttemptPolicyTest`, `AuthServiceTest`, `LoginLockoutConcurrencyTest` |
| Timing and message differences | Same error `INVALID_CREDENTIALS` for a wrong email or a wrong password; a dummy hash is checked for unknown emails so the response time is similar | `AuthServiceTest` proves the same error; the timing itself is not tested, because timing tests are unreliable |
| Stolen access token | JWT signed with HS256, valid 15 minutes, kept in browser memory (not `localStorage`) | `TokenServiceTest` |
| Stolen refresh token | Random 256-bit value, only its SHA-256 hash is stored, 7 days; rotation on every use; reuse of a revoked token revokes the whole family | `RefreshTokenServiceTest`, `RefreshFlowTest` |
| Reading the refresh cookie from JavaScript | Cookie attributes `HttpOnly`, `Secure` (set by `COOKIE_SECURE`), `SameSite=Strict`, `Path=/api/auth` | `RefreshCookieFactoryTest`, `RefreshFlowTest` |
| Cross-site requests to cookie endpoints | `/api/auth/refresh` and `/api/auth/logout` require the header `X-Requested-With`; missing header gives 403 `MISSING_CSRF_HEADER` (see ADR-0011) | `RefreshFlowTest` |
| Forged log lines | `X-Request-Id` is accepted only if it is a UUID, otherwise a new one is generated | `RequestIdFilterTest` (in `common/web`) |
| Personal data in logs | Emails are masked (`a***@example.com`); passwords and tokens are never logged | `EmailMaskerTest`, `AuthServiceTest` |
| Old data piling up | A scheduled job deletes refresh tokens 30 days after they expired | `RefreshTokenCleanupJobTest` |

## Known limits (accepted or planned)

1. **A 429 reveals that an email exists.** Only existing accounts are locked, so an
   attacker who sees `ACCOUNT_LOCKED` for an email knows it is registered. We accept
   this for now: the alternative (counting failures for unknown emails too) needs a
   separate table and is planned together with rate limiting. The login error message
   and its timing do not reveal anything.
2. **`enabled` is not checked.** The `enabled` field exists on the user, but `login`
   and `refresh` do not look at it yet. It is fixed together with the admin feature
   that disables accounts.
3. **A locked account can still refresh.** Refresh tokens issued before the lock keep
   working until they expire or are revoked.
4. **A logout does not end the current access token.** A copied access token works
   until its 15 minutes are over, because it is verified by signature and expiry only.
5. **Two browser tabs can log the user out.** Rotation plus reuse detection treats a
   second tab with the old cookie as theft (see the README, "Known limitations").
6. **No rate limit per IP address yet.** Lockout protects one account, not the login
   endpoint as a whole.
7. **A refresh request with a present but blank cookie is not covered by a test.**

## Not covered yet

Role-based access to money endpoints, ownership checks on accounts, idempotency,
transfers, and everything about deployment (secrets in SSM, security headers, actuator
exposure). These come in later phases and will be added here.
