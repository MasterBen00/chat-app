-- =====================================================================
-- Messenger schema V1
-- Enums are modeled as VARCHAR + CHECK (not native PG ENUM types) so the
-- JPA @Enumerated(STRING) mapping round-trips without custom type casts.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- ---------------------------------------------------------------------
-- users
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id              UUID         PRIMARY KEY,
    email           VARCHAR(254) NOT NULL,
    username        VARCHAR(32)  NOT NULL,
    display_name    VARCHAR(80)  NOT NULL,
    profile_picture VARCHAR(512),
    password_hash   VARCHAR(100) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_users_email    ON users (lower(email));
CREATE UNIQUE INDEX ux_users_username ON users (lower(username));
CREATE INDEX ix_users_username_trgm     ON users USING gin (username gin_trgm_ops);
CREATE INDEX ix_users_display_name_trgm ON users USING gin (display_name gin_trgm_ops);

-- ---------------------------------------------------------------------
-- conversations
-- ---------------------------------------------------------------------
CREATE TABLE conversations (
    id          UUID         PRIMARY KEY,
    type        VARCHAR(20)  NOT NULL CHECK (type IN ('DIRECT', 'GROUP')),
    name        VARCHAR(120),
    description VARCHAR(500),
    avatar      VARCHAR(512),
    created_by  UUID         NOT NULL REFERENCES users(id),
    direct_key  VARCHAR(73),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_conversations_direct_key
    ON conversations (direct_key) WHERE direct_key IS NOT NULL;

-- ---------------------------------------------------------------------
-- conversation_members (membership + read/delivery watermarks)
-- ---------------------------------------------------------------------
CREATE TABLE conversation_members (
    conversation_id           UUID        NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    user_id                   UUID        NOT NULL REFERENCES users(id),
    role                      VARCHAR(20) NOT NULL DEFAULT 'MEMBER'
                                          CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    last_read_message_id      BIGINT,
    last_delivered_message_id BIGINT,
    muted                     BOOLEAN     NOT NULL DEFAULT false,
    joined_at                 TIMESTAMPTZ NOT NULL DEFAULT now(),
    left_at                   TIMESTAMPTZ,
    PRIMARY KEY (conversation_id, user_id)
);

CREATE INDEX ix_members_user ON conversation_members (user_id) WHERE left_at IS NULL;

-- ---------------------------------------------------------------------
-- messages (hot, append-heavy table)
-- ---------------------------------------------------------------------
CREATE TABLE messages (
    id                BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversation_id   UUID         NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id         UUID         NOT NULL REFERENCES users(id),
    message_type      VARCHAR(20)  NOT NULL DEFAULT 'TEXT'
                                   CHECK (message_type IN ('TEXT', 'IMAGE', 'FILE', 'SYSTEM')),
    content           TEXT,
    client_message_id UUID         NOT NULL,
    reply_to_id       BIGINT       REFERENCES messages(id),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    edited_at         TIMESTAMPTZ,
    deleted_at        TIMESTAMPTZ
);

CREATE INDEX ix_messages_conv_id_desc ON messages (conversation_id, id DESC);
CREATE UNIQUE INDEX ux_messages_client_id ON messages (conversation_id, client_message_id);
CREATE INDEX ix_messages_content_fts
    ON messages USING gin (to_tsvector('simple', content)) WHERE deleted_at IS NULL;
CREATE INDEX brin_messages_created_at ON messages USING brin (created_at);

-- ---------------------------------------------------------------------
-- attachments
-- ---------------------------------------------------------------------
CREATE TABLE attachments (
    id            UUID         PRIMARY KEY,
    message_id    BIGINT       REFERENCES messages(id) ON DELETE CASCADE,
    owner_id      UUID         NOT NULL REFERENCES users(id),
    storage_key   VARCHAR(512) NOT NULL,
    file_name     VARCHAR(255) NOT NULL,
    content_type  VARCHAR(120) NOT NULL,
    size_bytes    BIGINT       NOT NULL,
    width         INT,
    height        INT,
    thumbnail_key VARCHAR(512),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_attachments_message ON attachments (message_id);

-- ---------------------------------------------------------------------
-- user_blocks
-- ---------------------------------------------------------------------
CREATE TABLE user_blocks (
    blocker_id UUID        NOT NULL REFERENCES users(id),
    blocked_id UUID        NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE INDEX ix_blocks_blocked ON user_blocks (blocked_id);

-- ---------------------------------------------------------------------
-- refresh_tokens (rotating; stored hashed)
-- ---------------------------------------------------------------------
CREATE TABLE refresh_tokens (
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL,
    device_info VARCHAR(255),
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_refresh_token_hash ON refresh_tokens (token_hash);
CREATE INDEX ix_refresh_user ON refresh_tokens (user_id) WHERE revoked_at IS NULL;
