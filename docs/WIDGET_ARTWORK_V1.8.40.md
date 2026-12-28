# Nocturne v1.8.40 — Full-Bleed Widget & Media Artwork

## Root cause

- YouTube `hqdefault`/`sddefault` thumbnails are 4:3 frames containing a 16:9 picture with baked-in
  black letterbox bars, plus grey/blurred side panels around the square cover.
- The widget processor and the Media3 `BitmapLoader` (`CoilBitmapLoader`) decoded with `FIT` and did
  not strip those baked-in bars. System/third-party home-screen media widgets that consume the
  MediaSession bitmap therefore rendered the 4:3 image inside a square container, exposing black
  bars and grey side margins.

## Fix

- Added shared `ArtworkGeometry` / `ArtworkBitmapCropper` helpers that apply exact uniform
  `CENTER_CROP` (`max` cover scale, centred, clipped) and strip baked-in letterboxing first.
- `CoilBitmapLoader` now publishes a normalized 512×512 full-bleed square bitmap to Media3,
  notifications and system media widgets.
- Nocturne widget buckets are generated from the sanitized source with the same centre-crop
  pipeline; no layout, dimensions, buttons, background or typography changed.
- Widget updates are atomic: only one artwork render runs at a time, stale/cancelled results are
  discarded, the previous complete widget stays visible until the new cover is ready, and state +
  bitmaps are persisted in generation files committed only after every bitmap is written.

## Verification

- JVM tests: 123 suites / 1,055 tests, 0 failures, 0 skipped.
- Instrumented tests: 3 passed (letterbox + side-panel normalization, centre-crop for
  portrait/landscape/square sources, end-to-end `CoilBitmapLoader` output).
- Debug and release builds passed; release APK signed with the existing Nocturne key.
- Version: `1.8.40` (`versionCode 49`), package `com.nocturne.music`, minSdk 24, targetSdk 35.
- Emulator check confirmed full-bleed widget art, atomic track changes and cleanup of old bitmap
  generations.
