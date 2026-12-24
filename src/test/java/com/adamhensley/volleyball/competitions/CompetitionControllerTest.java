package com.adamhensley.volleyball.competitions;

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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Runs against a real Postgres. Each test's changes are rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CompetitionControllerTest {

    private static final String PATH = "/api/v1/competitions";

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @CsvSource({"TWOS, MENS, 2", "TWOS, WOMENS, 2", "FOURS, MENS, 4", "FOURS, WOMENS, 4"})
    void setsTheTeamSizeFromTheFormat(String format, String division, int teamSize) throws Exception {
        create("ana", event(format, division, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.type").value("TOURNAMENT"))
                .andExpect(jsonPath("$.name").value("Sunset"))
                .andExpect(jsonPath("$.startsOn").value("2027-05-01"))
                .andExpect(jsonPath("$.format").value(format))
                .andExpect(jsonPath("$.division").value(division))
                .andExpect(jsonPath("$.teamSize").value(teamSize))
                .andExpect(jsonPath("$.coedMix").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"TWOS, 1", "FOURS, 2"})
    void splitsCoedTeamsEvenlyByDefault(String format, int each) throws Exception {
        create("ana", event(format, "COED", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coedMix.men").value(each))
                .andExpect(jsonPath("$.coedMix.women").value(each));
    }

    @Test
    void keepsAChosenCoedMix() throws Exception {
        create("ana", event("FOURS", "COED", "{\"men\": 1, \"women\": 3}")).andExpect(status().isCreated());

        list("ana")
                .andExpect(jsonPath("$[0].coedMix.men").value(1))
                .andExpect(jsonPath("$[0].coedMix.women").value(3));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "FOURS | COED  | {\"men\": 1, \"women\": 1}",
                "TWOS  | COED  | {\"men\": 2, \"women\": 2}",
                "TWOS  | COED  | {\"men\": 2, \"women\": 0}",
                "FOURS | COED  | {\"men\": 5, \"women\": -1}",
                "FOURS | COED  | {\"men\": 2}",
                "FOURS | MENS  | {\"men\": 2, \"women\": 2}",
            })
    void refusesAMixThatDoesNotFit(String format, String division, String mix) throws Exception {
        String id = createFor("ana");

        create("ana", event(format, division, mix)).andExpect(status().isBadRequest());
        as("ana", put(PATH + "/" + id), event(format, division, mix)).andExpect(status().isBadRequest());

        list("ana").andExpect(jsonPath("$[*].id", contains(id)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"type", "name", "startsOn", "format", "division"})
    void needsEveryOtherField(String field) throws Exception {
        String missing = event("TWOS", "COED", null).replace("\"" + field + "\"", "\"ignored\"");

        create("ana", missing).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"TOURNAMENT, LEAGUE", "Sunset, '  '", "2027-05-01, 2027-02-30", "TWOS, THREES", "MENS, OPEN"})
    void refusesInvalidValues(String valid, String invalid) throws Exception {
        create("ana", event("TWOS", "MENS", null).replace(valid, invalid)).andExpect(status().isBadRequest());
    }

    @Test
    void refusesANameThatIsTooLong() throws Exception {
        String event = event("TWOS", "MENS", null);

        create("ana", event.replace("Sunset", "x".repeat(81))).andExpect(status().isBadRequest());
        create("ana", event.replace("Sunset", "x".repeat(80))).andExpect(status().isCreated());
    }

    @Test
    void listsTheLatestDateFirst() throws Exception {
        String event = event("TWOS", "MENS", null);
        create("ana", event.replace("Sunset", "June").replace("2027-05", "2027-06"));
        create("ana", event.replace("Sunset", "zebra"));
        create("ana", event.replace("Sunset", "Apple"));
        create("ana", event.replace("Sunset", "July").replace("2027-05", "2027-07"));

        list("ana").andExpect(jsonPath("$[*].name", contains("July", "June", "Apple", "zebra")));
    }

    @Test
    void changesAnEvent() throws Exception {
        String id = createFor("ana");

        as("ana", put(PATH + "/" + id), event("FOURS", "MENS", null).replace("Sunset", "Sunrise"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        list("ana")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Sunrise"))
                .andExpect(jsonPath("$[0].teamSize").value(4))
                .andExpect(jsonPath("$[0].coedMix").isEmpty());
    }

    @Test
    void removesAnEvent() throws Exception {
        String id = createFor("ana");

        as("ana", delete(PATH + "/" + id)).andExpect(status().isNoContent());

        list("ana").andExpect(jsonPath("$", empty()));
        as("ana", delete(PATH + "/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void letsOnlyTheOrganizerSeeOrChangeAnEvent() throws Exception {
        String id = createFor("ana");

        list("ben").andExpect(jsonPath("$", empty()));
        as("ben", put(PATH + "/" + id), event("FOURS", "MENS", null)).andExpect(status().isNotFound());
        as("ben", delete(PATH + "/" + id)).andExpect(status().isNotFound());

        list("ana").andExpect(jsonPath("$[0].format").value("TWOS"));
    }

    @Test
    void needsSignIn() throws Exception {
        String event = PATH + "/" + UUID.randomUUID();

        mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(PATH)).andExpect(status().isUnauthorized());
        mockMvc.perform(put(event)).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(event)).andExpect(status().isUnauthorized());
    }

    private static String event(String format, String division, String mix) {
        return """
                {"type": "TOURNAMENT", "name": " Sunset ", "startsOn": "2027-05-01",
                 "format": "%s", "division": "%s", "coedMix": %s}""".formatted(format, division, mix);
    }

    /** Creates a coed 2s event and returns its ID. */
    private String createFor(String organizer) throws Exception {
        String created = create(organizer, event("TWOS", "COED", null))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(created, "$.id");
    }

    private ResultActions create(String organizer, String event) throws Exception {
        return as(organizer, post(PATH), event);
    }

    private ResultActions list(String organizer) throws Exception {
        return as(organizer, get(PATH)).andExpect(status().isOk());
    }

    private ResultActions as(String organizer, MockHttpServletRequestBuilder request, String body) throws Exception {
        return as(organizer, request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions as(String organizer, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt().jwt(token -> token.subject(organizer))));
    }
}
