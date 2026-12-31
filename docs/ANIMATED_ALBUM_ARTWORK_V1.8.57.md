# Astel v1.8.57 - Seamless Lateralus Album Loop, Now Playing Stays Static

## What changed

### 1. Seamless album-page loop (`assets/lateralus_motion_tall.mp4`)
- The original 85-frame (2.833 s) *Lateralus* motion clip is not cyclic: its last
  frame is visibly different from its first frame (mean absolute frame delta
  `0.0491`, about 14× a normal frame step), so ExoPlayer's `REPEAT_MODE_ONE`
  produced an instant visual cut every loop.
- The bundled tall loop is now a **forward-then-reverse (breathing) loop**:
  frames `0..84` forward, then `83..1` backward (168 unique frames, 5.6 s at
  30 fps, 1080×1440, H.264 High / yuv420p, no audio, 4,143,814 bytes).
- Every frame transition, including the wrap from the last frame back to the
  first and both direction turnarounds, is now a normal one-frame step
  (measured wrap MAD `0.0053` vs consecutive median `0.0035`, max `0.0043`).
  The discontinuity at the old loop point is gone, with no crossfade ghosting.
- The asset remains stored uncompressed in the APK and plays through the
  existing offline `ArtistCanvasPlayer` on the album page only.

### 2. Now Playing cover animation removed (`PlayerScreen.kt`)
- Reverted the v1.8.56 Now Playing motion-artwork overlay entirely. Now Playing
  is back to the validated static cover (with its existing crossfade/swipe
  behavior); no cover-video ExoPlayer is created while the player is open.
- `MotionAlbumArtwork` now carries only the album-page `tallAssetUrl`;
  `MotionAlbumArtworkCatalog.forQuery` and the square loop asset
  `lateralus_motion_square.mp4` were removed as unused.

### 3. Matching unchanged for the album page
- `MotionAlbumArtworkCatalog.forAlbum` still matches only Tool's *Lateralus*
  (album title "Lateralus" or edition suffix + artist "Tool"/"Tool - Topic"),
  accepting the credit from the album subtitle or track uploader. Other Tool
  albums, tribute/cover albums and other artists stay static.
- `MotionAlbumArtworkTest` covers matching, edition suffixes and rejection of
  tributes/other albums (3 tests).

## Verification

- Full `:app:testDebugUnitTest` passes (all existing tests plus the updated
  `MotionAlbumArtworkTest`).
- `:app:assembleDebug` and `:app:assembleRelease` succeed; release is
  `versionCode 66` / `versionName "1.8.57"`.
- Loop check on the bundled asset: 168 decoded frames; wrap-around MAD `0.0053`
  against a consecutive-frame median of `0.0035` (the old asset's wrap was
  `0.0491` vs `0.0035`).
- Emulator (API 35, 720×1560): album page plays the seamless tall loop; Now
  Playing for a Lateralus track creates no cover ExoPlayer and shows the static
  cover; non-Lateralus tracks are unchanged; no crashes.

## Release

- APK: `Astel-v1.8.57-release.apk` - 71,322,743 bytes (68.02 MiB), SHA-256
  `d26eccaab84726d5e15fe74bdce4816a61ec0dd0e5d2ca12ac19ea703a36aedb`,
  signed with the unchanged Astel release certificate, published on GitHub
  Releases so the in-app updater offers it to older installs.
