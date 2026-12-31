# Astel v1.8.56 - Animated Album Artwork for Tool's Lateralus

## What changed

### 1. Bundled motion artwork (`app/src/main/assets/`)
- `lateralus_motion_square.mp4` - 1080x1080, H.264 High / yuv420p, 30 fps,
  85 frames (2.833 s), no audio, 2,052,777 bytes. Used by the Now Playing cover.
- `lateralus_motion_tall.mp4` - 1080x1440, H.264 High / yuv420p, 30 fps,
  85 frames (2.833 s), no audio, 2,441,132 bytes. Used by the album-page header
  backdrop (artwork-only tall loop, matching Apple Music's album view).
- Both files are stored uncompressed in the APK and play entirely offline.

### 2. Catalogue matching (`core/artwork/MotionAlbumArtwork.kt`)
- `MotionAlbumArtworkCatalog.forQuery(query)` matches the player's
  `AlbumArtworkRepository.Query` when `album` is "Lateralus" (optionally with a
  delimiter suffix such as a deluxe/edition tag) and `artist` is "Tool"
  (case-insensitive; also accepts the "Tool - Topic" channel suffix).
- `MotionAlbumArtworkCatalog.forAlbum(title, artists)` accepts several artist
  candidates because the album page may expose the artist via the album subtitle
  or only via its tracks' uploader.
- Tribute/cover albums (`Lateralus` by Brass Against, karaoke/piano tributes,
  etc.), artists such as "Toolbox"/"Tool Tribute", and other Tool albums
  (*Fear Inoculum*, *Undertow*) do not match and remain static.
- Unit tests: `MotionAlbumArtworkTest` (4 tests, including all matching and
  rejection cases).

### 3. Now Playing (`features/player/PlayerScreen.kt`)
- `PlayerArtworkSteadyCard` draws `ArtistCanvasPlayer` over the validated static
  cover when the current track's album/artist matches.
- The overlay is mounted only while the full player is actually visible, the
  artwork card is opaque, lyrics are closed and no full-screen Spotify Canvas is
  active. Collapsing to the mini-player, opening lyrics, or letting a Canvas
  take over disposes the cover loop and releases its ExoPlayer; the static cover
  remains underneath as the fallback until the first video frame fades in.
- `PlayerArtworkMorphConfig.isPlayerVisibleProvider` (wired to
  `isMorphVisibleState`) gates mounting without recomposing on playback ticks.
- Because matching is album + artist based, every track from *Lateralus* (The
  Grudge, Mantra, Parabol, etc.) gets the animated cover, not just the title
  track.

### 4. Album page (`features/album/AlbumScreen.kt`)
- `PageBackground` accepts an optional `MotionAlbumArtwork` and overlays the tall
  `ArtistCanvasPlayer` loop between the static artwork and the existing top
  scrim / bottom wash gradient, so the title, credit, metadata and controls keep
  their existing readable scrim.
- The loop mounts only while the album page is not covered by the full player
  (`LocalFullPlayerCovered`), so at most one cover-video decoder is active at a
  time; it fades back in on returning to the album page.

## Verification

- **Unit tests:** full `:app:testDebugUnitTest` passes - 1,093 tests, 0
  failures, 0 errors, 128 suites (includes the 4 new
  `MotionAlbumArtworkTest` tests).
- **Builds:** `:app:assembleDebug` and `:app:assembleRelease` succeed; release
  APK is `versionCode 65` / `versionName "1.8.56"`, package
  `com.nocturne.music`.
- **Emulator (API 35, 720x1560, software GPU, debug + release):**
  - Album page for Tool's *Lateralus* shows the tall animated artwork beneath
    the title/buttons; two 650-700 ms-apart screenshots differ over the header
    (PSNR ~21.5 dB), and logcat shows one cover ExoPlayer with the emulator's
    `c2.goldfish.h264.decoder`.
  - Now Playing for The Grudge shows the square animated artwork full-bleed,
    dissolving into the gradient behind the metadata; two frames 650-700 ms
    apart differ (PSNR ~22.7-23.7 dB).
  - Opening lyrics unmounts the video cleanly (lyrics view shows no artwork
    over it). Collapsing to the mini-player releases the cover ExoPlayer
    (`ExoPlayerImpl: Release` in logcat); reopening creates one new player.
  - Opening Now Playing from the album page releases the album-page cover
    ExoPlayer and mounts the Now Playing cover player (verified by logcat
    init/release sequence), keeping one motion decoder active.
  - Playing a non-Lateralus track ("Shape of You" by Ed Sheeran) creates no
    cover ExoPlayer and no H.264 decoder for artwork and shows the normal static
    cover.
  - No `FATAL EXCEPTION` or app crashes during these checks.
- **Release APK:** `app/build/outputs/apk/release/app-release.apk` -
  71,673,065 bytes (68.35 MB), SHA-256
  `BECD269853454FAFB4D7FF7A704EA7CF946CA2E42DE3BC63481BD267CDCB07FE`.
  Both motion assets are present uncompressed under `assets/` in the APK.

## Notes / limitations

- Catalogue playback on the test emulator is blocked by YouTube's sign-in
  requirement for streams, so artwork state was verified from selected queue
  items (which still update Now Playing metadata/artwork) and from the album
  page; actual audible playback path is unchanged.
- Only Tool's *Lateralus* has bundled motion artwork. The loops are 1080p H.264
  and reuse the existing `ArtistCanvasPlayer` / `CanvasVideoConfig` decoder
  limits (max 1080x1440, 4.5 Mbps, silent, foreground-lifecycle aware).
- Physical-device codec behavior and reduced-effects/low-RAM tuning for the
  extra cover decoder were not separately benchmarked.
