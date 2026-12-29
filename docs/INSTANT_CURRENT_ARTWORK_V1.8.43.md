# Nocturne v1.8.43 — Instant Current Artwork, No Previous-Cover Leakage

## What was still wrong

1. **Strict album-cover resolution delayed the first paint.** `AlbumArtworkRepository` waited for
   square validation and/or an Apple Music catalog lookup before exposing any URL to the player.
   Tracks with provider/video thumbnails that did not pass the strict album policy could end up
   `Unavailable`, leaving the Now Playing card on the neutral placeholder even though the track
   had its own artwork URL.
2. **Now Playing retained the outgoing track's cover layer.** `PlayerArtworkSteadyCard` kept its
   `shown` artwork state across track changes until the new validated cover arrived, so the new
   title/artist could appear over the previous track's cover.
3. **Swipe-carousel neighbour previews borrowed the live cover** as a fallback while their own
   neighbour query was unresolved, showing the current/previous track's art on a different queue
   entry.
4. **Neighbour prefetch only resolved a URL, not the bitmap.** The next/previous raw artwork was
   not warmed in Coil memory/disk, so a fast skip still needed a network fetch/decode before
   painting.

## Fixes

- `AlbumArtworkRepository` now:
  - publishes the current track's own artwork URL **provisionally/immediately** while validation
    and catalog lookup continue in the background;
  - never returns `Unavailable` when the track has a displayable artwork URL — a memory-only
    `RAW_FALLBACK` Ready state is returned instead;
  - pre-warms raw provider thumbnails through `ArtworkRepository.loadCandidateBitmap` so neighbour
    prefetch downloads/decodes them into the shared Coil cache before a skip;
  - persists only validated catalog covers, never raw fallbacks.
- `PlayerArtworkSteadyCard`:
  - resets shown/incoming artwork layers and fade state per track (`remember(artworkTrackKey)`),
    so outgoing artwork cannot paint under a new track;
  - uses the current track's raw URL through `ArtworkRepository` immediately while the validated
    cover is loading, then silently swaps to the validated/high-res cover of the same track.
- `ArtworkCarouselPreviewCard` uses its own neighbour's artwork/raw URL or a neutral placeholder;
  it no longer falls back to the live (previous/current) track's cover.
- Keeps v1.8.42's generation-token widget coordinator, shared source loading, cancellation and
  persistence fixes, plus full-bleed `CENTER_CROP` output.

## Verification

- Instrumented tests: **13 passed**, including new `AlbumArtworkProvisionalFallbackTest`:
  - query uses the preserved original artwork URI (not session endpoint);
  - raw displayable artwork resolves as `Ready` with `RAW_FALLBACK` instead of `Unavailable`.
- Emulator manual checks:
  - "My Name Is Human" (JK) full player paints its cover immediately; mini-player and full player
    artwork match;
  - rapid-next burst while full player is open: 150 ms frame shows the neutral current-track
    placeholder (no previous cover), and the new track's own artwork is displayed once loaded.
- Existing widget rapid-skip/persistence/session-artwork tests remain green.
- JVM suite and debug/release builds verified for version `1.8.43` (`versionCode 52`).
