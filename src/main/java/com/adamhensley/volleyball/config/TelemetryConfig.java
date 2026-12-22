package com.adamhensley.volleyball.config;

import io.micrometer.observation.ObservationPredicate;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.security.config.observation.SecurityObservationSettings;

/** What Spring Boot's OpenTelemetry support leaves to the application. */
@Configuration(proxyBeanMethods = false)
public class TelemetryConfig {

    /** Health probes run every few seconds and would drown out real requests. */
    @Bean
    ObservationPredicate ignoreActuatorRequests() {
        return (name, context) -> !(context instanceof ServerRequestObservationContext request
                && request.getCarrier().getRequestURI().startsWith("/actuator"));
    }

    /** Spring Security would add four spans to every request, and trace health probes too. */
    @Bean
    SecurityObservationSettings noSecuritySpans() {
        return SecurityObservationSettings.noObservations();
    }

    /**
     * Connects the Logback appender to OpenTelemetry. The check is here, not in a bean condition,
     * because a native image evaluates conditions at build time.
     */
    @Bean
    SmartInitializingSingleton openTelemetryLogs(
            OpenTelemetry openTelemetry, @Value("${management.logging.export.otlp.enabled}") boolean enabled) {
        return () -> {
            if (enabled) {
                OpenTelemetryAppender.install(openTelemetry);
            }
        };
    }
}
