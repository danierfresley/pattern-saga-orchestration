CREATE TABLE processed_compensation_commands (
    transaction_id UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL
);
