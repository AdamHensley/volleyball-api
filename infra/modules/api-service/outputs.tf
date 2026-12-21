output "service_name" {
  description = "Cloud Run service name."
  value       = google_cloud_run_v2_service.api.name
}

output "url" {
  description = "Public URL of the service."
  value       = google_cloud_run_v2_service.api.uri
}

output "runtime_service_account" {
  description = "Service account the service runs as."
  value       = google_service_account.runtime.email
}

output "neon_project_id" {
  description = "Neon project that holds this environment's database."
  value       = neon_project.db.id
}

output "database_host" {
  description = "Hostname of the database's read-write endpoint."
  value       = neon_project.db.primary_compute.host
}

output "db_password_secret" {
  description = "Secret Manager secret that holds the database password."
  value       = google_secret_manager_secret.db_password.secret_id
}
