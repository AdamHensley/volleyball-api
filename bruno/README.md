# API collection (Bruno)

Requests for every endpoint, saved as plain text so they're reviewed in PRs like code.
Each request has assertions, so the collection also runs as API smoke tests in CI.

## Use it

- **App:** open this `bruno/` folder in [Bruno](https://www.usebruno.com/) and pick the `local` or `prod` environment.
- **CLI:** with the API running locally:

  ```bash
  cd bruno
  npx @usebruno/cli run --env local
  ```

## Environments and secrets

| Environment | `baseUrl` |
|---|---|
| `local` | `http://localhost:8080` |
| `staging` | read from `STAGING_BASE_URL` |
| `prod` | read from `PROD_BASE_URL` |

Nothing secret is committed. Copy `.env.example` to `.env` (gitignored) and fill it in.
Requests read those values as `{{process.env.NAME}}`.

## Conventions

- One folder per area (`status/`, `health/`, and later `players/`, `events/`, `teams/`).
- Add or update requests in the **same PR** as the endpoint change.
- Every request asserts at least the status code and the key fields of the response.
- For a new area, you can import the OpenAPI spec (`/v3/api-docs` or `target/openapi.json`) into Bruno to start, then move the requests into this folder.
