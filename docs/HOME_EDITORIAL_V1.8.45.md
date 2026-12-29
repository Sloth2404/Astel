# Nocturne v1.8.45 — Editorial Listen Now (Home) Redesign

## Overview

Listen Now (Home) was rebuilt as a quiet, artwork-first editorial feed modelled on the rhythm of
Apple Music on iPhone: a compact greeting, large featured picks, square card carousels, a circular
artist row and a single compact "Continue Listening" card. Every section is derived from the
existing offline-first Home cache, listening history, speed dial and local playlist store. No new
network calls, analytics or fabricated statistics were introduced, and Now Playing, lyrics, the
other tabs and playback behaviour are untouched.

## Sections and data sources

| Section | What it shows | Source (all existing) |
| --- | --- | --- |
| Greeting | "Good morning / afternoon / evening / night" plus first name from the signed-in profile, a short daypart line and the profile avatar shortcut | Local clock, `UserAccountManager` |
| **Hot Picks for You** | Up to 12 large 1:1 featured cards with title and artist over a soft bottom scrim | `shelf_quick_picks` playable tracks first; falls back to mood, trending and remote feed shelves. Duplicates are removed by normalised track key |
| **Recently Played** | Up to 12 compact square tiles, newest first, covering songs and containers (albums, playlists, artists, radio) | Live `HistoryRepository.history` merged with `SpeedDialRepository.entries`; history enriches songs with artist names and updates immediately when a track starts |
| **Made for You** | Liked Songs (only when it has tracks), genuine cached "Listen Again" and "Made For You" mixes, and local user/artist playlists | Playlist snapshots from the existing playlist store, `shelf_listen_again`, `shelf_made_for_you` with Hot Picks removed so nothing is recommended twice |
| **Favourite Artists** | Up to 10 circular artist portraits that open the existing artist profile | Speed dial artist entries, the listener's own `shelf_heavy_rotation` cards, and top artists from listening history as a name-resolved fallback |
| **Albums You Might Like** | Up to 12 album cards that open the existing album screen | `shelf_recommended_albums` items typed album/single/ep with a real `MPRE`/`OLAK` browse id; falls back to other cached feed shelves before hiding |
| **Continue Listening** | One rounded card with artwork, title, artist, a 3dp progress bar, queue status ("N songs up next" / elapsed time) and a play/pause button | Live `PlaybackState` and `PlaybackController.currentPosition` |
| Offline | A quiet offline pill and, when downloads exist, a "Your Downloads" shelf with tap-to-open and press-and-hold-to-play | `isOffline`, `offlineDownloadedPlaylists` |

Section visibility is data-driven: a new profile sees fallback Hot Picks and Albums, while
Recently Played, Made for You, Favourite Artists and Continue Listening only appear once real
history, collections or a loaded queue exist. Generic region chart shelves (for example
"YouTube Top artists") are never relabelled as the listener's favourites.

## Architecture

- **`features/home/HomeEditorialModels.kt`** — pure, JVM-testable editorial models and the
  `HomeEditorialComposer`. It performs no I/O, dedupes recommendations, caps every shelf and
  contains the greeting, queue-status, progress and artwork-URL helpers.
- **`features/home/HomeViewModel.kt`** — existing public API retained for `RadioScreen`. Adds:
  - `libraryCollections`: maps `playlistRepository.allPlaylists` to lightweight snapshots on
    `Dispatchers.IO`, seeding covers from real track artwork when a playlist has none;
  - `editorial`: `combine(uiState, history, speedDialEntries, libraryCollections)` computed on
    `Dispatchers.Default` and exposed as `StateFlow` (`WhileSubscribed(5_000)`);
  - `currentPosition` and `togglePlayPause()` for the compact player card.
- **`features/home/HomeEditorialSections.kt`** — new Home-only composables: greeting header,
  featured pick cards, square shelf cards, circular artist row, Liked Songs gradient tile,
  Continue Listening card, offline pill/downloads shelf, matching skeleton and a one-time
  fade/slide reveal per section.
- **`features/home/ListenNowScreen.kt`** — rewritten around a single `LazyColumn` with the existing
  callbacks (`onArtistNavigate`, `onAlbumNavigate`, `onPlaylistNavigate`, `onLikedSongsNavigate`,
  `onDownloadedPlaylistNavigate`, `onProfileClick`, `onBrowseClick`), pull-to-refresh,
  `TrackQuickActionsSheet` and the `statusBarsPadding()` + landscape-safe horizontal padding
  pattern. Bottom content padding is 212dp so the last section clears the docked navigation bar
  and mini-player.
- **`core/components/editorial/EditorialComponents.kt`** — `EditorialArtwork` gains an optional
  `showHairline: Boolean = true`. Home passes `false` for borderless artwork; every other screen
  keeps the existing hairline default.
