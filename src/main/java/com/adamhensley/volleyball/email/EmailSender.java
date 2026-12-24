package com.adamhensley.volleyball.email;

import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Sends email through Resend. Without an API key, as when running locally, it sends nothing. */
@Component
public class EmailSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

    private final RestClient resend;
    private final String from;
    private final boolean enabled;

    EmailSender(
            @Value("${app.email.api-url}") String apiUrl,
            @Value("${app.email.api-key}") String apiKey,
            @Value("${app.email.from}") String from) {
        // Short, because whoever caused the email is waiting for their response.
        SimpleClientHttpRequestFactory http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(Duration.ofSeconds(3));
        http.setReadTimeout(Duration.ofSeconds(5));
        this.resend = RestClient.builder()
                .requestFactory(http)
                .baseUrl(apiUrl)
                .defaultHeaders(headers -> headers.setBearerAuth(apiKey))
                // Resend refuses requests without one.
                .defaultHeader(HttpHeaders.USER_AGENT, "volleyball-api")
                .build();
        this.from = from;
        this.enabled = !apiKey.isBlank();
    }

    /**
     * Sends a plain text email. It's sent before this returns, because Cloud Run takes the CPU away after the
     * response. A failure is logged, without the addresses, and not thrown.
     */
    public void send(Collection<String> to, String subject, String text) {
        if (!enabled || to.isEmpty()) {
            return;
        }
        try {
            resend.post()
                    .uri("/emails")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("from", from, "to", to, "subject", subject, "text", text))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            log.error(
                    "Resend refused an email with status {}", e.getStatusCode().value());
        } catch (RestClientException e) {
            log.error("Could not reach Resend to send an email");
        }
    }
}
