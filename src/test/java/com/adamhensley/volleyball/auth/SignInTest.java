package com.adamhensley.volleyball.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Runs real signed tokens through the real decoder. A local server stands in for Firebase's public keys.
 */
@SpringBootTest(
        properties = {
            "app.auth.firebase-project-id=" + SignInTest.PROJECT_ID,
            "app.cors.allowed-origins=" + SignInTest.WEB_CLIENT
        })
@AutoConfigureMockMvc
class SignInTest {

    static final String PROJECT_ID = "volleyball-test";
    static final String WEB_CLIENT = "https://client.example";

    private static final RSAKey FIREBASE_KEY = newKey();
    private static final HttpServer KEY_SERVER = serveKeys();

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void useLocalKeys(DynamicPropertyRegistry registry) {
        registry.add(
                "app.auth.jwk-set-uri",
                () -> "http://localhost:" + KEY_SERVER.getAddress().getPort() + "/certs");
    }

    @AfterAll
    static void stopKeyServer() {
        KEY_SERVER.stop(0);
    }

    @Test
    void returnsTheSignedInPerson() throws Exception {
        getMe(sign(validClaims(), FIREBASE_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("1234567890"))
                .andExpect(jsonPath("$.name").value("Sam Rivera"))
                .andExpect(jsonPath("$.email").value("sam@example.com"));
    }

    @Test
    void usesTheEmailWhenThereIsNoName() throws Exception {
        getMe(sign(validClaims().claim("name", null), FIREBASE_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("sam@example.com"));
    }

    @Test
    void refusesAnUnverifiedEmail() throws Exception {
        getMe(sign(validClaims().claim("email_verified", false), FIREBASE_KEY)).andExpect(status().isUnauthorized());
    }

    @Test
    void refusesATokenForAnotherProject() throws Exception {
        getMe(sign(validClaims().audience("other-project"), FIREBASE_KEY)).andExpect(status().isUnauthorized());
    }

    @Test
    void refusesATokenFromAnotherIssuer() throws Exception {
        getMe(sign(validClaims().issuer("https://securetoken.google.com/other-project"), FIREBASE_KEY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refusesAnExpiredToken() throws Exception {
        Date anHourAgo = Date.from(Instant.now().minus(Duration.ofHours(1)));
        getMe(sign(validClaims().expirationTime(anHourAgo), FIREBASE_KEY)).andExpect(status().isUnauthorized());
    }

    @Test
    void refusesATokenSignedWithAnotherKey() throws Exception {
        getMe(sign(validClaims(), newKey())).andExpect(status().isUnauthorized());
    }

    @Test
    void refusesChangesWithoutSignIn() throws Exception {
        mockMvc.perform(post("/api/v1/anything")).andExpect(status().isUnauthorized());
    }

    @Test
    void letsASignedInPersonThroughToTheEndpoint() throws Exception {
        mockMvc.perform(post("/api/v1/anything")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sign(validClaims(), FIREBASE_KEY)))
                .andExpect(status().isNotFound());
    }

    /** Without the CORS header, the browser hides the 401 or 403 and the client sees a network error. */
    @Test
    void letsTheWebClientReadARefusal() throws Exception {
        mockMvc.perform(get("/api/v1/me").header(HttpHeaders.ORIGIN, WEB_CLIENT))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, WEB_CLIENT));

        mockMvc.perform(get("/api/v1/players")
                        .header(HttpHeaders.ORIGIN, WEB_CLIENT)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + sign(validClaims(), FIREBASE_KEY)))
                .andExpect(status().isForbidden())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, WEB_CLIENT));
    }

    private ResultActions getMe(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private static JWTClaimsSet.Builder validClaims() {
        return new JWTClaimsSet.Builder()
                .issuer("https://securetoken.google.com/" + PROJECT_ID)
                .audience(PROJECT_ID)
                .subject("1234567890")
                .claim("name", "Sam Rivera")
                .claim("email", "sam@example.com")
                .claim("email_verified", true)
                .issueTime(new Date())
                .expirationTime(Date.from(Instant.now().plus(Duration.ofHours(1))));
    }

    private static String sign(JWTClaimsSet.Builder claims, RSAKey key) throws JOSEException {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256)
                        .keyID(FIREBASE_KEY.getKeyID())
                        .build(),
                claims.build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("firebase-key").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer serveKeys() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            byte[] keys = new JWKSet(FIREBASE_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server.createContext("/certs", exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, keys.length);
                exchange.getResponseBody().write(keys);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
