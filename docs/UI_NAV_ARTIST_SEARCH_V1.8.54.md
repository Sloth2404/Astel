# Astel v1.8.54 - UI, Navigation and Interaction Refinement

## Root causes found during inspection
- **Artist pages hid the navigation pill:** `MainActivity` only reported the dock as visible on
  secondary routes when `hasTrack` was true, and `BottomNavigationBar` independently hid
  `BottomNavBar` whenever the route was a "secondary screen" (artist, album, playlist, category,
  etc.). Artist pages therefore showed only the mini-player. The dock also reserved an extra
  "gap" for a non-existent navigation row on those routes.
- **Radio was a fifth tab in the single navigation pill**, leaving only five equal slots and no
  visual separation for Search.
- **Bottom dock geometry** used a 64dp bar, 10dp bottom margin and a full-width mini-player with
  44dp artwork and 64dp total content padding assumptions; detail lists still hard-coded
  120-140dp bottom padding (not enough for the mini-player + navigation dock).
- **Recently Searched rows re-ran a search.** `EditorialSearchScreen` handled
  `onRecentClick` by setting the query and calling `performSearch(result.title)`, so a song opened
  a results page instead of playing and an artist/album opened results instead of its own page.
- **Artist page vertical jumps:** the main artist `LazyColumn` was wired to
  `rememberSectionSnapFlingBehavior`, which deliberately snaps a vertical fling onto section
  starts (Top Songs, Albums, ...). Scrolling down could therefore leap the list until Top Songs
  sat at the top.
- **Top Songs horizontal drift:** the paged `LazyRow` of four-song columns used the default free
  scroll fling with no snapping, so it could rest anywhere between two columns.
- **Now Playing overlay text:** inspection of `PlayerScreen` and the whole app found no debug,
  development or implementation text in Astel's Now Playing UI. The circled text in the supplied
  screenshot is a foreign overlay window drawn on top of the app. The full player now suppresses
  non-system overlay windows while it is open.

## What changed

### 1. Bottom dock and mini-player (`BottomNavigationBar.kt`, `MainActivity.kt`)
- **Radio tab removed:** `MainActivity`'s `bottomNavItems` no longer contains Radio, the `radio`
  nav destination was removed from the graph and the Paper theme's primary-route list. The
  remaining main pill is **Home / New / Library**, distributed evenly across the pill by equal
  weight.
- **Search has its own pill:** `BottomNavigationBar` splits items into the main pill and a
  separate `SearchNavPill` placed to its right with an 8dp gap. It uses the same 60dp height,
  corner language, glass material, frozen-glass handoff during the player morph and slide-out
  behavior as the main pill. When selected it gets a subtle Astel-red tint, border and red
  icon/label; on artist/album pages neither main tab is falsely highlighted.
- **Main navigation visibility:** the main pill now renders on every primary tab and every
  browsing/detail screen (artist, album, remote playlist, category, liked songs, playlist,
  history, library collections). It is hidden only in full-screen Now Playing, selection mode,
  the dedicated full-screen Search surface and About/Sources.
- **Slightly lower, safe-area aware:** the dock keeps `navigationBarsPadding()` and the bottom
  margin was reduced from 10dp to 4dp so the navigation row sits just above the Android system
  navigation bar for both gesture and three-button navigation.
- **Slimmer, more compact mini-player:** bar height is 60dp (was 64dp), artwork 40dp, tighter
  gaps and controls, and an extra 18dp horizontal inset per side (30dp total each side instead of
  12dp). Playback buttons remain 44dp touch targets inside a 60dp bar; the whole mini-player
  still opens Now Playing and drags into the existing morph. The fallback morph geometry uses the
  new `MiniPlayerSideMargin` so the docked capsule and full player remain pixel-aligned.
- **Content never sits under the dock:** added `dockBottomContentPadding(extra)` which combines
  the live `WindowInsets.navigationBars` inset with `DockGeometry.TotalDockHeight` (132dp). The
  artist, album, remote playlist, playlist, liked songs, category, history and library-collection
  lists now use this dynamic bottom padding.

### 2. Navigation on artist and browsing pages (`MainActivity.kt`)
- `showBottomNav` is `(primary route || browsing/detail route) && !about && !dedicatedSearch`.
  It no longer depends on `hasTrack`.
- Removed the `isSecondaryScreen` gate inside `BottomNavigationBar` so the mini-player and the
  navigation row are shown together while scrolling artist and other detail pages.
- Existing `navigatePrimary` behavior is reused (Home pops back to Home; New, Library and Search
  use saved-state single-top navigation), so switching between Home, New, Library, Search and
  artist pages works with the same navigation graph.

### 3. Search screen
- Kept the existing Apple Music-inspired two-stage Search design: minimal Search landing with
  heading, profile action, prominent rounded search bar and two-column real catalog category grid;
  tapping the bar opens the dedicated full-screen surface with back arrow, auto-focused field and
  keyboard, Recently Searched list, Clear and per-row remove.
