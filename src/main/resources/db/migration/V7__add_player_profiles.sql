-- What a player says about themselves. It belongs to their account, unlike the rows in players, which belong
-- to the organizer who has them on their list.
CREATE TABLE player_profiles (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Firebase account ID.
    account_id  text        NOT NULL UNIQUE,
    -- Together with the nickname, these fit in players.name.
    first_name  varchar(30) NOT NULL CHECK (first_name <> ''),
    last_name   varchar(30) NOT NULL CHECK (last_name <> ''),
    nickname    varchar(15) CHECK (nickname <> ''),
    city        varchar(60) NOT NULL CHECK (city <> ''),
    -- Two-letter postal code.
    state       char(2)     NOT NULL,
    gender      text        NOT NULL CHECK (gender IN ('WOMAN', 'MAN')),
    skill_level text        NOT NULL CHECK (skill_level IN ('C', 'B', 'BB', 'A', 'AA', 'AAA')),
    -- Whether organizers can find it.
    searchable  boolean     NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now()
);

-- Apart from the profile, so that reading profiles doesn't read their photos.
CREATE TABLE player_photos (
    profile_id uuid PRIMARY KEY REFERENCES player_profiles ON DELETE CASCADE,
    -- New for every upload, so that browsers can keep a photo without showing an old one.
    id         uuid  NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    jpeg       bytea NOT NULL
);

-- Set when the organizer added the player from their profile. The name and gender then follow the profile.
-- Without the profile, the player stays on the list like one that the organizer typed in.
ALTER TABLE players ADD COLUMN profile_id uuid REFERENCES player_profiles ON DELETE SET NULL;
ALTER TABLE players ADD UNIQUE (organizer_id, profile_id);
CREATE INDEX players_profile_id_idx ON players (profile_id);
