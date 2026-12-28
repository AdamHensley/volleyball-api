package com.adamhensley.volleyball.profiles;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Who a director is looking for. */
public record ProfileSearch(
        @Schema(
                description = "The start of a first name, last name or nickname, or several of them",
                example = "sam riv")
        @NotNull
        @Size(min = 2, max = 80)
        String name) {

    public ProfileSearch {
        name = name == null ? null : name.strip();
    }
}
