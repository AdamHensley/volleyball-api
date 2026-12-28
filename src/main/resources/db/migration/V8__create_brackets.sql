-- An event's bracket. Only its organizer sees it until it's published.
CREATE TABLE brackets (
    competition_id uuid PRIMARY KEY REFERENCES competitions ON DELETE CASCADE,
    elimination    text    NOT NULL CHECK (elimination IN ('SINGLE', 'DOUBLE')),
    published      boolean NOT NULL DEFAULT false
);

-- The first round, from top to bottom. Slots 1 and 2 play each other, then 3 and 4, and so on. The number of slots
-- is a power of two, and the later rounds follow from it.
CREATE TABLE bracket_slots (
    competition_id uuid     NOT NULL REFERENCES brackets ON DELETE CASCADE,
    slot           smallint NOT NULL CHECK (slot >= 1),
    -- Empty when the other team in the match has a bye.
    team_number    smallint,
    PRIMARY KEY (competition_id, slot),
    -- Nobody plays in two places.
    UNIQUE (competition_id, team_number),
    FOREIGN KEY (competition_id, team_number) REFERENCES teams ON DELETE CASCADE
);
