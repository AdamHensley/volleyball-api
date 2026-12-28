package com.adamhensley.volleyball.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What a director calls their company. */
public record CompanyRequest(
        @Schema(description = "Empty to have no company name", example = "Sunset Volleyball Co.")
        @NotNull
        @Size(max = 80)
        String name) {

    public CompanyRequest {
        name = name == null ? null : name.strip();
    }
}
