# Astel v1.8.60 - Distinct Hot Picks Covers and Manual-only Recently Played

## Root causes found during inspection
1. **Every Hot Picks card used the same template.** `HomeHotPickCardView` rendered one shared
   `HotPickBackdrop` (gradient + glow + concentric rings + diagonal grain), one shared three-circle
   `HotPickArtworkComposition` and one shared text block for every card; only the palette selected
   by `index % HotPickPalettes.size` changed. That is why the carousel looked like the same card
   recoloured.
2. **Recently Played included every played track.** `PlaybackController` added every track to
   `history` after 20 seconds of playback with source `"auto"`, regardless of how playback started.
   `HomeEditorialComposer.composeRecentlyPlayed` then merged all history entries with every speed
   dial entry (speed dial also records each queue transition, including auto-advance, radio and
   automix), so every queued/naturally advancing song, and speed-dial-only tracks, appeared under
   Recently Played.

## What changed

### 1. Hot Picks: four structurally different cover archetypes (`HomeHotPicksSection.kt`, `HomeEditorialModels.kt`)
The single palette/template renderer was replaced by four independent cover bodies, one per
`HomeHotPickKind`. A four-card refresh always contains one of each:

- **Featured / Similar Artists — flat artist-disc cover.** Solid muted tone (berry, slate, plum,
  moss, clay or steel-teal, stable per card id), no gradient/rings/glow. One large hero circle
  upper-left, a medium circle lower-right and a smaller circle lower-centre-left, cropped cleanly
  from the card's real artist portraits/track artwork with no borders or shadows.
- **Discovery — hard-edged diagonal colour blocks.** No artwork or glow: violet base, large blue
  diagonal slab, deeper indigo lower slab, a thin translucent stripe and a subtle lower contrast
  wash. Pure geometric "station" cover in the spirit of Apple Music's Made for You/Discovery
  Station card.
- **Rotation — diffuse warm gradient with oversized centred display type.** Soft pink/peach/coral
  gradient with large out-of-focus radial colour blobs (no hard shapes, no rings) and big bold
  white "IN ROTATION" display typography centred in the upper/middle area, plus the usual
  bottom-left label/title.
- **Fresh Finds — vivid solid green with outlined lightning motif and third copy line.** Bright
  green backdrop, oversized pale-lime double outlined lightning bolt in the upper area, and a
  three-line bottom-left block: eyebrow, title and a truthful supporting line
  (`Fresh tracks shaped by your listening.` or `New releases and discoveries to explore.`).
  Added optional `description` to `HomeHotPickCard` for this line.

Shared across covers: identical card dimensions/peek carousel, bottom-left label/title placement,
small white Astel shooting-star wordmark at top-right (replacing the dark circular badge), optional
`Playing` pill top-left, merged button semantics and the same real queued tracks/playback path.
Tap/long-press behaviour and `HomeEditorialComposer` card generation rules are unchanged.

### 2. Recently Played: only explicitly played songs (`PlaybackController.kt`, `ManualPlayTracker.kt`, `HistoryRepository.kt`, `HomeEditorialModels.kt`)
- Added `ManualPlayTracker`, a bounded (64) thread-safe set of queue-entry ids the listener
  explicitly chose. Marks are added in:
  - `playTrack` (search results, song taps, history taps, widget playback),
  - `playPlaylist` for the actual start item (albums, playlists, artist Play/Shuffle, Liked Songs,
    Home mixes, categories, folders),
  - `skipToNext` / `skipToPrevious` when switching entries (not restart-current),
  - `skipToQueueItem` (queue row tap),
  - `addToQueue` / `addToQueueNext` (explicitly queued songs).
  The mark is consumed exactly once when that queue entry becomes active in
  `syncActiveMediaItem`. Auto-advance, crossfade/automix handoff, radio continuation and restored
  playback are never marked and resolve to automatic.
- History session tracking now also keys on the queue entry id (`currentQueueEntryForHistory`), so
  replaying the same song manually resets the 20-second counter and is attributed correctly.
- When the 20-second history threshold is reached, `historyRepository.addTrack` receives
  `manual` or `auto` (`HISTORY_SOURCE_MANUAL` / `HISTORY_SOURCE_AUTO`).
- `HistoryRepository.resolveHistoryOrigin` keeps a manual entry manual if the same song is later
  reached automatically, and keeps its manual-play timestamp so auto-advance cannot bump a
  previously manual song to the top of Recently Played. Auto-only songs remain `auto` until the
  listener explicitly starts them.
- `HomeEditorialComposer.composeRecentlyPlayed` now builds the row exclusively from history items
  whose source is not `auto` (new `manual`, legacy non-auto sources such as `home`/`search`).
  Auto-played history entries and all speed-dial entries (auto-advancing tracks and container
  sessions) are ignored. The result contains only songs (track tiles), newest manual play first,
  deduplicated by video id and capped at 12 like before.
- The separate History screen still shows the full listening log; only Home's Recently Played row
  is restricted to manual song plays.

## Verification
- **JVM tests:** full `:app:testDebugUnitTest` passes, including:
  - updated `HomeEditorialComposerTest`: Recently Played includes only manual/non-auto history
    songs, ignores auto entries and speed dial (tracks and containers), hides when all plays are
    auto; Hot Picks cards have four distinct kinds and the Fresh Finds description.
  - new `HistoryOriginTest`: manual upgrades auto, auto never downgrades manual/legacy manual,
    auto-only stays auto, `HistoryItem.isManualPlay` semantics.
  - new `ManualPlayTrackerTest`: marked entries consumed once, unmarked/radio entries never
    manual, bounded capacity eviction, blank ids ignored.
- **Emulator (API 35, `emulator-5554`, 720x1560):**
  - Hot Picks verified by swiping through all four cards: muted artist-disc card, purple/blue
    colour-block Discovery card, pink/peach "IN ROTATION" typographic card and green lightning
    Fresh Finds card; dimensions, peeking and text stayed crisp with real artwork and the Astel
    wordmark.
  - Seeded `history` with a newer `auto` row (`Dilruba Dilnasheen`) plus two older `manual` rows
    (`Alfaaz`, `FA FA FA`) while `speed_dial` also contained unrelated tracks including the
    currently playing `Don't say sorry`. After relaunch, Home's Recently Played showed exactly
    the two manual songs (`Alfaaz`, `FA FA FA`) and neither the newer auto entry nor the
    speed-dial-only/current track.
- **Build:** `:app:assembleDebug` and `:app:assembleRelease` succeed offline; version is
  `versionCode 69` / `versionName "1.8.60"`.
- **Release APK:** `Astel-v1.8.60-release.apk` is `85,907,830` bytes
  (`SHA-256 9b5c1f840b509d0bc2369e3c60ce4094cbe64389c21f8051d80801e62ad7aa48`), signed with the
  unchanged release certificate
  (`1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`), package
  `com.nocturne.music`. Fresh install on the API 35 emulator launched to Home and rendered the new
  muted artist-disc Hot Picks cover with the Astel wordmark and next-card peek.

## Scope preserved
- Playback engine, queue, crossfade/automix, streaming, notifications, lock-screen controls,
  History screen, recommendations and all other Home sections remain unchanged. No database
  schema migration was needed.
