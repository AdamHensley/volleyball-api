terraform {
  required_version = ">= 1.9"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 8.12"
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

module "api" {
  source = "../../modules/api-service"

  project_id          = var.project_id
  region              = var.region
  environment         = "production"
  min_instances       = 0
  max_instances       = 5
  deletion_protection = true
}
