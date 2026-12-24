locals {
  name = "volleyball-api-${var.environment}"
}

# Each environment runs as its own identity with no project-level roles, so a
# compromise in one environment can't reach the other.
resource "google_service_account" "runtime" {
  project      = var.project_id
  account_id   = local.name
  display_name = "volleyball-api (${var.environment}) runtime"
}

resource "google_cloud_run_v2_service" "api" {
  project             = var.project_id
  name                = local.name
  location            = var.region
  ingress             = "INGRESS_TRAFFIC_ALL"
  deletion_protection = var.deletion_protection

  labels = {
    app         = "volleyball-api"
    environment = var.environment
    managed-by  = "terraform"
  }

  template {
    service_account                  = google_service_account.runtime.email
    max_instance_request_concurrency = var.concurrency

    scaling {
      min_instance_count = var.min_instances
      max_instance_count = var.max_instances
    }

    containers {
      image = var.initial_image

      ports {
        container_port = 8080
      }

      env {
        name  = "SPRING_PROFILES_ACTIVE"
        value = var.environment
      }

      env {
        name  = "CORS_ALLOWED_ORIGINS"
        value = join(",", var.cors_allowed_origins)
      }

      env {
        name  = "ADMIN_EMAILS"
        value = var.admin_emails
      }

      # For links in emails.
      env {
        name  = "WEB_URL"
        value = var.web_url
      }

      env {
        name = "RESEND_API_KEY"
        value_source {
          secret_key_ref {
            secret = google_secret_manager_secret.resend_api_key.secret_id
            # A fixed version, so replacing the key also restarts the service with it.
            version = google_secret_manager_secret_version.resend_api_key.version
          }
        }
      }

      # Standard Spring Boot datasource settings.
      env {
        name  = "SPRING_DATASOURCE_URL"
        value = "jdbc:postgresql://${neon_project.db.primary_compute.host}/${neon_project.db.database_name}?sslmode=require"
      }

      env {
        name  = "SPRING_DATASOURCE_USERNAME"
        value = neon_project.db.database_user
      }

      env {
        name = "SPRING_DATASOURCE_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = google_secret_manager_secret.db_password.secret_id
            version = "latest"
          }
        }
      }

      # Standard OpenTelemetry settings, which Spring Boot maps onto its own.
      # The app sends no telemetry without them.
      dynamic "env" {
        for_each = {
          OTEL_EXPORTER_OTLP_ENDPOINT = var.otlp_endpoint
          OTEL_RESOURCE_ATTRIBUTES    = "deployment.environment.name=${var.environment}"
          # Trace every request, unless the browser decided not to sample it.
          OTEL_TRACES_SAMPLER   = "parentbased_always_on"
          OTEL_METRICS_EXPORTER = "otlp"
          OTEL_LOGS_EXPORTER    = "otlp"
        }
        content {
          name  = env.key
          value = env.value
        }
      }

      env {
        name = "OTEL_EXPORTER_OTLP_HEADERS"
        value_source {
          secret_key_ref {
            secret = google_secret_manager_secret.otlp_headers.secret_id
            # A fixed version, so replacing the credentials also restarts the service with them.
            version = google_secret_manager_secret_version.otlp_headers.version
          }
        }
      }

      resources {
        limits = {
          cpu    = var.cpu
          memory = var.memory
        }
        # Only bill CPU while handling requests.
        cpu_idle          = true
        startup_cpu_boost = true
      }

      startup_probe {
        http_get {
          path = "/actuator/health/readiness"
        }
        period_seconds    = 1
        failure_threshold = 30
      }

      liveness_probe {
        http_get {
          path = "/actuator/health/liveness"
        }
        period_seconds = 30
      }
    }
  }

  # The runtime identity must be able to read each secret before a revision
  # that references it can start.
  depends_on = [
    google_secret_manager_secret_version.db_password,
    google_secret_manager_secret_iam_member.runtime_db_password,
    google_secret_manager_secret_version.otlp_headers,
    google_secret_manager_secret_iam_member.runtime_otlp_headers,
    google_secret_manager_secret_version.resend_api_key,
    google_secret_manager_secret_iam_member.runtime_resend_api_key,
  ]

  lifecycle {
    # CI owns which image is running (main -> staging, tags -> production).
    # Terraform owns everything else about the service.
    ignore_changes = [
      template[0].containers[0].image,
      client,
      client_version,
    ]
  }
}

resource "google_cloud_run_v2_service_iam_member" "public" {
  count = var.public ? 1 : 0

  project  = var.project_id
  location = google_cloud_run_v2_service.api.location
  name     = google_cloud_run_v2_service.api.name
  role     = "roles/run.invoker"
  member   = "allUsers"
}
