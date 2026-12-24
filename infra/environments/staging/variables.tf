variable "project_id" {
  description = "Google Cloud project ID. Set with TF_VAR_project_id or -var."
  type        = string
}

variable "region" {
  description = "Region for the environment."
  type        = string
  default     = "us-central1"
}

variable "neon_org_id" {
  description = "Neon organization ID (org-...). Set with TF_VAR_neon_org_id or -var."
  type        = string
}

variable "admin_emails" {
  description = "Email addresses of the people who approve directors, separated by commas. Set with TF_VAR_admin_emails."
  type        = string

  validation {
    condition     = can(regex("^[^@,]+@[^@,]+(,[^@,]+@[^@,]+)*$", var.admin_emails))
    error_message = "Use one or more email addresses, separated by commas."
  }
}

variable "resend_api_key" {
  description = "Resend API key (re_...), for sending email. Set with TF_VAR_resend_api_key."
  type        = string
  sensitive   = true
  ephemeral   = true

  validation {
    condition     = startswith(var.resend_api_key, "re_")
    error_message = "Use the whole key, which starts with re_."
  }
}

variable "resend_api_key_version" {
  description = "Bump to write resend_api_key to Secret Manager again, for example after replacing the key."
  type        = number
  default     = 1
}

variable "otlp_endpoint" {
  description = "Grafana Cloud OTLP endpoint, for example https://otlp-gateway-prod-us-central-0.grafana.net/otlp. Set with TF_VAR_otlp_endpoint."
  type        = string

  validation {
    condition     = can(regex("^https://.+/otlp$", var.otlp_endpoint))
    error_message = "Use the base endpoint, which starts with https:// and ends in /otlp."
  }
}

variable "otlp_headers" {
  description = "OTEL_EXPORTER_OTLP_HEADERS value from Grafana Cloud: Authorization=Basic%20<token>. Set with TF_VAR_otlp_headers."
  type        = string
  sensitive   = true
  ephemeral   = true

  validation {
    condition     = startswith(var.otlp_headers, "Authorization=Basic%20")
    error_message = "Use the whole value, starting with Authorization=Basic%20."
  }

  # Grafana answers a malformed value with a 401, so catch one here instead.
  validation {
    condition = can(regex("^[0-9]+:.+", base64decode(replace(
      trimprefix(trimspace(var.otlp_headers), "Authorization=Basic%20"), "%3D", "="
    ))))
    error_message = "Use the whole value from Grafana's OpenTelemetry page: Authorization=Basic%20, then the encoded instance ID and token. The token alone (glc_...) doesn't work."
  }
}

variable "otlp_headers_version" {
  description = "Bump to write otlp_headers to Secret Manager again, for example after replacing the Grafana token."
  type        = number
  default     = 1
}
