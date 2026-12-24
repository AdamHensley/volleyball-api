package com.adamhensley.volleyball.players;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Runs against a real Postgres. Each test's changes are rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql("/directors.sql")
class PlayerControllerTest {

    private static final String SAM = """
            {"name": "Sam Rivera", "gender": "WOMAN", "skillLevel": "BB"}""";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void addsPlayersAndListsThemByName() throws Exception {
        add("ana", "{\"name\": \"  zoe Park \", \"gender\": \"WOMAN\", \"skillLevel\": \"AAA\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("zoe Park"))
                .andExpect(jsonPath("$.gender").value("WOMAN"))
                .andExpect(jsonPath("$.skillLevel").value("AAA"));
        add("ana", "{\"name\": \"Alex Kim\", \"gender\": \"MAN\", \"skillLevel\": \"C\"}")
                .andExpect(status().isCreated());
        add("ana", SAM).andExpect(status().isCreated());

        list("ana").andExpect(jsonPath("$[*].name", contains("Alex Kim", "Sam Rivera", "zoe Park")));
    }

    @Test
    void changesAPlayer() throws Exception {
        String id = addSamTo("ana");

        as("ana", put("/api/v1/players/" + id), "{\"name\": \"Sam Lee\", \"gender\": \"MAN\", \"skillLevel\": \"A\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        list("ana")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Sam Lee"))
                .andExpect(jsonPath("$[0].gender").value("MAN"))
                .andExpect(jsonPath("$[0].skillLevel").value("A"));
    }

    @Test
    void removesAPlayer() throws Exception {
        String id = addSamTo("ana");

        as("ana", delete("/api/v1/players/" + id)).andExpect(status().isNoContent());

        list("ana").andExpect(jsonPath("$", empty()));
        as("ana", delete("/api/v1/players/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void keepsEachOrganizersListToThemselves() throws Exception {
        String id = addSamTo("ana");

        list("ben").andExpect(jsonPath("$", empty()));
        as("ben", put("/api/v1/players/" + id), SAM).andExpect(status().isNotFound());
        as("ben", delete("/api/v1/players/" + id)).andExpect(status().isNotFound());

        list("ana").andExpect(jsonPath("$[*].id", contains(id)));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"name\": \"Sam\", \"gender\": \"WOMAN\", \"skillLevel\": \"D\"}",
                "{\"name\": \"Sam\", \"gender\": \"WOMAN\", \"skillLevel\": 3}",
                "{\"name\": \"Sam\", \"gender\": \"WOMAN\"}",
                "{\"name\": \"Sam\", \"gender\": \"OTHER\", \"skillLevel\": \"B\"}",
                "{\"name\": \"Sam\", \"skillLevel\": \"B\"}",
                "{\"name\": \"  \", \"gender\": \"WOMAN\", \"skillLevel\": \"B\"}",
                "{\"gender\": \"WOMAN\", \"skillLevel\": \"B\"}",
            })
    void refusesInvalidPlayers(String player) throws Exception {
        String id = addSamTo("ana");

        add("ana", player).andExpect(status().isBadRequest());
        as("ana", put("/api/v1/players/" + id), player).andExpect(status().isBadRequest());

        list("ana").andExpect(jsonPath("$[*].name", contains("Sam Rivera")));
    }

    @ParameterizedTest
    @EnumSource(SkillLevel.class)
    void storesEverySkillLevel(SkillLevel level) throws Exception {
        add("ana", SAM.replace("BB", level.name())).andExpect(status().isCreated());

        list("ana").andExpect(jsonPath("$[0].skillLevel").value(level.name()));
    }

    @Test
    void refusesANameThatIsTooLong() throws Exception {
        add("ana", SAM.replace("Sam Rivera", "x".repeat(81))).andExpect(status().isBadRequest());
        add("ana", SAM.replace("Sam Rivera", "x".repeat(80))).andExpect(status().isCreated());
    }

    @Test
    void needsSignIn() throws Exception {
        String player = "/api/v1/players/" + UUID.randomUUID();

        mockMvc.perform(get("/api/v1/players")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/players")).andExpect(status().isUnauthorized());
        mockMvc.perform(put(player)).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(player)).andExpect(status().isUnauthorized());
    }

    private String addSamTo(String organizer) throws Exception {
        String player = add(organizer, SAM).andReturn().getResponse().getContentAsString();
        return JsonPath.read(player, "$.id");
    }

    private ResultActions add(String organizer, String player) throws Exception {
        return as(organizer, post("/api/v1/players"), player);
    }

    private ResultActions list(String organizer) throws Exception {
        return as(organizer, get("/api/v1/players")).andExpect(status().isOk());
    }

    private ResultActions as(String organizer, MockHttpServletRequestBuilder request, String body) throws Exception {
        return as(organizer, request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions as(String organizer, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt().jwt(token -> token.subject(organizer))));
    }
}
