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

variable "deletion_protection" {
  description = "Block terraform destroy on the service."
  type        = bool
  default     = false
}
