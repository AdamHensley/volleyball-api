output "url" {
  description = "Public URL of the API in this environment."
  value       = module.api.url
}

output "service_name" {
  description = "Cloud Run service name, used by the deploy pipeline."
  value       = module.api.service_name
}

output "neon_project_id" {
  description = "Neon project that holds this environment's database."
  value       = module.api.neon_project_id
}

output "database_host" {
  description = "Hostname of the database's read-write endpoint."
  value       = module.api.database_host
}

output "web_url" {
  description = "Public URL of the web client in this environment."
  value       = module.web.url
}

output "web_dns_records" {
  description = "DNS changes the web client's domain still needs at the registrar."
  value       = module.web.dns_records
}
