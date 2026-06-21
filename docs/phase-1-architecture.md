# Messenger Application — Phase 1: Architecture, ERD, Schema, API & Folder Structure

> **Scope of Phase 1 (this document):** System architecture & decisions, ERD, full
> PostgreSQL schema with indexes, REST + WebSocket API contracts (DTOs, validation,
> examples), and the backend/frontend folder structures. No application code yet —
> code begins in Phase 2.

---

## 0. Reconciling the Spec with the Existing Scaffold

The repository already contains two scaffolds. I am building **on top of them** rather than
regenerating, because they are clean, current, and discarding them would be wasteful.

| Area | Spec asked for | On disk | Decision |
|------|----------------|---------|----------|
| Backend build tool | Maven | **Gradle** (Spring Boot 4.1.0 plugin) | **Keep Gradle.** It is already wired to Boot 4.1 + Java 25 toolchain and is functionally equivalent. Converting to Maven would throw away a working build for no benefit. The dependency list below is given in Gradle form; a Maven equivalent is mechanical if ever required. |
| Web base package | — | `com.developer.chatappbackend` | **Keep it.** All Phase 2 code lives under `com.developer.chatappbackend.*`. |
| Web styling | Tailwind CSS | not installed | Add in Phase 4 (`tailwindcss`, `@tailwindcss/vite`). |
| HTTP / realtime client | Axios, VueUse | not installed | Add in Phase 4 (`axios`, `@vueuse/core`, plus `@stomp/stompjs` for WebSocket). |
| Web stack | Vue 3 / TS / Vite / Pinia / Router | Vue 3.5 / TS 6 / Vite 8 / Pinia 3 / Router 5 | Matches — no change. |

Everything else in the requested stack (Spring Security, Data JPA, WebSocket, PostgreSQL,
Redis, JWT, Lombok, MapStruct, Flyway, Testcontainers, JUnit 5, Docker) is adopted as
specified.

---

## 1. Architecture Overview

### 1.1 High-level topology

```
                         ┌──────────────────────────────────────────────┐
                         │                  Browser (SPA)                │
                         │  Vue 3 + Pinia + Vue Router + Tailwind        │
                         │  Axios (REST)        STOMP/SockJS (WS)        │
                         └───────────────┬───────────────┬──────────────┘
                              HTTPS/REST  │               │ WSS (STOMP)
                                          ▼               ▼
                         ┌──────────────────────────────────────────────┐
                         │            Spring Boot 4.1 (Java 25)          │
                         │                                               │
                         │  Controller ─► Service ─► Repository ─► JPA   │
                         │       ▲             │            │            │
                         │   Security      WebSocket     MapStruct       │
                         │   (JWT filter)  (STOMP)       DTO mapping     │
                         └───────┬───────────────┬───────────────┬──────┘
                                 │               │               │
                       ┌─────────▼───┐   ┌───────▼────────┐  ┌───▼─────────┐
                       │ PostgreSQL  │   │     Redis      │  │ Local FS /  │
                       │ (durable    │   │ presence,      │  │ S3 (future) │
                       │  store)     │   │ typing TTL,    │  │ via Storage │
                       │             │   │ sessions,      │  │ Service     │
                       │             │   │ pub/sub (ph.7) │  │ abstraction │
                       └─────────────┘   └────────────────┘  └─────────────┘
```

### 1.2 Layered (Clean) backend architecture

Dependencies point **inward**: `controller → service → repository → entity`. Web concerns
(HTTP, WebSocket, JSON) never leak into services; persistence concerns (JPA) never leak into
controllers. DTOs are the boundary contract; entities never cross the controller boundary.

```
HTTP / WS  ─►  Controller / WS handler   (transport, auth principal, DTO in/out)
                     │  DTOs
                     ▼
               Service / UseCase          (business rules, transactions, authorization)
                     │  Entities + domain
                     ▼
               Repository (Spring Data)    (persistence, queries, projections)
                     │
                     ▼
               Entity (JPA) ◄─ MapStruct ─► DTO
```

### 1.3 Key architectural decisions (and why)

1. **STOMP over WebSocket (not raw WS).** Spring's STOMP support gives us destinations
   (`/topic`, `/user/queue`), subscription management, per-user queues, and a pluggable
   broker. Today we use the **simple in-memory broker**; Phase 7 swaps in a Redis-backed
   relay **without changing controllers or the frontend** — the destinations stay identical.
   This is the single most important scalability seam.

2. **Redis for ephemeral, high-churn state only.** Presence, typing indicators, and the
   WebSocket-session → user mapping live in Redis (typing keys use **TTL auto-expiry** so a
   dropped client never leaves a stuck "typing…"). Durable data (messages, membership, read
   watermarks) lives in PostgreSQL. This keeps Postgres write load bounded and makes presence
   horizontally shardable.

3. **Read state as a per-member watermark, not per-message rows.** Storing one
   `MessageRead` row per (message × recipient) is `O(messages × members)` and explodes at
   millions of messages. Instead each `conversation_members` row carries
   `last_read_message_id` and `last_delivered_message_id`. Unread count becomes a single
   indexed `COUNT(*) WHERE id > last_read_message_id`, and "seen" is a watermark comparison.
   This is the chosen efficient schema (see §3.4) and the primary defense against N+1.

