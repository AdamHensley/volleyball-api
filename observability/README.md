# Observability

Staging and production send OpenTelemetry data to one [Grafana Cloud](https://grafana.com/products/cloud/)
free-tier stack. `environment` tells them apart.

| Signal | What | Where in Grafana |
|---|---|---|
| Traces | Every API request, continuing the trace the browser started. Health checks are left out. | Tempo |
| Metrics | HTTP, memory, threads and other Micrometer metrics, updated every minute | Prometheus |
| Logs | Application logs, linked to their trace. They also still go to Cloud Logging. | Loki |
| Browser | Page loads, errors, web vitals and API calls from volleyball-web | Frontend Observability |

```
browser (Faro) --traceparent header--> API (Spring Boot) --> database
```

The database step appears once the API makes queries, which starts with the players feature. It
needs a JDBC observation library, such as `datasource-micrometer-spring-boot`, added with the driver.

## Setup

1. Create a free [Grafana Cloud](https://grafana.com/auth/sign-up/create-user) account and stack.
2. In the [Cloud Portal](https://grafana.com/profile/org), open the stack's **OpenTelemetry** tile, choose
   **Configure**, and generate a token. Copy the `OTEL_EXPORTER_OTLP_ENDPOINT` and
   `OTEL_EXPORTER_OTLP_HEADERS` values it shows.
3. From the repository root, apply both environments. Terraform also needs the variables from
   [infra/README.md](../infra/README.md#first-time-setup).

   ```bash
   export TF_VAR_otlp_endpoint='<OTEL_EXPORTER_OTLP_ENDPOINT value>'
   export TF_VAR_otlp_headers='<OTEL_EXPORTER_OTLP_HEADERS value, starting with Authorization=Basic%20>'
   for env in staging production; do
     (cd infra/environments/$env && terraform init -backend-config="bucket=${TF_VAR_project_id}-tfstate" && terraform apply)
   done
   ```

   The header value goes to Secret Manager and never into Terraform state. To replace the token
   later, export the new value and add `-var=otlp_headers_version=2`
   (any new number). That also restarts the API with it. A `401` in the API's logs means Grafana didn't accept
   the value.
4. In Grafana, open **Frontend Observability** and create an app named `volleyball-web`. Allow the origins
   `https://hensley-volleyball-staging.web.app` and `https://hensley-volleyball.web.app`. Put the collector
   URL it gives you in volleyball-web's `.env.staging` and `.env.production` as `VITE_FARO_URL`. Browser
   logs are labelled with the name you give the app here.
5. In Grafana, go to **Dashboards**, then **New**, then **Import**, and upload [`dashboard.json`](dashboard.json).

## How it works

- **Off by default.** Without the `OTEL_*` variables that Terraform sets, the API sends nothing. To try it
  locally, set the same variables and run the app.
- **Latency and error rate come from traces, not metrics.** Instances scale to zero, and one that serves
  a few requests and stops may report its counters only once. Prometheus needs two points to see an
  increase, so those requests would be missing. Every request is traced, so traces count them all.
- **Data is sent during health checks.** Cloud Run gives the API CPU only during requests, health checks
  and shutdown, so sends that start in the background freeze and time out. `TelemetryFlushFilter` sends
  everything during the liveness probe instead, so data arrives up to 30 seconds late and no user waits for it.
- **Native image.** GraalVM fixes which beans exist at build time, so `pom.xml` switches the exporters on
  for the build, and the environment variables decide at runtime whether they send anything.
