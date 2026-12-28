# Nocturne v1.8.41 — Nothing OS Media Widget Artwork Fix

## Why v1.8.40 still showed bars in Nothing OS Media Player

The Nothing OS Media Player widget does not only consume the bitmap Nocturne publishes through
MediaSession. It also reads the platform legacy metadata artwork URI
(`android.media.metadata.ALBUM_ART_URI` / `ART_URI` / `DISPLAY_ICON_URI`) and loads that URI
directly. When those URIs still pointed at a raw 4:3 YouTube thumbnail, Nothing's ImageView
fit-centered that 4:3 image inside its square widget: black letterbox bars top/bottom and the
thumbnail's grey/blurred side panels around the square cover.

## Fix

- Added `SessionArtworkContentProvider` (`content://com.nocturne.music.sessionart/square/...`):
  - HMAC-signed read-only URI, so external widgets cannot request arbitrary URLs/local files.
  - Loads the existing artwork source through Coil, strips baked-in letterboxing, applies exact
    `CENTER_CROP`, and returns a cached 512×512 full-bleed PNG.
- `MusicService.buildMediaItem` now sets `MediaMetadata.artworkUri` to that session URI and keeps
  the original full-resolution URL in `EXTRA_ORIGINAL_ARTWORK_URI`.
- `NowPlayingState`, PlaybackController, PlayerScreen, queue checkpoints, history, crossfade and
  Android Auto resolution read the original artwork URI for Nocturne's own UI and caches.
- MediaSession legacy metadata now exposes the signed square content URI in all three artwork URI
  keys **and** the normalized 512×512 bitmap. This covers both bitmap-consuming and
  URI-consuming versions of the Nothing OS widget (and other system media widgets).

## Verification

- Android instrumented tests: 6 passed.
  - `SessionArtworkContentProviderTest` verifies an external read returns a 512×512 full-bleed
    image from a 4:3 letterboxed source, forged URIs are rejected, and wrapped metadata preserves
    the original URI for app UI.
  - Real MediaSession probe confirmed `ALBUM_ART=512x512`, `DISPLAY_ICON=512x512`, and
    `ALBUM_ART_URI`/`ART_URI`/`DISPLAY_ICON_URI` all set to the signed
    `content://com.nocturne.music.sessionart/square/...` URI; reading that URI from another
    process returned a 512×512 PNG.
- JVM test suite and debug/release builds verified for v1.8.41 (`versionCode 50`).
- Version uses the existing release signing certificate; package `com.nocturne.music`.
