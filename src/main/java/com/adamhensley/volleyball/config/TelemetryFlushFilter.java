package com.adamhensley.volleyball.config;

import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.logs.SdkLoggerProvider;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Sends waiting telemetry during Cloud Run's liveness probe.
 *
 * <p>Between requests Cloud Run takes the CPU away, so a send that starts in the background freezes
 * and times out. The CPU is always on during a probe, and no user is waiting for one to finish.
 */
@Component
public class TelemetryFlushFilter extends OncePerRequestFilter {

    /** Below the probe's one-second timeout. A send that needs longer resumes at the next probe. */
    private static final long MAX_WAIT_MS = 700;

    private static final Logger log = LoggerFactory.getLogger(TelemetryFlushFilter.class);

    private final boolean enabled;
    private final SdkTracerProvider traces;
    private final SdkLoggerProvider logs;
    private final HeldMetricsSender metrics;

    public TelemetryFlushFilter(
            @Value("${app.telemetry.flush-on-liveness}") boolean enabled,
            SdkTracerProvider traces,
            SdkLoggerProvider logs,
            HeldMetricsSender metrics) {
        this.enabled = enabled;
        this.traces = traces;
        this.logs = logs;
        this.metrics = metrics;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || !request.getRequestURI().equals("/actuator/health/liveness");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CompletableResultCode.ofAll(List.of(traces.forceFlush(), logs.forceFlush(), flushMetrics()))
                .join(MAX_WAIT_MS, TimeUnit.MILLISECONDS);
        chain.doFilter(request, response);
    }

    private CompletableResultCode flushMetrics() {
        CompletableResultCode result = new CompletableResultCode();
        Thread.ofVirtual().name("metrics-flush").start(() -> {
            try {
                metrics.flush();
                result.succeed();
            } catch (Exception e) {
                log.warn("Failed to send metrics", e);
                result.fail();
            }
        });
        return result;
    }
}
