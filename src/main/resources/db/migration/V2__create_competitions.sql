-- What the app calls an event. Leagues will be rows here too, so that they can share teams and matches.
CREATE TABLE competitions (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Firebase account ID of the organizer who runs it.
    organizer_id text        NOT NULL,
    type         text        NOT NULL CHECK (type IN ('TOURNAMENT')),
    name         varchar(80) NOT NULL CHECK (name <> ''),
    starts_on    date        NOT NULL,
    format       text        NOT NULL CHECK (format IN ('TWOS', 'FOURS')),
    division     text        NOT NULL CHECK (division IN ('MENS', 'WOMENS', 'COED')),
    -- Players of each gender on a coed team. Empty for the other divisions.
    coed_men     smallint CHECK (coed_men >= 1),
    coed_women   smallint CHECK (coed_women >= 1),
    created_at   timestamptz NOT NULL DEFAULT now(),
    CHECK ((division = 'COED') = (coed_men IS NOT NULL)),
    CHECK ((division = 'COED') = (coed_women IS NOT NULL)),
    CHECK (coed_men + coed_women = CASE format WHEN 'TWOS' THEN 2 WHEN 'FOURS' THEN 4 END)
);

CREATE INDEX competitions_organizer_id_idx ON competitions (organizer_id);
