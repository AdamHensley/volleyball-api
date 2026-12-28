package com.adamhensley.volleyball.auth;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.annotation.Transactional;

/** Runs against a real Postgres. Each test's changes are rolled back. */
@SpringBootTest(properties = "app.auth.admin-emails= Root@example.com , second@example.com")
@AutoConfigureMockMvc
@Transactional
class DirectorAccessTest {

    private static final String DIRECTORS = "/api/v1/admin/directors";
    private static final String EVENTS = "/api/v1/competitions";
    private static final String EVENT = """
            {"type": "TOURNAMENT", "name": "Sunset", "startsOn": "2099-05-01", "format": "TWOS", "division": "MENS"}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void asksAndGetsApproved() throws Exception {
        as("cam", get("/api/v1/me"))
                .andExpect(jsonPath("$.director").value(false))
                .andExpect(jsonPath("$.admin").value(false))
                .andExpect(jsonPath("$.directorRequest").value(nullValue()));

        ask("cam")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.directorRequest").value("WAITING"));
        as("cam", get(EVENTS)).andExpect(status().isForbidden());
        as("root", get(DIRECTORS))
                .andExpect(jsonPath("$[*].accountId", contains("cam")))
                .andExpect(jsonPath("$[0].name").value("Name of cam"))
                .andExpect(jsonPath("$[0].email").value("cam@example.com"))
                .andExpect(jsonPath("$[0].status").value("WAITING"))
                .andExpect(jsonPath("$[0].since").isNotEmpty());

        approve("cam").andExpect(status().isNoContent());

        as("cam", get("/api/v1/me"))
                .andExpect(jsonPath("$.director").value(true))
                .andExpect(jsonPath("$.admin").value(false))
                .andExpect(jsonPath("$.directorRequest").value("APPROVED"));
        as("cam", get(EVENTS)).andExpect(status().isOk());
        as("root", get(DIRECTORS)).andExpect(jsonPath("$[*].status", contains("APPROVED")));
    }

    @Test
    void staysDeclinedUntilAnAdminApproves() throws Exception {
        ask("cam");
        decline("cam").andExpect(status().isNoContent());

        ask("cam")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.directorRequest").value("DECLINED"));
        as("cam", get(EVENTS)).andExpect(status().isForbidden());

        approve("cam").andExpect(status().isNoContent());
        as("cam", get(EVENTS)).andExpect(status().isOk());
    }

    @Test
    void removesADirectorAtOnceAndKeepsTheirEvents() throws Exception {
        ask("cam");
        approve("cam");
        String event = as(
                        "cam",
                        post(EVENTS).contentType(MediaType.APPLICATION_JSON).content(EVENT))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        as("root", delete(DIRECTORS + "/cam")).andExpect(status().isNoContent());

        as("cam", get(EVENTS)).andExpect(status().isForbidden());
        as("cam", get("/api/v1/me")).andExpect(jsonPath("$.directorRequest").value(nullValue()));
        as("root", get(DIRECTORS)).andExpect(jsonPath("$", empty()));
        mockMvc.perform(get("/api/v1/join/" + JsonPath.read(event, "$.joinCode")))
                .andExpect(status().isOk());

        ask("cam").andExpect(jsonPath("$.directorRequest").value("WAITING"));
        approve("cam");
        as("cam", get(EVENTS)).andExpect(jsonPath("$[*].name", contains("Sunset")));
    }

    @Test
    void endsAccessOnItsEndDateAndCanRenewIt() throws Exception {
        ask("cam");
        approve("cam");
        jdbc.sql("UPDATE director_access SET ends_at = now() + interval '1 day'")
                .update();
        as("cam", get(EVENTS)).andExpect(status().isOk());

        jdbc.sql("UPDATE director_access SET ends_at = now() - interval '1 second'")
                .update();
        as("cam", get(EVENTS)).andExpect(status().isForbidden());

        approve("cam");
        as("cam", get(EVENTS)).andExpect(status().isOk());
    }

    @Test
    void listsWaitingRequestsFirstAndDeclinedOnesLast() throws Exception {
        jdbc.sql("INSERT INTO director_access (account_id, source) VALUES ('early', 'EXISTING')")
                .update();
        ask("no");
        decline("no");
        ask("yes");
        approve("yes");
        ask("new");

        as("root", get(DIRECTORS))
                .andExpect(jsonPath("$[*].status", contains("WAITING", "APPROVED", "APPROVED", "DECLINED")))
                .andExpect(jsonPath("$[?(@.accountId == 'early')].name", contains(nullValue())));
    }

    @Test
    void letsAdminsRunEventsWithoutAsking() throws Exception {
        for (String admin : new String[] {"root", "second"}) {
            as(admin, get("/api/v1/me"))
                    .andExpect(jsonPath("$.admin").value(true))
                    .andExpect(jsonPath("$.director").value(true));
            as(admin, get(EVENTS)).andExpect(status().isOk());
        }
        ask("root").andExpect(jsonPath("$.directorRequest").value(nullValue()));
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /api/v1/players",
        "POST, /api/v1/players",
        "PUT, /api/v1/players/00000000-0000-0000-0000-000000000000",
        "DELETE, /api/v1/players/00000000-0000-0000-0000-000000000000",
        "GET, /api/v1/competitions",
        "POST, /api/v1/competitions",
        "PUT, /api/v1/competitions/00000000-0000-0000-0000-000000000000",
        "DELETE, /api/v1/competitions/00000000-0000-0000-0000-000000000000",
        "GET, /api/v1/competitions/00000000-0000-0000-0000-000000000000/teams",
        "PUT, /api/v1/competitions/00000000-0000-0000-0000-000000000000/teams",
        "PUT, /api/v1/me/company"
    })
    void refusesEveryoneElse(HttpMethod method, String path) throws Exception {
        as("cam", MockMvcRequestBuilders.request(method, path)).andExpect(status().isForbidden());
        mockMvc.perform(MockMvcRequestBuilders.request(method, path)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /api/v1/admin/directors",
        "POST, /api/v1/admin/directors/cam/approve",
        "POST, /api/v1/admin/directors/cam/decline",
        "DELETE, /api/v1/admin/directors/cam"
    })
    void letsOnlyAdminsDecide(HttpMethod method, String path) throws Exception {
        ask("cam");
        ask("dee");
        approve("dee");

        as("cam", MockMvcRequestBuilders.request(method, path)).andExpect(status().isForbidden());
        as("dee", MockMvcRequestBuilders.request(method, path)).andExpect(status().isForbidden());
        mockMvc.perform(MockMvcRequestBuilders.request(method, path)).andExpect(status().isUnauthorized());
        as("cam", get("/api/v1/me")).andExpect(jsonPath("$.directorRequest").value("WAITING"));
    }

    @Test
    void reportsPeopleWhoNeverAsked() throws Exception {
        approve("nobody").andExpect(status().isNotFound());
        decline("nobody").andExpect(status().isNotFound());
        as("root", delete(DIRECTORS + "/nobody")).andExpect(status().isNotFound());
    }

    @Test
    void needsSignInToAsk() throws Exception {
        mockMvc.perform(put("/api/v1/me/director-request")).andExpect(status().isUnauthorized());
    }

    private ResultActions ask(String account) throws Exception {
        return as(account, put("/api/v1/me/director-request"));
    }

    private ResultActions approve(String account) throws Exception {
        return as("root", post(DIRECTORS + "/" + account + "/approve"));
    }

    private ResultActions decline(String account) throws Exception {
        return as("root", post(DIRECTORS + "/" + account + "/decline"));
    }

    private ResultActions as(String account, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt().jwt(token ->
                token.subject(account).claim("name", "Name of " + account).claim("email", account + "@example.com"))));
    }
}
