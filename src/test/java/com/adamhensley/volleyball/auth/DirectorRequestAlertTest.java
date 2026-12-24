package com.adamhensley.volleyball.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Sends real requests to a local server that stands in for Resend. */
@SpringBootTest(
        properties = {
            "app.auth.admin-emails=root@example.com",
            "app.email.api-key=re_test",
            "app.web-url=https://client.example"
        })
@AutoConfigureMockMvc
@Transactional
class DirectorRequestAlertTest {

    private record Sent(String path, String authorization, String userAgent, String body) {}

    private static final List<Sent> SENT = new CopyOnWriteArrayList<>();
    private static volatile int answer;
    private static final HttpServer RESEND = startResend();

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void useLocalResend(DynamicPropertyRegistry registry) {
        registry.add(
                "app.email.api-url",
                () -> "http://localhost:" + RESEND.getAddress().getPort());
    }

    @BeforeEach
    void reset() {
        SENT.clear();
        answer = 200;
    }

    @AfterAll
    static void stopResend() {
        RESEND.stop(0);
    }

    @Test
    void emailsTheAdminOncePerRequest() throws Exception {
        ask("cam").andExpect(status().isOk());
        ask("cam").andExpect(status().isOk());

        assertThat(SENT).singleElement().satisfies(sent -> {
            assertThat(sent.path()).isEqualTo("/emails");
            assertThat(sent.authorization()).isEqualTo("Bearer re_test");
            assertThat(sent.userAgent()).isNotBlank();
            assertThat(JsonPath.<List<String>>read(sent.body(), "$.to")).containsExactly("root@example.com");
            assertThat(JsonPath.<String>read(sent.body(), "$.from")).contains("@resend.dev");
            assertThat(JsonPath.<String>read(sent.body(), "$.text")).contains("https://client.example/directors");
            // Who asked stays out of the email service.
            assertThat(sent.body()).doesNotContain("cam");
        });
    }

    @Test
    void sendsNothingWhenAnAdminAsks() throws Exception {
        ask("root").andExpect(status().isOk());

        assertThat(SENT).isEmpty();
    }

    @Test
    void keepsTheRequestWhenTheEmailFails() throws Exception {
        answer = 500;

        ask("cam")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.directorRequest").value("WAITING"));

        assertThat(SENT).hasSize(1);
    }

    private ResultActions ask(String account) throws Exception {
        return mockMvc.perform(put("/api/v1/me/director-request")
                .with(jwt().jwt(token -> token.subject(account)
                        .claim("name", "Name of " + account)
                        .claim("email", account + "@example.com"))));
    }

    private static HttpServer startResend() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                SENT.add(new Sent(
                        exchange.getRequestURI().getPath(),
                        exchange.getRequestHeaders().getFirst("Authorization"),
                        exchange.getRequestHeaders().getFirst("User-Agent"),
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
                exchange.sendResponseHeaders(answer, -1);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