4. **Keyset (cursor) pagination for messages, not OFFSET.** `WHERE conversation_id = ? AND
   id < ? ORDER BY id DESC LIMIT n` stays `O(n)` regardless of how deep you scroll —
   essential for infinite scroll over millions of rows. OFFSET pagination degrades linearly.

5. **BIGINT identity PK for `messages`, UUID for everything else.** Messages are the
   hot, append-heavy, range-scanned table — a monotonically increasing `BIGINT` gives compact
   indexes, natural chronological ordering, and clean keyset cursors. Users/conversations are
   referenced in URLs and benefit from non-enumerable **UUIDv7** (time-ordered, index-friendly).

6. **Access + refresh token split with refresh rotation.** Short-lived JWT access token
   (15 min, stateless) + long-lived **rotating** refresh token (7 days) persisted *hashed* in
   `refresh_tokens` for revocation and reuse-detection. Logout and "log out everywhere" become
   possible without making access tokens stateful.

7. **Storage behind a `StorageService` port.** Controllers/services depend on the interface;
   `LocalStorageService` is the Phase-5 adapter, `S3StorageService` is the Phase-7 adapter.
   Swapping is a config flip, not a code change (hexagonal port/adapter).

8. **Soft delete for messages.** `deleted_at` preserves history, audit, and conversation
   integrity ("This message was deleted"), and lets us emit `MESSAGE_DELETED` without breaking
   reply chains.

9. **Idempotent sends.** Each outgoing message carries a client-generated `client_message_id`
   (unique per conversation). Retries after a flaky network won't duplicate messages.

---

## 2. ERD

```mermaid
erDiagram
    USERS ||--o{ CONVERSATION_MEMBERS : "joins"
    USERS ||--o{ MESSAGES : "sends"
    USERS ||--o{ USER_BLOCKS : "blocker"
    USERS ||--o{ USER_BLOCKS : "blocked"
    USERS ||--o{ REFRESH_TOKENS : "owns"
    USERS ||--o{ CONVERSATIONS : "created_by"

    CONVERSATIONS ||--o{ CONVERSATION_MEMBERS : "has"
    CONVERSATIONS ||--o{ MESSAGES : "contains"

    MESSAGES ||--o{ ATTACHMENTS : "has"
    MESSAGES ||--o{ MESSAGES : "reply_to"

    CONVERSATION_MEMBERS }o--|| MESSAGES : "last_read_message_id"

    USERS {
        uuid id PK
        varchar email UK
        varchar username UK
        varchar display_name
        varchar profile_picture
        varchar password_hash
        timestamptz created_at
        timestamptz updated_at
    }

    CONVERSATIONS {
        uuid id PK
        varchar type "DIRECT | GROUP"
        varchar name "null for DIRECT"
        varchar description
        varchar avatar
        uuid created_by FK
        varchar direct_key UK "sorted user pair, null for GROUP"
        timestamptz created_at
        timestamptz updated_at
    }

    CONVERSATION_MEMBERS {
        uuid conversation_id PK,FK
        uuid user_id PK,FK
        varchar role "OWNER | ADMIN | MEMBER"
        bigint last_read_message_id FK
        bigint last_delivered_message_id
        boolean muted
        timestamptz joined_at
        timestamptz left_at "null = active"
    }

    MESSAGES {
        bigint id PK
        uuid conversation_id FK
        uuid sender_id FK
        varchar message_type "TEXT | IMAGE | FILE | SYSTEM"
        text content
        uuid client_message_id "idempotency"
        bigint reply_to_id FK
        timestamptz created_at
        timestamptz edited_at
        timestamptz deleted_at
    }

    ATTACHMENTS {
        uuid id PK
        bigint message_id FK
        varchar storage_key
        varchar file_name
        varchar content_type
        bigint size_bytes
        int width
        int height
        varchar thumbnail_key
        timestamptz created_at
    }

    USER_BLOCKS {
        uuid blocker_id PK,FK
        uuid blocked_id PK,FK
        timestamptz created_at
    }

    REFRESH_TOKENS {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        varchar device_info
        timestamptz expires_at
        timestamptz revoked_at
        timestamptz created_at
    }
```

> `MessageRead` from the spec is **realized as the watermark columns on
> `CONVERSATION_MEMBERS`** (`last_read_message_id`, `last_delivered_message_id`) rather than a
> per-message table — see decision #3. A separate per-message read table is documented in §3.7
> as an optional add-on for "seen by Alice, Bob, …" detail in large groups.

---

## 3. Database Schema (PostgreSQL) — Flyway `V1__init.sql`

This is the canonical Phase-2 migration. UUIDs are **v7** (time-ordered) generated app-side;
`messages.id` is a Postgres identity column.

### 3.1 Extensions & enums

```sql
CREATE EXTENSION IF NOT EXISTS pg_trgm;   -- trigram index for user search

CREATE TYPE conversation_type AS ENUM ('DIRECT', 'GROUP');
CREATE TYPE member_role       AS ENUM ('OWNER', 'ADMIN', 'MEMBER');
CREATE TYPE message_type       AS ENUM ('TEXT', 'IMAGE', 'FILE', 'SYSTEM');
```

