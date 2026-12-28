-- The company or club a director runs events as. Anyone with an event's code can see it.
CREATE TABLE director_companies (
    -- Firebase account ID. Not a reference to director_access, because admins are directors without a row there.
    account_id text PRIMARY KEY,
    name       varchar(80) NOT NULL CHECK (name <> '')
);
