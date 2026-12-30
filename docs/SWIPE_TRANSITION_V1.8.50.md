# Astel v1.8.50 - Apple Music-style Swipe Transition

## What changed

Swiping the Now Playing artwork left or right is now a two-part, stationary transition modeled
on Apple Music instead of the previous horizontal YouTube Music-style carousel slide.

1. **Metadata transitions first.** On swipe commit the song title and artist run a subtle fade and
   small vertical glide: the outgoing text fades out over 140 ms while the incoming text fades and
   glides in from 70 ms to 310 ms (`META_FADE_OUT_MS`, `META_FADE_IN_DELAY_MS`, `META_FADE_IN_MS`).
2. **Artwork crossfades in place.** The artwork never slides, translates, scales, rotates or
   page-turns during the drag or after release. Starting 110 ms after the metadata fade begins
   (`SWIPE_ARTWORK_START_DELAY_MS`, anchored to the frame the metadata transition actually starts),
   the previous cover dissolves into the next cover over 260 ms (`SWIPE_ARTWORK_FADE_MS`). The
   outgoing bitmap stays opaque underneath while the incoming bitmap fades in on top using a
   draw-phase `graphicsLayer { alpha = ... }` so the animation does not recompose the screen.
3. **Previous cover retained until ready.** The outgoing cover remains on screen while the next
   track's validated bitmap resolves; if it resolves late the crossfade begins as soon as it is
   ready. There is no placeholder flash and no wrong-track cover.
4. **Rapid consecutive swipes stay safe.** Each swipe re-arms stationary artwork retention for the
   new target and cancels/replaces the in-flight metadata and artwork transitions. The existing
   `resolveArtworkCrossfade` reducer decides whether an in-progress incoming layer has become the
   new base (>= 50% visible) or is replaced, so stale covers never remain and no backward jump is
   shown. Retention is pinned to the expected incoming track key, expires after 3 s for a stuck
   cover and is cleared by any non-swipe change, so it can never leak onto an unrelated track.

## Scope

- Only the swipe-based track transition animation and the player artwork's cover-layer state
  changed (`SwipeTrackTransition.kt`, `PlayerScreen.kt`).
- Gesture detection, swipe thresholds, direction logic and haptics (`ArtworkGestures.kt`,
  `ArtworkGestureLogic.kt`) are unchanged; the drag-preview translation callbacks were simply no
  longer used by swipes.
- Transport-button Previous/Next keep the existing 300 ms horizontal carousel slide and neighbour
  preview layer (`SLIDE_DURATION_MS`). The button path clears swipe artwork retention and keeps the
  carousel handoff snap.
- Non-swipe track changes (auto-advance, unanimated skips, button handoffs) still reset cover layers
  immediately so an old cover is never shown under a new track's title.
- Player layout, artwork geometry, playback controls, lyrics, background styling, playback
  engine/streaming architecture, `applicationId`/namespace (`com.nocturne.music`), signing key and
  all existing functionality are unchanged.

## Verification

- **JVM tests:** full `:app:testDebugUnitTest` suite passes (including the rewritten
  `SwipeTrackTransitionTest`, `ArtworkCrossfadeStateTest`, `ArtworkCarouselTest` and
  `ArtworkGestureLogicTest`).
- **Emulator (API 35, 720x1560):** verified swipe left and swipe right on Now Playing; recorded
  frame-by-frame the artwork region is a linear crossfade between the outgoing and incoming
  bitmaps with no spatial translation; metadata transition starts before the artwork crossfade;
  rapid consecutive swipes finish on the correct track with no crash or blank/wrong cover.
- **Transport buttons:** Previous/Next still change tracks with the existing slide behavior.
- **Builds:** debug and signed release builds succeed for `1.8.50` (`versionCode 59`) with the
  unchanged release certificate and `com.nocturne.music` package.
