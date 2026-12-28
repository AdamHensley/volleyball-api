package com.adamhensley.volleyball.players;

import com.adamhensley.volleyball.auth.SecurityConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The signed-in organizer's player list. A player on someone else's list is reported as not found. */
@RestController
@RequestMapping(path = "/api/v1/players", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Players")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Not a director", content = @Content)
public class PlayerController {

    private final PlayerRepository players;

    PlayerController(PlayerRepository players) {
        this.players = players;
    }

    @GetMapping
    @Operation(operationId = "listPlayers", summary = "Your players, by name")
    @ApiResponse(responseCode = "200", description = "Your players", useReturnTypeSchema = true)
    public List<Player> listPlayers(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return players.findAll(token.getSubject());
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createPlayer", summary = "Add a player")
    @ApiResponse(responseCode = "201", description = "Added", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid name, gender or skill level", content = @Content)
    public Player createPlayer(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @Valid @RequestBody PlayerRequest player) {
        return players.create(token.getSubject(), player);
    }

    @PostMapping(path = "/from-profile", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "addProfileToPlayers",
            summary = "Add a player from their own profile",
            description = "Their name and gender follow the profile. The skill level starts as theirs, and is then"
                    + " yours to change. Adding someone again changes nothing.")
    @ApiResponse(responseCode = "201", description = "On your list, now or before", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No such profile that you can find", content = @Content)
    public Player addProfileToPlayers(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @Valid @RequestBody ProfileChoice choice) {
        return players.addProfile(token.getSubject(), choice.profileId()).orElseThrow(PlayerController::notFound);
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updatePlayer",
            summary = "Change a player",
            description = "For a player who has a profile, only the skill level changes.")
    @ApiResponse(responseCode = "200", description = "Changed", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid name, gender or skill level", content = @Content)
    @ApiResponse(responseCode = "404", description = "Not on your list", content = @Content)
    public Player updatePlayer(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token,
            @PathVariable UUID id,
            @Valid @RequestBody PlayerRequest player) {
        return players.update(token.getSubject(), id, player).orElseThrow(PlayerController::notFound);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deletePlayer", summary = "Remove a player")
    @ApiResponse(responseCode = "204", description = "Removed")
    @ApiResponse(responseCode = "404", description = "Not on your list", content = @Content)
    public void deletePlayer(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        if (!players.delete(token.getSubject(), id)) {
            throw notFound();
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
