output "url" {
  description = "Public URL of the site, and the origin browsers send to the API."
  value       = "https://${google_firebase_hosting_site.web.site_id}.web.app"
}
