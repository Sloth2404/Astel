# Nocturne v1.8.39 — Icon-Only Now Playing Controls

Scope: modify only the six Now Playing playback/action controls requested. Artwork, dynamic
gradient, metadata, progress bar, lyrics UI, animations, overall layout and every other screen
were left untouched.

## Changes (all in `features/player/PlayerScreen.kt`, `PlayerMainContent`)

### Main playback controls (3)

- **Previous / Next:** already bare icon canvases; kept `NocturneSkipButton` with white tint,
  unchanged 56 dp invisible touch targets and centre-aligned 18 dp spacing.
- **Play / Pause:** removed the white circular backdrop by passing
  `circleBackgroundColor = null` (was `Color.White`) and changed the icon tint from black to
  white. Icon size (38 dp) remains larger than the 32 dp Previous/Next icons; the 68 dp
  invisible touch target, press-scale animation, buffering PulseLoader and click action are
  unchanged.
- The minimized-Canvas compact pill animation share of the old button code was intentionally
  not touched.

### Bottom action controls (3)

- Removed `.whiteGlassEffect(hazeState, CircleShape)` from **Lyrics**, **Add to Playlist (+)**
  and **Queue**.
- Removed all `.background(...)` container/active-state fills (including the translucent
  active highlight on Lyrics/Queue and the transparent Add backdrop).
- Removed the circular ripple indications (`indication = null`), leaving no visible pressed
  background.
- All three icons now use `Color.White` (previously 80 % white when inactive).
- Preserved 54 dp invisible touch targets, `Arrangement.SpaceEvenly`, `pressableScale`
  feedback, `playlistTriggerBounds` / `queueTriggerBounds` for the liquid sheet handoff,
  trigger-alpha fades and every existing onClick handler.

No changes were made to button positions, sizes, spacing, icon assets or actions.

## Verification

- `:app:compileDebugKotlin` / `:app:assembleDebug` — success.
- `:app:testDebugUnitTest` — **123 suites / 1053 tests, 0 failures, 0 skipped**.
- `:app:assembleRelease` — success, versionCode 48 / versionName 1.8.39, signed with the
  existing release certificate
  (`1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`).
- Emulator `Nocturne_API35` (720×1560): verified Now Playing shows six bare white icons over
  the dynamic gradient — Previous, larger Play/Pause and Next centred above evenly spaced
  Lyrics, Add to Playlist and Queue — with no circles, borders, shadows, glass or ripples.
  Verified Play/Pause toggles playback and updates the icon (play triangle ↔ pause bars),
  Previous/Next remain wired, Lyrics opens the unchanged lyrics UI, Queue opens the queue
  sheet and Add to Playlist opens the playlist sheet. No `FATAL EXCEPTION`.
- In-place upgrade install over v1.8.38 (47 → 48) verified on the emulator.

## Manual QA checklist

- [ ] Six white icons only; no circular container/glass/border/shadow/ripple visible in
      portrait, dark, bright-white or illustrated covers.
- [ ] Play/Pause icon is visibly larger than Previous/Next; bottom icons are evenly spaced.
- [ ] Previous (restart past 3 s / previous track), Play/Pause and Next all work with the
      same invisible touch target sizes.
- [ ] Lyrics, Add to Playlist (+) and Queue open their existing interfaces and maintain the
      same sheet trigger bounds/fade animations.
- [ ] Artwork, gradient, metadata, timeline, lyrics UI, transitions and layout are unchanged.
