variable "project_id" {
  description = "Google Cloud project ID."
  type        = string
}

variable "region" {
  description = "Region for the Cloud Run service."
  type        = string
}

variable "environment" {
  description = "Environment name, used in resource names (for example staging or production)."
  type        = string

  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{1,20}$", var.environment))
    error_message = "Use lowercase letters, digits and dashes."
  }
}

variable "initial_image" {
  description = "Image used only when the service is first created. CI deploys real images after that, and Terraform ignores image changes."
  type        = string
  default     = "us-docker.pkg.dev/cloudrun/container/hello"
}

variable "min_instances" {
  description = "Minimum instances. 0 scales to zero (free when idle, with a cold start of about a second for the native image)."
  type        = number
  default     = 0
}

variable "max_instances" {
  description = "Maximum instances, which also caps cost."
  type        = number
  default     = 2
}

variable "cpu" {
  description = "CPU limit per instance."
  type        = string
  default     = "1"
}

variable "memory" {
  description = "Memory limit per instance. The native image needs far less than a JVM."
  type        = string
  default     = "256Mi"
}

variable "concurrency" {
  description = "Maximum concurrent requests per instance."
  type        = number
  default     = 80
}

variable "public" {
  description = "Allow unauthenticated requests. The API is called directly from the browser client."
  type        = bool
  default     = true
}

variable "cors_allowed_origins" {
  description = "Origins allowed to call the API from a browser, for example https://example.web.app."
  type        = list(string)
  default     = []
}

variable "admin_emails" {
  description = "Email addresses of the people who approve directors, separated by commas."
  type        = string

  validation {
    condition     = can(regex("^[^@,]+@[^@,]+(,[^@,]+@[^@,]+)*$", var.admin_emails))
    error_message = "Use one or more email addresses, separated by commas."
  }
}

variable "web_url" {
  description = "Public URL of the web client, for links in emails."
  type        = string
}

variable "resend_api_key" {
  description = "Resend API key (re_...), for sending email."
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

variable "deletion_protection" {
  description = "Block terraform destroy on the service."
  type        = bool
  default     = false
}

variable "neon_org_id" {
  description = "Neon organization ID (org-...) that owns the database project. Find it in the Neon console under Organization settings."
  type        = string
}

variable "neon_region" {
  description = "Neon region. aws-us-east-2 (Ohio) is the closest Neon region to us-central1."
  type        = string
  default     = "aws-us-east-2"
}

variable "postgres_version" {
  description = "Postgres major version."
  type        = number
  default     = 17
}

variable "db_min_cu" {
  description = "Minimum Neon compute units while the database is awake. 0.25 CU is 1 GB of RAM."
  type        = number
  default     = 0.25
}

variable "db_max_cu" {
  description = "Maximum Neon compute units for autoscaling. The Free plan allows up to 2."
  type        = number
  default     = 0.5
}

variable "db_history_retention_seconds" {
  description = "Point-in-time restore window. The Free plan allows up to 6 hours (21600)."
  type        = number
  default     = 21600
}

variable "db_password_version" {
  description = "Bump to copy the database password into Secret Manager again, for example after resetting it in Neon."
  type        = number
  default     = 1
}

variable "otlp_endpoint" {
  description = "Grafana Cloud OTLP endpoint, for example https://otlp-gateway-prod-us-central-0.grafana.net/otlp.False"
  type        = string

  validation {
    condition     = can(regex("^https://.+/otlp$", var.otlp_endpoint))
    error_message = "Use the base endpoint, which starts with https:// and ends in /otlp."
  }
}

variable "otlp_headers" {
  description = "OTEL_EXPORTER_OTLP_HEADERS value from Grafana Cloud: Authorization=Basic%20<token>.False"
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
