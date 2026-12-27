terraform {
  required_version = ">= 1.11"

  required_providers {
    google = {
      source  = "hashicorp/google"
      version = "~> 8.12"
    }
    # Firebase Hosting resources exist only in the beta provider.
    google-beta = {
      source  = "hashicorp/google-beta"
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

# Firebase APIs need a quota project when they're called with a person's credentials.
provider "google-beta" {
  project               = var.project_id
  region                = var.region
  billing_project       = var.project_id
  user_project_override = true
}

# Reads the API key from the NEON_API_KEY environment variable.
provider "neon" {}

module "web" {
  source = "../../modules/web-site"

  project_id = var.project_id
  site_id    = "hensley-volleyball" # also set in volleyball-web's deploy workflow

  custom_domain = "sandbaggersport.com" # also set in volleyball-web's deploy workflow
}

module "api" {
  source = "../../modules/api-service"

  project_id          = var.project_id
  region              = var.region
  environment         = "production"
  min_instances       = 0
  max_instances       = 5
  deletion_protection = true

  # Only this environment's own client may call the API from a browser.
  cors_allowed_origins = module.web.origins

  # Private, so it has no default here.
  admin_emails = var.admin_emails

  web_url                = module.web.url
  resend_api_key         = var.resend_api_key
  resend_api_key_version = var.resend_api_key_version

  neon_org_id = var.neon_org_id
  db_max_cu   = 1

  otlp_endpoint        = var.otlp_endpoint
  otlp_headers         = var.otlp_headers
  otlp_headers_version = var.otlp_headers_version
}
