CREATE TABLE IF NOT EXISTS example_requests (
    id          VARCHAR(36)  NOT NULL,
    user_id     VARCHAR(255) NOT NULL,
    value       INT          NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_example_requests_user_id ON example_requests (user_id);
