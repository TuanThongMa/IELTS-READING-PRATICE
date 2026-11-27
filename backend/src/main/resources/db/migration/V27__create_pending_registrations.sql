CREATE TABLE pending_registrations (
    email_normalized varchar(254) PRIMARY KEY,
    challenge_id uuid NOT NULL UNIQUE,
    email varchar(254) NOT NULL,
    display_name varchar(100) NOT NULL,
    password_hash text NOT NULL,
    code_hash text NOT NULL,
    failed_attempts smallint NOT NULL DEFAULT 0 CHECK (failed_attempts BETWEEN 0 AND 5),
    resend_after timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL
);

CREATE INDEX ix_pending_registrations_expiry ON pending_registrations (expires_at);
