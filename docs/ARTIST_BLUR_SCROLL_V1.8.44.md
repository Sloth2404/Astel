# Nocturne v1.8.44 — Scroll-Driven Artist Hero Blur

## What was wrong

The artist profile hero was a parallax backdrop: as the `LazyColumn` scrolled, the whole hero
(photo, motion canvas, foot merge, scrim and wash) simply translated upward with the list. There
was no progressive blur or foreground fade, so the sharp artist photo disappeared off-screen and
the screen transitioned straight to the flat palette background instead of dissolving into the
heavily blurred backdrop shown in the reference design.

## Fixes

- **Real scroll-driven progress.** `SharedArtistProfileContent` converts the actual
  `LazyListState` scroll offset into a normalized `0f..1f` progress over the artist header
  height (`artHeight + 20.dp`). Progress is `0` at the top, increases linearly with scroll, and
  saturates at `1` once the header item leaves the viewport. Scrolling back up unwinds through
  the same curve and restores `0` at the top.
- **Two independent hero layers.**
  - A fixed **background layer** stays in place, scales from `1.00` to `1.08`, and progressively
    blurs from `0dp` to `36dp` as progress rises.
  - A separate **foreground layer** holds the sharp photo, optional Motion Artwork canvas video
    and the soft blurred foot merge. Its alpha fades from `1f` to `0f` while sharing the same
    scale, so the foreground sharp image dissolves into the blurred backdrop in place without
    ghosting or doubling.
- **Efficient per-frame rendering.** On Android 12+ (API 31+) the background uses a GPU
  `BlurEffect(radius, radius, TileMode.Clamp)` inside a `graphicsLayer` block. Scroll progress is
  read only inside `graphicsLayer` lambdas (backed by `derivedStateOf`), so scrolling updates
  blur, scale and alpha in the draw/layer phase without recomposing the artist screen each frame.
- **Older-Android fallback.** Below API 31 there is no RenderEffect blur, so the screen loads one
  small 300px-wide software-decoded copy of the hero, runs `StackBlur` once off the main thread,
  caches the resulting `ImageBitmap` and crossfades it in with scroll progress. It never blurs on
  the UI thread per frame.
- **Preserved artist identity.** Dynamic palette extraction and application (`dynamicBg`,
  `dynamicAccent`, `playColor`, `wash`), header logo/name, top scrim, wash gradient, Haze glass
  source, hero image request, canvas playback and soften-foot behavior are unchanged. No changes
  were made to the New tab, Now Playing, lyrics or playback.

## Verification

- **JVM tests:** `ArtistHeroScrollTransformTest` covers normalized header-collapse progress,
  clamping/NaN handling, monotonic blur/alpha/scale curves, symmetric reverse-scroll values,
  and the software-blur crossfade alpha. Full unit suite passes with **1060 tests, 0 failures**
  across 124 suites.
- **Emulator (API 35, 720×1560 @ 280dpi), The Weeknd artist profile:**
  - Top: original sharp full-bleed hero, progress `0` (background-only Laplacian variance
    `22.12`).
  - Incremental motion-event drag through the header collapse: background-only patch sharpness
    falls monotonically `22.12 → 7.74 → 5.49 → 3.59 → 1.75 → 1.48`, while content moves normally
    and the fixed backdrop visibly blurs.
  - Collapsed: heavily blurred backdrop behind the latest-release card and sections.
  - Reverse drag back to the top: sharpness rises symmetrically
    `3.19 → 4.61 → 7.46 → 16.36 → 22.12`, and the final top frame matches the original top
    frame exactly.
  - Gojira profile (motion-art logo/name) also verified at top and after collapse with no
    regressions to the dynamic background/palette.
  - Pre-API-31 software fallback path exercised on the emulator by forcing the fallback branch:
    top sharp, mid crossfade, collapsed heavy blur all render correctly.
- **Instrumented tests:** all **15 tests pass** across artwork, widget, persistence and UI suites.
- **Builds & upgrade:** debug and signed release builds verified for version `1.8.44`
  (`versionCode 53`), signed with the same release certificate as v1.8.43; in-place upgrade from
  installed v1.8.43 release to the v1.8.44 release APK succeeded on the API 35 emulator.
