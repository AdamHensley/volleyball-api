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
| `staging` | https://volleyball-api-staging-axzgnt4q4a-uc.a.run.app |
| `prod` | https://volleyball-api-production-axzgnt4q4a-uc.a.run.app |

The service URLs are public, so they're committed. Secrets, such as auth tokens once sign-in
exists, never are: copy `.env.example` to `.env` (gitignored) and requests read them as
`{{process.env.NAME}}`.

## Conventions

- One folder per area (`status/`, `health/`, `players/`, `competitions/`, `teams/`, `directors/`).
- Add or update requests in the **same PR** as the endpoint change.
- Every request asserts at least the status code and the key fields of the response.
- For a new area, you can import the OpenAPI spec (`/v3/api-docs` or `target/openapi.json`) into Bruno to start, then move the requests into this folder.
