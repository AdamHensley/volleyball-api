variable "project_id" {
  description = "Google Cloud project ID, with Firebase added (bootstrap.sh does this)."
  type        = string
}

variable "site_id" {
  description = "Firebase Hosting site ID. It must be unique across all of Firebase and becomes https://<site_id>.web.app."
  type        = string

  validation {
    condition     = can(regex("^[a-z0-9][a-z0-9-]{2,28}[a-z0-9]$", var.site_id))
    error_message = "Use 4 to 30 lowercase letters, digits and dashes."
  }
}

variable "custom_domain" {
  description = "Domain to serve the site on, without https:// or www, for example example.com. Null serves it only on web.app."
  type        = string
  default     = null

  validation {
    condition     = var.custom_domain == null || (can(regex("^([a-z0-9-]+\\.)+[a-z]{2,}$", var.custom_domain)) && !can(regex("^www\\.", var.custom_domain)))
    error_message = "Use the bare domain in lowercase, such as example.com."
  }
}
