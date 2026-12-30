# Astel v1.8.51 - Now Playing Top Bar, Thumb-less Seekbar and Buffering Shimmer

## What changed

Targeted Now Playing UI adjustments only:

1. **Down-arrow collapse button removed**
   - The downward chevron and its circular glass clickable container/background are no longer
     rendered in Now Playing.
   - No replacement icon or button was added.
   - Top-bar spacing and album-artwork positioning are unchanged (same 72 dp / 56 dp bar box).
   - The existing top-left **Close Lyrics** control still appears while the lyrics panel is open,
     preserving lyrics controls and their spacing.
2. **Seekbar thumb hidden**
   - Both the Linear (`NocturneSlider`) and Squiggly (`SquigglySlider`) seekbars now accept
     `showThumb = false` for Now Playing, hiding the circular thumb in resting and dragging states.
   - Track thickness, colours, glow, transition-window cue and progress fill are unchanged.
   - All tap and drag gesture handling for seeking is untouched.
3. **Buffering feedback moved to the seekbar**
   - The Now Playing Play/Pause buttons no longer display `PulseLoader` or dim/hide the icon while
     buffering (`showBufferingIndicator = false`); the normal Play/Pause glyph stays in its original
     position. A small transport-intent helper keeps the icon stable through a buffering interval
     so mid-playback seeks do not briefly flip Pause to Play.
   - While buffering, a soft translucent capsule highlight (`SeekbarBufferingIndicator.kt`) sweeps
     left-to-right along the seekbar track underneath the solid white active progress. Its peak
     alpha is 50%, clearly weaker than the 100% playback-progress line.
   - Sweep timing is 1,150 ms with smoothstep easing; it enters/exits fully outside the rounded track
     caps and is clipped to the track span.
   - It is driven by a single `Animatable` in a `LaunchedEffect(active, bufferingKey)` and read only
     inside the Canvas draw lambda, so frames redraw the seekbar without recomposing player UI.
   - It pauses/hides while scrubbing (`isDragging`), stops immediately when `isBuffering` becomes
     false, resets on track changes (`mediaId`), and falls back to a static subtle highlight at
     62% when reduced motion is enabled.

## Scope preserved

- Player layout, album artwork, title/artist metadata, transport controls positions, lyrics panel,
  background styling, gestures, playback engine/streaming architecture, `applicationId`/namespace
  (`com.nocturne.music`) and signing key are unchanged.
- Mini-player and bottom-navigation Play/Pause usages keep their existing `PlayPauseButton`
  behavior (`showBufferingIndicator` defaults to `true`).

## Verification

- **JVM tests:** full `:app:testDebugUnitTest` passes, including new
  `SeekbarBufferingIndicatorTest` geometry/timing tests.
- **Emulator (API 35, 720x1560):**
  - UI dump confirms no Back/down-arrow semantics or clickable container in normal Now Playing.
  - Mid-drag seekbar screenshot shows the enlarged glowing track with **no circular thumb**;
    releasing at a new position updates playback time/remaining time (seek works).
  - Under throttled network (`adb emu network speed gsm`), seeking triggers `STATE_BUFFERING`
    for ~1.3–1.6 s: captured screenshots show the moving translucent highlight on the unplayed
    track while the Play/Pause button remains a normal icon (no spinner); after buffering ends the
    highlight is gone on the next capture.
  - Paused playback shows no buffering highlight.
  - Lyrics open shows the preserved Close Lyrics button and Translate Lyrics button at their
    original positions; tapping Close returns to Now Playing.
- **Builds:** debug and signed release builds succeed for `1.8.51` (`versionCode 60`) with the
  unchanged release certificate and `com.nocturne.music` package.
