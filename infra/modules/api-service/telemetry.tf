# Credentials for sending traces, metrics and logs to Grafana Cloud. Like the
# database password, the value is write-only, so it is never stored in state.

resource "google_secret_manager_secret" "otlp_headers" {
  project   = var.project_id
  secret_id = "${local.name}-otlp-headers"

  labels = {
    app         = "volleyball-api"
    environment = var.environment
    managed-by  = "terraform"
  }

  replication {
    auto {}
  }
}

resource "google_secret_manager_secret_version" "otlp_headers" {
  secret                 = google_secret_manager_secret.otlp_headers.id
  secret_data_wo         = var.otlp_headers
  secret_data_wo_version = var.otlp_headers_version

  # Keep the old value until the service has switched to the new one.
  lifecycle {
    create_before_destroy = true
  }
}

# Only this environment's runtime identity can read its own secret.
resource "google_secret_manager_secret_iam_member" "runtime_otlp_headers" {
  project   = var.project_id
  secret_id = google_secret_manager_secret.otlp_headers.secret_id
  role      = "roles/secretmanager.secretAccessor"
  member    = "serviceAccount:${google_service_account.runtime.email}"
}