### 3.2 `users`

```sql
CREATE TABLE users (
    id              UUID         PRIMARY KEY,
    email           VARCHAR(254) NOT NULL,
    username        VARCHAR(32)  NOT NULL,
    display_name    VARCHAR(80)  NOT NULL,
    profile_picture VARCHAR(512),
    password_hash   VARCHAR(100) NOT NULL,        -- BCrypt = 60 chars; headroom
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_users_email    ON users (lower(email));
CREATE UNIQUE INDEX ux_users_username ON users (lower(username));
-- Fast "search users" by username/display name (ILIKE '%term%'):
CREATE INDEX ix_users_username_trgm     ON users USING gin (username gin_trgm_ops);
CREATE INDEX ix_users_display_name_trgm ON users USING gin (display_name gin_trgm_ops);
```

### 3.3 `conversations`

```sql
CREATE TABLE conversations (
    id          UUID              PRIMARY KEY,
    type        conversation_type NOT NULL,
    name        VARCHAR(120),
    description VARCHAR(500),
    avatar      VARCHAR(512),
    created_by  UUID              NOT NULL REFERENCES users(id),
    direct_key  VARCHAR(73),      -- 'uuidA:uuidB' sorted; NULL for groups
    created_at  TIMESTAMPTZ       NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ       NOT NULL DEFAULT now()
);

-- Guarantees at most ONE direct conversation per user pair (prevents dup 1-1 chats):
CREATE UNIQUE INDEX ux_conversations_direct_key
    ON conversations (direct_key) WHERE direct_key IS NOT NULL;
```

### 3.4 `conversation_members` (membership + read/delivery watermarks)

```sql
CREATE TABLE conversation_members (
    conversation_id           UUID        NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    user_id                   UUID        NOT NULL REFERENCES users(id),
    role                      member_role NOT NULL DEFAULT 'MEMBER',
    last_read_message_id      BIGINT,                       -- watermark: read receipts / unread
    last_delivered_message_id BIGINT,                       -- watermark: delivered receipts
    muted                     BOOLEAN     NOT NULL DEFAULT false,
    joined_at                 TIMESTAMPTZ NOT NULL DEFAULT now(),
    left_at                   TIMESTAMPTZ,                  -- NULL = active member
    PRIMARY KEY (conversation_id, user_id)
);

-- "List my conversations" ordered by recent activity:
CREATE INDEX ix_members_user ON conversation_members (user_id) WHERE left_at IS NULL;
```

### 3.5 `messages` (hot table)

```sql
CREATE TABLE messages (
    id                BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversation_id   UUID         NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id         UUID         NOT NULL REFERENCES users(id),
    message_type      message_type NOT NULL DEFAULT 'TEXT',
    content           TEXT,
    client_message_id UUID         NOT NULL,                 -- idempotency
    reply_to_id       BIGINT       REFERENCES messages(id),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    edited_at         TIMESTAMPTZ,
    deleted_at        TIMESTAMPTZ
);

-- Keyset pagination + history fetch (the single most important index):
CREATE INDEX ix_messages_conv_id_desc ON messages (conversation_id, id DESC);

-- Idempotent sends: a client retry can't create a duplicate:
CREATE UNIQUE INDEX ux_messages_client_id ON messages (conversation_id, client_message_id);

-- Full-text message search per conversation:
CREATE INDEX ix_messages_content_fts
    ON messages USING gin (to_tsvector('simple', content))
    WHERE deleted_at IS NULL;

-- Time-range scans on a huge table stay cheap (block-range index):
CREATE INDEX brin_messages_created_at ON messages USING brin (created_at);
```

**Unread count query (O(rows-unread), index-only):**

```sql
SELECT count(*)
FROM   messages m
WHERE  m.conversation_id = :cid
  AND  m.id  > COALESCE(:lastReadMessageId, 0)
  AND  m.sender_id <> :me
  AND  m.deleted_at IS NULL;
```

**Conversation list with unread counts, no N+1** (one round trip via lateral join):

```sql
SELECT c.id, lm.id AS last_msg_id, lm.content, lm.created_at,
       cm.last_read_message_id,
       (SELECT count(*) FROM messages m
         WHERE m.conversation_id = c.id
           AND m.id > COALESCE(cm.last_read_message_id, 0)
           AND m.sender_id <> :me AND m.deleted_at IS NULL) AS unread
FROM   conversation_members cm
JOIN   conversations c ON c.id = cm.conversation_id
LEFT   JOIN LATERAL (
         SELECT id, content, created_at FROM messages m2
         WHERE m2.conversation_id = c.id AND m2.deleted_at IS NULL
         ORDER BY m2.id DESC LIMIT 1
       ) lm ON true
WHERE  cm.user_id = :me AND cm.left_at IS NULL
ORDER BY lm.created_at DESC NULLS LAST;
```

### 3.6 `attachments`

