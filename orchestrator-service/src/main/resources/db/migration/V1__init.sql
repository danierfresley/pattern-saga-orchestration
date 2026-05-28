CREATE TABLE customers (
    id UUID PRIMARY KEY,
    document_type VARCHAR(16) NOT NULL,
    document_number VARCHAR(64) NOT NULL,
    country_calling_code VARCHAR(8) NOT NULL,
    phone_number VARCHAR(32) NOT NULL,
    email VARCHAR(255) NOT NULL,
    first_name VARCHAR(128) NOT NULL,
    second_name VARCHAR(128),
    first_surname VARCHAR(128) NOT NULL,
    second_surname VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    client_transaction_id VARCHAR(128) NOT NULL,
    customer_id UUID NOT NULL REFERENCES customers (id),
    amount_cents BIGINT NOT NULL,
    currency_code VARCHAR(3) NOT NULL,
    country_code VARCHAR(2) NOT NULL,
    payment_method_id VARCHAR(64) NOT NULL,
    webhook_url TEXT NOT NULL,
    redirect_url TEXT NOT NULL,
    description TEXT,
    expiration_time TIMESTAMPTZ,
    status VARCHAR(32) NOT NULL,
    provider_reference VARCHAR(128),
    processing_date TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_client_transaction_id UNIQUE (client_transaction_id)
);

CREATE INDEX idx_transactions_status ON transactions (status);
CREATE INDEX idx_transactions_processing_date ON transactions (processing_date);
