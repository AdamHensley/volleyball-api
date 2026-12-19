# How work flows in this repo

This repo uses **GitHub Flow**: `main` is always deployable, work happens on short-lived
branches, and every change lands through a pull request with green CI.

## Branches

One branch per issue, cut from the latest `main` and named after it:

| Prefix | Use | Example |
|---|---|---|
| `feature/` | New behavior | `feature/12-player-ratings` |
| `fix/` | Bug fixes | `fix/31-bracket-bye-seeding` |
| `chore/` | Tooling, dependencies, CI | `chore/40-bump-spring-boot` |
| `docs/` | Documentation only | `docs/branching-strategy` |

Keep branches small and short-lived (ideally merged within a day or two).
There are no long-lived `develop` or `release` branches.

## Pull requests

1. Push the branch and open a PR against `main`. The PR template asks for the linked issue (`Closes #12`), what changed and how it was tested.
2. CI must pass. Branch protection on `main` makes the checks required.
3. **Squash and merge**, so each PR becomes one commit on `main` with a clear message.
4. Delete the branch after merging.

Before pushing, run the same checks CI runs:

```bash
./mvnw verify
# with the app running (./mvnw spring-boot:run), the API smoke tests:
cd bruno && npx @usebruno/cli run --env local
```

## Environments and releases

| Trigger | Deploys to | Purpose |
|---|---|---|
| Merge to `main` | **Staging** | Every change is live on staging within minutes |
| Tag `vX.Y.Z` | **Production** | Deliberate, versioned releases |

- Production deploys the **same build** that was tested on staging. The tag promotes it; nothing is rebuilt.
- Releases follow [semantic versioning](https://semver.org/): `MAJOR` for breaking API changes, `MINOR` for features, `PATCH` for fixes.
- To release, create a GitHub Release from `main` with a new `vX.Y.Z` tag and auto-generated notes. The production deploy waits for approval in the `production` environment.
- To roll back, redeploy the previous tag.

## Commits

Write commit messages in the imperative ("Add player ratings", not "Added..."), with a short
first line and a body that explains *why* when it isn't obvious.
