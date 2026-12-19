# Infrastructure

Google Cloud infrastructure for volleyball-api, as code.

```
infra/
  bootstrap/bootstrap.sh       one-time project setup, run by the owner
  modules/api-service/         one Cloud Run environment (service, runtime identity, access)
  environments/staging/        staging, built from the module
  environments/production/     production, built from the same module
```

Staging and production are two instances of **one module**, so they can't drift apart. Only
their sizing differs. Each environment has its own Terraform state, so changing staging can't
touch production.

| | Staging | Production |
|---|---|---|
| Deployed by | Every merge to `main` | `vX.Y.Z` tags, after approval |
| Min / max instances | 0 / 2 | 0 / 5 |
| Deletion protection | Off | On |

Both scale to zero, so idle environments cost nothing. The native image starts in about 0.1 s,
so a cold start is barely noticeable. Setting `min_instances = 1` in production would remove the
cold start entirely, at the cost of paying for an idle instance.

## Who owns what

- **Bootstrap script:** things that must exist before Terraform or CI can run: APIs, the state bucket, the image registry, the deployer identity and keyless GitHub login, and the budget.
- **Terraform:** each environment's Cloud Run service, its runtime service account and public access.
- **CI:** which image is running. Terraform ignores image changes, so a deploy never fights Terraform.

## First-time setup

1. Create a Google Cloud project and link billing.
2. Open [Cloud Shell](https://shell.cloud.google.com), clone this repo, and run:

   ```bash
   ./infra/bootstrap/bootstrap.sh <project-id>
   ```

3. Add the values it prints as repository variables in GitHub, under **Settings**, then **Secrets and variables**, then **Actions**, then **Variables**.
4. Install Terraform. Cloud Shell doesn't include it. Installing it in `~/bin` keeps it across Cloud Shell sessions:

   ```bash
   mkdir -p ~/bin
   curl -sLo /tmp/terraform.zip https://releases.hashicorp.com/terraform/1.17.3/terraform_1.17.3_linux_amd64.zip
   unzip -o /tmp/terraform.zip terraform -d ~/bin
   export PATH="$HOME/bin:$PATH"
   terraform version
   ```

5. Create the environments:

   ```bash
   export TF_VAR_project_id=<project-id>
   for env in staging production; do
     (cd infra/environments/$env \
       && terraform init -backend-config="bucket=${TF_VAR_project_id}-tfstate" \
       && terraform apply)
   done
   ```

   Each service starts with Google's placeholder "hello" image until the deploy pipeline ships the real one.

## Deploys

`.github/workflows/deploy.yml` handles deploys. It authenticates to Google Cloud with no keys.

| Trigger | What happens |
|---|---|
| Merge to `main` | Builds the native image once, pushes it as `IMAGE_REPOSITORY:<commit sha>`, deploys it to staging, and runs the Bruno collection against staging |
| Push tag `vX.Y.Z` | Waits for approval, then deploys **the same image** staging ran for that commit to production, tags it `vX.Y.Z`, and runs Bruno against production |
| Run the workflow manually with a version | Redeploys an existing version to production, for rollback |

The deploy updates only the image (`gcloud run services update`). It never creates services,
so Terraform stays the single owner of everything else.

**One-time GitHub setup:** in **Settings**, then **Environments**, create `staging` and `production`.
On `production`, add yourself under **Required reviewers**, so every production deploy waits for a click.

### Releasing

1. Make sure the commit you want to release has deployed to staging and looks good.
2. Create a GitHub Release from `main` with a new tag, such as `v0.2.0`, and generate the notes.
3. Approve the deploy when GitHub asks.

### Rolling back

Open **Actions**, then **Deploy**, then **Run workflow**, and enter the previous version, such as `v0.1.0`.

## Security notes

- **No service account keys:** GitHub Actions authenticates through Workload Identity Federation, and only workflows in `AdamHensley/volleyball-api` can impersonate the deployer.
- **Separate runtime identities:** each environment runs as its own service account with no project-level roles.
- **State bucket:** versioned, with public access prevention and uniform access control.
