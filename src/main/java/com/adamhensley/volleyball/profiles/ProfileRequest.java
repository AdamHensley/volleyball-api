package com.adamhensley.volleyball.profiles;

import com.adamhensley.volleyball.players.Gender;
import com.adamhensley.volleyball.players.SkillLevel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What a player enters about themselves. */
public record ProfileRequest(
        @Schema(example = "Samantha") @NotBlank @Size(max = 30)
        String firstName,

        @Schema(example = "Rivera") @NotBlank @Size(max = 30)
        String lastName,

        @Schema(description = "Optional", example = "Sam") @Size(max = 15)
        String nickname,

        @Schema(description = "Only the city, never an address", example = "Phoenix") @NotBlank @Size(max = 60)
        String city,

        @NotNull UsState state,

        @NotNull Gender gender,

        @Schema(description = SkillLevel.DESCRIPTION) @NotNull
        SkillLevel skillLevel,

        @Schema(description = "Whether directors can find it") @NotNull
        Boolean searchable) {

    public ProfileRequest {
        firstName = strip(firstName);
        lastName = strip(lastName);
        nickname = nickname == null || nickname.isBlank() ? null : nickname.strip();
        city = strip(city);
    }

    /** Fits in 80 characters, which is the limit for a name on an organizer's list. */
    String name() {
        return nickname == null ? firstName + " " + lastName : firstName + " “" + nickname + "” " + lastName;
    }

    private static String strip(String text) {
        return text == null ? null : text.strip();
    }
}
