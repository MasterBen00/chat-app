# Ember — a real-time Messenger

Ember is a production-grade, WhatsApp-/Telegram-style messenger: real-time 1:1 and group
chat, presence, typing, read receipts, file sharing, and 1:1 voice/video calls — built with a
**Spring Boot 4.1 (Java 25)** backend and a **Vue 3 + TypeScript** single-page app.

> New here? See the **[User Guide](docs/user-guide.md)**. Building/operating it? Read on.

---

## A look at Ember

<p align="center"><img src="docs/images/login.png" alt="Ember sign-in" width="860"></p>

A live conversation — light and dark themes (note typing/online status, quoted replies, and ✓✓ read receipts):

<table>
  <tr>
    <td width="50%"><img src="docs/images/chat-light.png" alt="Chat — light mode"></td>
    <td width="50%"><img src="docs/images/chat-dark.png" alt="Chat — dark mode"></td>
  </tr>
</table>

First-run welcome tour · conversation details:

<table>
  <tr>
    <td width="50%"><img src="docs/images/onboarding.png" alt="First-run onboarding tour"></td>
    <td width="50%"><img src="docs/images/details.png" alt="Conversation details panel"></td>
  </tr>
</table>

---

## Highlights

- **Auth** — register, login, JWT access tokens with **rotating refresh tokens** (reuse-detection),
  email verification, password reset, change password.
- **Conversations** — direct (1:1) and groups with roles (owner/admin/member): add/remove members,
  rename, group avatar, leave, **mute**.
- **Messaging** — text, image, and file messages; **reply**, edit, soft-delete; keyset-paginated
  history with infinite scroll; per-conversation **and cross-conversation full-text search**;
  idempotent sends; image **thumbnails**; system + call log entries in the timeline.
- **Real time (WebSocket/STOMP)** — live message/edit/delete events, **typing indicators**,
  **presence** (online / last-seen), **read & delivered receipts**. Horizontally scalable via a
  Redis pub/sub relay.
- **Calls** — 1:1 **WebRTC** voice/video with STOMP signaling; call history + missed-call records.
- **Notifications** — in-app toasts, **desktop notifications**, and a push-notification architecture
  with a real **FCM** adapter (device-token registry).
- **Files** — local storage by default behind a `StorageService` port; **S3/MinIO** adapter via config.
- **Security & ops** — per-user/IP **rate limiting** (Redis), CORS, security headers/CSP, global error
  envelope, **Prometheus metrics**, structured JSON logs, health checks, scheduled token cleanup.
- **First-run onboarding** — an in-app welcome tour explains the app on first sign-in.

---

## Tech stack

| Layer | Technologies |
|-------|--------------|
| Backend | Java 25, Spring Boot 4.1 (WebMVC, Security, Data JPA, WebSocket, Data Redis, Validation, Actuator), Flyway, jjwt, MapStruct, Lombok, Micrometer/Prometheus, firebase-admin, AWS SDK v2 |
| Frontend | Vue 3.5, TypeScript, Vite 8, Pinia, Vue Router, Tailwind CSS v4, Axios, `@stomp/stompjs` + SockJS, VueUse |
| Data | PostgreSQL 17, Redis 7 |
| Infra | Docker Compose, nginx (SPA + reverse proxy), GitHub Actions CI |
| Testing | JUnit 5, Mockito, Testcontainers, MockMvc; Vitest; Playwright (incl. a multi-user e2e) |

---

## Architecture (at a glance)

```
Browser (Vue SPA)
  │  REST (Axios)          STOMP/SockJS (WebSocket)
  ▼                        ▼
nginx  ──reverse-proxy──▶  Spring Boot
                            controller → service → repository → entity   (clean layering)
                            security (JWT) · websocket (STOMP) · realtime (EventBroadcaster)
                               │              │                    │
                          PostgreSQL        Redis            Local FS / S3
                       (durable store)  (presence, typing,   (attachments via
                                         rate-limit, WS relay) StorageService port)
```

- **Clean architecture** by feature: `controller → service → repository → entity`, DTOs at the
  boundary (no entities leak out; no mass-assignment).
- **Realtime seam** — services publish through an `EventBroadcaster`; `local` delivers to this node's
  broker, `redis` relays across a cluster. STOMP destinations stay identical either way.
- **Scale-minded data model** — `BIGINT` identity messages with keyset pagination; read state as a
  per-member **watermark** (no per-message read rows); UUIDv7 elsewhere.

Phase-by-phase design docs live in [`docs/`](docs/) (architecture, ERD, schema, API, WebSocket
contract, Docker, testing, scalability, calling, hardening, and feature write-ups).

---

## Repository layout

```
chat-app/
├── chat-app-backend/   Spring Boot API + WebSocket (Gradle, Java 25)
├── chat-app-web/       Vue 3 SPA (Vite, TypeScript)
├── docs/               design + feature documentation, and the user guide
├── docker-compose.yml  full stack: postgres + redis + backend + web
└── .env.example        configuration template
```

---

## Getting started

### Run the whole stack (Docker)

```bash
cp .env.example .env          # then set a strong JWT_SECRET for anything real
docker compose up --build
```

- Web UI → **http://localhost:8081**
- API → **http://localhost:8080/api/v1**
- Metrics → http://localhost:8080/actuator/prometheus

Create two accounts in two browser profiles to try real-time chat and calls.
(Calls and notifications require **HTTPS** in production — see the go-live notes below.)

### Local development

