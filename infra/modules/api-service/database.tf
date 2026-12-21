# Serverless Postgres on Neon, one project per environment, so staging data can
# never touch production. The compute scales to zero after 5 minutes idle, so an
# idle environment costs nothing, and it wakes on the first connection.

resource "neon_project" "db" {
  name       = local.name
  org_id     = var.neon_org_id
  region_id  = var.neon_region
  pg_version = var.postgres_version

  database_name = "volleyball"
  database_user = "volleyball_api"

  # The Free plan keeps at most 6 hours of point-in-time restore history.
  history_retention_seconds = var.db_history_retention_seconds

  branch = {
    name = "main"
  }

  primary_compute = {
    autoscaling_limit_min_cu = var.db_min_cu
    autoscaling_limit_max_cu = var.db_max_cu
  }
}

# The password is read through an ephemeral resource and written to Secret
# Manager as a write-only value, so it is never stored in Terraform state.
ephemeral "neon_role" "app" {
  project_id = neon_project.db.id
  branch_id  = neon_project.db.branch.id
  name       = neon_project.db.database_user

  lifecycle {
    postcondition {
      condition     = self.password != ""
      error_message = "Neon returned an empty password for the database role."
    }
  }
}

resource "google_secret_manager_secret" "db_password" {
  project   = var.project_id
  secret_id = "${local.name}-db-password"

  labels = {
    app         = "volleyball-api"
    environment = var.environment
    managed-by  = "terraform"
  }

  replication {
    auto {}
  }
}

resource "google_secret_manager_secret_version" "db_password" {
  secret                 = google_secret_manager_secret.db_password.id
  secret_data_wo         = ephemeral.neon_role.app.password
  secret_data_wo_version = var.db_password_version
}

# Only this environment's runtime identity can read its own secret.
resource "google_secret_manager_secret_iam_member" "runtime_db_password" {
  project   = var.project_id
  secret_id = google_secret_manager_secret.db_password.secret_id
  role      = "roles/secretmanager.secretAccessor"
  member    = "serviceAccount:${google_service_account.runtime.email}"
}
