output "url" {
  description = "Public URL of the API in this environment."
  value       = module.api.url
}

output "service_name" {
  description = "Cloud Run service name, used by the deploy pipeline."
  value       = module.api.service_name
}
