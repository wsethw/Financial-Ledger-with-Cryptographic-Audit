CREATE SCHEMA IF NOT EXISTS ledger;

CREATE TABLE IF NOT EXISTS ledger.accounts (
    id UUID PRIMARY KEY,
    balance NUMERIC(19,4) NOT NULL CHECK (balance >= 0),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_ledger_accounts_id ON ledger.accounts (id);

CREATE TABLE IF NOT EXISTS ledger.transactions (
    id UUID PRIMARY KEY,
    transaction_type VARCHAR(16) NOT NULL CHECK (transaction_type IN ('CREDIT', 'DEBIT', 'TRANSFER')),
    from_account_id UUID NULL REFERENCES ledger.accounts (id),
    to_account_id UUID NULL REFERENCES ledger.accounts (id),
    amount NUMERIC(19,4) NOT NULL CHECK (amount > 0),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED')),
    idempotency_key VARCHAR(128) NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ NULL,
    failure_reason VARCHAR(255) NULL,
    request_id VARCHAR(64) NULL,
    CONSTRAINT chk_transaction_parties CHECK (from_account_id IS NOT NULL OR to_account_id IS NOT NULL),
    CONSTRAINT chk_transaction_distinct_accounts CHECK (from_account_id IS NULL OR to_account_id IS NULL OR from_account_id <> to_account_id)
);

ALTER TABLE ledger.transactions ADD COLUMN IF NOT EXISTS transaction_type VARCHAR(16);
ALTER TABLE ledger.transactions ADD COLUMN IF NOT EXISTS completed_at TIMESTAMPTZ NULL;
ALTER TABLE ledger.transactions ADD COLUMN IF NOT EXISTS failure_reason VARCHAR(255) NULL;
ALTER TABLE ledger.transactions ADD COLUMN IF NOT EXISTS request_id VARCHAR(64) NULL;
UPDATE ledger.transactions
SET transaction_type = CASE
    WHEN from_account_id IS NOT NULL AND to_account_id IS NOT NULL THEN 'TRANSFER'
    WHEN from_account_id IS NOT NULL THEN 'DEBIT'
    ELSE 'CREDIT'
END
WHERE transaction_type IS NULL;
ALTER TABLE ledger.transactions ALTER COLUMN transaction_type SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_ledger_transactions_idempotency_key
    ON ledger.transactions (idempotency_key)
    WHERE idempotency_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_ledger_transactions_created_at ON ledger.transactions (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ledger_transactions_request_id ON ledger.transactions (request_id);

CREATE TABLE IF NOT EXISTS ledger.ledger_entries (
    id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL REFERENCES ledger.transactions (id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES ledger.accounts (id),
    entry_type VARCHAR(16) NOT NULL CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    amount NUMERIC(19,4) NOT NULL CHECK (amount > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ledger_entries_transaction_id ON ledger.ledger_entries (transaction_id);
CREATE INDEX IF NOT EXISTS idx_ledger_entries_account_id ON ledger.ledger_entries (account_id);

CREATE TABLE IF NOT EXISTS ledger.merkle_audit (
    block_id BIGSERIAL PRIMARY KEY,
    transaction_count INTEGER NOT NULL CHECK (transaction_count > 0),
    node_count INTEGER NOT NULL DEFAULT 1 CHECK (node_count > 0),
    merkle_root CHAR(64) NOT NULL,
    hash_algorithm VARCHAR(16) NOT NULL DEFAULT 'SHA-256',
    started_at TIMESTAMPTZ NOT NULL,
    closed_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE ledger.merkle_audit ADD COLUMN IF NOT EXISTS node_count INTEGER NOT NULL DEFAULT 1;
ALTER TABLE ledger.merkle_audit ADD COLUMN IF NOT EXISTS hash_algorithm VARCHAR(16) NOT NULL DEFAULT 'SHA-256';
CREATE INDEX IF NOT EXISTS idx_ledger_merkle_audit_created_at ON ledger.merkle_audit (created_at DESC);

CREATE TABLE IF NOT EXISTS ledger.merkle_nodes (
    id BIGSERIAL PRIMARY KEY,
    block_id BIGINT NOT NULL REFERENCES ledger.merkle_audit (block_id) ON DELETE CASCADE,
    level INTEGER NOT NULL CHECK (level >= 0),
    node_index INTEGER NOT NULL CHECK (node_index >= 0),
    hash CHAR(64) NOT NULL,
    left_hash CHAR(64) NULL,
    right_hash CHAR(64) NULL,
    transaction_id UUID NULL,
    payload_json JSONB NULL,
    is_leaf BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_ledger_merkle_nodes_block_level_index
    ON ledger.merkle_nodes (block_id, level, node_index);

INSERT INTO ledger.accounts (id, balance, version)
VALUES
    ('11111111-1111-1111-1111-111111111111', 1000.0000, 0),
    ('22222222-2222-2222-2222-222222222222', 500.0000, 0),
    ('33333333-3333-3333-3333-333333333333', 250.0000, 0)
ON CONFLICT (id) DO NOTHING;
