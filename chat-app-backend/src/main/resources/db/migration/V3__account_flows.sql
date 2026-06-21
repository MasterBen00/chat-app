-- =====================================================================
-- V3: email verification + password reset
-- =====================================================================

ALTER TABLE users ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT false;

-- One-time, single-use, hashed tokens for email verification and password reset.
CREATE TABLE account_tokens (
    id         UUID         PRIMARY KEY,
    user_id    UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(64)  NOT NULL,
    type       VARCHAR(20)  NOT NULL CHECK (type IN ('VERIFY_EMAIL', 'PASSWORD_RESET')),
    expires_at TIMESTAMPTZ  NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_account_tokens_hash ON account_tokens (token_hash);
CREATE INDEX ix_account_tokens_user ON account_tokens (user_id);
