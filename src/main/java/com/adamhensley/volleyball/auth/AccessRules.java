package com.adamhensley.volleyball.auth;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Decides who is a director and who is an admin. Both are looked up on every request instead of being kept in
 * the sign-in token, so a change takes effect at once and staging and production can differ.
 */
@Component
class AccessRules {

    private final DirectorRepository directors;
    private final Set<String> adminEmails;

    AccessRules(DirectorRepository directors, @Value("${app.auth.admin-emails}") Set<String> adminEmails) {
        this.directors = directors;
        this.adminEmails = adminEmails.stream()
                .map(String::strip)
                .filter(email -> !email.isEmpty())
                .map(email -> email.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Matching by email is safe because a token is refused unless its email is verified. */
    boolean isAdmin(Jwt token) {
        String email = token.getClaimAsString("email");
        return email != null && adminEmails.contains(email.toLowerCase(Locale.ROOT));
    }

    Set<String> adminEmails() {
        return adminEmails;
    }

    boolean isDirector(Jwt token) {
        return isAdmin(token) || directors.hasAccess(token.getSubject());
    }

    <T> AuthorizationManager<T> directorsOnly() {
        return (authentication, request) -> new AuthorizationDecision(
                authentication.get() instanceof JwtAuthenticationToken signedIn && isDirector(signedIn.getToken()));
    }

    <T> AuthorizationManager<T> adminsOnly() {
        return (authentication, request) -> new AuthorizationDecision(
                authentication.get() instanceof JwtAuthenticationToken signedIn && isAdmin(signedIn.getToken()));
    }
}
