package com.adamhensley.volleyball.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "management.opentelemetry.tracing.sampler=parent-based-always-on",
            "app.auth.admin-emails=" + TelemetryConfigTest.EMAIL
        })
@AutoConfigureMockMvc
class TelemetryConfigTest {

    static final String EMAIL = "stays-private@example.com";

    private static final String TRACE_ID = "0af7651916cd43dd8448eb211c80319c";
    private static final String BROWSER_SPAN_ID = "b7ad6b7169203331";
    private static final List<SpanData> SPANS = new CopyOnWriteArrayList<>();

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void clearSpans() {
        SPANS.clear();
    }

    @Test
    void continuesTheTraceStartedInTheBrowser() throws Exception {
        mockMvc.perform(get("/api/v1/status").header("traceparent", "00-" + TRACE_ID + "-" + BROWSER_SPAN_ID + "-01"))
                .andExpect(status().isOk());

        assertThat(SPANS).singleElement().satisfies(span -> {
            assertThat(span.getTraceId()).isEqualTo(TRACE_ID);
            assertThat(span.getParentSpanId()).isEqualTo(BROWSER_SPAN_ID);
        });
    }

    @Test
    void tracesQueriesWithoutTheirValues() throws Exception {
        String organizer = "organizer-who-stays-private";
        // An admin, whose access is known without a query of its own.
        mockMvc.perform(get("/api/v1/players")
                        .with(jwt().jwt(token -> token.subject(organizer).claim("email", EMAIL))))
                .andExpect(status().isOk());

        SpanData request = SPANS.stream()
                .filter(span -> span.getKind() == SpanKind.SERVER)
                .findFirst()
                .orElseThrow();
        assertThat(SPANS)
                .filteredOn(span -> span.getKind() == SpanKind.CLIENT)
                .singleElement()
                .satisfies(query -> {
                    assertThat(query.getParentSpanId()).isEqualTo(request.getSpanId());
                    assertThat(query.getAttributes().toString()).contains("FROM players");
                });
        assertThat(SPANS)
                .noneMatch(span ->
                        span.toString().contains(organizer) || span.toString().contains(EMAIL));
    }

    @Test
    void doesNotTraceHealthChecks() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());

        assertThat(SPANS).isEmpty();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RecordSpans {

        @Bean
        SimpleSpanProcessor recordingSpanProcessor() {
            return (SimpleSpanProcessor) SimpleSpanProcessor.create(new SpanExporter() {
                @Override
                public CompletableResultCode export(Collection<SpanData> spans) {
                    SPANS.addAll(spans);
                    return CompletableResultCode.ofSuccess();
                }

                @Override
                public CompletableResultCode flush() {
                    return CompletableResultCode.ofSuccess();
                }

                @Override
                public CompletableResultCode shutdown() {
                    return CompletableResultCode.ofSuccess();
                }
            });
        }
    }
}
