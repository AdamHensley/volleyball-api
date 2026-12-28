package com.adamhensley.volleyball.auth;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
class CompanyTest {

    private static final String EVENTS = "/api/v1/competitions";
    private static final String EVENT = """
            {"type": "TOURNAMENT", "name": "Sunset", "startsOn": "2099-05-01", "format": "TWOS", "division": "MENS"}""";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void namesRenamesAndRemovesACompany() throws Exception {
        as("ana", get("/api/v1/me")).andExpect(jsonPath("$.companyName").value(nullValue()));

        name("ana", " Sunset Co. ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value("Sunset Co."));
        name("ana", "Sunrise Co.");
        as("ana", get("/api/v1/me")).andExpect(jsonPath("$.companyName").value("Sunrise Co."));

        name("ana", "  ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyName").value(nullValue()));
    }

    @Test
    void showsTheCompanyOnlyOnItsOwnEvents() throws Exception {
        String anasEvent = create("ana");
        String bensEvent = create("ben");
        name("ana", "Sunset Co.");

        as("ana", get(EVENTS)).andExpect(jsonPath("$[*].companyName", contains("Sunset Co.")));
        mockMvc.perform(get("/api/v1/join/" + JsonPath.read(anasEvent, "$.joinCode")))
                .andExpect(jsonPath("$.companyName").value("Sunset Co."));
        mockMvc.perform(get("/api/v1/join/" + JsonPath.read(bensEvent, "$.joinCode")))
                .andExpect(jsonPath("$.companyName").value(nullValue()));
        as("ben", get("/api/v1/me")).andExpect(jsonPath("$.companyName").value(nullValue()));

        as("ana", put(EVENTS + "/" + JsonPath.read(anasEvent, "$.id")), EVENT)
                .andExpect(jsonPath("$.companyName").value("Sunset Co."));
    }

    @Test
    void refusesANameThatIsTooLong() throws Exception {
        name("ana", "x".repeat(81)).andExpect(status().isBadRequest());
        name("ana", "x".repeat(80)).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\": null}"})
    void needsAName(String body) throws Exception {
        as("ana", put("/api/v1/me/company"), body).andExpect(status().isBadRequest());
    }

    private String create(String organizer) throws Exception {
        return as(organizer, post(EVENTS), EVENT)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private ResultActions name(String director, String name) throws Exception {
        return as(director, put("/api/v1/me/company"), "{\"name\": \"" + name + "\"}");
    }

    private ResultActions as(String account, MockHttpServletRequestBuilder request, String body) throws Exception {
        return as(account, request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions as(String account, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(
                request.with(jwt().jwt(token -> token.subject(account).claim("email", account + "@example.com"))));
    }
}
