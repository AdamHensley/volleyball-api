package com.adamhensley.volleyball.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.registry.otlp.OtlpMetricsSender;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "management.opentelemetry.tracing.sampler=always-on",
            "management.logging.export.otlp.enabled=true",
            "spring.test.tracing.export=true"
        })
@AutoConfigureMockMvc
@ActiveProfiles("staging")
class TelemetryFlushTest {

    private static final Set<String> RECEIVED = ConcurrentHashMap.newKeySet();
    private static HttpServer collector;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private HeldMetricsSender metrics;

    @DynamicPropertySource
    static void startCollector(DynamicPropertyRegistry properties) throws IOException {
        collector = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        collector.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            RECEIVED.add(exchange.getRequestURI().getPath());
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        collector.start();
        String url = "http://localhost:" + collector.getAddress().getPort();
        properties.add("management.opentelemetry.tracing.export.otlp.endpoint", () -> url + "/v1/traces");
        properties.add("management.opentelemetry.logging.export.otlp.endpoint", () -> url + "/v1/logs");
        properties.add("test.metrics-url", () -> url + "/v1/metrics");
    }

    @AfterAll
    static void stopCollector() {
        collector.stop(0);
    }

    @Test
    void sendsEverythingDuringTheLivenessProbeAndNotBefore(@Autowired Environment environment) throws Exception {
        mockMvc.perform(get("/api/v1/status")).andExpect(status().isOk());
        metrics.send(OtlpMetricsSender.Request.builder(new byte[] {1})
                .address(environment.getProperty("test.metrics-url"))
                .build());
        assertThat(RECEIVED).isEmpty();

        mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());

        assertThat(RECEIVED).containsExactlyInAnyOrder("/v1/traces", "/v1/logs", "/v1/metrics");
    }
}
