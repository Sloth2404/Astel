# Astel v1.8.62 - Native Lossless migrated to the new Monochrome/Spectrima API

## Reported issue
"Active lossless session giving error." After v1.8.61 stopped the active session row from opening
the verification dialog, Native Lossless still failed with the same `Native Lossless session check
failed (HTTP 410)` error and playback could not use Native Lossless.

## Root cause
Monochrome retired the old `apiv2.monochrome.st` API host. Every old endpoint used by Astel now
returns **HTTP 410 Gone**:

- `https://apiv2.monochrome.st/session` (session verification/exchange)
- `https://apiv2.monochrome.st/catalog/...` (catalog search)
- `https://apiv2.monochrome.st/listen/...` (playback resolution)
- `https://apiv2.monochrome.st/default/...` (fallback track resolution)

Because Astel still called those retired endpoints, session verification/renewal failed with
`HTTP 410` and Native Lossless streams could not be resolved. This was not a UI bug: the backend
protocol itself had moved.

## New protocol (mapped from the live monochrome.st web client and verified against the live API)
- Catalog/search: `GET https://api.spectrima.org/api/catalog/search/tracks?q=...&limit=...`
  returns the same `tracks` schema (`id`, `title`, `artistNames`, `duration` in ms, `artwork`).
- Playback resolver: `GET https://api.spectrima.org/api/v2/play/{urlencodedId}?q=lossless|high|low`,
  optionally `&failed={rid}` to skip a source whose media fetch failed. It returns JSON such as
  `{"url":"/api/media/audio/<token>","rid":"...","quality":"lossless","lossless":true,
  "format":"flac","bitrate":989,...}`.
- Media URL: resolved against `https://api.spectrima.org/api` (for example
  `https://api.spectrima.org/api/media/audio/<token>`), verified to stream real FLAC for
  `lossless` and lossy audio for `high`/`low`.
- Session exchange: `POST https://api.jukebox.work/session` with JSON `{"token":"<turnstile token>"}`
  returns `{"session":"...","expires":<epoch seconds>}`. The challenge page
  `https://monochrome.st/challenge` and its Turnstile site key are unchanged, so the existing
  WebView challenge flow remains valid.
- The web client only appends the `s=<session>` query parameter to URLs served from
  `api.jukebox.work`; the signed `api.spectrima.org` media URL is used as-is.

## Fix
- `MonochromeSource.kt`:
  - Replaced all old `apiv2.monochrome.st` constants with the new Spectrima catalog, play resolver,
    media base and jukebox session endpoint.
  - Added `buildPlayUrl`, `parsePlayResponse`, `resolvePlaybackUrl` and
    `appendSessionTokenIfRequired` helpers.
  - Reworked `stream()`/probing: call the playback JSON resolver, resolve the media URL, probe it
    with a small `Range: bytes=0-63` request (`peekBody(64)`), then return a `SourceStream` backed
    by the resolved media URL with the detected format (FLAC/lossless bit depth and sample rate,
    AAC/MP3/Opus fallbacks preserved).
  - Restored source-fallback behavior matching the web client: 400/404/410 move to the next
    quality tier; 429 honours `retryAfter` (header or JSON body) with bounded retries; 5xx and
    network failures retry briefly; a failed media probe/expired signed media URL retries the play
    resolver with `failed=<previous rid>` up to 3 attempts.
  - Session 401/403 responses only invalidate the stored session when the server reports a session
    problem (HTTP 401 or `SESSION_REQUIRED`); a signed Spectrima media token returning 401/403 now
    simply requests another source instead of discarding a valid session.
  - Session exchange sends JSON + `Accept: application/json` + `Origin`/`Referer`
    (`https://monochrome.st`) and reports the server error code (for example
    `HTTP 403: CHALLENGE_FAILED`) when present.
  - Expanded `isMonochromeHostUrl` to `monochrome.st`, `spectrima.org` and `jukebox.work` (and
    subdomains) and added `clearMonochromeCooldowns()` covering all three host roots.
- `MonochromeSessionManager.kt` and `NocturnePlaybackService.kt`: session verification/renewal and
  session recovery now clear cooldowns for all new Monochrome hosts, not only `monochrome.st`.

## Verification
- JVM unit tests updated in `MonochromeQualityTest` for the new play URL builder (including
  `failed=<rid>`), play JSON parsing, relative media URL resolution, session-token attachment only
  for `api.jukebox.work`, new host detection, and session URL extraction.
  Full `:app:testDebugUnitTest` passes.
- Live API checks: old `apiv2.monochrome.st` endpoints return HTTP 410; new catalog search returns
  HTTP 200; new play resolver returns HTTP 200 JSON; resolved media URLs return HTTP 206 audio/FLAC
  with valid `fLaC` headers; `POST api.jukebox.work/session` with a dummy token returns
  `403 {"error":"CHALLENGE_FAILED"}` (reachable, not 410).
- Emulator (API 35, `emulator-5554`) with seeded active Native Lossless session and Native Lossless
  quality: searched and played "Blinding Lights". Logs show
  `QualityUpgrade: Upgrade found for J7p4bzqLvCw: Lossless FLAC 24-bit 44kHz 1058kbps from Native
  Lossless`, followed by `C2SoftFlacDec` decoding 44100 Hz / 2 channels and advancing playback.
  No HTTP 410 or session error occurred, and the stored session token was retained.

## Release
- Version: `versionCode 71` / `versionName "1.8.62"`
- `Astel-v1.8.62-release.apk` size `85,907,829` bytes
  (`SHA-256 0de5fbf7337a3aa84864b5f77a8262b1bcfd74231a19ec4d711463a5832e5d87`)
- Signed with the unchanged Astel release certificate
  (`1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`).
- Release build (`:app:assembleRelease`, offline) succeeded.

## Scope preserved
- Changes are limited to the Native Lossless API client, Monochrome host/cooldown handling and
  its tests. Playback engine, queue, streaming behavior, notifications, background playback, the
  verification dialog UI and the v1.8.61 active-session row behavior are unchanged.