- **`NocturneApplication.kt`** — the shared Coil OKHttp interceptor now falls back from
  `hq720.jpg` to the existing `sddefault` → `hqdefault` chain on 404, so square editorial cards can
  request HD 16:9 frames and center-crop them without letterbox bars.

## Artwork and performance

- All editorial art uses `EditorialArtwork`: Coil with the shared memory/disk cache, 180 ms
  crossfade, `ContentScale.Crop`, `RoundedCornerShape(8.dp)` for square tiles and `CircleShape`
  for artists, on a neutral placeholder. No 3D borders, heavy shadows or outer card strokes.
- Persisted 120px YouTube Music thumbnails from history, speed dial and playlist covers are
  upgraded to 544px; canonical 4:3 `hqdefault` frames are requested as 16:9 `hq720` and
  center-cropped so they fill the square cleanly.
- Only `HomeContinueListeningSection` collects the once-per-second position flow, keeping the
  rest of Home free of per-second recomposition. Favourite-artist artwork is merged in place when
  a higher-priority source resolves a browse id or cover.
- Carousels use `LazyRow` with stable keys, horizontal content padding of 20dp and 14dp gaps,
  default fling behaviour and `rememberLazyListState`. Horizontal image loading stays lazy.
- Sections fade and rise 1/28 of their height on first appearance only; returning to the top or
  switching tabs does not replay the animation.

## Visual system

- 20dp page gutters; section titles use the shared `EditorialType.sectionTitle` (22sp bold) with
  13sp secondary subtitles; card titles are 14.5sp medium with 1–2 line ellipsis.
- Surfaces come from `EditorialColors` so AMOLED, Original charcoal and Paper themes all adapt
  automatically. The Continue Listening card uses the slightly lighter `surface` token and a
  compact rounded 16dp container.
- Hot Picks are 228dp 1:1 cards; Recently Played, Made for You and Albums share 152dp cards;
  Favourite Artists are 84dp circles inside 88dp touch targets; the Continue Listening card is
  full-width with 54dp artwork and a 38dp accent play/pause button.
- The press-and-hold quick-actions sheet now uses a fixed 24dp rounded-top shape instead of the
  app theme's pill-shaped `extraLarge` corner, so its header and actions stay inside their bounds.

## Preserved behaviour

- Bottom navigation and the morphing mini-player are unchanged; they still float above Home and
  the 212dp bottom padding keeps all content reachable.
- Track taps keep the previous routing rules (collections open their existing screens, playable
  tracks play through `HomeViewModel.playTrack`); mix tiles start a queue via `playPlaylist`.
- Offline mode shows cached picks and a subtle pill; a fresh offline profile gets a clear
  "You're offline" state with retry, and an empty online profile gets a "Find your next
  favourite" prompt to Browse.
- No changes to Now Playing, lyrics, playback, New, Radio, Library, Search, Artist, Album,
  Playlist or Liked Songs screens. `RadioScreen` continues to use the unchanged `HomeViewModel`
  members.

## Verification

- **JVM tests:** new `HomeEditorialComposerTest` (15 tests) covers greeting dayparts and name
  sanitising, Hot Picks priority/dedupe/fallback and subtitle cleanup, Recently Played merge and
  cap, Made for You genuine-only sources and Hot Picks de-duplication, Favourite Artists sources
  (including ignoring generic remote artist charts), Albums validation/fallback, Continue
  Listening progress/status helpers and artwork URL upgrades. Full unit suite passes with
  **1075 tests, 0 failures** across 125 suites.
- **Emulator (API 35, 720×1560 @ 280dpi):**
  - Existing profile with history: Hot Picks, Recently Played, Made for You (Listen Again + Made
    for You mixes), Favourite Artists (heavy rotation and history-derived "Rito Riba" name
    fallback), Albums and Continue Listening all render with crisp square artwork and no image
    borders.
  - Interactions: tapping a Hot Pick plays it and updates Recently Played live in red accent;
    tapping Listen Again starts a queue; tapping a history-derived artist opens the existing
    artist profile via name resolution; tapping an album opens AlbumScreen; Continue Listening
    play/pause updates icon, progress bar and status live; press-and-hold opens the quick actions
    sheet with working Play action; profile avatar opens Settings/Profile; pull-to-refresh shows
    the indicator and refreshes shelves.
  - Offline: cached picks stay visible with the offline pill. New profile while offline shows
    the "You're offline" empty state with a working Try again; new profile online hides Recently
    Played, Made for You and Favourite Artists until real data exists.
  - Tabs New, Radio, Library, Search and back to Home show no regressions; Home scroll state is
    preserved when returning.
- **Instrumented tests:** all **15 tests pass** (executed with `am instrument`; the Android
  Gradle Plugin UTP runner wrapper failed to collect results on this host, while the same
  test APK passed every test on the API 35 emulator).
- **Builds & upgrade:** debug and signed release builds verified for version `1.8.45`
  (`versionCode 54`), signed with the same release certificate as v1.8.44; installing the release
  APK over the installed app succeeds.
