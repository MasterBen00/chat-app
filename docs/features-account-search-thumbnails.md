# Features: Account Flows + Cross-Conversation Search + Image Thumbnails

Three features. **Implemented and verified at runtime.**

> **Status:** backend `./gradlew test` 8/8 · stack rebuilt (Flyway **V3** applied) · 7/7 account+search
> checks pass live; thumbnail generation + serving verified.

## 1. Account flows (email verification, password reset, change password)

- **V3 migration:** `users.email_verified` + `account_tokens` (hashed, single-use, typed).
- **Email port:** `EmailService` with `LogEmailService` (default — logs the link) and
  `SmtpEmailService` (gated on `app.email.provider=smtp`, uses `spring-boot-starter-mail`).
- **`AccountService`:** issues hashed one-time tokens; on register sends a verification link;
  `verifyEmail`, `requestPasswordReset` (**non-enumerating** — same response whether the email
  exists or not), `resetPassword` (revokes all sessions), `changePassword`, `resendVerification`.
- **Endpoints:** public `POST /auth/{verify-email,forgot-password,reset-password}`; authed
  `POST /users/me/password` and `POST /users/me/resend-verification`. `MeResponse.emailVerified`
  surfaces state to the UI.
- **Frontend:** Forgot/Reset/Verify pages (token from query string), "Forgot?" link on login,
  change-password section in the profile dialog, and an unverified-email banner with "Resend".

  Verified live (tokens read from the log adapter): verify-email → `emailVerified=true`; reset →
  old password rejected (401), new accepted; change-password → 204.

## 2. Cross-conversation search

- `MessageRepository.searchAll` — a native FTS query joined to the caller's **active** memberships
  (authorization built into the query), keyset-paged. `GET /api/v1/messages/search?q=`.
- **Frontend:** the conversation-list search box now also returns matching messages under a
  "Messages" section; clicking opens that conversation.

  Verified: a unique word sent in a conversation is found by the global search.

## 3. Image thumbnails

- On image upload, `AttachmentService` reads dimensions and (for non-GIF images over 480px)
  generates a downscaled **JPEG thumbnail** via `ImageIO`/`Graphics2D`, stored under its own key;
  `width`/`height`/`thumbnailKey` are persisted. Best-effort — a failure never fails the upload.
- File serving resolves either the full or thumbnail key and serves thumbnails as `image/jpeg`.
- **Frontend:** `MessageBubble` shows the thumbnail (lazy-loaded) and links to the full image.

  Verified: 800×600 upload → dimensions captured, thumbnail generated and served as JPEG.

## Bug found & fixed during verification
The non-root container (uid 1001) couldn't write uploads to the **root-owned `uploads` volume** →
file uploads 500'd (`UncheckedIOException: Failed to store file`). Fixed in the backend Dockerfile
by creating + `chown`-ing `/data/uploads` to the `spring` user before the volume mount, so the
named volume inherits 1001 ownership. (Recreating the existing volume was required.)

## Notes
- FCM/SMTP send paths and these new pages are unverified visually (no browser / no real
  Firebase/SMTP) — code compiles, type-checks, and the API flows pass end-to-end.
- Persisted account tokens are single-use; expired ones are left to accumulate (a cleanup job
  like the refresh-token one could prune them).
