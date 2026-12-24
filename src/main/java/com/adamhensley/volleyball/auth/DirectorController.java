package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Where an admin decides who can run events. */
@RestController
@RequestMapping(path = SecurityConfig.ADMIN_PATH + "/directors", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Directors")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Not an admin", content = @Content)
public class DirectorController {

    private final DirectorRepository directors;

    DirectorController(DirectorRepository directors) {
        this.directors = directors;
    }

    @GetMapping
    @Operation(
            operationId = "listDirectors",
            summary = "Waiting requests, then directors, then declined requests",
            description = "Admins are directors without being listed, unless they also asked or had events before.")
    @ApiResponse(responseCode = "200", description = "Everyone", useReturnTypeSchema = true)
    public List<DirectorAccount> listDirectors() {
        return directors.findAll();
    }

    @PostMapping("/{accountId}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "approveDirector", summary = "Approve a request, even one that was declined")
    @ApiResponse(responseCode = "204", description = "Now a director")
    @ApiResponse(responseCode = "404", description = "This person hasn't asked", content = @Content)
    public void approveDirector(@PathVariable String accountId) {
        orNotFound(directors.approve(accountId));
    }

    @PostMapping("/{accountId}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "declineDirector", summary = "Decline a waiting request")
    @ApiResponse(responseCode = "204", description = "Declined")
    @ApiResponse(responseCode = "404", description = "No request from this person is waiting", content = @Content)
    public void declineDirector(@PathVariable String accountId) {
        orNotFound(directors.decline(accountId));
    }

    @DeleteMapping("/{accountId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "removeDirector",
            summary = "Remove a director",
            description = "Takes effect at once. Their events and players are kept, their events still open with "
                    + "their codes, and they can ask again.")
    @ApiResponse(responseCode = "204", description = "No longer a director")
    @ApiResponse(responseCode = "404", description = "Not a director", content = @Content)
    public void removeDirector(@PathVariable String accountId) {
        orNotFound(directors.remove(accountId));
    }

    private static void orNotFound(boolean found) {
        if (!found) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
