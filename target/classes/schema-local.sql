-- H2 schema for the local profile (Flyway is disabled).
-- "value" is a reserved keyword in H2 — quoted as `"value"` to avoid parse errors.

CREATE TABLE IF NOT EXISTS example_requests (
    id         VARCHAR(36)  NOT NULL,
    user_id    VARCHAR(255) NOT NULL,
    "value"    INT          NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_example_requests_user_id ON example_requests (user_id);
