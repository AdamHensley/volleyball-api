terraform {
  required_version = ">= 1.11" # ephemeral resources and write-only arguments

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 8.12"
    }
    neon = {
      source = "neondatabase/neon"
      # The official provider is in beta, and Terraform installs a beta only
      # when it is pinned exactly.
      version = "0.19.0-beta.4"
    }
  }
}
