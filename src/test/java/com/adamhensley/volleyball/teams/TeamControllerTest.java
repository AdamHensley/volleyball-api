package com.adamhensley.volleyball.teams;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Runs against a real Postgres. Each test's changes are rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql("/directors.sql")
class TeamControllerTest {

    private static final String EVENT = """
            {"type": "TOURNAMENT", "name": "Sunset", "startsOn": "2027-05-01", "format": "TWOS", "division": "COED"}""";

    @Autowired
    private MockMvc mockMvc;

    private String event;
    private String alex;
    private String blair;
    private String casey;

    @BeforeEach
    void addAnEventAndPlayers() throws Exception {
        event = addEvent("ana");
        alex = addPlayer("ana", "Alex");
        blair = addPlayer("ana", "blair");
        casey = addPlayer("ana", "Casey");
    }

    @Test
    void startsWithoutTeams() throws Exception {
        getTeams("ana", event).andExpect(status().isOk()).andExpect(content().json(lineup()));
    }

    @Test
    void savesTeamsInOrderWithPlayersByName() throws Exception {
        String expected = lineup(List.of(casey), List.of(), List.of(alex, blair));

        putTeams("ana", event, lineup(List.of(casey), List.of(), List.of(blair, alex)))
                .andExpect(status().isOk())
                .andExpect(content().json(expected));

        getTeams("ana", event).andExpect(content().json(expected));
    }

    @Test
    void replacesTheTeamsFromBefore() throws Exception {
        putTeams("ana", event, lineup(List.of(alex, blair), List.of(casey)));

        putTeams("ana", event, lineup(List.of(casey, alex))).andExpect(status().isOk());
        getTeams("ana", event).andExpect(content().json(lineup(List.of(alex, casey))));

        putTeams("ana", event, lineup()).andExpect(status().isOk());
        getTeams("ana", event).andExpect(content().json(lineup()));
    }

    @Test
    void savesTeamsThatBreakTheSizeOrMix() throws Exception {
        // Three women in a coed 2s event.
        putTeams("ana", event, lineup(List.of(alex, blair, casey)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teams[0].playerIds", hasSize(3)));
    }

    @Test
    void letsAPlayerJoinTeamsInSeveralEvents() throws Exception {
        String another = addEvent("ana");

        putTeams("ana", event, lineup(List.of(alex))).andExpect(status().isOk());
        putTeams("ana", another, lineup(List.of(), List.of(alex))).andExpect(status().isOk());

        getTeams("ana", event).andExpect(content().json(lineup(List.of(alex))));
    }

    @Test
    void refusesAPlayerWhoIsRepeatedOrNotOnTheList() throws Exception {
        String saved = lineup(List.of(alex));
        putTeams("ana", event, saved);

        putTeams("ana", event, lineup(List.of(alex), List.of(alex))).andExpect(status().isBadRequest());
        putTeams("ana", event, lineup(List.of(alex, alex))).andExpect(status().isBadRequest());
        putTeams("ana", event, lineup(List.of(addPlayer("ben", "Drew")))).andExpect(status().isBadRequest());
        putTeams("ana", event, lineup(List.of(UUID.randomUUID().toString()))).andExpect(status().isBadRequest());

        getTeams("ana", event).andExpect(content().json(saved));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{}",
                "{\"teams\": [null]}",
                "{\"teams\": [{}]}",
                "{\"teams\": [{\"playerIds\": [null]}]}",
                "{\"teams\": [{\"playerIds\": [\"alex\"]}]}"
            })
    void refusesInvalidTeams(String body) throws Exception {
        putTeams("ana", event, body).andExpect(status().isBadRequest());
    }

    @Test
    void refusesTooManyTeams() throws Exception {
        String team = "{\"playerIds\": []}";

        putTeams("ana", event, "{\"teams\": [" + String.join(",", Collections.nCopies(201, team)) + "]}")
                .andExpect(status().isBadRequest());
        putTeams("ana", event, "{\"teams\": [" + String.join(",", Collections.nCopies(200, team)) + "]}")
                .andExpect(status().isOk());
    }

    @Test
    void suggestsBalancedTeamsWithoutSavingThem() throws Exception {
        String drew = addPlayer("ana", "Drew", "MAN", "AAA");
        String eli = addPlayer("ana", "Eli", "MAN", "C");
        String fay = addPlayer("ana", "Fay", "WOMAN", "AA");
        String saved = lineup(List.of(casey));
        putTeams("ana", event, saved);

        // The best man plays with the weaker woman.
        String suggested = balance("ana", event, roster(drew, eli, fay, alex))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        List<List<String>> teams = JsonPath.read(suggested, "$.teams[*].playerIds");
        assertThat(teams.stream().map(Set::copyOf)).containsExactlyInAnyOrder(Set.of(drew, alex), Set.of(eli, fay));
        getTeams("ana", event).andExpect(content().json(saved));
    }

    @Test
    void explainsWhyTheChosenPlayersCannotFillTheTeams() throws Exception {
        balance("ana", event, roster(alex, blair))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(
                        jsonPath("$.detail").value("2 women can’t make full teams of 1 man and 1 woman. Add 2 men."));
    }

    @Test
    void refusesToBalancePlayersWhoAreNotOnTheList() throws Exception {
        balance("ana", event, roster(alex, addPlayer("ben", "Drew"))).andExpect(status().isBadRequest());
        balance("ana", event, roster(UUID.randomUUID().toString())).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"playerIds\": []}", "{\"playerIds\": [null]}", "{\"playerIds\": [\"alex\"]}"})
    void refusesToBalanceAnInvalidRoster(String body) throws Exception {
        balance("ana", event, body).andExpect(status().isBadRequest());
    }

