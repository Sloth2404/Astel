# Nocturne v1.8.42 — Race-Safe Artwork Loading During Rapid Track Changes

## Root causes

1. **Widget renderer not invalidated when a newer track already had cached art.** Starting a slow
   artwork render for track A and then skipping to cached track B/C did not cancel A's job. A's
   late result could still write stale state/artwork into persistence and broadcast an obsolete
   update.
2. **Obsolete-heavy bitmap processing ignored cancellation.** Stack-blur/row loops in
   `WidgetImageProcessor` are CPU-bound and kept running after skip cancellation, delaying the
   latest render. Every generated bitmap generation was also written/encoded even when superseded.
3. **Persistence could pair mismatched generations.** A metadata-only save changed the artwork
   URI while retaining the previous bitmap generation; late/old generations could then be served
   for the new URI after process restart.
4. **Central artwork loader races.** `ArtworkRepository.request` assigned generation tokens inside
   the launched coroutine (so scheduling order could invert requests), did not register/cancel its
   in-flight jobs, and shared Coil loads continued even after every interested caller was gone.
5. **Album cover repo queued obsolete catalog lookups.** Rapid skips left old
   `AlbumArtworkRepository` resolve jobs running ahead of the latest track.
6. `albumArtworkQueryFor` read the derived session URI instead of the preserved original artwork
   URI after v1.8.41.

## Fixes

- Widget artwork now has a single generation-token coordinator:
  - one render/retry in flight; every track change cancels the previous job and invalidates its token
  - results are validated against `pendingArtState` / latest controller state + exact artwork URI
    before caching, persisting or broadcasting
  - previous complete widget artwork stays visible until the new cover is ready
  - bounded retries (`3` attempts) with backoff, then a clear fallback and delayed background retry;
    failures never permanently blank the widget
  - `WidgetImageProcessor` checks cancellation in row/octave loops and between buckets
- Widget source loading now delegates to `ArtworkRepository.loadWidgetArtworkSource`, sharing the
  Coil singleton/disk cache, coalesced in-flight dedupe, bounded bitmap pool and letterbox
  normalization with player/mini-player.
- `ArtworkRepository`:
  - claims generation tokens synchronously in call order and stores/cancels its in-flight jobs
  - cancels shared Coil loads once the last waiting caller cancels
  - bounded transient retries and monotonic base-state merging (no downgrade of high-res/seeded art)
- `AlbumArtworkRepository` cancels superseded current/neighbour resolve jobs so rapid skips cannot
  queue stale catalog lookups behind the latest track.
- `WidgetPersistence`:
  - records the artwork URI associated with each bitmap generation
  - skips obsolete generations before encoding/committing
  - metadata-only URI changes clear any mismatched generation (prevents wrong cover reuse)
  - raw cache hits validate both state URI and generation URI.
- Restored original-URI handling in `albumArtworkQueryFor` for app UI/cache identity.

## Verification

- JVM suite: 123 suites / 1055 tests passed.
- Instrumented tests: 12 passed, including:
  - 30-track rapid next/previous burst with cached + uncached covers; only final green cover
    survives in cache and persistence, no obsolete URI returns a bitmap.
  - Slow HTTP artwork superseded by a fast final track cannot overwrite after its late response.
  - Missing cover keeps previous artwork during retries, then metadata advances and mismatched
    generation is cleared (no stale old cover reused).
  - Widget persistence race tests for rapid bitmap generations and metadata-only updates.
  - Existing 512×512 session artwork provider/cropper/loader tests.
- Emulator UI stress test: 31+ track queue, 55+ rapid media next/previous events in bursts across
  multiple albums/artists; final widget artwork, widget prefs, media-session title and Now Playing
  screen all matched the final track (Saiyaara Teaser then bargad); exactly one persisted bitmap
  generation remained and no crash/playback interruption occurred.
- Debug and release builds verified; signed with existing Nocturne release key; version `1.8.42`
  (`versionCode 51`), package `com.nocturne.music`.
