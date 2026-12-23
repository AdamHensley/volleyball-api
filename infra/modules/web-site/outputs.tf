locals {
  web_app_url = "https://${google_firebase_hosting_site.web.site_id}.web.app"
  url         = var.custom_domain == null ? local.web_app_url : "https://${var.custom_domain}"
}

output "url" {
  description = "Public URL of the site: its own domain if it has one, otherwise web.app."
  value       = local.url
}

output "origins" {
  description = "Every origin browsers send to the API. Firebase always serves the web.app address too."
  value       = distinct([local.url, local.web_app_url])
}

output "dns_records" {
  description = "DNS changes Firebase still needs for each domain. Empty lists once it has them all."
  value = {
    for domain in concat(google_firebase_hosting_custom_domain.apex, google_firebase_hosting_custom_domain.www) :
    domain.custom_domain => distinct(flatten([
      for update in domain.required_dns_updates : [
        for set in concat(update.discovered, update.desired) : [
          for record in set.records : "${record.required_action} ${record.type} ${record.domain_name} ${record.rdata}"
          if coalesce(record.required_action, "NONE") != "NONE"
        ]
      ]
    ]))
  }
}
