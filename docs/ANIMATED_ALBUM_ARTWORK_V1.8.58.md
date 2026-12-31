# Astel v1.8.58 - Album-Page Fade Fix and Seamless Now Playing Artwork

## Root causes fixed

### 1. Hard cut in the album-page cover behind the header buttons
- The animated album backdrop is rendered by `ArtistCanvasPlayer`'s `TextureView`. The tall
  video is 3:4 (1080x1440) while the album page art box follows the 0.92 `SLEEVE_RATIO`
  (720x783 px on the 720-px test display). `ArtistCanvasPlayer` centre-crops the video with a
  TextureView matrix (`scaleY ≈ 1.226`), so the scaled 720x960 content spills roughly 88 px
  below the 720x783 view bounds.
- The page-wash / top-scrim gradients inside `PageBackground` were drawn behind the
  `AndroidView` (TextureView), so they never covered the video. The cropped video overflow
  therefore appeared as a bright horizontal strip behind Shuffle/Play/Search/Favourite and
  ended with a hard horizontal cut where the overflow stopped.
- **Fix (`AlbumScreen.kt`):** `ReleaseHeader` now draws the same page-wash gradient and top
  scrim above the video but below the title / credit / meta / button `Column` (the
  `LazyColumn` header content is drawn after `PageBackground`). The wash mask is extended to
  `artHeight + 64.dp` with its gradient stops scaled to the `artHeight` fraction, so it reaches
  solid `palette.wash` at the art-box bottom and stays opaque across the entire video overflow
  (~51 dp). The cover now dissolves smoothly into the page wash with no visible edge behind the
  buttons, and scrolls in lockstep with the header.

### 2. Now Playing cover animation
- Restored the Now Playing cover overlay in `PlayerScreen.kt` using the bundled square loop
  (same mount gating as v1.8.56): it is mounted only while the full player is visible, the
  artwork card is opaque, lyrics are closed, and no full-screen Spotify Canvas is active. The
  static validated cover stays underneath as fallback until the video's first frame fades in.
- The square loop is now seamless as well: frames `0..84` forward then `83..1` backward
  (168 frames, 5.6 s at 30 fps, 1080x1080, H.264 High / yuv420p, no audio, 3,277,672 bytes).

### 3. Album-page loop remains seamless
- `assets/lateralus_motion_tall.mp4` stays the forward-then-reverse loop from v1.8.57
  (168 frames, 5.6 s, 1080x1440, 4,143,814 bytes).
- Measured loop-wrap frame MAD: square `0.0053` vs consecutive median `0.0028`; tall `0.0053`
  vs consecutive median `0.0035` (the original 85-frame clips jumped at `0.0491`). No visible
  cut at the loop point and no crossfade ghosting.

## Matching (unchanged)
- `MotionAlbumArtworkCatalog.forQuery(query)` matches Now Playing from the track's
  album/artist metadata; `forAlbum(title, artists)` matches the album page from its title and
  subtitle/track uploader. Only Tool's *Lateralus* (with optional edition suffix; artist
  "Tool" or "Tool - Topic") matches; other Tool albums, tribute/cover albums and other artists
  stay static.

## Verification
- Full `:app:testDebugUnitTest`: **1,093 tests, 0 failures, 128 suites** (includes 4
  `MotionAlbumArtworkTest` cases for id/title/artist matching, player query matching, and
  tribute/other-album rejection).
- `:app:assembleDebug` and `:app:assembleRelease` succeed; release is `versionCode 67` /
  `versionName "1.8.58"`.
- Emulator (API 35, 720x1560, debug build with the fade fix): Lateralus album page shows the
  animated tall backdrop with the page-wash gradient fading smoothly behind the header buttons
  - the bright strip / hard horizontal cut is gone; two frames 600 ms apart differ
  (PSNR ~22.3 dB) with one cover ExoPlayer and no crashes.
- Now Playing uses the same overlay code path verified in v1.8.56 (motion, lifecycle release,
  lyrics/collapse unmount) with the new seamless square loop.

## Release
- APK: `Astel-v1.8.58-release.apk` - 74,600,642 bytes (71.14 MiB), SHA-256
  `782e7ea728e5090b6e335f286f9c700dfa14e091a566de86d3deb159d9eb24ec`, signed with the
  unchanged Astel release certificate and published on GitHub Releases for the in-app updater.
