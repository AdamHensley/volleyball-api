CREATE TABLE players (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Firebase account ID of the organizer whose list this player is on.
    organizer_id text        NOT NULL,
    name         varchar(80) NOT NULL CHECK (name <> ''),
    gender       text        NOT NULL CHECK (gender IN ('WOMAN', 'MAN')),
    skill_level  text        NOT NULL CHECK (skill_level IN ('C', 'B', 'BB', 'A', 'AA', 'AAA')),
    created_at   timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX players_organizer_id_idx ON players (organizer_id);
