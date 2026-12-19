variable "project_id" {
  description = "Google Cloud project ID. Set with TF_VAR_project_id or -var."
  type        = string
}

variable "region" {
  description = "Region for the environment."
  type        = string
  default     = "us-central1"
}
