# Astel v1.8.53 - Editorial Hot Picks Redesign

## What changed

### 1. Editorial Hot Picks cards (`HomeHotPicksSection.kt`)
- Replaced the small square Quick Pick tiles with large, rounded (`24 dp`) Apple Music-style
  editorial covers in the existing horizontal carousel.
- Every card has a distinct static colour story (six authored palettes: warm coral/plum, electric
  blue, amber/rose, teal/navy, violet/orchid, sunset magenta) with a soft radial glow, faint
  concentric ring texture and diagonal grain drawn on a single `Canvas`. There are no looping
  animations; the only motion is the natural `LazyRow` scroll and Coil's one-time fade-in.
- Circular artwork composition: one prominent hero circle with two smaller supporting circles
  (upper-left and lower-right) layered with soft elevation, rim highlights and a halo behind the
  hero. Cards with only one or two usable images centre/balance gracefully.
- A small white-tinted Astel shooting-star mark sits in a translucent dark circle at the top-right
  of every card (no Apple branding). An optional "Playing" pill appears at the top-left when the
  card's mix is the active playback queue.
- Two-line text hierarchy at the bottom-left: a small descriptive label (`Featuring ...`,
  `Because you play ...`, `In your rotation`, `For fans of ...`, `Fresh discovery`, ...) above a
  larger bold title. A layered bottom scrim plus a soft text shadow keeps both lines readable over
  any artwork or palette. Typography scales with card width (`256 dp`-`340 dp`, `20 sp`/`23 sp`
  title) and stays ellipsized to two lines.
- Carousel sizing: `80%` of the available width clamped to `256-340 dp`, `1.06:1` height-to-width
  ratio, `12 dp` gap and the standard editorial page padding, so part of the neighbouring card is
  always visible on phones and small tablets.
- Coil loading: each artwork URL is requested once at a fixed `512 px` decode size (shared by hero
  and supporting circles, cached in the existing memory/disk caches) with no per-circle crossfade
  override, so scrolling reuses cached bitmaps without re-decoding or flickering. Artwork
  placeholders remain the subtle translucent circle gradient, never an unrelated image.
- Accessibility: the card is a single merged button with `onClickLabel = "Play <mix title>"` and
  `onLongClickLabel = "More options"`; decorative artwork/mark images are hidden from TalkBack.

### 2. Real recommendation mixes (`HomeEditorialModels.kt`)
- Added `HomeHotPickKind`, `HomeHotPickVisual` and `HomeHotPickCard`; `HomeHotPicks` keeps its
  existing `tracks` list (still used to de-duplicate the Made for You discovery mix) and gains a
  `cards` list.
- `composeHotPicks(shelves, history, speedDialEntries)` now also feeds
  `composeHotPickCards`, which turns the real discovery picks into up to four editorial mixes per
  refresh:
  1. **Similar Artists** (`Featuring <artist>`)
  2. **Discovery** (`Because you play ...` / `Inspired by your rotation` / `Fresh discovery`)
  3. **Rotation** (`<artist> & Related Artists` / `Worth a listen`)
  4. **Fresh Finds** (`For fans of ...` / `Fresh tracks picked for you`, or `Fresh finds` /
     `Fresh tracks to explore` on a cold start)
- Picks come from the existing `shelf_quick_picks` shelf with the same playable-type filter,
  id/normalized-track-key de-duplication and 12-track cap, and the same curated/remote fallbacks
  as before. Every pick is queued on exactly one card - no track is repeated across cards.
- Anchors are grounded in real listener data only: artists in the listener's heavy-rotation shelf
  (`shelf_heavy_rotation`), history and played speed-dial artists, plus artists actually credited
  on one of the picks. The artist credited on a card's anchor pick is reserved into that card's
  queue. Generic catalog/"Top artists" entries never anchor a card unless they are truly credited
  on a pick or part of the listener's rotation.
