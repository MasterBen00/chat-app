-- =====================================================================
-- V2: push notification device tokens + call history
-- =====================================================================

-- ---------------------------------------------------------------------
-- device_tokens: FCM/APNs registration tokens per user device
-- ---------------------------------------------------------------------
CREATE TABLE device_tokens (
    id           UUID         PRIMARY KEY,
    user_id      UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token        VARCHAR(512) NOT NULL,
    platform     VARCHAR(20)  NOT NULL CHECK (platform IN ('WEB', 'ANDROID', 'IOS')),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_seen_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_device_tokens_token ON device_tokens (token);
CREATE INDEX ix_device_tokens_user ON device_tokens (user_id);

-- ---------------------------------------------------------------------
-- calls: one row per call, for history + missed-call records
-- ---------------------------------------------------------------------
CREATE TABLE calls (
    id              UUID        PRIMARY KEY,          -- client-generated callId
    conversation_id UUID        NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    caller_id       UUID        NOT NULL REFERENCES users(id),
    callee_id       UUID        NOT NULL REFERENCES users(id),
    media           VARCHAR(20) NOT NULL CHECK (media IN ('AUDIO', 'VIDEO')),
    status          VARCHAR(20) NOT NULL
                                CHECK (status IN ('RINGING', 'ANSWERED', 'ENDED', 'MISSED', 'DECLINED')),
    started_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    answered_at     TIMESTAMPTZ,
    ended_at        TIMESTAMPTZ
);

CREATE INDEX ix_calls_conversation ON calls (conversation_id, started_at DESC);
CREATE INDEX ix_calls_caller ON calls (caller_id);
CREATE INDEX ix_calls_callee ON calls (callee_id);

-- ---------------------------------------------------------------------
-- messages: allow the CALL type (call-log entries in the timeline)
-- ---------------------------------------------------------------------
ALTER TABLE messages DROP CONSTRAINT IF EXISTS messages_message_type_check;
ALTER TABLE messages ADD CONSTRAINT messages_message_type_check
    CHECK (message_type IN ('TEXT', 'IMAGE', 'FILE', 'SYSTEM', 'CALL'));
