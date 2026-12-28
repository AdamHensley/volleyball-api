-- The clock time where the event is, and that place's time zone, such as America/Phoenix. Kept apart instead of as
-- one timestamptz, so that the time stays right if the zone's rules change. Existing events have neither.
ALTER TABLE competitions
    ADD COLUMN start_time time,
    ADD COLUMN time_zone  text,
    ADD CHECK ((start_time IS NULL) = (time_zone IS NULL));
