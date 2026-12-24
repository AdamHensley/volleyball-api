# Infrastructure

Google Cloud infrastructure for volleyball-api, as code.

```
infra/
  bootstrap/bootstrap.sh       one-time project setup, run by the owner
  modules/api-service/         one environment: Cloud Run service, runtime identity, access,
                               Neon Postgres database, and its password and the
                               Grafana Cloud and Resend credentials in Secret Manager
  modules/web-site/            one environment's Firebase Hosting site for volleyball-web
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
| Database compute (Neon) | 0.25 to 0.5 CU | 0.25 to 1 CU |

Both scale to zero, so idle environments cost nothing. The native image starts in about 0.1 s,
so a cold start is barely noticeable. Setting `min_instances = 1` in production would remove the
cold start entirely, at the cost of paying for an idle instance.

## Database

Each environment gets its own [Neon](https://neon.com) serverless Postgres project, so staging
data can never touch production. Neon's Free plan covers both: up to 100 projects, 1 GB of
storage per project and 100 compute-unit hours per project each month. The database suspends
after 5 minutes idle and wakes on the first connection (in about half a second), so like
Cloud Run it costs nothing when nobody is using it.

Terraform creates the Neon project with a `volleyball` database and a `volleyball_api` role, then
copies the role's password into Secret Manager as `volleyball-api-<environment>-db-password`.
The Cloud Run service gets the standard Spring Boot settings:

| Variable | Value |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<neon host>/volleyball?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | `volleyball_api` |
| `SPRING_DATASOURCE_PASSWORD` | the secret, latest version |

The app connects with these when it starts, and applies any new schema migrations.

To rotate the password, reset it in the Neon console, then run `terraform apply -var=db_password_version=2`
(any new number) and redeploy so new instances pick up the new secret version.

The database is **not** protected from `terraform destroy` the way the production Cloud Run
service is. Neon keeps 6 hours of point-in-time history on the Free plan, so restore quickly
if something goes wrong.

## Web client

Each environment also gets a [Firebase Hosting](https://firebase.google.com/docs/hosting) site for
[volleyball-web](https://github.com/AdamHensley/volleyball-web): static files on a global CDN with
TLS, free at this size, and deployed with the same keyless login as the API.

| | URL |
|---|---|
| Staging | https://hensley-volleyball-staging.web.app |
| Production | https://sandbaggersport.com (`www` redirects there) and https://hensley-volleyball.web.app |

Terraform passes each site's addresses to its own API as `CORS_ALLOWED_ORIGINS`, so a browser can call
the staging API only from the staging client, and the production API only from the production
client. Site IDs are unique across all of Firebase. If one is taken, change it in
`environments/<environment>/main.tf` and in volleyball-web's `deploy.yml`.

### Custom domain

`custom_domain` in `environments/production/main.tf` connects a domain to the site. To set one up:

1. Run `terraform apply`. It doesn't wait for DNS. See the records Firebase asks for with
   `terraform output web_dns_records`.
2. Add them at the domain's registrar or DNS host. Remove any other `A`, `AAAA` or `CNAME` records on
   the bare domain and `www`, such as a parking page. Keep the `TXT` record for good: it proves ownership.
3. Wait for Firebase to issue the certificate, usually within a few hours and at most 24. Running
   `terraform apply -refresh-only` updates `web_dns_records`, whose lists are empty when nothing is missing.
4. Add the domain to Firebase sign-in's [authorized domains](../README.md#sign-in) and to the
   [allowed origins in Grafana](../observability/README.md#setup).

## Who owns what

- **Bootstrap script:** things that must exist before Terraform or CI can run: APIs, the state bucket, the image registry, Firebase, the two deployer identities and keyless GitHub login, and the budget.
- **Terraform:** each environment's Cloud Run service, its runtime service account, public access, its Neon database, the database password, Grafana credentials and Resend key secrets, and the web client's hosting site.
- **CI:** which image is running, and (from volleyball-web) which client build is published. Terraform ignores image changes, so a deploy never fights Terraform.

## First-time setup

1. Create a Google Cloud project and link billing.
2. Open [Cloud Shell](https://shell.cloud.google.com), clone this repo, and run:

   ```bash
   ./infra/bootstrap/bootstrap.sh <project-id>
   ```

3. Add the values it prints as repository variables in GitHub, in volleyball-api and volleyball-web, under **Settings**, then **Secrets and variables**, then **Actions**, then **Variables**.
4. Install Terraform. Cloud Shell doesn't include it. Installing it in `~/bin` keeps it across Cloud Shell sessions:

   ```bash
   mkdir -p ~/bin
   curl -sLo /tmp/terraform.zip https://releases.hashicorp.com/terraform/1.17.3/terraform_1.17.3_linux_amd64.zip
   unzip -o /tmp/terraform.zip terraform -d ~/bin
   export PATH="$HOME/bin:$PATH"
   terraform version
   ```

5. Create a free [Neon](https://console.neon.tech) account. Under **Organization settings**, copy
   the organization ID (`org-...`) and create an organization API key. Keep the key out of the
   repo; export it only in your shell:

   ```bash
   export NEON_API_KEY=<neon-api-key>
   export TF_VAR_neon_org_id=<org-...>
   ```

6. Get the Grafana Cloud endpoint and header (steps 1 and 2 of the
   [observability setup](../observability/README.md#setup)) and export them. Every `terraform apply` needs them:

   ```bash
   export TF_VAR_otlp_endpoint=<https://otlp-gateway-...grafana.net/otlp>
   export TF_VAR_otlp_headers='<Authorization=Basic%20...>'
   ```

7. Choose who approves directors, by the email address they sign in with. Separate several with commas. Keep the
   addresses out of the repo. Every `terraform apply` needs them:

   ```bash
   export TF_VAR_admin_emails=<you@example.com>
   ```

8. Create a free [Resend](https://resend.com) account **with that same email address**. It emails the admins when someone
   asks to be a director. Until a domain is set up in Resend, it can email only the account's own address, so other
   admins would stop the alert from being sent. Create an API key with **Sending access** and export it. Every
   `terraform apply` needs it:

   ```bash
   export TF_VAR_resend_api_key=<re_...>
   ```

9. Create the environments:

   ```bash
   export TF_VAR_project_id=<project-id>
   for env in staging production; do
     (cd infra/environments/$env \
       && terraform init -backend-config="bucket=${TF_VAR_project_id}-tfstate" \
       && terraform apply)
   done
   ```

   Each service starts with Google's placeholder "hello" image until the deploy pipeline ships the real one.

### Changing the admins

Export every variable from the steps above again, with the new list in `TF_VAR_admin_emails`, and run `terraform apply`
in each environment. The service restarts with the new list.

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

- **No service account keys:** GitHub Actions authenticates through Workload Identity Federation, and each repository can impersonate only its own deployer. The volleyball-web deployer can only publish to Firebase Hosting.
- **Separate runtime identities:** each environment runs as its own service account with no project-level roles.
- **State bucket:** versioned, with public access prevention and uniform access control.
- **Database password never in state:** Terraform reads it through an ephemeral resource and writes it to Secret Manager as a write-only value. Each environment's runtime identity can read only its own secret.
- **Grafana credentials never in state:** they are written to Secret Manager the same way, with one secret per environment.
- **Resend API key never in state:** stored like the Grafana credentials. To replace it, export the new key and add `-var=resend_api_key_version=2` (any new number).
- **Encrypted connections:** the JDBC URL requires TLS (`sslmode=require`).