- The dedicated screen continues to persist recent songs/artists/albums in Room
  (`search_history.type`), ordered most-recent-first.

### 4. Recently Searched interaction (`EditorialSearchScreen.kt`)
- `onRecentClick` now calls the existing `openResult(result)` instead of starting a text search:
  - **Song/video:** starts playing immediately through `SearchViewModel.playTrack`; the
    Recently Searched list stays visible and no search results are loaded.
  - **Artist:** opens the artist page directly.
  - **Album:** opens the album page directly.
  - **Playlist:** opens the playlist page directly.
- Opening an artist/album records it again (updates timestamp); a played song is recorded by the
  existing successful-playback path. `videoId` stays the unique identity and the stored `type`
  remains `song`/`video`/`artist`/`album`, so items round-trip to the correct action.

### 5. Artist page vertical scrolling (`ArtistProfileContent.kt`)
- Removed `rememberSectionSnapFlingBehavior` from the artist `LazyColumn` (and the
  `ArtistSectionStarts` selector); the list now uses Compose's standard decay fling. Slow drags
  stay where released and flicks decay naturally with no forced section jump.
- Kept the existing scroll-driven hero blur/scale and elastic overscroll; header, actions, Latest
  Release, Top Songs, Albums, Singles & EPs, Featured On, Fans Might Also Like, About and Shows
  keep their existing order.
- Bottom content padding now clears the always-visible mini-player + navigation dock.

### 6. Top Songs horizontal scrolling (`ArtistProfileContent.kt`)
- Top Songs now owns a remembered `LazyListState` and uses
  `rememberSnapFlingBehavior(lazyListState = topSongsListState)`. Every slow drag or fast flick
  settles on a whole four-song column, aligned to the 18dp start content padding, with the next
  column peeking. No item layout, artwork, title, artist, favourite or overflow controls changed.

### 7. Now Playing cleanup (`PlayerScreen.kt`, `AndroidManifest.xml`)
- Confirmed there are no development notes, debug strings or implementation text in the Now
  Playing composables or resources (searched `PlayerScreen.kt` and the APK). The marked text is
  not rendered by Astel - it is another app's overlay window.
- While the full Now Playing surface is actively shown (`morphController.isVisible`), the player
  window now calls `Window.setHideOverlayWindows(true)` on Android 12+ and clears it when
  collapsed/disposed. Added the normal `android.permission.HIDE_OVERLAY_WINDOWS` permission
  (auto-granted, no runtime prompt) and guarded calls with `runCatching`.
- System bars, media session controls, notification/lock-screen controls, playback, lyrics,
  artwork loading and Astel's own UI are unaffected.

## Verification
- **JVM tests:** full `:app:testDebugUnitTest` passes, including updated `DockGeometryTest`
  assertions for the 60dp bars, 8dp gap, 4dp bottom margin, slimmer mini-player margins, 76dp
  standalone Search pill and 132dp total dock height.
- **Emulator (API 35, `emulator-5554`, 720x1560):**
  - Home, Search landing, New and Library show the three-item main pill and the visually separate
    Search pill; Radio is gone; the mini-player is narrower than the navigation row; content
    scrolls clear of both.
  - Artist page (Arijit Singh) opened from Search shows the mini-player and bottom navigation
    together while scrolling from top to bottom; Home/New/Library/Search remain tappable and the
    last artist section scrolls above the dock.
  - Slow vertical drag and fling on the artist page stop naturally at intermediate offsets with
    no jump to Top Songs.
  - Top Songs slow swipe and fast flick both settle with a complete four-song column aligned at
    the 18dp start padding and the next column peeking.
  - Recently Searched showed a song, two artists and an album with the correct artwork/subtitle,
    verified in `search_history` as `song`, `artist`, `album` rows with their own ids.
  - Tapping the recent song started playback immediately (mini-player updated to Kesariya) while
    the screen stayed on Recently Searched; tapping recent artists and the recent album opened
    the artist/album pages directly.
  - Opening Now Playing from the compact mini-player works and no overlay/debug text is rendered.
- **Build:** `:app:assembleDebug` and `:app:assembleRelease` succeed offline; version is
  `versionCode 63` / `versionName "1.8.54"`.
- **Release verification:** `Astel-v1.8.54-release.apk` is `67,178,674` bytes
  (`SHA-256 a2f3a21cc94742fa08a7b4d3028b40c025749eaa6d5ea1722e0ebdaaf5aa1379`), signed with the
  unchanged release certificate
  (`1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`), package
  `com.nocturne.music`, versionCode 63 / versionName 1.8.54. Fresh install on the API 35 emulator
  shows the refined Home dock (Home / New / Library main pill + separate Search pill) and opens
  Now Playing from the compact mini-player without a crash.

## Scope preserved
- Playback engine, streaming sources, queue/radio engine, audio session, lyrics, artwork
  pipeline, notifications/lock-screen controls, mini-player morph, Search ranking/persistence,
  Home editorial sections and database schema are unchanged.
