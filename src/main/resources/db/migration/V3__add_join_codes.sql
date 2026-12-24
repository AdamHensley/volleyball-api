-- Eight characters without vowels, so that codes don't spell words, or look-alikes such as 0 and O.
-- That's 378 billion codes. The bytes come from a version 4 UUID, which Postgres fills from its secure
-- random source. Bytes 6 and 8 are skipped because they hold the version and variant.
CREATE FUNCTION new_join_code() RETURNS text LANGUAGE sql VOLATILE AS $$
    WITH random AS MATERIALIZED (SELECT uuid_send(gen_random_uuid()) AS bytes)
    SELECT string_agg(substr('BCDFGHJKMNPQRSTVWXYZ23456789', 1 + get_byte(bytes, i) % 28, 1), '')
    FROM random, unnest(ARRAY[0, 1, 2, 3, 4, 5, 9, 10]) AS i
$$;

-- Anyone with the code can see the event. Existing events each get their own.
ALTER TABLE competitions ADD COLUMN join_code text NOT NULL UNIQUE DEFAULT new_join_code();
