# Nocturne v1.8.37 — Artwork-First Editorial Redesign

Reference: `Apple_Music_iPhone_UI_Reference_and_Android_Master_Prompt.pdf`
Scope: primary navigation and browsing surfaces, plus a light editorial theme. Playback,
queue, lyrics, notifications, widgets, Android Auto, stream resolution, authentication,
downloads and settings architecture were not rewritten.

## 1. Architecture audit (before edits)

- **App identity**: `com.nocturne.music`, versionCode 45 / versionName 1.8.36, minSdk 24,
  targetSdk 35, compileSdk 36, Kotlin 2.0.20, Compose BOM 2026.03.01, AGP 8.9.1.
- **Single activity shell**: `MainActivity` owns a Navigation-Compose `NavHost` with
  `home`, `search`, `library`, `profile`, detail routes (`album/{id}`, `artist/{id}`,
  `remote_playlist/{id}`, `playlist/{id}`, `liked_songs`, `category/...`, `history`) and
  settings routes (`equalizer`, `downloads`, `check_update`, `about`, `sources`).
- **Playback (untouched)**: UI -> `MusicService` / `PlaybackController` ->
  `QueueManager` -> Media3 `MediaSessionService` (`NocturnePlaybackService`), with
  `AudioStreamRepository`, `CrossfadeEngine`, `AudioPipeline`, notification, audio focus,
  headset and Android Auto handling unchanged. All new UI actions still call
  `PlaybackController` or the existing ViewModels that call it.
- **Data**: Room database (`AppDatabase`) with playlists/playlist tracks, liked songs,
  downloads, history, search history, speed dial. `LibraryViewModel` observes
  `PlaylistRepository`, `DownloadRepository` and local folders; `HomeViewModel` observes
  `HomeRepository`, speed dial and playback; `SearchViewModel` wraps `MusicService`
  catalog/search/explore calls.
- **Design before**: floating two-bar dock (mini-player + navigation) and dark-only
  AMOLED/Original themes; UI screens hard-coded white text in many legacy files.
- **Files that must stay untouched**: `core/playback/*`, `core/sources/*`,
  `core/music/MusicService.kt`, `core/data/repository/AudioStreamRepository.kt`,
  `features/player/*` (Now Playing, lyrics, queue), download/equalizer/auto/widget code,
  `AndroidManifest.xml`, signing config/keystore and Room schema version.

## 2. Changes

### New design system
`core/components/editorial/EditorialComponents.kt`
- `EditorialColors` (semantic surfaces/text/fill/accent; switches to light paper values),
  previously frozen `TextStyle` values corrected to dynamic getters.
- `EditorialType`, `EditorialDimens`, `EditorialArtShape`, `editorialArtworkUrl`.
- Reusable components: `EditorialArtwork` (neutral placeholder, stable aspect, Coil
  crossfade), `EditorialIconButton`, `EditorialPlayButton`, `EditorialSectionHeader`,
  `EditorialArtworkCard`, `EditorialHeroCard`, `EditorialSkeletonBox`,
  `EditorialEmptyState`, `EditorialTrackRow`, `EditorialDivider`.

### Primary navigation
`MainActivity.kt`
- Five destinations: **Home** (`home`), **New** (`browse`), **Radio** (`radio`),
  **Library** (`library`), **Search** (`search`).
- Added collection route `library/{collection}`.
- Settings/Profile reached from the avatar on Home, Search and Library (works signed out).
- Mini-player/morph geometry preserved. Detail pages keep their immersive status bar
  behaviour; `library/{collection}` is treated as a secondary page.
- System bar icon contrast follows the Paper light/dark destination via
  `enableEdgeToEdge(SystemBarStyle.light/dark)`.
- Existing quick-action playback loading state, queue callbacks, category routing and
  profile/update deep links remain wired.

### Home / Listen Now
`features/home/ListenNowScreen.kt` (new) — replaces the rendered `HomeScreen`; old
`HomeScreen.kt` is preserved untouched for reference.
- Large "Listen Now" header and avatar; existing HomeViewModel category pills.
- Two-column Recently Played grid from history-backed speed dial; tapping plays tracks or
  opens containers; active track state unchanged from HomeViewModel.
- Offline download shelf and banner; automatically paginated via `loadMoreHome()`.
- First shelf rendered as wide hero cards, remaining shelves as horizontal square/round
  artwork cards.
- Long-press quick-actions bottom sheet for playable songs using the existing
  `TrackActionRow` (favorite, queue, download, add to playlist, speed dial pin).
- Search and detail navigation callbacks; profile always opens Settings.
- Initial load skeleton, cached-content loading, manual pull-to-refresh badge, empty,
  offline and error states.

