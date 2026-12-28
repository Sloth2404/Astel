# Nocturne v1.8.38 — Immersive Full-Bleed Now Playing

Requested scope: redesign only the actual Now Playing player screen to match the supplied
Apple Music iPhone reference. Other redesigned screens and the existing lyrics UI were left
unchanged.

## 1. Audit before editing

- **Entry point:** `features/player/PlayerScreen.kt` (`PlayerScreen`, `PlayerMainContent`,
  `PlayerArtworkCard`, `PlayerArtworkSteadyCard`, `PlayerProgressRow`, `PlayerMenuSheetDialog`,
  `PlayerAddToPlaylistDialog`, `PlayerQueueSheetDialog`).
- **Host:** `MainActivity` / `UnifiedPlayerOverlay` present `PlayerScreen` as a persistent
  overlay above the navigation shell with one `PlaybackState` from `PlaybackController`.
- **Playback path (untouched):** UI -> `PlaybackController` -> Media3 `MediaSessionService`
  (`NocturnePlaybackService`) / `QueueManager`; notifications, audio focus, headset/Bluetooth,
  Android Auto, crossfade, audio quality resolution and streaming sources were not modified.
- **Artwork pipeline (reused):** `AlbumArtworkRepository` validates/resolves the square cover,
  seeds the bitmap into `ArtworkRepository`, `PlayerArtworkSteadyCard` crossfades between
  retained and incoming layers, and neighbours are prefetched. No new image loader or cache was
  introduced.
- **Lyrics (untouched):** `CrossfadingPlayerLyricsSlots`, `SyncedLyricsView`, Kinetic, Timeline,
  NeonRain and `PlayerLyricsSlotView` were not edited. The Lyrics button still toggles
  `st.isLyricsOpen`; the top-bar close/translate controls remain intact.
- **Before state:** portrait used a centred rounded square cover (`ContentScale.Fit`, 16 dp
  radius, 1 dp border) between the top bar and a bottom controls deck with shuffle / previous /
  play-pause / next / repeat; the three-dot Options button lived in the top bar; title/artist
  used the frosted-glyph blur effect.

## 2. Implementation

### Full-bleed artwork stage (portrait)

- Geometry in `PlayerScreen` now targets `topPadding = 0`, `paddingStart/End = 0`,
  `artworkWidth = screenWidth`, `artworkRadius = 0`, `borderAlpha = 0` and a responsive portrait
  height (roughly 53–68 % of viewport height, reaching just behind the metadata row).
- `PlayerArtworkGeometry.fullBleedArtwork` tells the artwork layers to switch from
  `ContentScale.Fit` to **centre `ContentScale.Crop`** (source proportions preserved, never
  stretched) and suppresses card borders/clipping. `PlayerArtworkSteadyCard` still draws the
  exact same validated bitmap/caching/crossfade pipeline.
- `playerArtworkMorphModifiers` gains an optional `fullBleedFadeProvider`. In steady state it
  applies a draw-phase `DstIn` vertical alpha mask: opaque at the top, beginning the dissolve
  around 46 %, nearly transparent by 84 % and fully transparent at the bottom. The layer is
  offscreen only while the mask is active. During mini-player expansion the mask reveal ramps
  in with morph progress, so the dock-to-player handoff remains continuous.
- Swipe-carousel preview cards (`ArtworkCarouselPreviewCard`) use the same full-bleed crop and
  `DstIn` bottom fade, so previous/next drags match the live stage instead of showing old
  rounded cards.
- A full-screen, non-interactive overlay at `zIndex(1f)` (above artwork, below Player UI)
  adds a soft top gradient for status-bar icons/back glyph and a restrained bottom scrim that
  preserves the artwork-derived `AmbientArtworkBackground` hue while guaranteeing contrast
  for title, timeline, transport and bottom controls. It fades with the artwork during lyrics
  opening and Canvas playback.
- The top-left collapse/close button keeps its glass effect and receives a dark lens overlay
  so the glyph stays readable on bright covers.
