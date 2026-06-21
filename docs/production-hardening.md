# Production Hardening

Operational readiness on top of Phases 1–8. **Implemented and verified at runtime.**

> **Status:** backend `./gradlew test` 8/8 · stack rebuilt · all items confirmed live (below).

## 1. Observability (verified)
- **Prometheus metrics** via `micrometer-registry-prometheus`, exposed at `/actuator/prometheus`
  (permitted in `SecurityConfig`). `management.metrics.tags.application` stamps every series.
- **Custom domain metrics:** `chat_messages_sent_total{type=…}` counter (incremented on send) and
  `chat_users_online` gauge (live WS users, from Redis presence) — see `MetricsConfig`.
- **Structured JSON logs** (ECS) in containers via `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`
  (compose-set); human-readable locally.
- Health: `/actuator/health` → `{"status":"UP"}` with liveness/readiness groups.

  Verified: `chat_messages_sent_total{type="TEXT"} 1.0`, `chat_users_online 0.0`, JVM + HTTP
  request series present; container logs emit ECS JSON (`@timestamp`, `log.level`, `service.name`).

## 2. Distributed rate limiting (verified)
`RateLimitInterceptor` now uses a **Redis fixed-window** (atomic `INCR` + `EXPIRE`), so limits are
shared across all instances. Fails **open** if Redis is unavailable. Auth = per-IP, sends = per-user.

  Verified: 12× `POST /auth/login` → `401 ×10` then `429 ×2` with `Retry-After`.

## 3. Security headers (verified)
nginx sets them on the served document: `Content-Security-Policy` (self + `ws:`/`wss:` connect,
`data:`/`blob:` images, inline styles for Vue/Tailwind), `X-Frame-Options: DENY`,
`X-Content-Type-Options: nosniff`, `Referrer-Policy`, and `Permissions-Policy` that **keeps
camera/microphone enabled for WebRTC** while denying the rest. Backend adds HSTS + referrer policy.

  Verified via `curl -I http://localhost:8081/` — all headers present.

## 4. Refresh-token cleanup (implemented)
`RefreshTokenCleanupJob` (`@Scheduled`, nightly cron, configurable via
`app.jobs.refresh-token-cleanup-cron`) purges expired tokens. `@EnableScheduling` added.

## 5. CI pipeline (added)
`.github/workflows/ci.yml` — three jobs:
- **backend:** JDK 25, `./gradlew build` (unit + Testcontainers integration; Docker is available on
  GitHub `ubuntu-latest`).
- **frontend:** Node 24, `type-check` + `test:unit` + `build`.
- **images:** `docker compose build` (gated on the two above).

## Notes / next
- The `chat_users_online` gauge polls `SMEMBERS` at scrape time — fine at this scale; switch to a
  cached `SCARD` if the online set grows large.
- CSP is moderate (`style-src 'unsafe-inline'` for Vue/Tailwind). Tightening to nonces is a future
  step and needs a browser to validate.
- Add Grafana dashboards + a TURN server (calls behind symmetric NAT) when deploying for real.
