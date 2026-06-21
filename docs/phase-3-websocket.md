# Phase 3 — WebSocket / Realtime Layer

Adds STOMP-over-WebSocket: JWT-authenticated connections, subscribe-time authorization,
Redis-backed presence + typing, and the **live `ChatEventPublisher`** that activates the
Phase-2 seam. No Phase-2 service code changed — the no-op publisher was simply superseded.

> **Status:** `./gradlew compileJava` → **BUILD SUCCESSFUL** (added `spring-boot-starter-websocket`).
> Not yet exercised against a live broker/Redis (needs the Phase-5 stack running).

---

## 1. Files added

| Area | Files |
|------|-------|
| Config | `WebSocketConfig` (endpoints, simple broker, 10s heartbeat, inbound interceptors) |
| Connection security | `StompAuthChannelInterceptor` (CONNECT auth), `SubscriptionAuthInterceptor` (SUBSCRIBE authz), `StompPrincipal` |
| Inbound handlers | `ChatWebSocketController` (`/app/**` typing + read) |
| Outbound fan-out | `StompChatEventPublisher` (`@Primary` `ChatEventPublisher`), `WsEvent`, `WsEventType` |
| Presence/typing | `PresenceService`, `TypingService`, `PresenceEventListener`, `PresencePayload`, `PresenceController` |
| Security | `SecurityConfig` — `/ws/**` permitted at the HTTP handshake layer |

---

## 2. Connection lifecycle

1. **Handshake** — client opens `ws(s)://host/ws` (native) or via SockJS fallback. Permitted at
   the HTTP layer; no auth yet.
2. **CONNECT** — client sends a STOMP `CONNECT` frame with header
   `Authorization: Bearer <accessToken>`. `StompAuthChannelInterceptor` validates the JWT and
   binds a `StompPrincipal` (name = userId) to the session. Invalid/missing → connection rejected.
3. **SUBSCRIBE** — `SubscriptionAuthInterceptor` checks membership before allowing a subscription
   to `/topic/conversations/{id}` (rejects non-members — WS-layer IDOR defense).
4. **Heartbeat** — STOMP `10000,10000`. If either side misses, the connection is torn down.
5. **DISCONNECT** — `PresenceEventListener` updates Redis; broadcasts `USER_OFFLINE` if it was
   the user's last session.

### Reconnection strategy (client, Phase 4)
Exponential backoff with jitter (1s → 2s → 4s … cap 30s). On reconnect: re-CONNECT, re-SUBSCRIBE,
then **backfill via REST** (`GET /conversations/{id}/messages?before=`) — REST is the source of
truth, WS is the live delta.

---

## 3. Destinations

| Destination | Dir | Purpose | Auth |
|-------------|-----|---------|------|
| `/app/conversations/{id}/typing` | C→S | `{ "typing": true\|false }` | session + membership |
| `/app/conversations/{id}/read` | C→S | `{ "messageId": 123 }` advances watermark | session + membership |
| `/topic/conversations/{id}` | S→C | all message/read/typing events for a conversation | SUBSCRIBE checks membership |
| `/topic/presence` | S→C | USER_ONLINE / USER_OFFLINE | authenticated session |
| `/user/queue/**` | S→C | per-user targeted events (reserved) | own session only |

---

## 4. Event envelope & payloads

Every server→client frame:

```json
{ "event": "MESSAGE_SENT", "conversationId": "0190…", "timestamp": "2026-06-19T10:00:00Z", "payload": { } }
```

| `event` | `payload` |
|---------|-----------|
| `MESSAGE_SENT` | full `MessageResponse` |
| `MESSAGE_EDITED` | `{ "id", "content", "editedAt" }` |
| `MESSAGE_DELETED` | `{ "id", "deletedAt" }` |
| `MESSAGE_READ` | `{ "userId", "lastReadMessageId" }` |
| `TYPING_STARTED` / `TYPING_STOPPED` | `{ "userId" }` |
| `USER_ONLINE` / `USER_OFFLINE` | `{ "userId", "online", "lastSeen" }` (`conversationId` is null) |

---

## 5. Presence & typing (Redis)

- **Presence** — `ws:sessions:{userId}` (set of sessionIds), `ws:online` (set of userIds),
  `ws:lastseen:{userId}`. Online while ≥1 session; transitions only fire on first-connect /
  last-disconnect, so multi-tab users don't flap. Correct across instances (shared Redis).
- **Typing** — `ws:typing:{convId}:{userId}` with a **6s TTL**. The TTL is the safety net: a
  client that drops mid-type leaves a key that auto-expires, so no stuck "typing…".
- **Snapshot** — `GET /api/v1/presence?userIds=a,b,c` for initial load.

---

## 6. How it closes the loop with Phase 2

- REST `POST /messages` → `MessageService.send` → `eventPublisher.messageSent(...)` →
  **now** `StompChatEventPublisher` → `/topic/conversations/{id}`.
- Edit/delete/read flow identically through the same publisher.
- WS `read` frame reuses `ConversationService.markRead`, which already publishes `MESSAGE_READ` —
  one code path, two entry points (REST + WS).

---

## 7. Phase 7 scale-out (unchanged contract)

Replace the in-memory simple broker with a Redis relay: each instance publishes to a Redis
channel and relays to its locally-connected subscribers. **Destinations, payloads, interceptors,
and the entire frontend are untouched** — this is exactly why STOMP destinations were chosen on
day one over ad-hoc routing.

*End of Phase 3. Next: Phase 4 — the Vue 3 SPA consuming this contract.*
