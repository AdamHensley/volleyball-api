-- An event's teams, numbered from 1. A team can be empty while the organizer is still building it.
CREATE TABLE teams (
    competition_id uuid     NOT NULL REFERENCES competitions ON DELETE CASCADE,
    number         smallint NOT NULL CHECK (number >= 1),
    PRIMARY KEY (competition_id, number)
);

CREATE TABLE team_players (
    competition_id uuid     NOT NULL,
    team_number    smallint NOT NULL,
    player_id      uuid     NOT NULL REFERENCES players ON DELETE CASCADE,
    -- Nobody plays for two teams in the same event.
    PRIMARY KEY (competition_id, player_id),
    FOREIGN KEY (competition_id, team_number) REFERENCES teams ON DELETE CASCADE
);

CREATE INDEX team_players_player_id_idx ON team_players (player_id);
