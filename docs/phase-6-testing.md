# Phase 6 — Testing Strategy

> **Status:** backend `./gradlew test` → **8/8 pass** (incl. Testcontainers integration) ·
> frontend `npm run test:unit` → **4/4 pass**.

## The pyramid

```
        ╱ E2E (Playwright) ╲          few — real browser, full stack
      ╱  Integration (TC)   ╲         some — real Postgres + Redis via Testcontainers
    ╱   Slice (@WebMvc/@DataJpa) ╲    more — one layer at a time
  ╱      Unit (JUnit/Mockito, Vitest) ╲  many — pure logic, no I/O
```

## Backend

| Level | Tooling | What it covers | Implemented |
|-------|---------|----------------|-------------|
| Unit | JUnit 5 + Mockito + AssertJ | pure logic, no Spring/DB | `UuidsTest`, `RefreshTokenServiceTest` (issue, **rotation**, **reuse-detection**) |
| Integration | `@SpringBootTest` + **Testcontainers** (Postgres + Redis) | full context, Flyway, security, real queries | `AbstractIntegrationTest`, `ChatAppBackendApplicationTests` (context boots), `AuthFlowIntegrationTest` (register → authed call → 401) |
| Slice (recommended next) | `@DataJpaTest` / `@WebMvcTest` | repository queries / controller mapping in isolation | pattern documented below |

The integration suite is high-value here: it proves **Flyway migrates, Hibernate validates the
entities against that schema, security rejects anonymous calls, and the auth flow issues usable
tokens** — all against real Postgres + Redis, not mocks/H2.

### Running
```bash
cd chat-app-backend
./gradlew test          # requires a running Docker daemon for Testcontainers
```

### Recommended next slices (patterns)
- `@DataJpaTest` (with `@AutoConfigureTestDatabase(replace = NONE)` + the Testcontainers
  Postgres) over `MessageRepository` — assert keyset pagination ordering and the
  `countUnread` watermark query, plus the conversation-summary native query.
- `@WebMvcTest(MessageController.class)` with a mocked `MessageService` and
  `spring-security-test` (`@WithMockUser`) — assert status codes, validation `fieldErrors`,
  and that IDOR attempts return 403.
- A `@SpringBootTest` STOMP test using a `WebSocketStompClient` to assert CONNECT auth
  rejection and that a non-member's SUBSCRIBE is denied.

## Frontend

| Level | Tooling | Implemented |
|-------|---------|-------------|
| Unit | **Vitest** (jsdom) | `conversation.spec.ts` (title/other-member/preview), `format.spec.ts` |
| Component (next) | Vitest + `@vue/test-utils` | mount `MessageBubble`/`ConversationItem` with a Pinia test store |
| E2E (next) | **Playwright** | `e2e/vue.spec.ts` smoke (root → /login); extend to full register→message journey |

### Running
```bash
cd chat-app-web
npm run test:unit       # vitest, fast, no infra
npm run test:e2e        # playwright — needs the app running
```

## CI shape (recommended)
1. **backend**: `./gradlew build` on a runner with Docker (Testcontainers).
2. **frontend**: `npm ci && npm run type-check && npm run test:unit && npm run build`.
3. **e2e** (nightly / pre-release): `docker compose up -d` → `npm run test:e2e` → tear down.

## What's intentionally not mocked
Database and Redis in integration tests use **real containers** — H2/embedded fakes hide
exactly the dialect/index/serialization bugs this app's hot paths depend on (keyset paging,
native LATERAL summary, `tstzrange`/`gin` behavior).
