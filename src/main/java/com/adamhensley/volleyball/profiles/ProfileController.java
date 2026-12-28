package com.adamhensley.volleyball.profiles;

import com.adamhensley.volleyball.auth.SecurityConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Where directors find players who have a profile. Players that a director typed in are never here. */
@RestController
@RequestMapping("/api/v1/profiles")
@Tag(name = "Player profiles")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
@ApiResponse(responseCode = "403", description = "Not a director", content = @Content)
public class ProfileController {

    private final ProfileRepository profiles;

    ProfileController(ProfileRepository profiles) {
        this.profiles = profiles;
    }

    // A POST, so that the names people search for stay out of the addresses in logs and traces.
    @PostMapping(
            path = "/search",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "searchProfiles",
            summary = "Find players by name",
            description = "The first 20, by name. Leaves out players who turned this off.")
    @ApiResponse(responseCode = "200", description = "The players", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Fewer than 2 characters, or too many", content = @Content)
    public List<FoundProfile> searchProfiles(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @Valid @RequestBody ProfileSearch search) {
        return profiles.search(token.getSubject(), search.name());
    }

    @GetMapping(path = "/photos/{photoId}", produces = MediaType.IMAGE_JPEG_VALUE)
    @Operation(operationId = "getPhoto", summary = "The photo of a player you can find or have on your list")
    @ApiResponse(responseCode = "200", description = "A JPEG", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No such photo", content = @Content)
    public ResponseEntity<byte[]> getPhoto(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @PathVariable UUID photoId) {
        byte[] jpeg = profiles.findPhoto(token.getSubject(), photoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        // The photo behind an ID never changes. Only this browser may keep it, and not for long, in case the
        // player removes it.
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(jpeg);
    }
}
