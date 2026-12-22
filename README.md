# volleyball-api

Backend for a beach volleyball app: players, skill-balanced teams, tournaments and (later) leagues.
Built with Spring Boot 4 on Java 21, deployed to Google Cloud Run.

Client: [volleyball-web](https://github.com/AdamHensley/volleyball-web)

## Run locally

Requires Java 21. The Maven wrapper downloads Maven for you.

```bash
./mvnw spring-boot:run
```

| URL | What it is |
|---|---|
| http://localhost:8080/api/v1/status | Service status (used by the client) |
| http://localhost:8080/actuator/health | Health check, with liveness and readiness probes |
| http://localhost:8080/swagger-ui.html | Interactive API docs |
| http://localhost:8080/v3/api-docs | OpenAPI spec (JSON) |

The server listens on `$PORT` when set (Cloud Run sets it), otherwise 8080.

## Sign-in

Organizers sign in with Google. The client gets an ID token from Google and sends it as
`Authorization: Bearer <token>`. The API checks the token's signature, issuer, expiry and audience,
and keeps no session or password of its own.

- **Reading** (`GET`) is public, so players don't need an account.
- **Changing anything** needs a valid token, as does `GET /api/v1/me`, which returns the signed-in organizer.
- **`Organizer.id`** is Google's permanent account ID. Use it to record who owns something. Emails can change.

`GOOGLE_CLIENT_ID` sets which OAuth client the tokens must come from. Without it, every token is
refused and public endpoints work as usual.

**One-time setup:** in the Google Cloud console, open
[Google Auth Platform](https://console.cloud.google.com/auth/clients), fill in the branding page, and
create one **Web application** client per environment. Google offers no API for this, so it isn't in
Terraform. No redirect URI or client secret is needed.

| Client | Authorized JavaScript origins |
|---|---|
| Staging and local | `https://hensley-volleyball-staging.web.app`, `http://localhost`, `http://localhost:5173` |
| Production | `https://hensley-volleyball.web.app` |

Separate clients keep a staging token from working in production.

## Build and test

```bash
./mvnw verify
```

`verify` also checks formatting. Run `./mvnw spotless:apply` to fix it.

The build also writes the OpenAPI spec to `target/openapi.json`. The client generates its
TypeScript API types from this spec, so the API contract is defined in one place.

## Container image

The API ships as a **GraalVM native executable** in a distroless image. It starts in a fraction
of a second, which matters on Cloud Run because instances scale to zero and every cold start is
a user waiting.

```bash
docker build -t volleyball-api .
docker run --rm -p 8080:8080 volleyball-api
```

- **Build stage:** compiles the native binary with GraalVM. This takes a few minutes and needs several GB of memory.
- **Runtime stage:** `gcr.io/distroless/base-debian12:nonroot`, with no shell or package manager, running as a non-root user.
- **Measurements:** the CI job reports the image size and the time from container start to ready on each run's summary page.

To build a native binary without Docker, install GraalVM 25 and run `./mvnw -Pnative native:compile`.

## Infrastructure

Staging and production run on Google Cloud Run, defined in Terraform under [`infra/`](infra/).
A one-time bootstrap script sets up keyless deploys from GitHub Actions. See
[infra/README.md](infra/README.md).

## Observability

Traces, metrics and logs go to Grafana Cloud through OpenTelemetry, with a dashboard for latency and
error rate. See [observability/README.md](observability/README.md).

## API collection

The [`bruno/`](bruno/) folder has a [Bruno](https://www.usebruno.com/) request for every endpoint,
with assertions. Open it in the Bruno app to explore the API, or run it as smoke tests:

```bash
cd bruno && npx @usebruno/cli run --env local
```

## CI

Every PR runs the build and unit tests, a formatting check, the Bruno collection against the
running app, a native container build that is smoke-tested with the same collection, and a dependency review that fails on high-severity vulnerabilities. Dependabot
opens weekly update PRs for Maven dependencies and GitHub Actions.

## Project layout

```
src/main/java/com/adamhensley/volleyball/
  VolleyballApiApplication.java   entry point
  auth/                           Google sign-in and access rules
  status/                         status endpoint
```

Code is organized by feature (players, events, teams, brackets) rather than by layer.

## Contributing

Work follows GitHub Flow: one short-lived branch per issue, merged by PR with green CI.
Merges to `main` deploy to staging, and `vX.Y.Z` tags deploy to production.
See [CONTRIBUTING.md](CONTRIBUTING.md).
