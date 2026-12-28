package com.adamhensley.volleyball.brackets;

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
class BracketControllerTest {

    private static final String EVENT = """
            {"type": "TOURNAMENT", "name": "Sunset", "startsOn": "2027-05-01", "format": "TWOS", "division": "COED"}""";

    private static final String SINGLE = "{\"elimination\": \"SINGLE\"}";

    @Autowired
    private MockMvc mockMvc;

    private String event;
    private String code;
    private String beginner;
    private String middle;
    private String pro;

    @BeforeEach
    void addAnEventWithThreeTeams() throws Exception {
        String added = add("/api/v1/competitions", EVENT);
        event = JsonPath.read(added, "$.id");
        code = JsonPath.read(added, "$.joinCode");
        beginner = addPlayer("Alex", "C");
        middle = addPlayer("Blair", "BB");
        pro = addPlayer("Casey", "AAA");
        putTeams(beginner, middle, pro).andExpect(status().isOk());
    }

    @Test
    void startsWithoutABracket() throws Exception {
        as("ana", get(path())).andExpect(status().isNoContent());
        joinBracket().andExpect(status().isNoContent());
    }

    @Test
    void ranksTheTeamsBySkillAndGivesTheBestOneTheBye() throws Exception {
        String expected = """
                {"elimination": "SINGLE", "published": false, "matches": [
                  {"number": 1, "section": "WINNERS", "round": 1, "ifNeeded": false,
                   "first": {"team": 2}, "second": {"team": 1}},
                  {"number": 2, "section": "WINNERS", "round": 2, "ifNeeded": false,
                   "first": {"team": 3}, "second": {"winnerOf": 1}}]}""";

        make(SINGLE).andExpect(status().isOk()).andExpect(content().json(expected));

        as("ana", get(path())).andExpect(status().isOk()).andExpect(content().json(expected));
    }

    @Test
    void leavesOutTeamsWithoutPlayers() throws Exception {
        putTeams(beginner, "", pro);

        make(SINGLE)
                .andExpect(jsonPath("$.matches", hasSize(1)))
                .andExpect(jsonPath("$.matches[0].first.team").value(3))
                .andExpect(jsonPath("$.matches[0].second.team").value(1));
    }

