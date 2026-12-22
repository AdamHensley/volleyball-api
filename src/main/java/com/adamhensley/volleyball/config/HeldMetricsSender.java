package com.adamhensley.volleyball.config;

import io.micrometer.core.ipc.http.HttpSender;
import io.micrometer.registry.otlp.OtlpHttpMetricsSender;
import io.micrometer.registry.otlp.OtlpMetricsSender;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Sends metrics, or on Cloud Run holds them until {@link TelemetryFlushFilter} asks for them.
 *
 * <p>Only the newest metrics are held. Counters are cumulative, so they include everything the
 * replaced ones had.
 */
@Component
public class HeldMetricsSender implements OtlpMetricsSender {

    private final OtlpMetricsSender http;
    private final AtomicReference<Request> held = new AtomicReference<>();
    private volatile boolean hold;

    public HeldMetricsSender(
            @Value("${app.telemetry.flush-on-liveness}") boolean hold,
            @Value("${management.otlp.metrics.export.connect-timeout}") Duration connectTimeout,
            @Value("${management.otlp.metrics.export.read-timeout}") Duration readTimeout) {
        this.hold = hold;
        HttpClient client =
                HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        this.http = new OtlpHttpMetricsSender(request -> post(client, readTimeout, request));
    }

    @Override
    public void send(Request request) throws Exception {
        if (hold) {
            held.set(request);
        } else {
            http.send(request);
        }
    }

    void flush() throws Exception {
        Request request = held.getAndSet(null);
        if (request != null) {
            http.send(request);
        }
    }

    /** The registry publishes once more while shutting down, when Cloud Run gives the instance CPU. */
    @EventListener(ContextClosedEvent.class)
    void stopHolding() {
        hold = false;
    }

    private static HttpSender.Response post(HttpClient client, Duration timeout, HttpSender.Request request)
            throws IOException {
        HttpRequest.Builder post = HttpRequest.newBuilder(
                        URI.create(request.getUrl().toString()))
                .timeout(timeout)
                .POST(BodyPublishers.ofByteArray(request.getEntity()));
        request.getRequestHeaders().forEach(post::header);
        try {
            HttpResponse<String> response = client.send(post.build(), BodyHandlers.ofString());
            return new HttpSender.Response(response.statusCode(), response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while sending metrics", e);
        }
    }
}