```bash
# Backend (needs Postgres + Redis; e.g. the compose ones)
cd chat-app-backend && ./gradlew bootRun

# Frontend (proxies /api and /ws to :8080)
cd chat-app-web && npm install && npm run dev    # http://localhost:5173
```

---

## Configuration (key env vars)

| Variable | Default | Purpose |
|----------|---------|---------|
| `JWT_SECRET` | dev fallback | HS256 signing key — **set a strong value in prod** |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | local Postgres | database connection |
| `REDIS_HOST` / `REDIS_PORT` | localhost:6379 | Redis |
| `WS_RELAY` | `local` (compose: `redis`) | `redis` for multi-instance WebSocket |
| `CORS_ORIGINS` | localhost dev origins | allowed browser origins |
| `WEB_BASE_URL` | http://localhost:5173 | base for email links |
| `STORAGE_BACKEND` | `local` | `s3` to use S3/MinIO (`S3_*` vars) |
| `EMAIL_PROVIDER` | `log` | `smtp` to send real email (`spring.mail.*`) |
| `PUSH_PROVIDER` | `log` | `firebase` for FCM (`GOOGLE_APPLICATION_CREDENTIALS`) |

---

## Deploying to production

The same containers run anywhere (Kubernetes, ECS, or a VM with Compose). To go live, put the
stack behind TLS and point it at real infrastructure:

1. **TLS / HTTPS** — terminate HTTPS at a reverse proxy or load balancer in front of the `web`
   service (Caddy, nginx + Let's Encrypt, or a cloud LB). **Required** — WebRTC calls and browser
   notifications don't work over plain HTTP.
2. **Secrets & origins** — set a strong `JWT_SECRET`; set `CORS_ORIGINS` and `WEB_BASE_URL` to your
   real domain. The browser's origin **must** appear in `CORS_ORIGINS` (e.g. `https://chat.example.com`,
   not `127.0.0.1`).
3. **Managed data** — point `DB_URL` / `REDIS_HOST` at managed, backed-up PostgreSQL + Redis (not the
   bundled volumes); enable point-in-time backups.
4. **Object storage** — `STORAGE_BACKEND=s3` + `S3_*` for durable, CDN-frontable attachments.
5. **Email** — `EMAIL_PROVIDER=smtp` + `spring.mail.*` so verification/reset emails actually send.
6. **Scale out** — run multiple backend replicas with `WS_RELAY=redis`; load-balance with sticky
   sessions for the SockJS handshake. Restrict `/actuator/**` to your internal network.

Example backend environment for a real deployment:

```env
JWT_SECRET=<openssl rand -base64 48>
CORS_ORIGINS=https://chat.example.com
WEB_BASE_URL=https://chat.example.com
DB_URL=jdbc:postgresql://db.internal:5432/chatapp
DB_USERNAME=chatapp   DB_PASSWORD=<secret>
REDIS_HOST=redis.internal   WS_RELAY=redis
STORAGE_BACKEND=s3  S3_BUCKET=ember-uploads  S3_REGION=us-east-1
S3_ACCESS_KEY=<key>  S3_SECRET_KEY=<secret>  S3_PUBLIC_URL=https://cdn.example.com
EMAIL_PROVIDER=smtp
```

Build & publish images (or `docker compose build` and run in place):

```bash
docker compose build                          # builds chat-app-backend + chat-app-web
# docker tag / docker push to your registry, then deploy with k8s/Helm or compose
```

> Full pre-launch checklist and scale-out guidance:
> **[docs/production-hardening.md](docs/production-hardening.md)** and
> **[docs/phase-7-scalability.md](docs/phase-7-scalability.md)**.

---

## Testing

```bash
# Backend — unit, slice, and Testcontainers integration tests (needs Docker)
cd chat-app-backend && ./gradlew test

# Frontend — unit tests
cd chat-app-web && npm run test:unit

# End-to-end (against a running stack) — register/chat/send, a two-user real-time
# journey, and the first-run tour
cd chat-app-web
docker compose -f ../docker-compose.yml up -d --build --wait
E2E_BASE_URL=http://localhost:8081 npx playwright test --project=chromium
```

CI (`.github/workflows/ci.yml`) runs the backend build, the frontend type-check/test/build,
a Docker image build, and the Playwright e2e against the live stack.

---

## Production / go-live

This is a complete, tested reference implementation. Before a public launch, address the items in
**[docs/production-hardening.md](docs/production-hardening.md)** — most importantly **TLS/HTTPS**
(WebRTC calls require it), real secrets, configured email/SMTP, and durable/backed-up data.
Scaling to very large user counts is covered in **[docs/phase-7-scalability.md](docs/phase-7-scalability.md)**.

## Documentation index

- [User Guide](docs/user-guide.md) — how to use Ember
- [Phase 1 — Architecture & ERD](docs/phase-1-architecture.md)
- [Phase 2 — Backend](docs/phase-2-backend.md) · [Phase 3 — WebSocket](docs/phase-3-websocket.md)
- [Phase 4 — Frontend](docs/phase-4-frontend.md) · [Phase 5 — Docker](docs/phase-5-docker.md) · [Phase 6 — Testing](docs/phase-6-testing.md)
- [Phase 7 — Scalability](docs/phase-7-scalability.md) · [Phase 8 — Calling](docs/phase-8-calling.md)
- [Production Hardening](docs/production-hardening.md) · [Push & Calls](docs/features-push-and-calls.md) · [Account flows / search / thumbnails](docs/features-account-search-thumbnails.md) · [Test depth & loose ends](docs/test-depth-and-loose-ends.md)
