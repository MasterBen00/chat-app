# Phase 4 — Vue 3 Frontend (SPA)

A production-quality, three-panel Messenger UI consuming the Phase 2/3 APIs.

> **Status:** `npm run type-check` → clean · `npm run build` → success (198 modules) ·
> `npm run test:unit` → 4/4 pass.

## Design language — "Ember on Ink"
Dark-first interface, deep ink base with a warm coral/ember accent (deliberately not the
purple-on-white cliché) and a warm-paper light mode. **Bricolage Grotesque** (display) +
**Hanken Grotesk** (body) + **JetBrains Mono**, self-hosted via `@fontsource`. Restrained
motion: staggered list reveal, message entrance, animated typing dots, pulsing online ring.
Full light/dark theming via Tailwind v4 `@theme inline` tokens keyed off a `.dark` class.

## Stack added
Tailwind CSS v4 (`@tailwindcss/vite`), Axios, Pinia, Vue Router, `@vueuse/core`,
`@stomp/stompjs` + `sockjs-client`. Vite dev server proxies `/api` and `/ws` to `:8080`.

## Architecture (feature-based)
```
src/
  api/         http.ts (axios + silent token refresh) + auth/user/conversation/message APIs
  stores/      auth · chat · user · notification  (Pinia)
  composables/ useWebSocket (STOMP + reconnect/backoff + dispatch) · useTheme · useTyping
  features/    auth · conversations · chat · details · profile
  components/ui Avatar · Button · Modal · ThemeToggle · ToastHost
  layouts/     AuthLayout   views/ MessengerView   types/ (mirror backend DTOs)
```

### Stores
- **auth** — access token (memory) + rotating refresh token (localStorage), bootstrap-on-load,
  wires the http 401→refresh handler.
- **chat** — conversations, keyset-paged messages, **optimistic send** (dedupe by id vs WS echo),
  edit/delete, typing map, read watermarks, unread counts; applies all WS events.
- **user** — directory + presence cache (seeded by REST, kept live by WS).
- **notification** — toasts.

## Features delivered
Login/Register · 3-panel responsive shell (list · chat · details) collapsing to single-pane on
mobile · dark mode · live messaging · typing indicators · online/last-seen presence · read
receipts (✓/✓✓) · infinite scroll with scroll-anchoring · image/file upload with previews ·
inline edit & delete · group create/rename/add-remove members/leave · direct chats · block/unblock
· profile + avatar upload.

## Run (dev)
```bash
cd chat-app-web
npm install
npm run dev     # http://localhost:5173  (proxies API/WS to :8080)
```

## Deliberately deferred
Interactive *reply composer* (reply rendering is implemented; composing a reply is a small
follow-up). WebRTC calling remains Phase 2-of-roadmap as specified.