```sql
CREATE TABLE attachments (
    id            UUID        PRIMARY KEY,
    message_id    BIGINT      NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    storage_key   VARCHAR(512) NOT NULL,     -- opaque key; resolved by StorageService
    file_name     VARCHAR(255) NOT NULL,
    content_type  VARCHAR(120) NOT NULL,
    size_bytes    BIGINT       NOT NULL,
    width         INT,                        -- images only
    height        INT,
    thumbnail_key VARCHAR(512),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_attachments_message ON attachments (message_id);
```

### 3.7 `user_blocks` & `refresh_tokens`

```sql
CREATE TABLE user_blocks (
    blocker_id UUID        NOT NULL REFERENCES users(id),
    blocked_id UUID        NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);
CREATE INDEX ix_blocks_blocked ON user_blocks (blocked_id);  -- "who blocked me?"

CREATE TABLE refresh_tokens (
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL,          -- SHA-256 hex of the opaque token
    device_info VARCHAR(255),
    expires_at  TIMESTAMPTZ NOT NULL,
    revoked_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_refresh_token_hash ON refresh_tokens (token_hash);
CREATE INDEX ix_refresh_user ON refresh_tokens (user_id) WHERE revoked_at IS NULL;
```

> **Optional per-message read detail (`message_reads`)** — only if a future requirement needs
> "seen by" avatars in big groups. Keep it bounded by writing **only** the recipient's latest
> read row (upsert on `(conversation_id, user_id)` storing `message_id`), which is just the
> watermark in §3.4. A true per-message fan-out table is intentionally avoided at this scale.

### 3.8 Index & scaling summary

| Table | Index | Purpose |
|-------|-------|---------|
| users | `ux_users_email`, `ux_users_username` | login / uniqueness |
| users | `gin trigram` on username & display_name | substring search |
| conversations | `ux_conversations_direct_key` (partial) | dedupe 1-1 chats |
| conversation_members | `ix_members_user` (partial active) | "my conversations" |
| messages | `(conversation_id, id DESC)` | keyset paging + history |
| messages | `ux_messages_client_id` | idempotent send |
| messages | `gin tsvector` (partial not-deleted) | message search |
| messages | `brin created_at` | cheap time-range on huge table |

**Future (Phase 7):** range-partition `messages` by `id` (or hash by `conversation_id`) once
the table approaches hundreds of millions of rows; the `(conversation_id, id DESC)` access
pattern partitions cleanly.

---

## 4. REST API Design

- **Base path:** `/api/v1`
- **Auth:** `Authorization: Bearer <accessToken>` on every endpoint except `/auth/register`,
  `/auth/login`, `/auth/refresh`.
- **Content type:** `application/json` (uploads use `multipart/form-data`).
- **IDs in path** are validated against the caller's membership/ownership on the server
  (prevents IDOR). Request bodies are explicit DTOs — entities are never bound directly
  (prevents mass assignment).

### 4.1 Standard error envelope (global exception handler)

```json
{
  "timestamp": "2026-06-18T10:15:30Z",
  "status": 403,
  "error": "FORBIDDEN",
  "code": "CONVERSATION_ACCESS_DENIED",
  "message": "You are not a member of this conversation.",
  "path": "/api/v1/conversations/2f.../messages",
  "fieldErrors": []
}
```

`code` is a stable machine-readable enum the frontend switches on; `message` is human text.
Validation failures return `400` with populated `fieldErrors: [{ field, message }]`.

