# The static site that serves volleyball-web in one environment: Firebase Hosting,
# which is a global CDN with TLS. Terraform owns the site; the volleyball-web repo's
# deploy pipeline owns what is published on it.
resource "google_firebase_hosting_site" "web" {
  provider = google-beta

  project = var.project_id
  site_id = var.site_id
}

# The site's own domain, if it has one. Terraform doesn't wait for DNS: the first apply returns the
# records to add at the registrar (the dns_records output), and Firebase issues the certificate
# once it sees them.
resource "google_firebase_hosting_custom_domain" "apex" {
  provider = google-beta
  count    = var.custom_domain == null ? 0 : 1

  project               = var.project_id
  site_id               = google_firebase_hosting_site.web.site_id
  custom_domain         = var.custom_domain
  wait_dns_verification = false
}

# www only redirects, so the client always runs on one origin.
resource "google_firebase_hosting_custom_domain" "www" {
  provider = google-beta
  count    = var.custom_domain == null ? 0 : 1

  project               = var.project_id
  site_id               = google_firebase_hosting_site.web.site_id
  custom_domain         = "www.${var.custom_domain}"
  redirect_target       = google_firebase_hosting_custom_domain.apex[0].custom_domain
  wait_dns_verification = false
}
