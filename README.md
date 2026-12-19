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

## Build and test

```bash
./mvnw verify
```

The build also writes the OpenAPI spec to `target/openapi.json`. The client generates its
TypeScript API types from this spec, so the API contract is defined in one place.

## Project layout

```
src/main/java/com/adamhensley/volleyball/
  VolleyballApiApplication.java   entry point
  status/                         status endpoint
```

Code is organized by feature (players, events, teams, brackets) rather than by layer.