### 4.2 Authentication APIs

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/auth/register` | public | Create account |
| POST | `/auth/login` | public | Obtain access + refresh tokens |
| POST | `/auth/refresh` | public (refresh token) | Rotate tokens |
| POST | `/auth/logout` | bearer | Revoke current refresh token |

**Register — request / validation:**

```json
{ "email": "alice@example.com", "username": "alice", "displayName": "Alice Wonder", "password": "S3cret!Pass" }
```

| Field | Rules |
|-------|-------|
| email | `@NotBlank @Email`, ≤254 |
| username | `@NotBlank`, `^[a-z0-9_]{3,32}$`, unique |
| displayName | `@NotBlank`, 1–80 |
| password | `@NotBlank`, 8–72, ≥1 letter & ≥1 digit |

**Login response (also returned by register/refresh):**

```json
{
  "accessToken": "eyJhbGciOi...",
  "refreshToken": "f1d2...opaque",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "user": { "id": "0190...", "username": "alice", "displayName": "Alice Wonder", "profilePicture": null }
}
```

- Access token = JWT, 15 min, claims `sub` (userId), `username`, `iat`, `exp`.
- Refresh token = opaque 256-bit random, 7 days, stored hashed; **rotated** on every refresh
  (old one revoked; reuse of a revoked token → revoke entire token family = theft response).

### 4.3 User APIs

| Method | Path | Description |
|--------|------|-------------|
| GET | `/users/me` | Current profile |
| PATCH | `/users/me` | Update `displayName` / `username` |
| POST | `/users/me/avatar` | Upload profile picture (multipart) |
| GET | `/users/{id}` | View a user's public profile |
| GET | `/users/search?q=&page=&size=` | Search by username/display name |
| POST | `/users/{id}/block` | Block user |
| DELETE | `/users/{id}/block` | Unblock user |
| GET | `/users/me/blocks` | List blocked users |

`UserSummaryResponse`: `{ id, username, displayName, profilePicture, online, lastSeen }`
(presence fields populated from Redis). Search is paginated (`Page<UserSummaryResponse>`).

### 4.4 Conversation APIs

| Method | Path | Description |
|--------|------|-------------|
| GET | `/conversations?cursor=&size=` | My conversations (with last message + unread) |
| POST | `/conversations/direct` | Open/create a 1-1 chat `{ "userId": "..." }` (idempotent) |
| POST | `/conversations/group` | Create group `{ name, description?, memberIds[] }` |
| GET | `/conversations/{id}` | Conversation details + members |
| PATCH | `/conversations/{id}` | Rename / change description (OWNER/ADMIN) |
| POST | `/conversations/{id}/avatar` | Change group avatar (multipart, OWNER/ADMIN) |
| POST | `/conversations/{id}/members` | Add member(s) `{ userIds[] }` (OWNER/ADMIN) |
| DELETE | `/conversations/{id}/members/{userId}` | Remove member (OWNER/ADMIN) |
| POST | `/conversations/{id}/leave` | Leave group |
| POST | `/conversations/{id}/read` | Advance read watermark `{ "messageId": 12345 }` |

`ConversationResponse`:

```json
{
  "id": "0190...", "type": "GROUP", "name": "Project X", "avatar": "/files/abc",
  "description": "Launch crew", "createdBy": "0190...",
  "members": [{ "userId": "0190...", "role": "OWNER", "displayName": "Alice", "online": true }],
  "lastMessage": { "id": 12345, "content": "ship it", "senderId": "0190...", "createdAt": "..." },
  "unreadCount": 3, "createdAt": "..."
}
```

### 4.5 Message APIs

| Method | Path | Description |
|--------|------|-------------|
| GET | `/conversations/{id}/messages?before=&limit=` | History, keyset by `before` (msg id), newest-first |
| POST | `/conversations/{id}/messages` | Send `{ clientMessageId, type, content?, attachmentIds?[], replyToId? }` |
| PATCH | `/messages/{id}` | Edit own message `{ content }` |
| DELETE | `/messages/{id}` | Soft-delete own message |
| GET | `/conversations/{id}/messages/search?q=&before=&limit=` | Full-text search in a conversation |
| POST | `/attachments` | Upload file → returns `attachmentId` to attach to a send (multipart) |

**Send request / validation:**

```json
{ "clientMessageId": "0190ab...", "type": "TEXT", "content": "Hello 👋", "replyToId": null, "attachmentIds": [] }
```

| Field | Rules |
|-------|-------|
| clientMessageId | `@NotNull` UUID (idempotency key) |
| type | enum `TEXT\|IMAGE\|FILE` (`SYSTEM` server-only) |
| content | required & 1–8000 for TEXT; optional caption otherwise |
| attachmentIds | required & non-empty for IMAGE/FILE; each must be owned & unattached |
| replyToId | optional; must reference a message in the same conversation |

**Message history response (page):**

```json
{
  "items": [
    { "id": 12345, "conversationId": "0190...", "senderId": "0190...", "type": "TEXT",
      "content": "Hello 👋", "replyTo": null, "attachments": [],
      "createdAt": "2026-06-18T10:00:00Z", "editedAt": null, "deletedAt": null }
  ],
  "nextCursor": 12290,
  "hasMore": true
}
```

Sending a message: server persists, then **broadcasts `MESSAGE_SENT`** over WebSocket to the
conversation topic (see §5). REST returns the created message so the sender gets it even if its
socket is momentarily down (reconciled by `clientMessageId`).

### 4.6 Cross-cutting policy

- **Rate limiting:** token-bucket (Bucket4j) keyed by userId — e.g. send ≤ 20 msg / 10 s,
  auth ≤ 5 / min / IP. Returns `429` with `Retry-After`.
- **CORS:** explicit allow-list of the web origin(s); credentials enabled for the SPA.
- **Method security:** `@PreAuthorize` on service methods for role checks
  (e.g. group admin operations) in addition to in-method membership checks.
- **Pagination defaults:** `size` default 20, max 100.

---

## 5. WebSocket Design (contract — implemented in Phase 3)

### 5.1 Transport & lifecycle

- **STOMP over SockJS** at endpoint `/ws`. SockJS gives transport fallback; native WS preferred.
- **Connection auth:** client sends the JWT access token in the STOMP `CONNECT` frame header
  `Authorization: Bearer <token>`. A `ChannelInterceptor` validates it and binds the
  authenticated `Principal` to the session. No token / invalid → `ERROR` frame + disconnect.
- **Heartbeat:** STOMP heartbeats `10000,10000` (client and server expect a beat every 10 s).
- **Reconnection (client):** exponential backoff with jitter (1s → 2s → 4s … cap 30s). On
  reconnect the client re-subscribes and calls `GET /conversations/{id}/messages?before=` to
  backfill anything missed while offline (REST is the source of truth; WS is the live feed).
- **Session registry:** on connect, `sessionId → userId` and `userId → {sessionIds}` are stored
  in Redis; on disconnect they're removed and presence is recomputed.

### 5.2 Destinations (topics & queues)

| Destination | Direction | Purpose |
|-------------|-----------|---------|
| `/app/conversations/{id}/typing` | client → server | publish typing start/stop |
| `/app/conversations/{id}/read` | client → server | advance read watermark live |
| `/topic/conversations/{id}` | server → subscribers | message + read + typing events for a conversation |
| `/user/queue/messages` | server → one user | events targeted to a single user (e.g. added to group) |
| `/topic/presence` | server → subscribers | online/offline broadcasts |

Subscriptions to `/topic/conversations/{id}` are **authorized** in a `SUBSCRIBE`
interceptor — a user may only subscribe to conversations they belong to (prevents
unauthorized conversation access over WS, the WS analogue of IDOR).

### 5.3 Event envelope

All server→client events share one envelope so the frontend has a single dispatcher:

```json
{ "event": "MESSAGE_SENT", "conversationId": "0190...", "timestamp": "2026-06-18T10:00:00Z", "payload": { } }
```

| `event` | Payload |
|---------|---------|
| `MESSAGE_SENT` | full message object (same shape as REST) |
| `MESSAGE_EDITED` | `{ id, content, editedAt }` |
| `MESSAGE_DELETED` | `{ id, deletedAt }` |
| `MESSAGE_READ` | `{ userId, lastReadMessageId }` |
| `TYPING_STARTED` / `TYPING_STOPPED` | `{ userId }` |
| `USER_ONLINE` / `USER_OFFLINE` | `{ userId, lastSeen }` |

**Typing example (client → `/app/conversations/{id}/typing`):**

```json
{ "typing": true }
```

Server sets a Redis key `typing:{conversationId}:{userId}` with a **4 s TTL** and broadcasts
`TYPING_STARTED`; a `typing:false` (or TTL expiry) broadcasts `TYPING_STOPPED`. TTL guarantees
the indicator self-heals if the client vanishes.

### 5.4 Scaling seam (Phase 7)

The simple broker is replaced by a Redis-backed fan-out: when an instance receives a message it
publishes to a Redis channel; every instance subscribes and relays to its locally-connected
subscribers. **Controllers, destinations, and the entire frontend stay unchanged** — this is
why we chose STOMP destinations over ad-hoc message routing on day one.

---

## 6. Backend Folder Structure

Base package `com.developer.chatappbackend`. Clean-architecture packaging by **layer then
feature**, so cross-cutting infra (config/security/websocket/exception) is centralized while
business code is grouped by domain.

```
chat-app-backend/
├── build.gradle                      # deps below (§6.1)
├── compose.yaml                      # postgres + redis for local dev (Phase 5)
└── src/
    ├── main/
    │   ├── java/com/developer/chatappbackend/
    │   │   ├── ChatAppBackendApplication.java
    │   │   │
    │   │   ├── config/                # framework wiring, no business logic
    │   │   │   ├── WebConfig.java            # CORS, argument resolvers
    │   │   │   ├── RedisConfig.java          # connection factory, templates
    │   │   │   ├── OpenApiConfig.java        # springdoc
    │   │   │   └── RateLimitConfig.java      # Bucket4j buckets
    │   │   │
    │   │   ├── security/              # authn/authz — the trust boundary
    │   │   │   ├── SecurityConfig.java       # filter chain, @EnableMethodSecurity
    │   │   │   ├── JwtTokenProvider.java     # sign/verify access tokens
    │   │   │   ├── JwtAuthenticationFilter.java
    │   │   │   ├── RefreshTokenService.java  # rotation + reuse detection
    │   │   │   └── CurrentUser.java          # @AuthenticationPrincipal helper
    │   │   │
    │   │   ├── user/                  # ── feature: users ──
    │   │   │   ├── UserController.java
    │   │   │   ├── UserService.java
    │   │   │   ├── UserRepository.java
    │   │   │   ├── BlockService.java
    │   │   │   ├── entity/ { User.java, UserBlock.java, RefreshToken.java }
    │   │   │   ├── dto/   { RegisterRequest, LoginRequest, UserResponse, ... }
    │   │   │   └── mapper/ UserMapper.java          # MapStruct
    │   │   │
    │   │   ├── auth/                  # ── feature: authentication ──
    │   │   │   ├── AuthController.java
    │   │   │   ├── AuthService.java
    │   │   │   └── dto/ { TokenResponse, RefreshRequest, ... }
    │   │   │
    │   │   ├── conversation/          # ── feature: conversations ──
    │   │   │   ├── ConversationController.java
    │   │   │   ├── ConversationService.java
    │   │   │   ├── ConversationRepository.java
    │   │   │   ├── MembershipService.java     # authorization: am I a member?
    │   │   │   ├── entity/ { Conversation.java, ConversationMember.java }
    │   │   │   ├── dto/    { CreateGroupRequest, ConversationResponse, ... }
    │   │   │   └── mapper/ ConversationMapper.java
    │   │   │
    │   │   ├── message/               # ── feature: messaging ──
    │   │   │   ├── MessageController.java
    │   │   │   ├── MessageService.java
    │   │   │   ├── MessageRepository.java     # keyset queries, unread counts
    │   │   │   ├── entity/ Message.java
    │   │   │   ├── dto/    { SendMessageRequest, MessageResponse, MessagePage }
    │   │   │   └── mapper/ MessageMapper.java
    │   │   │
    │   │   ├── attachment/            # ── feature: files ──
    │   │   │   ├── AttachmentController.java
    │   │   │   ├── AttachmentService.java
    │   │   │   ├── entity/ Attachment.java
    │   │   │   └── storage/                    # StorageService PORT + adapters
    │   │   │       ├── StorageService.java     # interface (port)
    │   │   │       ├── LocalStorageService.java
    │   │   │       └── S3StorageService.java   # Phase 7 (stub now)
    │   │   │
    │   │   ├── presence/              # ── feature: presence/typing (Redis) ──
    │   │   │   ├── PresenceService.java        # online set, lastSeen
    │   │   │   └── TypingService.java          # TTL keys
    │   │   │
    │   │   ├── notification/          # backend-only architecture (Phase 1 design)
    │   │   │   ├── NotificationService.java    # interface
    │   │   │   ├── WebNotificationService.java # via WebSocket /user/queue
    │   │   │   └── PushNotificationPort.java   # future Firebase adapter
    │   │   │
    │   │   ├── websocket/             # STOMP transport layer
    │   │   │   ├── WebSocketConfig.java        # endpoints, broker, heartbeat
    │   │   │   ├── StompAuthChannelInterceptor.java   # CONNECT auth
    │   │   │   ├── SubscriptionAuthInterceptor.java   # SUBSCRIBE authz
    │   │   │   ├── WsEventPublisher.java       # service-facing fan-out API
    │   │   │   ├── ChatWebSocketController.java# @MessageMapping handlers
    │   │   │   └── event/ { WsEvent.java, WsEventType.java }
    │   │   │
    │   │   └── exception/             # global error handling
    │   │       ├── GlobalExceptionHandler.java # @RestControllerAdvice
    │   │       ├── ApiError.java
    │   │       └── { NotFoundException, ForbiddenException, ConflictException }
    │   │
    │   └── resources/
    │       ├── application.yml
    │       ├── application-docker.yml
    │       └── db/migration/V1__init.sql      # Flyway (§3)
    │
    └── test/
        ├── java/.../ (unit + slice tests)
        └── java/.../integration/ (Testcontainers: Postgres + Redis)
