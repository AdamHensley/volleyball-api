terraform {
  required_version = ">= 1.11"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 8.12"
    }
    neon = {
      source  = "neondatabase/neon"
      version = "0.19.0-beta.4"
    }
  }

  # The bucket is passed at init time, because it's named after the project:
  #   terraform init -backend-config="bucket=<project-id>-tfstate"
  backend "gcs" {
    prefix = "volleyball-api/production"
  }
}

provider "google" {
  project = var.project_id
  region  = var.region
}

# Reads the API key from the NEON_API_KEY environment variable.
provider "neon" {}

module "api" {
  source = "../../modules/api-service"

  project_id          = var.project_id
  region              = var.region
  environment         = "production"
  min_instances       = 0
  max_instances       = 5
  deletion_protection = true

  neon_org_id = var.neon_org_id
  db_max_cu   = 1
}
