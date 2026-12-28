package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/me", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Sign-in")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
public class MeController {

    private final AccessRules access;
    private final DirectorRepository directors;
    private final DirectorRequestAlert alert;
    private final CompanyRepository companies;

    MeController(
            AccessRules access, DirectorRepository directors, DirectorRequestAlert alert, CompanyRepository companies) {
        this.access = access;
        this.directors = directors;
        this.alert = alert;
        this.companies = companies;
    }

    @GetMapping
    @Operation(operationId = "getMe", summary = "The signed-in person, and what they may do")
    @ApiResponse(responseCode = "200", description = "Signed in", useReturnTypeSchema = true)
    public Account getMe(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        String email = token.getClaimAsString("email");
        return new Account(
                token.getSubject(),
                nameIn(token),
                email,
                access.isDirector(token),
                access.isAdmin(token),
                directors.findRequest(token.getSubject()).orElse(null),
                companies.findName(token.getSubject()).orElse(null));
    }

    @PutMapping("/director-request")
    @Operation(
            operationId = "requestDirector",
            summary = "Ask to be a director",
            description = "An admin sees your name and email address, and decides. Asking again changes nothing.")
    @ApiResponse(responseCode = "200", description = "Asked, now or before", useReturnTypeSchema = true)
    public Account requestDirector(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        if (!access.isDirector(token)
                && directors.request(token.getSubject(), nameIn(token), token.getClaimAsString("email"))) {
            alert.send();
        }
        return getMe(token);
    }

    @PutMapping(path = "/company", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "nameCompany",
            summary = "Name your company",
            description = "Anyone with the code of one of your events can see it. An empty name removes it.")
    @ApiResponse(responseCode = "200", description = "Named", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Missing or too long", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not a director", content = @Content)
    public Account nameCompany(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @Valid @RequestBody CompanyRequest company) {
        companies.save(token.getSubject(), company.name());
        return getMe(token);
    }

    /** Accounts that sign in with an emailed link have no name. */
    private static String nameIn(Jwt token) {
        String name = token.getClaimAsString("name");
        return name != null ? name : token.getClaimAsString("email");
    }
}
