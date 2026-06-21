# Phase 8 — WebRTC Voice & Video Calling

Implements the feature deferred in the brief ("voice/video calling APIs … prepared … actual
WebRTC can be phase 2"). 1:1 audio/video calls with **peer-to-peer media** — only SDP/ICE
signaling crosses the server.

> **Status:** backend compiles + 8/8 tests pass · frontend type-check clean + build succeeds.

## Architecture

```
Caller browser ──WS── Spring (stateless relay) ──WS── Callee browser
  RTCPeerConnection        /app/calls/{id}/signal         RTCPeerConnection
  getUserMedia             → /user/queue/calls            getUserMedia
        └──────────────  media flows peer-to-peer (P2P)  ─────────────┘
```

The server **never sees media** and stores no call state — it authorizes both parties as
conversation members, stamps `from`, and forwards the signal to the target's user queue.

## Backend (new)
- `WsEventType.CALL_SIGNAL` — one envelope; the step lives in the payload's `type`.
- `CallSignal` — `{ callId, type, to, media, sdp, candidate, from, conversationId }`.
- `CallController` `@MessageMapping("/app/calls/{conversationId}/signal")` — membership-checks
  both endpoints, relays via `EventBroadcaster.sendToUser(...)` (so it also works across the
  Phase-7 cluster).
- `IceServerController` `GET /api/v1/calls/ice-servers` — serves STUN/TURN config from
  `app.webrtc.ice-servers` (defaults to Google STUN; add TURN for production NAT traversal).

## Signaling sub-protocol (`type`)
`OFFER` (invite + SDP) · `ANSWER` (SDP) · `ICE` (candidate JSON) · `REJECT` · `CANCEL` (caller
aborts pre-answer) · `END` (hang up) · `BUSY` (callee already in a call).

## Frontend (new)
- `stores/call.store.ts` — state machine (`idle → outgoing/incoming → connecting → active →
  ended`) + `MediaStream`s (shallowRef).
- `composables/useWebRTC.ts` — the engine: `getUserMedia`, `RTCPeerConnection`, offer/answer/ICE
  exchange, mute/camera toggles, teardown. Registers a single signal handler on
  `useWebSocket().onCallSignal`.
- `useWebSocket` extended: subscribes `/user/queue/calls`, dispatches `CALL_SIGNAL`, and exposes
  `sendCallSignal`.
- `features/call/CallOverlay.vue` — incoming-call prompt + full-screen in-call UI (remote video,
  local PiP, audio-call avatar view, mute / camera / hang-up, live duration). Mounted globally in
  `MessengerView`, so calls work regardless of the open conversation.
- Audio/video call buttons in the chat header for **direct** conversations.

## Limitations & next steps
- **1:1 only.** Group calls need an SFU (e.g. mediasoup/LiveKit) — the signaling envelope already
  carries `to`, so it extends to mesh/SFU.
- **TURN required in production.** Public STUN alone fails on symmetric NATs; configure
  `app.webrtc.ice-servers` with a TURN server (coturn).
- **Browser secure-context:** `getUserMedia` needs HTTPS (or localhost in dev).
- Call history/missed-call records aren't persisted yet — a `calls` table + a `CALL` system
  message would slot in behind the existing message model.
