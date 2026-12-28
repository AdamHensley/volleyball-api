package com.adamhensley.volleyball.profiles;

import com.adamhensley.volleyball.auth.SecurityConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** The signed-in person's own player profile. Anyone can have one, whether or not they are a director. */
@RestController
@RequestMapping("/api/v1/me/profile")
@Tag(name = "Player profiles")
@SecurityRequirement(name = SecurityConfig.SIGN_IN)
@ApiResponse(responseCode = "401", description = "Missing, expired or invalid token", content = @Content)
public class MyProfileController {

    /** The web client makes photos much smaller than this before it sends them. */
    static final int MAX_PHOTO_BYTES = 200_000;

    private final ProfileRepository profiles;

    MyProfileController(ProfileRepository profiles) {
        this.profiles = profiles;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "getMyProfile", summary = "Your player profile")
    @ApiResponse(responseCode = "200", description = "Your profile", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "You don't have one", content = @Content)
    public Profile getMyProfile(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        return profiles.find(token.getSubject()).orElseThrow(MyProfileController::notFound);
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "saveMyProfile",
            summary = "Create or change your player profile",
            description = "Your name and gender also change on the list of every director who added your profile.")
    @ApiResponse(responseCode = "200", description = "Saved", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Invalid details", content = @Content)
    public Profile saveMyProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @Valid @RequestBody ProfileRequest profile) {
        profiles.save(token.getSubject(), profile);
        return getMyProfile(token);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteMyProfile",
            summary = "Delete your player profile and photo",
            description = "Directors who added you keep your name, gender and skill level on their list, without a"
                    + " link to you.")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @ApiResponse(responseCode = "404", description = "You don't have one", content = @Content)
    public void deleteMyProfile(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        if (!profiles.delete(token.getSubject())) {
            throw notFound();
        }
    }

    @GetMapping(path = "/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    @Operation(operationId = "getMyPhoto", summary = "Your photo")
    @ApiResponse(responseCode = "200", description = "A JPEG", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "You don't have one", content = @Content)
    public ResponseEntity<byte[]> getMyPhoto(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        byte[] jpeg = profiles.findPhoto(token.getSubject()).orElseThrow(MyProfileController::notFound);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(jpeg);
    }

    @PutMapping(path = "/photo", consumes = MediaType.IMAGE_JPEG_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "saveMyPhoto",
            summary = "Add or replace your photo",
            requestBody =
                    @io.swagger.v3.oas.annotations.parameters.RequestBody(
                            required = true,
                            description = "A JPEG of up to 200 kB",
                            content =
                                    @Content(
                                            mediaType = MediaType.IMAGE_JPEG_VALUE,
                                            schema = @Schema(type = "string", format = "binary"))))
    @ApiResponse(responseCode = "200", description = "Saved", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Not a JPEG", content = @Content)
    @ApiResponse(responseCode = "404", description = "You don't have a profile", content = @Content)
    @ApiResponse(responseCode = "413", description = "Too big", content = @Content)
    public Profile saveMyPhoto(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt token, @Parameter(hidden = true) InputStream body)
            throws IOException {
        // Stops reading at the limit, so that a huge upload can't fill the memory.
        byte[] jpeg = body.readNBytes(MAX_PHOTO_BYTES + 1);
        if (jpeg.length > MAX_PHOTO_BYTES) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
        }
        if (!isJpeg(jpeg)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        if (!profiles.savePhoto(token.getSubject(), jpeg)) {
            throw notFound();
        }
        return getMyProfile(token);
    }

    @DeleteMapping("/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteMyPhoto", summary = "Remove your photo")
    @ApiResponse(responseCode = "204", description = "You have no photo now")
    public void deleteMyPhoto(@Parameter(hidden = true) @AuthenticationPrincipal Jwt token) {
        profiles.deletePhoto(token.getSubject());
    }

    /** Every JPEG starts with these three bytes. */
    private static boolean isJpeg(byte[] file) {
        return file.length > 3 && file[0] == (byte) 0xFF && file[1] == (byte) 0xD8 && file[2] == (byte) 0xFF;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
