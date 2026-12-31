# Astel v1.8.59 - Full 20-Second Lateralus Motion Artwork

## Root cause of the "short" animation

- Apple's `motionDetailSquare` / `motionDetailTall` HLS playlists point to one fragmented MP4
  file per aspect via `EXT-X-MAP` and `EXT-X-BYTERANGE`. The playlist covers the entire file
  (all 7 byte-range segments), but FFmpeg's HLS demuxer stopped after the first segment when
  reading the direct media playlist, producing only 85 frames / 2.833 s.
- The complete MP4 referenced by that playlist contains **600 frames at 30 fps = 20.0 s** of
  animation (container `format.duration` reports 30.0 s because the track starts at
  `start_time=10.033 s`, but it holds 600 video frames and the HLS playlist totals 20 s).
  That is the longer version: both the square and tall full files are ~24.8 MB source MP4s.
- Downloading the complete MP4 instead of the truncated HLS remux gives the full animation.
  It is cyclic by design, so no forward-reverse or crossfade loop construction is needed.

## What changed

### Bundled assets (full 20 s, 600 frames)
- `assets/lateralus_motion_tall.mp4` - 1080x1440, 30 fps, 600 frames, 20.000 s, H.264 High /
  yuv420p, no audio, 10,073,477 bytes (~4.03 Mbps). Used on the Lateralus album page.
- `assets/lateralus_motion_square.mp4` - 1080x1080, 30 fps, 600 frames, 20.000 s, H.264 High /
  yuv420p, no audio, 8,638,812 bytes (~3.46 Mbps). Used by the Now Playing cover.
- Both were encoded with libx264 CRF 26 / preset slow; bitrates stay below the existing
  `CanvasVideoConfig.MAX_BITRATE_BPS` (4.5 Mbps) decoder cap and both fit the 1080x1440 max.
- Previous 85-frame forward-reverse loops (5.6 s) were replaced; no code/schema change was
  needed because `MotionAlbumArtwork` still exposes the same two `asset:///` URLs.

### Loop continuity
- Source full clip wrap-around frame delta: tall `0.0049`, square `0.0046` (mean absolute
  difference on 90x120 / 96x96 thumbnails) against consecutive-frame medians of `0.0037` /
  `0.0032` and maxima of `0.0065` / `0.0061` - a normal single-frame step, unlike the old
  85-frame clip's `0.0491` jump.
- After CRF 26 encoding, wrap delta is `0.0080` for both assets vs medians `0.0034` / `0.0030`
  (GOP-boundary compression noise); there is no cut, freeze or direction reversal.
- 20 seconds is long enough that the glow, halo and chakra animation completes its full
  evolution before looping.

### Kept from v1.8.58
- Album-page page-wash + top-scrim gradient is drawn above the cover video (extended by 64 dp
  so the TextureView crop overflow stays masked), so the cover dissolves cleanly behind the
  title, credit and Shuffle/Play/Search/Favourite row with no hard cut.
- Now Playing keeps the animated square cover with the same lifecycle/mount gating
  (visible full player, artwork opaque, lyrics closed, no full-screen Spotify Canvas), and the
  static validated cover as fallback.
- Matching remains album + artist based (Tool / Lateralus, optional edition suffix);
  tribute/cover albums and other artists stay static.

## Verification
- Bundled assets probed: 600 decoded frames each, 20.000 s, 1080x1440 / 1080x1080.
- Full `:app:testDebugUnitTest`: 1,093 tests, 0 failures, 128 suites.
- `:app:assembleDebug` and `:app:assembleRelease` succeed; release is `versionCode 68` /
  `versionName "1.8.59"`.
- Album-page fade fix and Now Playing motion path remain as verified in v1.8.58.

## Release
- APK: `Astel-v1.8.59-release.apk` - 85,891,455 bytes (81.91 MiB), SHA-256
  `1cf3872de38889b7e46e6ed660ae6ea85c7035cf4e3d061a0fe304c5c7151a18`, signed with the
  unchanged Astel release certificate and published on GitHub Releases for the in-app updater.
