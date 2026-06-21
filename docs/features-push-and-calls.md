# Features: Push Notifications + Call History

Two features built on the existing seams. **Implemented and verified at runtime.**

> **Status:** backend `./gradlew test` 8/8 · stack rebuilt (Flyway **V2** applied) · 5/5 feature
> checks pass live.

## 1. Push notifications — real FCM

- **`device_tokens` table** (V2) + `DeviceToken` entity/repo/service.
- **Registration API:** `POST /api/v1/users/me/devices {token, platform}` (idempotent upsert) and
  `DELETE /api/v1/users/me/devices?token=…`. Clients call this after login / on logout.
- **`FirebasePushNotificationService`** (replaces the stub; active when `app.push.provider=firebase`):
  resolves the user's tokens, sends a multicast notification via `firebase-admin`
  (`sendEachForMulticast`), and **prunes** tokens FCM reports `UNREGISTERED`/`INVALID_ARGUMENT`.
  Credentials via `GOOGLE_APPLICATION_CREDENTIALS` (application-default).
- Wiring is unchanged: `NotificationDispatcher` already fires async pushes to **offline** members
  on each message — now backed by a real provider.

Verified: register / idempotent re-register / unregister all return `204`.

> **Honest scope:** the FCM *send path* compiles and is gated off by default (`provider=log`), so
> it isn't exercised end-to-end here — that needs a real Firebase project + a client that obtains
> an FCM token (web push additionally needs a service worker + VAPID key). The backend is complete;
> client token acquisition is platform-specific.

## 2. Call history + missed calls

- **`calls` table** (V2) + `Call` entity (`RINGING → ANSWERED → ENDED | MISSED | DECLINED`).
- **`CallService`** observes the signaling stream from `CallController` (the relay stays stateless)
  and records the lifecycle: OFFER creates the row, ANSWER marks answered, END/REJECT/CANCEL/BUSY
  terminate it — **idempotently** (duplicate hang-ups from both peers are no-ops).
- On a terminal event it writes a **`CALL` message** into the conversation timeline (new
  `MessageType.CALL`, migration extends the `messages` CHECK constraint), e.g.
  `Voice call · 2:14`, `Missed video call`, `Voice call declined`. It broadcasts live and becomes
  the conversation's last-message preview.
- **Frontend:** `MessageList` renders CALL entries as a centered call pill (phone icon; **red** for
  missed). No call-overlay change needed — the message simply appears when a call ends.

Verified: answered call → `Voice call · 0:00`; cancelled-while-ringing → `Missed video call`.

## Notes / next
- Persisted call rows enable a future "Calls" tab / recent-calls list (`GET /me/calls`) — the data
  is already captured.
- Group calls would extend `Call` to participants + an SFU (Phase-4-of-roadmap).
