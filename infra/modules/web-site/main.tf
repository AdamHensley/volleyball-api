# The static site that serves volleyball-web in one environment: Firebase Hosting,
# which is a global CDN with TLS. Terraform owns the site; the volleyball-web repo's
# deploy pipeline owns what is published on it.
resource "google_firebase_hosting_site" "web" {
  provider = google-beta

  project = var.project_id
  site_id = var.site_id
}
