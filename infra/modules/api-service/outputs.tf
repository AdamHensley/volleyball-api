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
