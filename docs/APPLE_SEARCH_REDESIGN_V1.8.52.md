# Astel v1.8.52 - Apple Music-Inspired Search Redesign

## What changed

### 1. Search landing screen (`SearchLandingScreen`)
- Pure black editorial canvas (theme-aware canvas; AMOLED default is `#000000`).
- Large bold **Search** heading at the top with the existing profile/settings circle action
  kept at the top-right.
- Large rounded dark-grey search bar (`26 dp` radius, `54 dp` height) with a search icon and the
  placeholder **"Artists, Songs, Lyrics and more"**. The bar is tappable and opens the dedicated
  search screen; it is not an inline expanding field.
- Clean two-column grid of real catalog categories from the existing `exploreState`
  (`getMoodAndGenres`), no hardcoded/fake categories:
  - Consistent `1.62:1` rounded tiles (`18 dp` corners), `12 dp` gutters.
  - Real category artwork desaturated and washed in the category's curated colour for an Apple
    Music-style tinted-photo look, with a light bottom scrim and bold white bottom-left label.
  - Gradient fallback while artwork loads or when no artwork exists; skeleton grid, error with
    retry and empty-category states are preserved.
- Removed the old landing clutter (recent chip strip, Browse Categories subtitle, filter pills,
  extra headings).
- Bottom navigation and the mini-player remain on the landing screen exactly as before.

### 2. Dedicated full-screen search (`DedicatedSearchContent`)
- Opens as a separate full-screen surface via `AnimatedContent` with a subtle fade/slide.
- Top row: back arrow + prominent rounded search field.
- Input auto-focuses and the keyboard opens automatically when the screen appears (verified via
  `dumpsys input_method` `mInputShown=true`).
- Uses `WindowInsets.safeDrawing` so status bar, navigation bar, cutouts and the IME are all
  respected; the content area shrinks above the keyboard instead of being covered by it.
- With an empty query it shows **Recently Searched**, a red-accented **Clear** action and a
  vertical list of persisted entries with artwork, title, artist/subtitle, subtle inset dividers
  and a per-row remove button. Empty history shows only a minimal
  **"No recent searches yet."** message.
- Typing shows the existing debounced typeahead suggestions/results; submitting searches (IME
  Search / suggestion / recent row) shows the existing loading skeleton, grouped results
  (Top Result, Songs, Artists, Albums, Videos, Playlists), filter pills, paging, empty state and
  retryable error state. Voice search remains available from the field's mic button.
- Tapping a result plays songs or navigates artists/albums/playlists exactly as before.
- Back arrow and system back return to the landing screen, restore its previous scroll state and
  slide the bottom navigation/mini-player back in. While the dedicated screen is open,
  `MainActivity` hides the bottom navigation + mini-player so the keyboard and history have the
  full display; playback continues and the mini-player returns immediately on back.

### 3. Real persistent search history
- Reused the existing Room `search_history` table / `SearchHistoryDao` / `SearchViewModel` flow.
- **DB migration 16 -> 17:** adds `type TEXT NOT NULL DEFAULT 'song'` to `search_history` so song,
  artist and album rows keep their correct metadata/kind. Existing rows default to `song`.
- Export/import (`AppDataBackupManager`) now includes `type`, defaulting old backups to `song`.
- History is recorded only on successful searches / accepted results:
  - A completed `SearchUiState.Success` (ALL filter) records the top eligible song, artist or
    album result.
  - Opening/playing a selected song/artist/album records that chosen result as the newest entry.
  - Empty/blank submissions, empty results and errors are never inserted; failed playback does
    not insert the failed song.
- Most-recent-first ordering uses `timestampMs DESC`; the `videoId` primary key with REPLACE
  semantics prevents duplicate rows for repeated searches/results.
- History survives app restarts; individual removal calls `deleteTrack`; Clear calls the existing
  `clearHistory` DAO query via a new `clearSearchHistory()` ViewModel method.

## Scope preserved
- Home, New, Radio, Library, Now Playing, playback engine, streaming integrations, theme and
  existing search result grouping/ranking/paging are untouched.
- `applicationId`/namespace (`com.nocturne.music`) and the release signing key are unchanged.

## Verification
- **JVM tests:** full `:app:testDebugUnitTest` passes, including new
  `SearchHistoryEntityTest` (round-trip kind/metadata + legacy default).
- **Emulator (API 35, 720x1560):**
  - Landing shows Search heading, profile action, rounded search bar, real category grid;
    bottom nav and mini-player present.
  - Tapping the bar opens the dedicated screen; `dumpsys input_method` confirms the keyboard is
    shown and the field is focused.
  - Real search for "Wicked Games" returns Top Result + Songs; keyboard dismisses; results are
    tappable and playback starts; returning to landing restores the mini-player.
  - Recently Searched shows the Wicked Games artwork, title and artist; "Ashish Yadav" search
    records an `Artist` entry at the top with recent-first ordering; tapping a recent row reopens
    its results; per-row X removes one entry; Clear removes all and shows the minimal empty state.
  - Force-stop + relaunch preserves history from Room; blank submit does not add an entry.
  - Back arrow and system back return to the landing screen; category tiles navigate to the real
    Category screen and back.
- **Builds:** debug and signed release builds succeed for `1.8.52` (`versionCode 61`) with the
  unchanged release certificate and `com.nocturne.music` package.