### New / Browse
`features/search/EditorialBrowseScreen.kt`
- Uses the existing `SearchViewModel.exploreState` (real catalog mood/genre sections).
- Featured hero, titled two-column art cards, empty/error/loading states, pull-to-refresh.

### Radio
`features/home/RadioScreen.kt`
- Featured "Song Radio" seed from the latest real listening history; starts continuous
  radio through the existing `HomeViewModel.playSpeedDialTrack` (SINGLE_TRACK queue is an
  unbounded AutoPlay session).
- Additional song seeds and genuine catalog shelves matching radio/mix/station/"for you".
- Explicit empty state when no seeds or shelves exist; no fabricated stations.

### Library
`features/library/EditorialLibraryScreen.kt` (new), `LibraryViewModel.kt`, `PlaylistDao.kt`
- `LibraryUiState` now exposes `likedTracks` (Room liked playlist flow) and
  `downloadedTracks` (completed downloads). No schema change.
- `LibraryViewModel.playLibraryTracks()` plays a merged library queue through
  `PlaybackController`, preferring downloaded local files for completed downloads.
- Library home: header actions (new playlist, profile, overflow menu with sort, listening
  history, Spotify/YouTube playlist import, local-folder picker, browse songs), shortcut
  card for Playlists / Artists / Albums / Songs with real counts, Recently Added row,
  playlist grid with Liked Songs cover, edit/rename/delete/download menus, Downloaded
  folders, Local Music, and existing create/import/edit/delete dialogs via the shared
  `LibraryDialogsHost`.
- Collection pages:
  - Playlists — all regular playlists including Liked Songs, create/edit/rename/delete.
  - Artists — derived from liked/downloaded tracks, grouped case-insensitively, weak
    placeholder names skipped; opens the existing artist page.
  - Albums — saved album playlists (library rows tagged `spotifyPlaylistId = album:*`);
    clear empty state with a Search action when none are saved.
  - Songs — merged liked + downloaded tracks, Play All, Shuffle, row overflow menu, tap to
    play at index.

### Search
`features/search/EditorialSearchScreen.kt`
- Rounded search field with focus border, clear, keyboard search action and voice search
  (same permission flow as before).
- Recent-search chips with remove; 2-column Browse Categories (shared category card).
- Typeahead suggestions and entity results.
- Grouped results with Top Result card, filter chips (All/Songs/Videos/Albums/Artists/
  Playlists), pagination, spell-correction banner, loading skeleton, empty/error states.
- Shared search row/overflow actions via `EditorialTrackRow` and existing
  `TrackActionRow`; playback still uses `SearchViewModel.playTrack`.
- Old `SearchScreen.kt` preserved; only three helpers were made `internal` for reuse
  (`SearchBrowseKind`, `resolveBrowseKind`, `SearchSection`, `searchSections`).

### Theme
`theme/ThemeColors.kt`, `theme/Theme.kt`, `components/BottomNavigationBar.kt`,
`components/LiquidSelectionPill.kt`, `components/Modifiers.kt`, `ProfileScreen.kt`
- Added `AppThemeMode.PAPER` ("Paper") alongside AMOLED and Original.
- Paper gives the five editorial surfaces light backgrounds/cards/fields and dark text;
  legacy pages retain their dark surfaces and white text so nothing becomes unreadable.
- Mini-player/navigation glass switches to a light glass style in Paper; icons/text use
  semantic colors, active tab/accent remain `#FA2D48`; active selection pill adapts.
- Extra neutral scrim keeps dock labels readable over bright artwork in dark modes.
- Existing Profile -> Appearance -> Theme dialog lists all three options.

### Version
- `versionCode` 46, `versionName` 1.8.37. `applicationId` unchanged.
- Release signing still reads the existing `keystore.properties`; no key regenerated or
  changed.

## 3. Files changed / added

Added:
- `app/src/main/java/com/nocturne/music/core/components/editorial/EditorialComponents.kt`
- `app/src/main/java/com/nocturne/music/features/home/ListenNowScreen.kt`
- `app/src/main/java/com/nocturne/music/features/home/RadioScreen.kt`
- `app/src/main/java/com/nocturne/music/features/library/EditorialLibraryScreen.kt`
- `app/src/main/java/com/nocturne/music/features/search/EditorialBrowseScreen.kt`
- `app/src/main/java/com/nocturne/music/features/search/EditorialSearchScreen.kt`
- `app/src/test/java/com/nocturne/music/features/library/EditorialLibraryDerivationsTest.kt`
- `app/src/test/java/com/nocturne/music/core/components/editorial/EditorialFormattingTest.kt`
- `docs/EDITORIAL_REDESIGN_V1.8.37.md`

