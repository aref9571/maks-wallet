# Maks

Maks is a digital wallet web application. Users can create an account, see their balance and send money to other users. The backend is built with Java and Spring Boot, a Python FastAPI service checks transfers for risk, and the frontend is built with React. Everything runs in Docker and will be deployed to AWS. I am building Maks to learn full-stack development step by step.

## Run the database locally

Maks needs PostgreSQL for development. Docker Compose starts it with the same setup on every machine.

1. Install Docker Desktop and make sure it is running.
2. Copy the example environment file. The values in it are fake and only meant for a local database.

```bash
cp .env.example .env
```

3. Start the database in the background.

```bash
docker compose up -d
```

The first start creates two databases, `maks` and `risk`, each with its own owner (`maks_app` and `risk_app`). Nobody else can connect to them. Check that the container is healthy with `docker compose ps`.

4. Connect to the `maks` database.

```bash
docker compose exec postgres psql -U maks_app -d maks
```

5. To delete all local data and start from scratch, remove the containers together with the data volume. This cannot be undone, and the databases are created again on the next start.

```bash
docker compose down -v
```

## Backend: build and test

You need Java 25 and Docker Desktop running. The tests start a real PostgreSQL container with Testcontainers, so Docker must be on.

1. Build and test the backend from the `backend` folder.

```bash
cd backend
./mvnw -B verify
```

This one command runs three checks: the tests, the formatting check (Spotless with google-java-format) and the coverage check (JaCoCo, at least 80% of lines and 70% of branches). If one of them fails, the build fails. The coverage report is written to `backend/target/site/jacoco/index.html`.

2. If the formatting check fails, fix the files with the formatter. This command changes files, so look at `git diff` afterwards.

```bash
./mvnw spotless:apply
```

3. Every push to GitHub starts the workflow in `.github/workflows/ci.yml`. It runs the same `./mvnw -B verify` on a clean machine in a job called `backend`. The `main` branch only accepts a commit whose `backend` check is green.

## Backend: the first admin account

There is no endpoint that creates an admin, so nobody can ask the API for one. The backend creates the admin once, at startup, from two environment variables.

| Variable | Meaning |
|---|---|
| `ADMIN_BOOTSTRAP_EMAIL` | Email of the admin account. It is trimmed and stored in lower case. |
| `ADMIN_BOOTSTRAP_PASSWORD` | Password of the admin account. It is stored only as a BCrypt hash. |

1. Set both variables before you start the backend. Use your own values. Never write them into a file that goes to Git.

```bash
export ADMIN_BOOTSTRAP_EMAIL=<admin email>
export ADMIN_BOOTSTRAP_PASSWORD=<long admin password>
```

2. On every start the backend does this: if either variable is empty, it creates nothing. If an admin already exists, it creates nothing. Otherwise it creates one admin with the role `ADMIN`. So restarting the backend never creates a second admin, and changing the variables later does not change an existing admin.

## Backend: authentication

The backend registers users, logs them in and keeps them logged in with two tokens. All requests below are ready to run in `docs/http/auth.http` (VS Code with the REST Client extension). Start the database and the backend first.

| Token | Where it lives | Lifetime |
|---|---|---|
| Access token (JWT) | In the response body; the client keeps it in memory and sends it as `Authorization: Bearer <token>` | 15 minutes |
| Refresh token | In the `refresh_token` cookie (`HttpOnly`, `SameSite=Strict`, `Path=/api/auth`); the database stores only its hash | 7 days |

1. Register with `POST /api/auth/register` and the body `{"email": "...", "fullName": "...", "password": "..."}`. The password needs 10 to 128 characters. The answer is 201 with the user. The same email again gives 409.

2. Log in with `POST /api/auth/login` and the body `{"email": "...", "password": "..."}`. The answer is 200 with `accessToken`, and a `Set-Cookie` header with the refresh cookie. A wrong email and a wrong password both give the same 401 `INVALID_CREDENTIALS`.

3. Call a protected endpoint with the access token. `GET /api/users/me` returns the logged-in user. Without a token, or with an expired one, the answer is 401.

4. When the access token expires, get a new one with `POST /api/auth/refresh`. This request needs the header `X-Requested-With: maks` and the refresh cookie. The answer contains a new access token and a new refresh cookie, and the old refresh token stops working. Without the header the answer is 403 `MISSING_CSRF_HEADER`.

5. Log out with `POST /api/auth/logout` (same header). The answer is 204, the cookie is cleared and the refresh tokens of this login are revoked. The access token you already have stays valid until it expires.

After 5 wrong passwords in a row the account is locked for 15 minutes: even the correct password answers 429 `ACCOUNT_LOCKED` with the time when it unlocks. A successful login resets the counter.

Every response carries an `X-Request-Id` header, and error bodies contain the same `requestId`. Send it when you report a problem; the same id is in the server log. A request id you send yourself is used only if it is a UUID.

Settings that matter:

| Variable | Meaning |
|---|---|
| `JWT_SECRET` | Base64 key that signs the access tokens. The default in `application.yml` is for local development only; use your own long random value everywhere else. |
| `COOKIE_SECURE` | `true` makes the browser send the refresh cookie only over HTTPS. The default `false` exists so that the cookie works on `http://localhost`. Set it to `true` in production. |

More about the risks and the known limits: `docs/security.md`.

## Known limitations

### Two tabs can log the user out

The refresh token works only once. When an old refresh token comes back, the backend thinks someone has a copy of it, so it revokes every token of that login and the user must log in again.

If two browser tabs refresh at the same moment, they both send the same token. The first tab gets a new token. The second tab sends a token that is already used, and the backend cannot tell this apart from a stolen copy. Both tabs are logged out.

This is rare, and the user only needs to log in again. A grace period that accepts a used token for a few seconds would avoid it, but it would also give a thief the same seconds, so Maks does not have one.
