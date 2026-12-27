# API key for sending email with Resend. Like the database password, the value is
# write-only, so it is never stored in state.

resource "google_secret_manager_secret" "resend_api_key" {
  project   = var.project_id
  secret_id = "${local.name}-resend-api-key"

  labels = {
    app         = "volleyball-api"
    environment = var.environment
    managed-by  = "terraform"
  }

  replication {
    auto {}
  }
}

resource "google_secret_manager_secret_version" "resend_api_key" {
  secret                 = google_secret_manager_secret.resend_api_key.id
  secret_data_wo         = var.resend_api_key
  secret_data_wo_version = var.resend_api_key_version

  # Keep the old value until the service has switched to the new one.
  lifecycle {
    create_before_destroy = true
  }
}

# Only this environment's runtime identity can read its own secret.
resource "google_secret_manager_secret_iam_member" "runtime_resend_api_key" {
  project   = var.project_id
  secret_id = google_secret_manager_secret.resend_api_key.secret_id
  role      = "roles/secretmanager.secretAccessor"
  member    = "serviceAccount:${google_service_account.runtime.email}"
}
