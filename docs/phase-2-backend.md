# Phase 2 — Spring Boot Backend Implementation

Builds the **runnable REST backend** on the existing Gradle scaffold. WebSocket/realtime is
Phase 3 (the seam is already in place); Docker is Phase 5; tests are Phase 6.

> **Status:** `./gradlew compileJava` → **BUILD SUCCESSFUL** (Spring Boot 4.1.0, Java 25
> toolchain, MapStruct + Lombok annotation processing verified).

---

## 1. What was built

| Layer | Files |
|-------|-------|
| Bootstrap / config | `ChatAppBackendApplication`, `AppProperties`, `WebConfig` (CORS + rate-limit interceptor), `RedisConfig` |
| Common | `Uuids` (RFC 9562 UUIDv7 generator) |
| Exceptions | `ErrorCode`, `ApiException`, `Exceptions.*`, `ApiError`, `GlobalExceptionHandler` |
| Security | `SecurityConfig`, `JwtTokenProvider`, `JwtAuthenticationFilter`, `AuthPrincipal`, `@CurrentUser`, `RestAuthErrorWriter`, `RateLimitInterceptor` |
| Entities | `User`, `UserBlock`(+Id), `RefreshToken`, `Conversation`, `ConversationMember`(+Id), `Message`, `Attachment` |
| Repositories | `UserRepository`, `UserBlockRepository`, `RefreshTokenRepository`, `ConversationRepository` (+`ConversationSummaryView`), `ConversationMemberRepository`, `MessageRepository`, `AttachmentRepository` |
| DTOs | auth (4) · user (3) · conversation (7) · message (4) · attachment (1) — Java records w/ Jakarta Validation |
| Mapper / assemblers | `UserMapper` (MapStruct), `ConversationAssembler`, `MessageAssembler` |
| Services | `AuthService`, `RefreshTokenService`, `UserService`, `BlockService`, `ConversationService`, `ConversationAccessGuard`, `MessageService`, `AttachmentService` |
| Storage | `StorageService` (port), `LocalStorageService` (adapter, `@ConditionalOnProperty`) |
| Realtime seam | `ChatEventPublisher` (port) + `NoOpChatEventPublisher` (Phase-2 impl) |
| Controllers | `AuthController`, `UserController`, `ConversationController`, `MessageController`, `AttachmentController` (+ file download) |
| Migration | `db/migration/V1__init.sql` (Flyway) |

---

## 2. Notable decisions & deviations (and why)

1. **Gradle, not Maven** — kept the existing scaffold (functionally equivalent; see Phase 1 §0).
2. **`VARCHAR + CHECK` instead of Postgres `ENUM`** — round-trips cleanly with
   `@Enumerated(STRING)`; no custom Hibernate type / cast needed.
3. **Entities reference by ID, not object graphs** — no lazy `@ManyToOne` webs. All access goes
   through explicit repository queries, which is what keeps the hot paths N+1-free.
4. **`@IdClass` for composite keys** (`ConversationMember`, `UserBlock`) — enables natural
   derived queries like `findByConversationIdAndUserId`.
5. **Conversation list = 3 queries total**, regardless of page size: one native LATERAL summary
   (last message + unread per row), one batch members fetch, one batch users fetch.
6. **Refresh-token rotation + reuse detection** — opaque tokens stored as SHA-256 hashes;
   replaying a revoked token burns the whole family.
7. **`RestAuthErrorWriter` serialises JSON by hand** — Boot 4 ships **Jackson 3**
   (`tools.jackson.*`); the 401/403 payload is fixed server strings, so we avoid coupling the
   security filters to the JSON layer entirely.
8. **Dependency-free in-memory rate limiter** — Bucket4j/springdoc coordinates aren't
   confirmed-stable on Boot 4.1, so Phase 2 uses a per-instance fixed-window limiter
   (`RateLimitInterceptor`). Phase 7 swaps in a Redis/Bucket4j shared bucket — same class is the seam.
9. **Idempotent sends** — `client_message_id` unique per conversation; a retried POST returns
   the original message instead of duplicating.

### Build-tooling notes discovered during compile
- Boot 4's `spring-boot-starter-webmvc` does **not** put Jackson on the compile classpath →
  added `spring-boot-starter-json` (also required for `@RestController` JSON at runtime).
- Local JDK is 26; the Gradle 25 toolchain resolved and compiled successfully.

---

## 3. Running locally

The app needs PostgreSQL and Redis (full Docker Compose arrives in Phase 5). Quick start:

```bash
# 1. Start dependencies (ad-hoc until Phase 5 compose lands)
docker run -d --name chat-pg  -e POSTGRES_DB=chatapp -e POSTGRES_USER=chatapp \
  -e POSTGRES_PASSWORD=chatapp -p 5432:5432 postgres:17
docker run -d --name chat-redis -p 6379:6379 redis:7

# 2. Run (Flyway applies V1 on startup)
cd chat-app-backend
./gradlew bootRun
```

Override config via env: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST`, `JWT_SECRET`
(≥32 bytes), `CORS_ORIGINS`, `STORAGE_PATH`.

### Smoke test
```bash
# register
curl -s localhost:8080/api/v1/auth/register -H 'Content-Type: application/json' \
  -d '{"email":"a@b.com","username":"alice","displayName":"Alice","password":"passw0rd"}'
# -> { accessToken, refreshToken, user: {...} }

# authed call
curl -s localhost:8080/api/v1/users/me -H "Authorization: Bearer <accessToken>"
```

---

## 4. Endpoint inventory (implemented)

- **Auth:** `POST /api/v1/auth/{register,login,refresh,logout}`
- **Users:** `GET/PATCH /users/me`, `POST /users/me/avatar`, `GET /users/{id}`,
  `GET /users/search`, `POST|DELETE /users/{id}/block`, `GET /users/me/blocks`
- **Conversations:** `GET /conversations`, `POST /conversations/{direct,group}`,
  `GET|PATCH /conversations/{id}`, `POST /conversations/{id}/{avatar,members,leave,read}`,
  `DELETE /conversations/{id}/members/{userId}`
- **Messages:** `GET|POST /conversations/{id}/messages`,
  `GET /conversations/{id}/messages/search`, `PATCH|DELETE /messages/{id}`
- **Attachments:** `POST /api/v1/attachments`, `GET /api/v1/files/{key}`

All error responses use the `ApiError` envelope; validation failures return populated
`fieldErrors`. Authorization (IDOR/unauthorized-access) is enforced in
`ConversationAccessGuard`, threaded through every conversation/message operation.

---

## 5. Known follow-ups (by design, deferred)

- **Realtime fan-out** is a no-op until Phase 3 supplies the `@Primary` STOMP publisher.
- **Presence/typing** (`spring-boot-starter-data-redis` is wired) land in Phase 3.
- **Default `@SpringBootTest`** requires Postgres/Redis; converted to Testcontainers in Phase 6.
- **System messages** (e.g. "X created the group", "Y joined") are intentionally not emitted
  yet — trivial to add via `MessageType.SYSTEM` once realtime is live.

*End of Phase 2. Next: Phase 3 — WebSocket/STOMP, presence, typing, and the real `ChatEventPublisher`.*