- **Landscape:** unchanged two-pane layout (left rounded cover / right controls) because the
  full-bleed top-stage model is portrait-specific. **Canvas mode:** unchanged full-screen video
  stage; full-bleed static artwork is disabled while Canvas is active.
- **Lyrics opening:** the artwork still fades out in place as before; the new scrim fades with
  it, and the lyrics layers are unchanged.

### Metadata row

- Title and artist remain over the lower artwork/gradient region at the top of the controls
  deck. `enableTextBlur` is now `false` for both player title and artist (crisp white text;
  artist at 78 % white), removing the frosted-glyph dimming on artwork-derived backgrounds.
- The favourite heart and the three-dot Options button now sit side by side on the right in
  translucent circular lenses. The three-dot trigger was moved out of the top bar into the
  metadata row (same `showMenuSheet` action, same trigger-bounds/liquid-sheet handoff).
- The metadata end area widens from 48 dp to 92 dp (96 dp while minimising Canvas) to fit both
  buttons; title/artist still marquee when long.

### Timeline and transport

- `PlayerProgressRow` is unchanged functionally: same seek bar styles (linear / squiggly),
  scrubbing, crossfade/Mixing cue, quality label + audio pipeline dialog. Only the time
  formatter changed from `mm:ss` to Apple-style `m:ss` for elapsed and `-m:ss` remaining.
- Transport row now contains only **previous / play-pause / next**, horizontally centred with
  18 dp spacing. Morph target coordinates are still reported through `onGloballyPositioned` so
  the shared mini-player expansion stays aligned.
- **Shuffle** and **Repeat / Repeat One** were added to the top of the existing Options sheet,
  preserving access to both playback modes through the existing `onShuffleClick` /
  `onRepeatClick` callbacks. Alert messages (`Shuffled` / `Shuffle Off`, `Repeat All` /
  `Repeat One` / `Repeat Off`) match the previous transport behaviour.

### Bottom controls and volume

- Bottom row still contains exactly three controls: **Lyrics**, **Add to Playlist (+)**, and
  **Queue**, with unchanged click handlers, trigger bounds and dialogs.
- There is no volume slider or replacement volume UI.

### System bars / rotation fix

- `MainActivity.onCreate` now calls `enableEdgeToEdge` with an explicit dark baseline style
  instead of the auto style. Previously EdgeToEdge registered an auto-style configuration-change
  view that re-applied light system-bar flags after rotation, leaving a white navigation-bar
  strip.
- System-bar contrast is re-applied on `ON_RESUME` and whenever Paper/Now Playing visibility
  changes. Now Playing is treated as dark/artwork-backed even when opened over a Paper light
  tab, so its status/navigation icons remain light.
- Navigation-bar padding and `animatedStatusBarsPadding` remain in place; the artwork itself
  draws edge-to-edge beneath both system bars.

## 3. Files changed

- `app/src/main/java/com/nocturne/music/features/player/PlayerScreen.kt`
  - full-bleed geometry/flag and full-bleed-aware morph modifier arguments
  - bottom-fade mask, top/bottom scrim, back-button lens
  - metadata heart + three-dot row; top-bar ellipsis removed
  - centred three-control transport row; shuffle/repeat moved to Options sheet
  - full-bleed crop/fade for live card and carousel preview cards
  - crisp title/artist, `m:ss` time labels
  - Options sheet Shuffle + Repeat rows
- `app/src/main/java/com/nocturne/music/MainActivity.kt`
  - explicit dark EdgeToEdge baseline, resume re-application, Now Playing-aware bar contrast
- `app/build.gradle.kts` — versionCode 47 / versionName 1.8.38
- `README.md`, `update.json`, this document

Not modified: lyrics views/components, `PlayerProgressRow` seek logic, `AmbientArtworkBackground`,
`AlbumArtworkRepository`, `ArtworkRepository`, `PlaybackController`, `NocturnePlaybackService`,
`QueueManager`, Media3/session/notifications/audio focus, queue/playlist/options dialogs'
functionality, and all other screen redesigns from v1.8.37.

## 4. Verification

