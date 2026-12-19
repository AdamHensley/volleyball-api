# ---- Build: compile a GraalVM native executable ----
FROM ghcr.io/graalvm/native-image-community:25 AS build
WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/

# Tests run in the regular CI build; this stage only produces the binary.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -Pnative -DskipTests native:compile

# ---- Runtime: distroless, no shell or package manager, non-root ----
FROM gcr.io/distroless/base-debian12:nonroot

COPY --from=build /workspace/target/volleyball-api /app/volleyball-api

# Cloud Run sends traffic to $PORT (8080 by default); the app reads it.
EXPOSE 8080
USER nonroot
ENTRYPOINT ["/app/volleyball-api"]