```

**Why each package exists**

| Package | Responsibility / reason |
|---------|------------------------|
| `config` | Framework/infra wiring kept out of business code so beans are discoverable in one place. |
| `security` | The authentication/authorization trust boundary — isolated so the attack surface is auditable in one spot. |
| `<feature>` (user/auth/conversation/message/attachment) | Cohesive vertical slices: controller→service→repository→entity→dto→mapper per domain. High cohesion, low coupling. |
| `entity` (per feature) | JPA persistence model; never leaves the service layer. |
| `dto` (per feature) | Explicit request/response contracts → prevents mass assignment & decouples API from schema. |
| `mapper` (per feature) | MapStruct entity↔DTO; compile-time, no reflection cost. |
| `presence` | Redis-backed ephemeral state, separated from durable JPA repositories. |
| `notification` | Port-based; web today, Firebase push later, no caller changes. |
| `websocket` | All STOMP transport concerns; services depend only on `WsEventPublisher`, never on STOMP types. |
| `exception` | One global advice → consistent error envelope, no try/catch scattered in controllers. |

### 6.1 Gradle dependencies (Phase 2 `build.gradle`)

```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-webmvc'
    implementation 'org.springframework.boot:spring-boot-starter-security'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-websocket'
    implementation 'org.springframework.boot:spring-boot-starter-data-redis'
    implementation 'org.springframework.boot:spring-boot-starter-validation'

    implementation 'org.flywaydb:flyway-core'
    implementation 'org.flywaydb:flyway-database-postgresql'
    runtimeOnly  'org.postgresql:postgresql'

    implementation 'io.jsonwebtoken:jjwt-api:0.12.6'
    runtimeOnly  'io.jsonwebtoken:jjwt-impl:0.12.6'
    runtimeOnly  'io.jsonwebtoken:jjwt-jackson:0.12.6'

    implementation 'com.bucket4j:bucket4j_jdk17-core:8.14.0'   // rate limiting
    implementation 'org.springdoc:springdoc-openapi-starter-webmvc-ui:2.7.0'

    compileOnly      'org.projectlombok:lombok'
    annotationProcessor 'org.projectlombok:lombok'
    implementation   'org.mapstruct:mapstruct:1.6.3'
    annotationProcessor 'org.mapstruct:mapstruct-processor:1.6.3'
    annotationProcessor 'org.projectlombok:lombok-mapstruct-binding:0.2.0'

    developmentOnly 'org.springframework.boot:spring-boot-docker-compose'

    testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
    testImplementation 'org.springframework.security:spring-security-test'
    testImplementation 'org.springframework.boot:spring-boot-testcontainers'
    testImplementation 'org.testcontainers:postgresql'
    testImplementation 'org.testcontainers:junit-jupiter'
    testRuntimeOnly  'org.junit.platform:junit-platform-launcher'
}
```

---

## 7. Frontend Folder Structure (feature-based)

```
chat-app-web/
├── package.json            # + axios, @vueuse/core, @stomp/stompjs, tailwindcss
├── tailwind.config.ts
├── vite.config.ts
└── src/
    ├── main.ts
    ├── App.vue
    ├── router/
    │   └── index.ts                  # routes + auth navigation guard
    ├── api/                          # Axios layer (transport only)
    │   ├── http.ts                   # axios instance: baseURL, interceptors
    │   ├── auth.api.ts
    │   ├── user.api.ts
    │   ├── conversation.api.ts
    │   └── message.api.ts
    ├── stores/                       # Pinia
    │   ├── auth.store.ts             # tokens, current user, login/logout/refresh
    │   ├── chat.store.ts             # conversations, messages, send/edit/delete
    │   ├── user.store.ts             # profiles, search, block list
    │   └── notification.store.ts     # in-app toasts/badges
    ├── composables/
    │   ├── useWebSocket.ts           # STOMP connect, reconnect/backoff, dispatch
    │   ├── useInfiniteScroll.ts      # keyset paging for message history
    │   ├── useTyping.ts              # debounced typing start/stop
    │   ├── usePresence.ts            # online/lastSeen lookups
    │   └── useTheme.ts               # dark mode (VueUse useDark)
    ├── features/
    │   ├── auth/        { LoginView.vue, RegisterView.vue, components/ }
    │   ├── conversations/ { ConversationList.vue, ConversationItem.vue, NewChatDialog.vue }
    │   ├── chat/        { ChatView.vue, MessageList.vue, MessageBubble.vue,
    │   │                  MessageComposer.vue, TypingIndicator.vue }
    │   ├── details/     { ConversationDetails.vue, MemberList.vue, GroupSettings.vue }
    │   └── profile/     { ProfileView.vue, AvatarUploader.vue }
    ├── layouts/
    │   ├── AuthLayout.vue
    │   └── MessengerLayout.vue        # 3-panel: list | chat | details (responsive)
    ├── components/ui/                  # reusable primitives (Button, Avatar, Modal…)
    ├── types/                          # shared TS types mirroring backend DTOs
    │   ├── auth.ts  user.ts  conversation.ts  message.ts  ws-events.ts
    └── assets/  (tailwind base.css)
