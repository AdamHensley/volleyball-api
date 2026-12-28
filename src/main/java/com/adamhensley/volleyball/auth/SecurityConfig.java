package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Anyone can read, except for an organizer's own data, such as their player list, events and teams. A join code
 * opens one event, its players' names and its published bracket without a sign-in. Changing anything takes a
 * sign-in, sent as a bearer token. Keeping players and running events also takes an admin's approval.
 *
 * <p>Firebase Authentication handles the sign-in itself (Google, Apple or an emailed link) and issues the
 * same kind of token for all of them, so nothing here depends on which one was used.
 *
 * <p>There are no cookies, so requests from other sites carry no credentials and CSRF protection
 * isn't needed.
 */
@Configuration(proxyBeanMethods = false)
@SecurityScheme(
        name = SecurityConfig.SIGN_IN,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "Firebase ID token")
public class SecurityConfig {

    /** Name of the security scheme in the OpenAPI spec. */
    public static final String SIGN_IN = "firebase";

    static final String ADMIN_PATH = "/api/v1/admin";

    /** What only directors can use. Add new endpoints for running events here. */
    private static final String[] DIRECTOR_PATHS = {
        "/api/v1/players/**", "/api/v1/profiles/**", "/api/v1/competitions/**", "/api/v1/me/company"
    };

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AccessRules access) throws Exception {
        return http.cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests.requestMatchers(DIRECTOR_PATHS)
                        .access(access.directorsOnly())
                        .requestMatchers(ADMIN_PATH + "/**")
                        .access(access.adminsOnly())
                        .requestMatchers("/api/v1/me/**")
                        .authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/api/**")
                        .permitAll()
                        .requestMatchers("/api/**")
                        .authenticated()
                        // Health checks and API docs.
                        .anyRequest()
                        .permitAll())
                .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${app.auth.jwk-set-uri}") String jwkSetUri,
            @Value("${app.auth.firebase-project-id}") String projectId) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(firebaseTokenValidator(projectId));
        return decoder;
    }

    private static OAuth2TokenValidator<Jwt> firebaseTokenValidator(String projectId) {
        // Every Firebase project shares the same signing keys, so these two checks are what keep out
        // tokens from other projects.
        return new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtIssuerValidator("https://securetoken.google.com/" + projectId),
                new JwtClaimValidator<List<String>>(
                        JwtClaimNames.AUD,
                        audience -> !projectId.isBlank() && audience != null && audience.contains(projectId)),
                // Emailed links need Firebase's password sign-up switched on, and that lets anyone register
                // an address they don't own. Those accounts stay unverified.
                new JwtClaimValidator<Boolean>("email_verified", Boolean.TRUE::equals));
    }
}