- `:app:compileDebugKotlin` — success.
- `:app:assembleDebug` — success.
- `:app:testDebugUnitTest` — **123 suites / 1053 tests, 0 failures, 0 skipped**.
- `:app:assembleRelease` — success, signed with the existing Nocturne release certificate
  (SHA-256 `1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`, identical to
  v1.8.36/v1.8.37), package `com.nocturne.music`, versionCode 47 / versionName 1.8.38.
- In-place upgrade on `Nocturne_API35`: v1.8.37 (versionCode 46) -> v1.8.38 (versionCode 47)
  installed successfully; release build launched with existing history/queue/preferences
  retained, and Now Playing opened from the mini-player with the full-bleed layout.
- Emulator `Nocturne_API35` (720×1560, `-gpu host` for stable hardware-accelerated rendering):
  - Opened Now Playing from the mini-player on dark, bright-white (`Weak And Powerless`) and
    illustrated covers; confirmed full-bleed top artwork, seamless colour-derived lower
    gradient, crisp metadata, heart + three-dot alignment, timeline, three-control transport
    and three bottom buttons.
  - Verified next-track button and horizontal swipe switch the full-bleed artwork/title and
    palette without flashes or crashes.
  - Verified Options sheet opens from the metadata ellipsis and toggles Shuffle
    (Off → On, red accent) and Repeat (Off → All → One).
  - Verified Lyrics opens the unchanged existing lyrics UI (BiniLyrics synced view) and closes
    from the existing top-left X.
  - Verified Queue sheet and Add to Playlist sheet still open from their buttons.
  - Switched to the Paper light theme and opened Now Playing from Home: now-playing bars use
    light icons on dark artwork; closing returns to dark icons on the light Paper Home.
  - Rotated portrait → landscape → portrait: landscape two-pane player renders; portrait
    returns without the previous white navigation-bar strip (app window shows no stale
    `LIGHT_*` flags).
  - No `FATAL EXCEPTION` during the above checks.

## 5. Known limitations / notes

- The portrait stage centre-crops the validated square cover to fill the edge-to-edge top
  region; proportions are preserved but the extreme left/right of the square may be cropped.
  Landscape and Canvas continue to use the original uncropped Fit/presentation.
- The emulator's 3-button navigation glyph colour stays the AOSP default dark grey; this is
  independent of the app (present in untouched builds as well). The white navigation-bar
  strip regression after rotation is fixed.
- As before, provider availability/network conditions can leave a track buffering or show a
  quality-upgrade label; playback/stream logic was not changed by this redesign.
- No physical device/90–120 Hz profiling was available; emulator used a software/host GPU.

## 6. Manual QA checklist

- [ ] Portrait Now Playing: artwork starts at the top edge, fills width, has no card edge and
      dissolves smoothly into a colour gradient from the current cover; test dark, bright and
      illustrated covers.
- [ ] Title/artist are crisp; heart + three-dot sit on the right and stay legible; three-dot
      opens Options with Shuffle and Repeat/Repeat One working.
- [ ] Progress bar seeks; elapsed `m:ss` and remaining `-m:ss` update; quality chip opens audio
      pipeline; Mixing cue still appears during AutoMix/crossfade.
- [ ] Previous (restart past 3 s / previous track), play/pause and next all work; no
      shuffle/repeat glyphs remain in the transport row.
- [ ] Swipe left/right changes tracks with full-bleed preview fade; double-tap ±10 s seek still
      works; drag down collapses to the mini-player and re-expanding has no jump.
- [ ] Lyrics button opens the existing lyrics screen unchanged; closing restores Now Playing.
- [ ] Add to Playlist and Queue open their existing sheets; bottom row has exactly three
      controls; no volume slider exists.
- [ ] Landscape two-pane player renders correctly; rotating back leaves no white navigation
      strip and bars remain readable.
- [ ] Paper theme → open Now Playing → light system icons on dark artwork; close → dark icons
      on Paper light screens.
- [ ] Background/notification/lock-screen/headset controls and stream error recovery still
      behave as before.