```

**Store responsibilities**

| Store | Owns |
|-------|------|
| `auth.store` | access/refresh tokens (access in memory, refresh handling), current user, login/register/logout, silent refresh on 401. |
| `chat.store` | conversation list, active conversation messages (keyset-paged), optimistic send via `clientMessageId`, applies WS events (`MESSAGE_*`, `*_READ`). |
| `user.store` | profile view/update, user search results, block/unblock, presence cache. |
| `notification.store` | unread badges, in-app toasts; later subscribes to push. |

The single `useWebSocket` composable owns one STOMP connection, routes inbound `WsEvent`s to the
relevant store, and handles reconnect/backoff + re-subscribe + REST backfill.

---

## 8. Security Threat → Control Map

| Threat | Control (where) |
|--------|-----------------|
| IDOR (read others' conversations/messages) | `MembershipService` checks membership on every conversation/message access; WS `SUBSCRIBE` interceptor mirrors it. |
| Mass assignment | Explicit request DTOs + bean validation; entities never bound from request bodies. |
| Unauthorized group ops | `@PreAuthorize` role checks (OWNER/ADMIN) + service-level membership checks. |
| Credential theft | BCrypt password hashing; refresh tokens stored hashed; rotation + reuse-detection revokes token family. |
| Brute force / spam | Bucket4j rate limits on auth and send endpoints (`429`). |
| XSS via message content | Content stored raw, rendered as text (never `v-html`); CSP headers. |
| CORS abuse | Explicit origin allow-list; credentials scoped to the SPA origin. |
| Info leak on errors | Global handler returns stable codes, never stack traces. |

---

## 9. Phase Roadmap (delivery order)

1. **Phase 1 — this document.** ✅ Architecture, ERD, schema, API + WS contracts, structure.
2. **Phase 2** — Gradle deps, `application.yml`, Security/JWT, entities, repositories, services, MapStruct, Flyway `V1`.
3. **Phase 3** — WebSocket: STOMP config, auth/subscribe interceptors, event publisher, typing/presence via Redis.
4. **Phase 4** — Vue 3 SPA: stores, Axios layer, `useWebSocket`, 3-panel responsive UI, dark mode, infinite scroll, uploads.
5. **Phase 5** — Docker Compose (Postgres + Redis + backend + web), profiles, healthchecks.
6. **Phase 6** — Testing: unit (services), slice (`@WebMvcTest`, `@DataJpaTest`), integration (Testcontainers Postgres+Redis), WS tests, Vitest + Playwright.
7. **Phase 7** — Scale-out: Redis STOMP relay, message table partitioning, S3 storage adapter, Firebase push adapter, read-replica routing.

---

*End of Phase 1. Awaiting go-ahead for Phase 2 (Spring Boot implementation).*
