#!/usr/bin/env bash
# One-time setup for a Google Cloud project, run by the project owner.
# Everything after this is managed by Terraform and GitHub Actions.
#
# Run it in Cloud Shell (gcloud is already signed in there):
#   ./infra/bootstrap/bootstrap.sh <project-id> [region]
#
# It is safe to run again: every step checks whether its resource already exists.
#
# Creates:
#   - required APIs
#   - a versioned bucket for Terraform state
#   - an Artifact Registry repository for container images
#   - a deployer service account that GitHub Actions impersonates through
#     Workload Identity Federation (no service account keys anywhere)
#   - a monthly budget with email alerts at 50%, 90% and 100%

set -euo pipefail

PROJECT_ID="${1:?Usage: bootstrap.sh <project-id> [region]}"
REGION="${2:-us-central1}"
GITHUB_REPO="AdamHensley/volleyball-api"
BUDGET_USD="${BUDGET_USD:-10}"

STATE_BUCKET="${PROJECT_ID}-tfstate"
REGISTRY="volleyball"
DEPLOYER_SA_NAME="github-deployer"
POOL="github"
PROVIDER="github-actions"

say() { printf '\n==> %s\n' "$*"; }

# IAM is eventually consistent: a service account or identity pool created a
# moment ago can be reported as missing for up to a minute or two. Retry
# IAM calls instead of failing on the first attempt.
retry() {
  local attempt=1 max=8 delay=10
  until "$@"; do
    if (( attempt >= max )); then
      echo "Still failing after ${max} attempts: $*" >&2
      return 1
    fi
    echo "  Not ready yet (attempt ${attempt}/${max}); retrying in ${delay}s..." >&2
    sleep "$delay"
    attempt=$(( attempt + 1 ))
  done
}

gcloud config set project "$PROJECT_ID" >/dev/null
PROJECT_NUMBER="$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')"
DEPLOYER_SA="${DEPLOYER_SA_NAME}@${PROJECT_ID}.iam.gserviceaccount.com"

say "Enabling APIs"
gcloud services enable \
  run.googleapis.com \
  artifactregistry.googleapis.com \
  iam.googleapis.com \
  iamcredentials.googleapis.com \
  sts.googleapis.com \
  cloudresourcemanager.googleapis.com \
  secretmanager.googleapis.com \
  billingbudgets.googleapis.com \
  cloudbilling.googleapis.com

say "Terraform state bucket gs://${STATE_BUCKET}"
if ! gcloud storage buckets describe "gs://${STATE_BUCKET}" >/dev/null 2>&1; then
  gcloud storage buckets create "gs://${STATE_BUCKET}" \
    --location="$REGION" \
    --uniform-bucket-level-access \
    --public-access-prevention
fi
gcloud storage buckets update "gs://${STATE_BUCKET}" --versioning >/dev/null

say "Artifact Registry repository ${REGISTRY}"
if ! gcloud artifacts repositories describe "$REGISTRY" --location="$REGION" >/dev/null 2>&1; then
  gcloud artifacts repositories create "$REGISTRY" \
    --repository-format=docker \
    --location="$REGION" \
    --description="volleyball app container images"
fi

say "Deployer service account ${DEPLOYER_SA}"
if ! gcloud iam service-accounts describe "$DEPLOYER_SA" >/dev/null 2>&1; then
  gcloud iam service-accounts create "$DEPLOYER_SA_NAME" \
    --display-name="GitHub Actions deployer"
fi

# Least privilege for what CI and Terraform do: manage Cloud Run services and
# their runtime service accounts, push images, and read/write Terraform state.
for role in \
  roles/run.admin \
  roles/iam.serviceAccountAdmin \
  roles/iam.serviceAccountUser \
  roles/artifactregistry.writer; do
  retry gcloud projects add-iam-policy-binding "$PROJECT_ID" \
    --member="serviceAccount:${DEPLOYER_SA}" --role="$role" \
    --condition=None --quiet >/dev/null
done
retry gcloud storage buckets add-iam-policy-binding "gs://${STATE_BUCKET}" \
  --member="serviceAccount:${DEPLOYER_SA}" --role=roles/storage.objectAdmin >/dev/null

say "Workload Identity Federation for ${GITHUB_REPO}"
if ! gcloud iam workload-identity-pools describe "$POOL" --location=global >/dev/null 2>&1; then
  gcloud iam workload-identity-pools create "$POOL" \
    --location=global --display-name="GitHub Actions"
fi
if ! gcloud iam workload-identity-pools providers describe "$PROVIDER" \
    --location=global --workload-identity-pool="$POOL" >/dev/null 2>&1; then
  gcloud iam workload-identity-pools providers create-oidc "$PROVIDER" \
    --location=global \
    --workload-identity-pool="$POOL" \
    --display-name="GitHub Actions OIDC" \
    --issuer-uri="https://token.actions.githubusercontent.com" \
    --attribute-mapping="google.subject=assertion.sub,attribute.repository=assertion.repository,attribute.ref=assertion.ref" \
    --attribute-condition="assertion.repository == '${GITHUB_REPO}'"
fi
# Only workflows in this one repository can impersonate the deployer.
retry gcloud iam service-accounts add-iam-policy-binding "$DEPLOYER_SA" \
  --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/${PROJECT_NUMBER}/locations/global/workloadIdentityPools/${POOL}/attribute.repository/${GITHUB_REPO}" \
  >/dev/null

say "Monthly budget (\$${BUDGET_USD})"
BILLING_ACCOUNT="$(gcloud billing projects describe "$PROJECT_ID" --format='value(billingAccountName)')"
BILLING_ACCOUNT="${BILLING_ACCOUNT#billingAccounts/}"
if [[ -z "$BILLING_ACCOUNT" ]]; then
  echo "No billing account linked to ${PROJECT_ID}; skipping the budget. Link one and run this again."
elif gcloud billing budgets list --billing-account="$BILLING_ACCOUNT" \
    --format='value(displayName)' | grep -qx "volleyball-app"; then
  echo "Budget already exists."
else
  gcloud billing budgets create \
    --billing-account="$BILLING_ACCOUNT" \
    --display-name="volleyball-app" \
    --budget-amount="${BUDGET_USD}USD" \
    --filter-projects="projects/${PROJECT_NUMBER}" \
    --threshold-rule=percent=0.5 \
    --threshold-rule=percent=0.9 \
    --threshold-rule=percent=1.0
fi

WIF_PROVIDER="projects/${PROJECT_NUMBER}/locations/global/workloadIdentityPools/${POOL}/providers/${PROVIDER}"

cat <<SUMMARY

Done. Add these as repository variables in GitHub
(volleyball-api -> Settings -> Secrets and variables -> Actions -> Variables).
None of them are secrets.

  GCP_PROJECT_ID     ${PROJECT_ID}
  GCP_REGION         ${REGION}
  GCP_WIF_PROVIDER   ${WIF_PROVIDER}
  GCP_DEPLOY_SA      ${DEPLOYER_SA}
  TF_STATE_BUCKET    ${STATE_BUCKET}
  IMAGE_REPOSITORY   ${REGION}-docker.pkg.dev/${PROJECT_ID}/${REGISTRY}/volleyball-api

Next, create the environments (see infra/README.md):

  cd infra/environments/staging
  terraform init -backend-config="bucket=${STATE_BUCKET}"
  terraform apply -var="project_id=${PROJECT_ID}"
SUMMARY
