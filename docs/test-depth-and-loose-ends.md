# Test Depth + Loose Ends

Hardening pass: real test coverage of the bespoke code, plus several feature loose ends.
**Implemented and verified at runtime.**

> **Status:** backend `./gradlew test` **22 tests green** · frontend type-check + build + 4/4 unit ·
> **Playwright e2e passes in a real browser** · mute + cleanup verified live.

## Test depth
- **Repository query tests** (`RepositoryQueriesTest`, `@SpringBootTest` + Testcontainers, `@Transactional`):
  keyset pagination (newest-first then older), the `countUnread` watermark (excludes own/deleted/below-watermark),
  the native conversation-summary (last message + unread), and FTS search.
- **Controller/security tests** (`SecurityAndValidationTest`, MockMvc over the real chain):
  validation `fieldErrors` (400), unauthenticated (401), and **IDOR** — a non-member gets 403
  `CONVERSATION_ACCESS_DENIED` on someone else's conversation.
- **WS interceptor tests** (`WsInterceptorTest`, Mockito): CONNECT rejected without/with-invalid token and
  bound on valid; SUBSCRIBE to a conversation you don't belong to is denied, allowed for members, and
  presence needs no membership. (Unit-testing the interceptors is deterministic vs a flaky live STOMP client.)
- **Playwright e2e** (`messenger.spec.ts`): register → start a direct chat → send, driven through the real
  UI against the docker stack. Added an `e2e` job to CI.

Two infra fixes the tests forced: **singleton Testcontainers** shared across all test classes (per-class
containers exhausted resources and flaked later classes), and `saveAndFlush` in tests so native queries see
inserts (Hibernate doesn't autoflush before native SQL).

## Loose ends
- **Account-token cleanup job** — nightly `@Scheduled` purge of used/expired verification + reset tokens.
- **Muted conversations** — `POST /conversations/{id}/mute`, `ConversationResponse.muted`, the
  `NotificationDispatcher` skips muted members, and the UI has a toggle (details) + indicator (list).
  Verified: false → true (persisted in list) → false.
- **Browser notifications** — the notification store requests permission and shows an OS notification for
  incoming messages while the tab is backgrounded (suppressed for muted conversations).

## Production bug found by the browser e2e (fixed)
The built SPA crashed on WebSocket connect with **`ReferenceError: global is not defined`** —
`sockjs-client` references the Node `global`, absent in the browser bundle. Every prior verification used
Node STOMP (native WebSocket), so this real SockJS-in-browser path had never run. Fixed with
`define: { global: 'globalThis' }` in `vite.config.ts`. The e2e now passes and the messenger renders
correctly (screenshot captured at `e2e/artifacts/messenger-journey.png`).

## Deliberately deferred (with reasons)
- **Group calls (SFU)** — needs an external media server (LiveKit/mediasoup); not a self-contained change.
- **Message-table partitioning rollout / read-replica routing** — meaningful only against a real dataset /
  replica DB; the DDL + approach are documented in `phase-7-scalability.md`.
- **Live SMTP / live FCM / web-push client** — real code exists and is gated by config, but exercising it
  needs an actual mail server / Firebase project + a service worker + VAPID key (external accounts).
- **Net-new breadth** (reactions, forwarding/pinning/starring, per-message seen-by, GDPR export, i18n,
  a11y audit) — out of the original brief; each is its own feature.