Modified:
- `MainActivity.kt`
- `theme/ThemeColors.kt`, `theme/Theme.kt`
- `core/components/BottomNavigationBar.kt`, `LiquidSelectionPill.kt`, `Modifiers.kt`
- `core/data/local/PlaylistDao.kt`
- `features/library/LibraryViewModel.kt`, `LibraryScreen.kt` (dialog host/state visibility)
- `features/search/SearchScreen.kt` (helper visibility)
- `features/profile/ProfileScreen.kt` (theme row subtitle)
- `app/build.gradle.kts`, `README.md`

Preserved untouched (not rendered, still compiled): old `HomeScreen.kt`, `SearchScreen.kt`
and `LibraryScreen.kt` implementations, all detail/player/playback/source/download files.

## 4. Verification

- `:app:compileDebugKotlin` — success.
- `:app:assembleDebug` — success.
- `:app:testDebugUnitTest` — **123 suites / 1053 tests, 0 failures, 0 skipped**
  (includes new tests for library artist/album/song derivations and editorial formatting).
- `:app:assembleRelease` — success, signed with the existing Nocturne release certificate
  (SHA-256 `1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`, matching
  v1.8.36). Package `com.nocturne.music`, versionCode 46 / versionName 1.8.37.
- Upgrade install on `Nocturne_API35`: in-place downgrade to published v1.8.36
  (versionCode 45) then `adb install -r Nocturne-v1.8.37-release.apk` -> success
  (versionCode 46), app launched with existing history/preferences intact.
- Emulator `Nocturne_API35` (720x1560, Android 15):
  - AMOLED Listen Now, New, Radio, Library, Search, Songs/Artists/Albums/Playlists
    collection pages, Browse Categories, category list and remote playlist detail checked.
  - Search typeahead and committed "radiohead" results checked.
  - New Playlist dialog opened from Playlists collection.
  - Paper theme checked on Listen Now, Library, Search and dark legacy category page; system
    bar icon contrast switches correctly.
  - No `FATAL EXCEPTION` during navigation/playback checks.

## 5. Known limitations / notes

- Light ("Paper") covers the new editorial surfaces and their navigation; legacy detail,
  player and Settings pages intentionally keep their dark art-wash surfaces. Extending
  Paper to every legacy composable was out of scope because those files hard-code white
  content colors and are large (e.g. `PlayerScreen.kt`, `ProfileScreen.kt`, `AlbumScreen.kt`).
- Albums in Library are saved album playlists (`album:` source tag). The local Room
  `playlist_tracks` table has no album columns for arbitrary downloaded folders, so folders
  are shown under "Downloaded" rather than misclassified as albums.
- Radio relies on the catalog's radio/mix shelves and real history seeds; there is no
  licensed live-station catalog in the current sources, so no fake stations are shown.
- Artist artwork/hero treatment on existing artist detail pages is unchanged.
- No physical device / 90-120 Hz profiling was available; emulator checks used software GPU.
- Streaming provider cooldown may occur on the emulator; audible stream sampling was not
  repeated exhaustively after UI-only changes. Playback wiring itself was not modified.

## 6. Manual QA checklist

- [ ] Fresh/upgrade install keeps package, account/library data, playback queue and settings.
- [ ] Home: Recently Played tile plays/navigates; hero Play and card tap behave; long-press
      a song card opens quick actions; categories reload; pull-to-refresh shows the badge;
      offline download shelf works.
- [ ] New: featured card and category cards open the category page; error retry works.
- [ ] Radio: featured seed starts endless radio; station shelves open/navigate; empty state
      appears when no seeds/shelves exist.
- [ ] Library: shortcuts open correct collections; Playlists create/edit/rename/delete works;
      Songs Play All/Shuffle/row tap play; Recently Added reflects new likes/downloads;
      overflow menu opens History, import dialogs, local folder picker and sorting.
- [ ] Search: idle categories, recent chips remove, typeahead, voice permission, filter
      chips, paging, empty/error states, top-result/row navigation and playback.
- [ ] Mini-player: tap expands, play/pause/next/previous work without leaving tab, labels
      remain readable on bright artwork, no gesture/nav-bar overlap.
- [ ] Theme: switch AMOLED / Original / Paper; check contrast on all five tabs, dark detail
      pages and system bar icons; restart app to confirm persistence.
- [ ] Playback regression: pause/resume, seek, next/previous, queue reorder, shuffle,
      repeat, background/notification/lock-screen/headset controls, network loss recovery.
- [ ] Upgrade install over the previous release (v1.8.36, versionCode 45) succeeds and data
      remains intact.
