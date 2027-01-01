# Astel v1.8.61 - Active Native Lossless Session Verification Fix

## Reported issue
"Active lossless session giving error."

## Root cause
The **Native Lossless Session** row in Profile > Native Lossless (shown as **Verified** when the
session is active) always called `MonochromeSessionManager.openInteractivePrompt()` when tapped,
regardless of the session state. That forced a new Cloudflare/Turnstile challenge and a session
exchange (`POST /session`) even though the stored session was already valid. When the exchange
failed (for example `Native Lossless session check failed (HTTP 410)`), the Verify Native Lossless
dialog showed a red error while the session row still said Verified.

Reproduced on the API 35 emulator with an active stored session: tapping the Verified row opened
"Verify Native Lossless" and displayed "Native Lossless session check failed (HTTP 410)" in red.

## Fix
- `ProfileScreen`: tapping the Native Lossless Session row when `hasValidMonochromeSession &&
  !monochromeSessionAlert` no longer opens the verification dialog. It shows a simple confirmation
  snackbar: **"Native Lossless session is active"**. The verification prompt only opens when the
  session is missing, expired, flagged by a server session alert, or explicitly requires
  interactive verification.
- `MonochromeSessionManager.openInteractivePrompt()` now shares the same guard through the pure
  helper `shouldOpenInteractivePrompt(hasValidSession, sessionAlert, interactiveRequired)` so no
  caller can launch a challenge over an already-active session. For a guarded call it also clears
  any stale prompt/error state and returns without cancelling background renewal timers.
- Genuine verification paths (missing/expired session, `SESSION_REQUIRED` / HTTP 401 invalidation,
  near-expiry background renewal that needs user interaction) are unchanged and still open the
  dialog.

## Verification
- JVM unit test added in `MonochromeQualityTest`: an active verified session never opens the
  interactive prompt, while missing session, session alert, or interactive-required still do.
- Emulator (API 35, `emulator-5554`): seeded an active stored session and Native Lossless quality,
  opened Profile > Native Lossless (row showed **Verified**), tapped the row:
  - Before fix: "Verify Native Lossless" dialog with red "Native Lossless session check failed
    (HTTP 410)".
  - After fix: no dialog/error; snackbar "Native Lossless session is active" appears.
- Full `:app:testDebugUnitTest` passes.

## Release
- Version: `versionCode 70` / `versionName "1.8.61"`
- `Astel-v1.8.61-release.apk` size `85,907,830` bytes
  (`SHA-256 6df38b31fc6764c6836a39f256548b3cc1afd64c5d641a0cf597c6108327c98b`)
- Signed with the unchanged Astel release certificate
  (`1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`).
- Release build (`:app:assembleRelease`, offline) succeeded with the unchanged signing certificate.

## Scope preserved
- Only the Native Lossless session row action, `openInteractivePrompt` guard and its unit test
  changed. Playback engine, streaming sources, verification dialog, background renewal logic,
  queue, notifications and other screens are untouched.
