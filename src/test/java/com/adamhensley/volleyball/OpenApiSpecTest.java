package com.adamhensley.volleyball;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Writes the OpenAPI spec to target/openapi.json on every build, so CI can publish it
 * and the client can generate its API types from it.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiSpecTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void generatesOpenApiSpec() throws Exception {
        String spec = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(spec)
                .contains(
                        "/api/v1/status",
                        "/api/v1/me/director-request",
                        "/api/v1/me/company",
                        "/api/v1/admin/directors",
                        "/api/v1/me/profile",
                        "/api/v1/me/competitions",
                        "/api/v1/profiles/search",
                        "/api/v1/players",
                        "/api/v1/competitions",
                        "/api/v1/competitions/{competitionId}/teams",
                        "/api/v1/competitions/{competitionId}/teams/balanced",
                        "/api/v1/join/{code}");

        Path out = Path.of("target", "openapi.json");
        Files.createDirectories(out.getParent());
        Files.writeString(out, spec);
    }
}
