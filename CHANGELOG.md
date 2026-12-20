# Changelog

All notable changes to Maks are written here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.1.0] - 2026-12-20

Authentication is complete: users can register, log in, stay logged in and log out.

### Added

- Registration with email and password (`POST /api/auth/register`). Emails are trimmed
  and stored in lower case; passwords are stored only as BCrypt hashes.
- Login (`POST /api/auth/login`) with a signed JWT access token that lives 15 minutes.
- Refresh tokens in an `HttpOnly` cookie that lives 7 days. The database stores only a
  hash. Every refresh rotates the token, and reuse of an old token revokes the whole
  login (`POST /api/auth/refresh`).
- Logout (`POST /api/auth/logout`) and a scheduled job that deletes old refresh tokens.
- The header `X-Requested-With` is required on the refresh and logout endpoints.
- Roles `USER` and `ADMIN`, access rules for `/api/admin/**`, and a first admin created
  at startup from `ADMIN_BOOTSTRAP_EMAIL` and `ADMIN_BOOTSTRAP_PASSWORD`.
- `GET /api/users/me` for the logged-in user.
- Login lockout: 5 failed attempts lock the account for 15 minutes (HTTP 429,
  `ACCOUNT_LOCKED`).
- A request id on every response (`X-Request-Id`) and in every log line and error body.
- Security events in the log with masked emails.
- Database migrations `V1` to `V3` with Flyway.
- Continuous integration on GitHub Actions: tests, Spotless formatting and JaCoCo
  coverage checks.
- Documentation: README sections for authentication and the first admin,
  `docs/security.md`, `docs/http/auth.http` and the decision records in `docs/adr`.

### Fixed

- Parallel wrong passwords could be counted too low because the failure counter was
  read, increased and saved in Java. The database now increases it in one atomic
  UPDATE.

### Known limitations

See `docs/security.md` and the README (two browser tabs can log the user out).

[Unreleased]: https://github.com/aref9571/maks-wallet/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/aref9571/maks-wallet/releases/tag/v0.1.0
