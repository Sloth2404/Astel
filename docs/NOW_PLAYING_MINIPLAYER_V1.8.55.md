# Astel v1.8.55 - Now Playing Status Bar and Mini-player Corrections

## Root causes found during inspection
- **Status bar stayed visible in Now Playing.** `shouldHideStatusBarUnified` only hid the status
  bar in Canvas mode when controls were minimized or in artwork mode when immersive/artwork
  expansion was active; lyrics mode forced it visible. Its effect was also gated on the morph
  being fully settled, so the status bar policy did not cover the whole lifetime of the open
  player.
- **Mini-player had been narrowed instead of shortened.** `DockGeometry` added an extra
  `MiniPlayerHorizontalInset = 18dp` on each side while sharing `BarHeight = 60dp` with the
  bottom navigation row. This made the capsule narrower without giving it its own shorter height.
- **Mini-player play/pause rendered a filled button.** The `PlayPauseButton` call passed
  `circleBackgroundColor = primaryContent` with contrasting `EditorialColors.canvas` glyph tint,
  drawing a white circle behind the icon on every mini-player state.

## What changed

### 1. Now Playing hides the Android status bar (`PlayerScreen.kt`)
- Replaced the conditional status-bar policy with `shouldHideStatusBarInNowPlaying(isNowPlayingVisible)`:
  while the full Now Playing overlay is visible, the Android status bar (clock, notification
  icons, network indicators and battery) is always hidden - artwork mode, Canvas mode, lyrics
  mode and expanded artwork alike.
- The hide is applied immediately when the player starts opening from the mini-player (not only
  after the morph settles), and re-applied on window focus gain and `ON_RESUME` so backgrounding
  and reopening the player cannot reveal the status bar.
- Only `WindowInsetsCompat.Type.statusBars()` is hidden through
  `StatusBarVisibilityCoordinator`; the navigation bar and gesture indicator are never hidden and
  the existing `navigationBarsPadding()` keeps controls correctly positioned above them.
- When Now Playing collapses, the player releases status-bar ownership without touching other
  screens; `MainActivity`'s existing route policy restores/shows the status bar for the screen
  underneath (primary tabs show it; existing secondary-screen policy is unchanged). This is not a
  global status-bar hide.

### 2. Mini-player full width, shorter height (`BottomNavigationBar.kt`, `UnifiedPlayerOverlay.kt`)
- Removed `MiniPlayerHorizontalInset`; the mini-player again uses the exact dock width and
  `HorizontalMargin = 12dp` left/right alignment (same as before and as the navigation row).
- Added an independent `MiniPlayerHeight = 54dp` (down from the previous shared `60dp` bar, and
  10dp shorter than the original 64dp capsule) so only the mini-player becomes vertically
  slimmer. The bottom navigation row remains untouched at 60dp.
- Internal content is recalculated for the shorter capsule: 40dp artwork with `ArtworkInset = 7dp`
  to remain vertically centred, `TitleCenterY = 20dp`, 8dp title gap, 44dp playback touch targets
  with 2dp end padding and fit inside the 54dp height. Title/artist text stays vertically centred
  with the same max-lines ellipsis behaviour.
- `MiniPlayerShape` uses `MiniPlayerHeight / 2`; `TotalDockHeight` is now
  `54 + 8 + 60 + 4 = 126dp`, so `dockBottomContentPadding()` automatically leaves correct space
  above the shorter dock.
- The morph fallback geometry in `UnifiedPlayerOverlay` now uses `MiniPlayerHeight`,
  `MiniPlayerSideMargin = HorizontalMargin` and derives the collapsed top position above the
  navigation row + gap so the capsule-to-full-player transition stays pixel-aligned. Measured
  mini-player bounds remain authoritative.

### 3. Icon-only Play/Pause in the mini-player (`BottomNavigationBar.kt`)
- `PlayPauseButton` is now called with `circleBackgroundColor = null` and `tint = primaryContent`.
- The mini-player renders only a white play/pause glyph directly on the capsule, matching the
  Previous/Next controls - no circle, fill, border, shadow or elevation behind it.
- The 44dp clickable touch target, press-scale feedback, buffering indicator and `onPlayPause`
  callback are preserved unchanged. `PlayPauseButton` itself was not modified, so the full
  player's circular play button is unaffected.

## Verification
- **JVM tests:** full `:app:testDebugUnitTest` passes. `DockGeometryTest` now asserts the restored
  full-width alignment (`MiniPlayerSideMargin == HorizontalMargin == 12dp`), the independent
  54dp mini-player height, 126dp total dock height, 7dp artwork inset, 44dp touch targets fitting
  inside 54dp and 103dp flexible title space on a 320dp-wide screen.
  `CanvasAndArtworkTransitionTest` asserts the new status-bar policy (hidden whenever Now Playing
  is visible, shown outside it).
- **Emulator (API 35, `emulator-5554`, 720x1560):**
  - Home with a track shows the mini-player spanning the same x-range as the navigation row
    (`[21,1255][699,1350]` vs dock margins), 95px / 54dp tall, with 44dp controls, 40dp artwork,
    centred title/artist and a white icon-only play/pause glyph (no background).
  - Opening Now Playing hides the status bar completely (no clock, network or battery icons),
    keeps the three-button Android navigation bar visible and correctly positioned, and renders
    the artwork edge-to-edge. Captured screenshots confirm both the hidden state in Now Playing
    and restoration of the status bar after pressing Back to Home.
  - Backgrounding Now Playing with Home, reopening Astel from the task switcher and resuming
    keeps the player open with the status bar still hidden.
  - `wm size 560x1240` compact-screen check: mini-player remains full-width and aligned with the
    navigation row, title truncates cleanly and all three controls remain fully visible with no
    clipping or distortion; `wm size reset` restored the default size.
  - Mini-player Play/Pause tap was verified to trigger the existing playback path (streaming
    attempt logged by the player; the test emulator's YouTube sign-in block prevents audible
    playback for that track). Changing the control visuals leaves its click handling unchanged.
- **Build:** `:app:assembleDebug` and `:app:assembleRelease` succeed offline; version is
  `versionCode 64` / `versionName "1.8.55"`.
- **Release verification:** `Astel-v1.8.55-release.apk` is `67,178,677` bytes
  (`SHA-256 b7749c4399c378667a566e76dd9583405706e8803b320625d2bd824c57097db7`), signed with the
  unchanged release certificate
  (`1f29786e50e3b4d427916d41bd220cc2be8b678b6c644b77d05675e66cb66502`), package
  `com.nocturne.music`, versionCode 64 / versionName 1.8.55. On the API 35 emulator the release
  build played a Hot Pick, showed the full-width shorter mini-player with an icon-only white
  play/pause glyph, opened edge-to-edge Now Playing with the status bar completely hidden and the
  three-button navigation bar visible, and restored the status bar on Home after Back.

## Scope preserved
- Bottom navigation layout, Search pill, Radio removal, other screens, playback engine, queue,
  streaming, notifications, lock-screen controls, background playback, lyrics and artwork loading
  are unchanged. `PlayPauseButton.kt` itself was not modified.
