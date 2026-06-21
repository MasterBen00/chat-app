# Phase 5 — Docker & Compose

One command brings up the whole system: PostgreSQL, Redis, the Spring Boot backend, and the
nginx-served Vue SPA.

> **Status:** `docker compose config` valid · `docker compose build` → **both images built**
> (backend 613 MB, web 102 MB).

## Files
- `chat-app-backend/Dockerfile` — multi-stage: `eclipse-temurin:25-jdk` builds the bootJar
  (deps cached on their own layer), `eclipse-temurin:25-jre` runs it as a **non-root** user.
  TCP-based `HEALTHCHECK` (no curl/wget in the JRE image).
- `chat-app-web/Dockerfile` — `node:24-alpine` builds the SPA, `nginx:alpine` serves it.
- `chat-app-web/nginx.conf` — SPA history fallback, immutable caching for hashed assets, and
  reverse-proxy of `/api` and `/ws` (with WebSocket upgrade headers) to `backend:8080`.
- `docker-compose.yml` — 4 services on a private network with health-gated startup
  (`backend` waits for Postgres + Redis healthy); named volumes for `pgdata`, `redisdata`,
  and uploaded files.
- `.env.example` — DB creds, `JWT_SECRET`, `CORS_ORIGINS`.

## Run
```bash
cp .env.example .env          # then edit JWT_SECRET for anything real
docker compose up --build
# Web UI  -> http://localhost:8081
# API     -> http://localhost:8080/api/v1
```

Because nginx reverse-proxies `/api` and `/ws`, the browser talks to a single origin
(`:8081`) — no CORS round-trips in the containerized setup.

## Notes
- Flyway applies `V1__init.sql` on backend startup (validated by the Phase 6 integration tests).
- Uploaded files persist in the `uploads` volume (the local `StorageService` adapter); the S3
  adapter is the Phase 7 swap.