    @Test
    void takesAnyOrderOfAnyOfTheTeams() throws Exception {
        make("{\"elimination\": \"DOUBLE\", \"teamNumbers\": [1, 3]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elimination").value("DOUBLE"))
                .andExpect(jsonPath("$.matches", hasSize(3)))
                .andExpect(jsonPath("$.matches[0].first.team").value(1))
                .andExpect(jsonPath("$.matches[0].second.team").value(3))
                .andExpect(jsonPath("$.matches[2].ifNeeded").value(true));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{}",
                "{\"elimination\": \"TRIPLE\"}",
                "{\"elimination\": \"SINGLE\", \"teamNumbers\": [1]}",
                "{\"elimination\": \"SINGLE\", \"teamNumbers\": [1, null]}",
                "{\"elimination\": \"SINGLE\", \"teamNumbers\": [1, 1]}",
                "{\"elimination\": \"SINGLE\", \"teamNumbers\": [1, 4]}"
            })
    void refusesAnInvalidBracket(String body) throws Exception {
        make(body).andExpect(status().isBadRequest());
    }

    @Test
    void needsTwoTeamsWithPlayers() throws Exception {
        putTeams(beginner, "");

        make(SINGLE)
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("A bracket needs at least 2 teams with players."));
    }

    @Test
    void showsTheBracketAndTeamsWithTheCodeOnlyWhilePublished() throws Exception {
        make("{\"elimination\": \"SINGLE\", \"teamNumbers\": [1, 2]}");
        joinBracket().andExpect(status().isNoContent());

        publish().andExpect(status().isOk()).andExpect(jsonPath("$.published").value(true));
        // Strict, so that nothing else about the players gets out.
        joinBracket().andExpect(status().isOk()).andExpect(content().json("""
                {"bracket": {"elimination": "SINGLE", "published": true, "matches": [
                    {"number": 1, "section": "WINNERS", "round": 1, "ifNeeded": false,
                     "first": {"team": 1, "winnerOf": null, "loserOf": null},
                     "second": {"team": 2, "winnerOf": null, "loserOf": null}}]},
                 "teams": [{"number": 1, "playerNames": ["Alex"]}, {"number": 2, "playerNames": ["Blair"]},
                           {"number": 3, "playerNames": ["Casey"]}]}""", JsonCompareMode.STRICT));

        as("ana", delete(path() + "/publication"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(false));
        joinBracket().andExpect(status().isNoContent());
    }

    @Test
    void hidesThePublishedBracketOnceTheCodeStopsWorking() throws Exception {
        make(SINGLE);
        publish();
        as(
                "ana",
                put("/api/v1/competitions/" + event)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EVENT.replace("2027-05-01", "2026-05-01")));

        joinBracket().andExpect(status().isNotFound());
    }

    @Test
    void refusesToPublishWithoutABracketOrPlayers() throws Exception {
        publish()
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Make the bracket before you publish it."));

        make(SINGLE);
        putTeams(beginner, "", pro);
        publish()
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Team 2 has no players."));
        joinBracket().andExpect(status().isNoContent());
    }

    @Test
    void keepsTheBracketWhenPlayersMoveButNotWhenTheNumberOfTeamsChanges() throws Exception {
        make(SINGLE);

        putTeams(pro, middle, beginner).andExpect(status().isOk());
        as("ana", get(path())).andExpect(status().isOk());

        putTeams(pro, middle).andExpect(status().isOk());
        as("ana", get(path())).andExpect(status().isNoContent());
    }

    @Test
    void refusesToReplaceAPublishedBracketOrChangeItsNumberOfTeams() throws Exception {
        make(SINGLE);
        publish();

        make(SINGLE).andExpect(status().isConflict());
        putTeams(pro, middle).andExpect(status().isConflict());
        // A late change of players still works, and shows up at once.
        putTeams(pro, middle, beginner).andExpect(status().isOk());
        joinBracket().andExpect(jsonPath("$.teams[0].playerNames[0]").value("Casey"));
    }

    @Test
    void removesTheBracketWithItsEvent() throws Exception {
        make(SINGLE);

        as("ana", delete("/api/v1/competitions/" + event)).andExpect(status().isNoContent());

        as("ana", get(path())).andExpect(status().isNotFound());
    }

    @Test
    void hidesTheBracketFromOtherOrganizers() throws Exception {
        make(SINGLE);

        as("ben", get(path())).andExpect(status().isNotFound());
        as("ben", put(path()).contentType(MediaType.APPLICATION_JSON).content(SINGLE))
                .andExpect(status().isNotFound());
        as("ben", put(path() + "/publication")).andExpect(status().isNotFound());
        as("ben", delete(path() + "/publication")).andExpect(status().isNotFound());
        as("cam", get(path())).andExpect(status().isForbidden());
    }

    @Test
    void needsSignIn() throws Exception {
        mockMvc.perform(get(path())).andExpect(status().isUnauthorized());
        mockMvc.perform(put(path())).andExpect(status().isUnauthorized());
        mockMvc.perform(put(path() + "/publication")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(path() + "/publication")).andExpect(status().isUnauthorized());
    }

    private String path() {
        return "/api/v1/competitions/" + event + "/bracket";
    }

    private String addPlayer(String name, String skillLevel) throws Exception {
        return JsonPath.read(add("/api/v1/players", """
                {"name": "%s", "gender": "WOMAN", "skillLevel": "%s"}""".formatted(name, skillLevel)), "$.id");
    }

    private String add(String path, String body) throws Exception {
        return as("ana", post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    /** Saves teams of one player each. An empty ID makes a team without players. */
    private ResultActions putTeams(String... playerIds) throws Exception {
        String teams = Arrays.stream(playerIds)
                .map(id -> id.isEmpty() ? "" : '"' + id + '"')
                .map(id -> "{\"playerIds\": [" + id + "]}")
                .collect(Collectors.joining(",", "{\"teams\": [", "]}"));
        return as(
                "ana",
                put("/api/v1/competitions/" + event + "/teams")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(teams));
    }

    private ResultActions make(String body) throws Exception {
        return as("ana", put(path()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions publish() throws Exception {
        return as("ana", put(path() + "/publication"));
    }

    private ResultActions joinBracket() throws Exception {
        return mockMvc.perform(get("/api/v1/join/{code}/bracket", code));
    }

    private ResultActions as(String organizer, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt().jwt(token -> token.subject(organizer))));
    }
}
