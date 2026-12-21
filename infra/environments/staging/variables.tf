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
}

variable "otlp_headers_version" {
  description = "Bump to write otlp_headers to Secret Manager again, for example after replacing the Grafana token."
  type        = number
  default     = 1
}
