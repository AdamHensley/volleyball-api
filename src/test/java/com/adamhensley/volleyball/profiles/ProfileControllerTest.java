package com.adamhensley.volleyball.profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

/** Ana and Ben are directors. Sam is a player. Runs against a real Postgres, and each test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Sql("/directors.sql")
class ProfileControllerTest {

    private static final String MINE = "/api/v1/me/profile";
    private static final String SAM = """
            {"firstName": "Samantha", "lastName": "Rivera", "nickname": "Sam", "city": "Phoenix", "state": "AZ",
             "gender": "WOMAN", "skillLevel": "BB", "searchable": true}""";
    private static final byte[] PHOTO = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

    @Autowired
    private MockMvc mockMvc;

    @Test
    void createsAndChangesAProfile() throws Exception {
        as("sam", get(MINE)).andExpect(status().isNotFound());

        save("sam", SAM.replace("Phoenix", " Phoenix "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Samantha “Sam” Rivera"))
                .andExpect(jsonPath("$.city").value("Phoenix"))
                .andExpect(jsonPath("$.photoId").doesNotExist());
        save("sam", SAM.replace("\"Sam\"", "\" \"").replace("Phoenix", "Tempe")).andExpect(status().isOk());

        as("sam", get(MINE))
                .andExpect(jsonPath("$.name").value("Samantha Rivera"))
                .andExpect(jsonPath("$.nickname").doesNotExist())
                .andExpect(jsonPath("$.city").value("Tempe"));
        as("alex", get(MINE)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @CsvSource({
        "Samantha, ''",
        "Rivera, ' '",
        "Rivera, abcdefghijklmnopqrstuvwxyzabcde",
        "\"Sam\", \"abcdefghijklmnop\"",
        "Phoenix, ''",
        "AZ, ZZ",
        "WOMAN, OTHER",
        "BB, D",
        "true, null"
    })
    void refusesInvalidProfiles(String valid, String invalid) throws Exception {
        save("sam", SAM.replace(valid, invalid)).andExpect(status().isBadRequest());
        as("sam", get(MINE)).andExpect(status().isNotFound());
    }

    @Test
    void theLongestNameFitsOnADirectorsList() throws Exception {
        save(
                        "sam",
                        SAM.replace("\"Sam\"", "\"" + "n".repeat(15) + "\"")
                                .replace("Samantha", "f".repeat(30))
                                .replace("Rivera", "l".repeat(30)))
                .andExpect(status().isOk());

        add("ana", findId("ana", "ffff")).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sam", "SAMAN", "riv", "rivera sam", "  sam   riv "})
    void directorsFindPlayersByTheStartOfAnyName(String name) throws Exception {
        save("sam", SAM);

        search("ana", name)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Samantha “Sam” Rivera"))
                .andExpect(jsonPath("$[0].city").value("Phoenix"))
                .andExpect(jsonPath("$[0].state").value("AZ"))
                .andExpect(jsonPath("$[0].skillLevel").value("BB"))
                .andExpect(jsonPath("$[0].onYourList").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"antha", "sam lee", "%%", "phoenix", "sam_"})
    void searchFindsNothingElse(String name) throws Exception {
        save("sam", SAM);

        search("ana", name).andExpect(jsonPath("$", empty()));
    }

    @Test
    void searchNeedsTwoCharactersAndFindsAtMostTwenty() throws Exception {
        for (int i = 0; i < 21; i++) {
            save("player" + i, SAM);
        }

        search("ana", "sam").andExpect(jsonPath("$", hasSize(20)));
        asJson("ana", post("/api/v1/profiles/search"), "{\"name\": \" s \"}").andExpect(status().isBadRequest());
        asJson("ana", post("/api/v1/profiles/search"), "{}").andExpect(status().isBadRequest());
    }

    @Test
    void searchNeverShowsPlayersThatADirectorTypedIn() throws Exception {
        asJson(
                        "ben",
                        post("/api/v1/players"),
                        "{\"name\": \"Sam Private\", \"gender\": \"MAN\", \"skillLevel\": \"B\"}")
                .andExpect(status().isCreated());

        search("ana", "sam").andExpect(jsonPath("$", empty()));
        search("ben", "sam").andExpect(jsonPath("$", empty()));
    }

    @Test
    void aPlayerCanStayOutOfSearch() throws Exception {
        save("sam", SAM);
        String id = findId("ana", "sam");
        savePhoto("sam", PHOTO);
        String photo = "/api/v1/profiles/photos/" + photoId("sam");
        add("ana", id);

        save("sam", SAM.replace("true", "false"));

        search("ana", "sam").andExpect(jsonPath("$", empty()));
        add("ben", id).andExpect(status().isNotFound());
        as("ben", get(photo)).andExpect(status().isNotFound());
        // Ana added Sam before.
        players("ana").andExpect(jsonPath("$[*].name", contains("Samantha “Sam” Rivera")));
        as("ana", get(photo)).andExpect(status().isOk());
    }

    @Test
    void addsAPlayerToOneDirectorsListOnce() throws Exception {
        save("sam", SAM);
        String id = findId("ana", "sam");

        String first = add("ana", id)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Samantha “Sam” Rivera"))
                .andExpect(jsonPath("$.hasProfile").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();
        add("ana", id).andExpect(status().isCreated()).andExpect(content().json(first));

        players("ana").andExpect(jsonPath("$", hasSize(1)));
        players("ben").andExpect(jsonPath("$", empty()));
        search("ana", "sam").andExpect(jsonPath("$[0].onYourList").value(true));
        search("ben", "sam").andExpect(jsonPath("$[0].onYourList").value(false));
    }

    @Test
    void theNameFollowsTheProfileAndTheSkillLevelIsTheDirectors() throws Exception {
        save("sam", SAM);
        String player = JsonPath.read(
                add("ana", findId("ana", "sam")).andReturn().getResponse().getContentAsString(), "$.id");

        asJson(
                        "ana",
                        put("/api/v1/players/" + player),
                        "{\"name\": \"Other\", \"gender\": \"MAN\", \"skillLevel\": \"A\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Samantha “Sam” Rivera"))
                .andExpect(jsonPath("$.gender").value("WOMAN"))
                .andExpect(jsonPath("$.skillLevel").value("A"));

        save("sam", SAM.replace("Rivera", "Lee").replace("BB", "C"));

        players("ana")
                .andExpect(jsonPath("$[0].name").value("Samantha “Sam” Lee"))
                .andExpect(jsonPath("$[0].skillLevel").value("A"));
    }

    @Test
    void deletingAProfileLeavesThePlayerOnTheList() throws Exception {
        save("sam", SAM);
        savePhoto("sam", PHOTO);
        add("ana", findId("ana", "sam")).andExpect(jsonPath("$.photoId").isNotEmpty());

        as("sam", delete(MINE)).andExpect(status().isNoContent());

        as("sam", delete(MINE)).andExpect(status().isNotFound());
        search("ana", "sam").andExpect(jsonPath("$", empty()));
        players("ana")
                .andExpect(jsonPath("$[0].name").value("Samantha “Sam” Rivera"))
                .andExpect(jsonPath("$[0].hasProfile").value(false))
                .andExpect(jsonPath("$[0].photoId").doesNotExist());
    }

    @Test
    void savesReplacesAndRemovesAPhoto() throws Exception {
        savePhoto("sam", PHOTO).andExpect(status().isNotFound());
        save("sam", SAM);

        savePhoto("sam", PHOTO).andExpect(status().isOk());
        String first = photoId("sam");
        as("sam", get(MINE + "/photo"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(PHOTO));
        as("ana", get("/api/v1/profiles/photos/" + first)).andExpect(content().bytes(PHOTO));

        savePhoto("sam", PHOTO).andExpect(status().isOk());
        assertThat(photoId("sam")).isNotEqualTo(first);
        as("ana", get("/api/v1/profiles/photos/" + first)).andExpect(status().isNotFound());

        as("sam", delete(MINE + "/photo")).andExpect(status().isNoContent());
        as("sam", get(MINE)).andExpect(jsonPath("$.photoId").doesNotExist());
        as("sam", get(MINE + "/photo")).andExpect(status().isNotFound());
    }

    @Test
    void refusesPhotosThatAreTooBigOrNotJpegs() throws Exception {
        save("sam", SAM);

        savePhoto("sam", Arrays.copyOf(PHOTO, MyProfileController.MAX_PHOTO_BYTES))
                .andExpect(status().isOk());
        savePhoto("sam", Arrays.copyOf(PHOTO, MyProfileController.MAX_PHOTO_BYTES + 1))
                .andExpect(status().isContentTooLarge());
        savePhoto("sam", "<svg/>".getBytes()).andExpect(status().isBadRequest());
        savePhoto("sam", new byte[0]).andExpect(status().isBadRequest());
    }

    @Test
    void listsThePlayersOwnEventsFromEveryDirector() throws Exception {
        save("sam", SAM);
        mine("sam").andExpect(jsonPath("$", empty()));
        String id = findId("ana", "sam");
        addToEvent("ana", id, "Past", "2020-05-01");
        addToEvent("ben", id, "Upcoming", "2099-05-01");
        asJson("ben", put("/api/v1/me/company"), "{\"name\": \"Sunset Co.\"}").andExpect(status().isOk());
        // On Ana's list, but not in this event.
        addEvent("ana", "Not mine", "2099-06-01");

        mine("sam")
                .andExpect(jsonPath("$[*].name", contains("Upcoming", "Past")))
                .andExpect(jsonPath("$[0].joinCode").isNotEmpty())
                .andExpect(jsonPath("$[0].companyName").value("Sunset Co."))
                .andExpect(jsonPath("$[1].joinCode").doesNotExist());
        mine("ana").andExpect(jsonPath("$", empty()));
    }

    @Test
    void onlyDirectorsFindAndAddPlayers() throws Exception {
        save("sam", SAM);
        savePhoto("sam", PHOTO);
        String id = findId("ana", "sam");

        search("sam", "sam").andExpect(status().isForbidden());
        add("sam", id).andExpect(status().isForbidden());
        as("sam", get("/api/v1/profiles/photos/" + photoId("sam"))).andExpect(status().isForbidden());
    }

    @Test
    void needsSignIn() throws Exception {
        for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[] {
            get(MINE),
            put(MINE),
            delete(MINE),
            get(MINE + "/photo"),
            put(MINE + "/photo"),
            delete(MINE + "/photo"),
            get("/api/v1/me/competitions"),
            post("/api/v1/profiles/search"),
            get("/api/v1/profiles/photos/00000000-0000-0000-0000-000000000000"),
            post("/api/v1/players/from-profile")
        }) {
            mockMvc.perform(request).andExpect(status().isUnauthorized());
        }
    }

    private void addToEvent(String director, String profileId, String name, String date) throws Exception {
        String player =
                JsonPath.read(add(director, profileId).andReturn().getResponse().getContentAsString(), "$.id");
        asJson(
                        director,
                        put("/api/v1/competitions/" + addEvent(director, name, date) + "/teams"),
                        "{\"teams\": [{\"playerIds\": [\"" + player + "\"]}]}")
                .andExpect(status().isOk());
    }

    private String addEvent(String director, String name, String date) throws Exception {
        String event = asJson(director, post("/api/v1/competitions"), """
                        {"type": "TOURNAMENT", "name": "%s", "startsOn": "%s", "format": "TWOS", "division": "WOMENS"}
                        """.formatted(name, date))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(event, "$.id");
    }

    private String findId(String director, String name) throws Exception {
        return JsonPath.read(search(director, name).andReturn().getResponse().getContentAsString(), "$[0].id");
    }

    private String photoId(String player) throws Exception {
        return JsonPath.read(as(player, get(MINE)).andReturn().getResponse().getContentAsString(), "$.photoId");
    }

    private ResultActions save(String player, String profile) throws Exception {
        return asJson(player, put(MINE), profile);
    }

    private ResultActions savePhoto(String player, byte[] photo) throws Exception {
        return as(player, put(MINE + "/photo").contentType(MediaType.IMAGE_JPEG).content(photo));
    }

    private ResultActions search(String director, String name) throws Exception {
        return asJson(director, post("/api/v1/profiles/search"), "{\"name\": \"" + name + "\"}");
    }

    private ResultActions add(String director, String profileId) throws Exception {
        return asJson(director, post("/api/v1/players/from-profile"), "{\"profileId\": \"" + profileId + "\"}");
    }

    private ResultActions players(String director) throws Exception {
        return as(director, get("/api/v1/players"));
    }

    private ResultActions mine(String player) throws Exception {
        return as(player, get("/api/v1/me/competitions")).andExpect(status().isOk());
    }

    private ResultActions asJson(String person, MockHttpServletRequestBuilder request, String body) throws Exception {
        return as(person, request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions as(String person, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt().jwt(token -> token.subject(person))));
    }
}
