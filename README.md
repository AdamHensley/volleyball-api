# volleyball-api

Backend for Sandbagger Sport, a beach volleyball app: players, skill-balanced teams, tournaments and (later) leagues.
Built with Spring Boot 4 on Java 21, deployed to Google Cloud Run.

Client: [volleyball-web](https://github.com/AdamHensley/volleyball-web)

## Run locally

Requires Java 21 and Docker, which runs the Postgres database. The Maven wrapper downloads Maven for you.

```bash
docker compose up -d --wait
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

People sign in with Google, Apple or a link sent to their email. Anyone who signs in can have a player profile.
Only approved directors can run events.
[Firebase Authentication](https://firebase.google.com/docs/auth) runs all three and gives the client
one kind of ID token, sent as `Authorization: Bearer <token>`. The API checks the token's signature,
issuer, audience and expiry, and that the email is verified. It stores no passwords or sessions.

- **Reading** (`GET`) is public, so players don't need an account.
- **Running events takes approval.** Player lists, events and teams are only for directors, which is what the code calls organizers. See [Directors](#directors).
- **Player lists are private.** They hold names, genders and skill levels, so each organizer sees and changes only their own. The one exception is the names of an event's players, below.
- **Events open with a code.** Only the organizer can list and change their events. Anyone with an event's code can see that one event and the names of the players on its teams, without an account, until the day after it (in UTC).
- **Start times** are optional. `startTime` is the clock time where the event is and `timeZone` says where that is, so one needs the other. The API works out `startsAt`, the moment to count down to.
- **Teams are private until the bracket is published.** Before that, only the organizer sees who is on which team, and an event's code shows the players' names in alphabetical order. Once it is published, the code also shows the bracket and who is on each team. Genders and skill levels are never shown.
- **Changing anything** needs a valid token, as does `GET /api/v1/me`, which returns the signed-in person and whether they are a director or an admin.
- **`Account.id`** is the permanent account ID. Use it to record who owns something. Emails can change.

Every environment, including local, uses the Firebase project set in `application.yml`, so one account
works in all of them. Set `FIREBASE_PROJECT_ID` to use another project.

**One-time setup** in the [Firebase console](https://console.firebase.google.com), under Authentication:

1. **Sign-in method:** enable Google, and Email/Password with **Email link (passwordless sign-in)** on.
2. **Settings > Authorized domains:** add `hensley-volleyball-staging.web.app`, `hensley-volleyball.web.app`, `sandbaggersport.com` and `localhost`.
3. **Apple** needs a paid [Apple Developer Program](https://developer.apple.com/programs/) membership. Follow [Firebase's Apple guide](https://firebase.google.com/docs/auth/web/apple), then set `VITE_APPLE_SIGN_IN=true` in volleyball-web.

## Directors

Someone who signs in asks to be a director with `PUT /api/v1/me/director-request`. An admin then approves or
declines them, and can remove them later, under `/api/v1/admin/directors`. volleyball-web has a page for it at `/directors`.

- **Admins** are the people whose email address is in `ADMIN_EMAILS`, separated by commas. They are directors too. The addresses are private, so they are never in this repository: Terraform sets them for staging and production. Without any, nobody can approve anyone.
- **Access is in the database**, not in the sign-in token, because staging and production share one Firebase project. It is checked on every request, so removing a director takes effect at once. Their data is kept, and their events still open with their codes.
- **New endpoints for running events** go in `DIRECTOR_PATHS` in `SecurityConfig`, which is the one place that check is made.
- **`director_access`** records how each person got access and when it ends, if it does, so that something other than an approval can grant it later. Everyone who had players or events before approvals began has it, as `EXISTING`.

- **A director can name their company** with `PUT /api/v1/me/company`. Everyone with the code of one of their events sees the name. An empty name removes it.
- **Admins get an email** about each new request, sent with [Resend](https://resend.com). It links to the page and doesn't say who asked, so that no one's details go to Resend. If sending fails, the request is kept and the API logs an error. Without `RESEND_API_KEY`, as when running locally, nothing is sent.

To be an admin locally, start the API with your own address:

```bash
ADMIN_EMAILS=<your email> ./mvnw spring-boot:run
```

## Player profiles

Anyone who signs in can describe themselves as a player with `PUT /api/v1/me/profile`, whether or not they are a
director. A profile holds a first name, last name, optional nickname, city, state, gender and skill level.

- **Directors find players** by name with `POST /api/v1/profiles/search`, and add one to their own list with `POST /api/v1/players/from-profile`. After that the player goes on teams like anyone else on the list. A player can stay out of search with `searchable`.
- **Search is limited.** It needs 2 characters, finds 20 players at most, and never shows an email address. It is a `POST` so that names stay out of the addresses in logs and traces.
- **Players that a director typed in stay private.** They are rows in `players`, which search never reads.
- **`players.profile_id`** links a list entry to its profile. The name and gender follow the profile, and the skill level is the director's. Deleting the profile clears the link and leaves the entry.
- **Photos** are JPEGs of up to 200 kB in the `player_photos` table. The client crops and shrinks them first, which also removes the location that phones save in them. Only the player, and directors who can find them or have them on their list, can load one.
- **`GET /api/v1/me/competitions`** lists the events where a director put the player on a team, upcoming and past.

## Balanced teams

`POST /api/v1/competitions/{id}/teams/balanced` splits the chosen players into full teams. It saves nothing: the
client shows the teams and saves them with `PUT`, like any other change to them.

1. **Snake draft:** men and then women, best first, in an order that reverses each round. Every team gets the event's mix.
2. **Swaps:** two teams trade players of the same gender whenever that brings their skill totals closer. No swap can widen the gap between the strongest and weakest team.
3. **Random starts:** if the teams could still be closer, it repeats the swaps from up to 49 random line-ups and keeps the best.

Each skill level counts as one step above the last, from 0 for C to 5 for AAA. Players of equal skill are shuffled,
so asking again can give different teams. If the players can't fill every team, the answer is a 422 that says
who to add or leave out.

## Brackets

`PUT /api/v1/competitions/{id}/bracket` makes a single or double elimination bracket. It stays private until
`PUT .../bracket/publication`, and `DELETE` on the same address hides it again.

- **Seeding:** `teamNumbers` ranks the teams, best first, and can leave some out. Without it, every team that has players is ranked by total skill. The best teams get the byes and can only meet late.
- **The first round is saved,** in `bracket_slots`, with an empty slot for a bye. `MatchPlan` works out every later match from it, so a first round that is arranged some other way needs nothing else.
- **Each match says who plays:** a team, or the winner or loser of an earlier match. Byes aren't matches. In double elimination, the last match is only played if the unbeaten team loses the first final.
- **Moving players between teams keeps the bracket.** Adding or removing a team renumbers the others, so it removes an unpublished bracket and is refused while the bracket is published.

## Database

Postgres, with the schema in versioned [Flyway](https://documentation.red-gate.com/flyway) migrations that run when the
API starts. To change the schema, add the next `V<number>__<description>.sql`. Never edit one that has
been merged, because Flyway refuses to start when an applied migration has changed.

## Build and test

```bash
./mvnw verify
```

The tests start their own Postgres with [Testcontainers](https://testcontainers.com), so Docker must be running.
`verify` also checks formatting. Run `./mvnw spotless:apply` to fix it.

The build also writes the OpenAPI spec to `target/openapi.json`. The client generates its
TypeScript API types from this spec, so the API contract is defined in one place.

## Container image

The API ships as a **GraalVM native executable** in a distroless image. It starts in a fraction
of a second, which matters on Cloud Run because instances scale to zero and every cold start is
a user waiting.

```bash
docker build -t volleyball-api .
docker compose up -d --wait
docker run --rm --network host volleyball-api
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
  auth/                           sign-in, directors and access rules
  competitions/                   events: tournaments now, leagues later
  email/                          sending email
  players/                        each organizer's player list
  profiles/                       players' own profiles and photos
  status/                         status endpoint
  teams/                          the teams in an event
src/main/resources/db/migration/  database schema, applied by Flyway at startup
```

Code is organized by feature (players, competitions, teams, brackets) rather than by layer.

## Contributing

Work follows GitHub Flow: one short-lived branch per issue, merged by PR with green CI.
Merges to `main` deploy to staging, and `vX.Y.Z` tags deploy to production.
See [CONTRIBUTING.md](CONTRIBUTING.md).