- Copy only claims personalisation when listening signal exists. On a cold start (no history,
  speed dial or heavy rotation) the cards stay catalog-oriented: `Featuring <artist>`,
  `<artist> & Fresh Finds`, `Discover new music`, `Artists worth exploring`, `Fresh tracks to
  explore` - never "Because you play", "Similar Artists" or "Related Artists".
- Portraits are real artist images only: heavy-rotation artist cards, speed-dial `ARTIST` entries
  and `type = "artist"` catalog entries (with their real `UC...` browse ids). Track thumbs are
  never promoted to artist portraits; they are only used with their true credit as supporting
  track artwork. Artwork is upgraded through the existing `homeHighResArtworkUrl` helper, and
  only `http(s)` artwork URLs are accepted - no placeholder or fabricated images.
- Card visuals: anchor portrait first (if any), then up to two distinct credited/real images from
  the card's own queue, then distinct track artwork - never duplicated by id or URL. Cards with no
  artist portrait at all fall back to their real track artwork and honest non-personal copy.
- Listening history now contributes normalized artist names (with `- Topic` suffixes stripped);
  unplayed speed-dial artists and collapsed credit strings such as `Sachin-Jigar, Arijit Singh &
  Ed Sheeran` are matched per credited collaborator.

### 3. Playback wiring (`ListenNowScreen.kt`)
- Tapping a card queues that card's real recommendation tracks through the existing
  `HomeViewModel.playPlaylist(tracks, startIndex = 0, ...)` path (the same `HOME_FEED` queue
  source and loading/error callbacks used by other Home playback actions). The mini-player,
  bottom navigation and playback engine behave exactly as before.
- Long-pressing a card opens the existing `TrackQuickActionsSheet` for the card's first track.
- Only the Hot Picks call site changed; Recently Played, Made for You, Favourite Artists, Albums
  You Might Like, Home header and all other screens are untouched.

## Verification
- **JVM tests:** full `:app:testDebugUnitTest` passes, including five new
  `HomeEditorialComposerTest` cases covering grounded mix composition from listening data and
  quick picks, cold-start honesty (no personalisation copy, no unrelated top-artist portraits),
  track-artwork-only fallback, speed-dial artist portraits and unplayed-artist exclusion, and the
  four-card cap with unique queued tracks and unique artwork.
- **Emulator (API 35, `emulator-5554`, 720x1560):**
  - Cold-start profile: four cards render with distinct gradients, the Astel mark, two-line
    hierarchy and a visible next-card peek; copy stays catalog-oriented; swiping reveals all four
    cards with no broken images or clipping.
  - Profile with real speed-dial artists (Arijit Singh, Shreya Ghoshal, Pritam, Alka Yagnik):
    cards switch to `Featuring Arijit Singh` / `Arijit Singh & Similar Artists`, `Because you play
    Shreya Ghoshal` / `New music for you`, `In your rotation` / `Pritam & Related Artists`, and
    `For fans of Arijit Singh` / `Fresh tracks picked for you`, using the real artist portraits and
    real queue artwork.
  - Tapping a card queued its first track in the existing mini-player and surfaced the existing
    YouTube sign-in message on the test emulator; no crash, and the card's queue/playback path is
    the shared Home playlist flow.
- Build: `:app:assembleDebug` and `:app:assembleRelease` both succeed offline; version bumped to
  `versionCode 62` / `versionName "1.8.53"`.
- **Release verification:** `Astel-v1.8.53-release.apk` is `67,178,634` bytes
  (`SHA-256 04e66cb5e286c099a2fb2a5e98bedc71f29052426c6c13223ed71ede434eec74`), signed with the
  unchanged release certificate
  (`1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`), package
  `com.nocturne.music`. Fresh install on the API 35 emulator renders the new Hot Picks covers, and
  an in-place `adb install -r` upgrade from v1.8.52 to v1.8.53 preserves app data and reports
  `versionCode 62` / `versionName 1.8.53` with Hot Picks rendering correctly.

## Scope preserved
- Only Hot Picks data composition, its dedicated section file, its Home call site and tests
  changed. No playback/recommendation logic, database schema, mini-player, bottom navigation,
  Recently Played, Made for You, or other Home sections were altered.
