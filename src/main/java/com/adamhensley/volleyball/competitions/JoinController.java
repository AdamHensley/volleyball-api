package com.adamhensley.volleyball.competitions;

import com.adamhensley.volleyball.brackets.BracketRepository;
import com.adamhensley.volleyball.brackets.PublishedBracket;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Opens an event for players and spectators, who have its code but no account. */
@RestController
@RequestMapping(path = "/api/v1/join", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Competitions")
public class JoinController {

    private final CompetitionRepository competitions;

    private final BracketRepository brackets;

    JoinController(CompetitionRepository competitions, BracketRepository brackets) {
        this.competitions = competitions;
        this.brackets = brackets;
    }

    @GetMapping("/{code}")
    @Operation(
            operationId = "joinCompetition",
            summary = "The event with this code",
            description = "Needs no sign-in. Ignores case, spaces and dashes in the code.")
    @ApiResponse(responseCode = "200", description = "The event", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No such code, or the event is over", content = @Content)
    public Competition joinCompetition(@PathVariable String code) {
        return find(code);
    }

    @GetMapping("/{code}/players")
    @Operation(
            operationId = "listJoinedCompetitionPlayers",
            summary = "The names of the players in the event with this code",
            description = "Everyone the organizer has put on a team, by name. Needs no sign-in, and doesn't say who is"
                    + " on which team.")
    @ApiResponse(responseCode = "200", description = "The players", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "No such code, or the event is over", content = @Content)
    public List<ListedPlayer> listPlayers(@PathVariable String code) {
        return competitions.findPlayers(find(code).id());
    }

    @GetMapping("/{code}/bracket")
    @Operation(
            operationId = "getJoinedCompetitionBracket",
            summary = "The bracket and teams of the event with this code",
            description = "Needs no sign-in. Says who is on each team, which the organizer agrees to by publishing"
                    + " the bracket.")
    @ApiResponse(responseCode = "200", description = "The bracket and teams", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "204", description = "The organizer hasn't published a bracket", content = @Content)
    @ApiResponse(responseCode = "404", description = "No such code, or the event is over", content = @Content)
    public ResponseEntity<PublishedBracket> getBracket(@PathVariable String code) {
        return brackets.findPublished(find(code).id())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    private Competition find(String code) {
        String plainCode = code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        return competitions
                .findByJoinCode(plainCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