    @Test
    void balancesTeamsOnlyInTheOrganizersOwnEvent() throws Exception {
        balance("ben", event, roster(addPlayer("ben", "Drew"))).andExpect(status().isNotFound());
    }

    @Test
    void takesARemovedPlayerOffTheirTeam() throws Exception {
        putTeams("ana", event, lineup(List.of(alex, blair)));

        as("ana", delete("/api/v1/players/" + alex)).andExpect(status().isNoContent());

        getTeams("ana", event).andExpect(content().json(lineup(List.of(blair))));
    }

    @Test
    void removesTeamsWithTheirEvent() throws Exception {
        putTeams("ana", event, lineup(List.of(alex)));

        as("ana", delete("/api/v1/competitions/" + event)).andExpect(status().isNoContent());

        getTeams("ana", event).andExpect(status().isNotFound());
        as("ana", get("/api/v1/players")).andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void hidesTeamsFromOtherOrganizers() throws Exception {
        String saved = lineup(List.of(alex));
        putTeams("ana", event, saved);

        getTeams("ben", event).andExpect(status().isNotFound());
        putTeams("ben", event, lineup()).andExpect(status().isNotFound());

        getTeams("ana", event).andExpect(content().json(saved));
    }

    @Test
    void showsOnlyThePlayersNamesToAnyoneWithTheCode() throws Exception {
        String code = joinCode("ana");
        joinPlayers(code).andExpect(status().isOk()).andExpect(content().json("[]", JsonCompareMode.STRICT));

        putTeams("ana", event, lineup(List.of(casey), List.of(), List.of(blair)));
        String another = addEvent("ana");
        putTeams("ana", another, lineup(List.of(alex)));

        // Not Alex, who is on the list but only plays in the other event.
        joinPlayers(code).andExpect(status().isOk()).andExpect(content().json("""
                        [{"name": "blair"}, {"name": "Casey"}]""", JsonCompareMode.STRICT));

        putTeams("ana", event, lineup(List.of(casey)));
        joinPlayers(code).andExpect(content().json("""
                [{"name": "Casey"}]""", JsonCompareMode.STRICT));
    }

    @Test
    void hidesThePlayersOnceTheCodeStopsWorking() throws Exception {
        String code = joinCode("ana");
        putTeams("ana", event, lineup(List.of(alex)));

        as(
                        "ana",
                        put("/api/v1/competitions/" + event)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(EVENT.replace("2027-05-01", "2026-05-01")))
                .andExpect(status().isOk());

        joinPlayers(code).andExpect(status().isNotFound());
        joinPlayers("AAAAAAAA").andExpect(status().isNotFound());
    }

    @Test
    void needsSignIn() throws Exception {
        mockMvc.perform(get(path(event))).andExpect(status().isUnauthorized());
        mockMvc.perform(put(path(event))).andExpect(status().isUnauthorized());
        mockMvc.perform(post(path(event) + "/balanced")).andExpect(status().isUnauthorized());
    }

    private static String path(String event) {
        return "/api/v1/competitions/" + event + "/teams";
    }

    @SafeVarargs
    private static String lineup(List<String>... teams) {
        return Arrays.stream(teams)
                .map(team -> team.stream().map(id -> '"' + id + '"').collect(Collectors.joining(",")))
                .map(ids -> "{\"playerIds\": [" + ids + "]}")
                .collect(Collectors.joining(",", "{\"teams\": [", "]}"));
    }

    private static String roster(String... playerIds) {
        return Arrays.stream(playerIds)
                .map(id -> '"' + id + '"')
                .collect(Collectors.joining(",", "{\"playerIds\": [", "]}"));
    }

    private String addEvent(String organizer) throws Exception {
        return add(organizer, "/api/v1/competitions", EVENT);
    }

    private String addPlayer(String organizer, String name) throws Exception {
        return addPlayer(organizer, name, "WOMAN", "BB");
    }

    private String addPlayer(String organizer, String name, String gender, String skillLevel) throws Exception {
        return add(organizer, "/api/v1/players", """
                {"name": "%s", "gender": "%s", "skillLevel": "%s"}""".formatted(name, gender, skillLevel));
    }

    private String add(String organizer, String path, String body) throws Exception {
        String added = as(
                        organizer,
                        post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(added, "$.id");
    }

    /** The code of the organizer's only event. */
    private String joinCode(String organizer) throws Exception {
        String events = as(organizer, get("/api/v1/competitions"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(events, "$[0].joinCode");
    }

    private ResultActions joinPlayers(String code) throws Exception {
        return mockMvc.perform(get("/api/v1/join/{code}/players", code));
    }

    private ResultActions getTeams(String organizer, String event) throws Exception {
        return as(organizer, get(path(event)));
    }

    private ResultActions putTeams(String organizer, String event, String body) throws Exception {
        return as(
                organizer,
                put(path(event)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions balance(String organizer, String event, String body) throws Exception {
        return as(
                organizer,
                post(path(event) + "/balanced")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body));
    }

    private ResultActions as(String organizer, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt().jwt(token -> token.subject(organizer))));
    }
}
