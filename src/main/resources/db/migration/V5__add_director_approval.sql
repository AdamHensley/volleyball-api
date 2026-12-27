-- Who may run events. A director is what the code calls an organizer.
CREATE TABLE director_access (
    -- Firebase account ID.
    account_id text PRIMARY KEY,
    -- EXISTING: had players or events before approval was needed. APPROVAL: approved by an admin.
    source     text        NOT NULL CHECK (source IN ('EXISTING', 'APPROVAL')),
    granted_at timestamptz NOT NULL DEFAULT now(),
    -- Empty if the access has no end.
    ends_at    timestamptz
);

-- One per person. The name and email are the ones they asked with, so that an admin can tell who it is.
CREATE TABLE director_requests (
    account_id   text PRIMARY KEY,
    name         text        NOT NULL,
    email        text        NOT NULL,
    status       text        NOT NULL DEFAULT 'WAITING' CHECK (status IN ('WAITING', 'APPROVED', 'DECLINED')),
    requested_at timestamptz NOT NULL DEFAULT now()
);

-- Nobody loses what they already use.
INSERT INTO director_access (account_id, source)
SELECT organizer_id, 'EXISTING' FROM players
UNION
SELECT organizer_id, 'EXISTING' FROM competitions;
