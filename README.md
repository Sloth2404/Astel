# Astel

<p align="center">
  <img src="Preview/app-icon.png" width="112" alt="Astel app icon" />
</p>

**Astel** (formerly Nocturne) is an open-source, GPLv3-licensed Android music player built with
Kotlin, Jetpack Compose and AndroidX Media3. It combines an artwork-first editorial interface with
multi-source streaming, offline downloads, synchronized lyrics, a full queue/radio engine and
background playback.

Current release: **v1.8.62** (`versionCode 71`) · Package: `com.nocturne.music`
Minimum Android: **7.0 (API 24)** · Target SDK: **35**

> **Astel rebrand:** the app name, launcher icon, adaptive/themed icons, notification icon,
> splash screen, About/banner artwork and all user-facing branding now use the Astel name and
> shooting-star identity. The application ID / namespace (`com.nocturne.music`), signing key,
> OAuth redirect scheme, database/preference names and legacy download folder are deliberately
> unchanged so existing installations update in place and keep their settings, downloads and
> playback state. The GitHub repository was renamed to **`Sloth2404/Astel`** in v1.8.48 and the
> in-app updater now targets that repository (GitHub redirects the old `Nocturne` URLs).

## Screenshots

The screenshots below show the current Astel interface. (`Preview/` images are refreshed with
each major visual release; earlier release notes in `docs/` remain historical records.)

| Listen Now | Now Playing |
| --- | --- |
| <img src="Preview/home.jpg" width="240" alt="Listen Now screen" /> | <img src="Preview/now-playing.jpg" width="240" alt="Now Playing screen" /> |
| **New** | **Library** |
| <img src="Preview/new.jpg" width="240" alt="New / Browse screen" /> | <img src="Preview/library.jpg" width="240" alt="Library screen" /> |
| **Search** | **Paper light theme** |
| <img src="Preview/search.jpg" width="240" alt="Search screen" /> | <img src="Preview/paper.jpg" width="240" alt="Paper light theme" /> |

## Project ownership & credits

- **Owner and developer:** [Sloth2404](https://github.com/Sloth2404) ([@Sloth2404](https://github.com/Sloth2404)).
- **Third-party components:** Libraries, native codecs, fonts and design references keep their
  required notices in [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md) and under
  [`licenses/`](licenses).
- **License:** GNU General Public License v3.0 — see [`LICENSE`](LICENSE) and
  [`FORK_NOTICE.md`](FORK_NOTICE.md).

Astel is not affiliated with or endorsed by YouTube, Google, Spotify, JioSaavn, Apple, or
Monochrome. All third-party trademarks belong to their respective owners.

## Features

### Editorial interface

- **Listen Now:** minimalist editorial Home built from real listening data: a clean **Home**
  heading, **Hot Picks for You**, **Recently Played**, **Made for You**, **Favourite Artists**,
  **Albums You Might Like** and a compact **Continue Listening** card. Mixed featured, square-card
  and circular-carousel layouts, borderless 1:1 artwork, pull-to-refresh, offline downloads,
  press-and-hold quick actions, and an offline/empty fallback for new profiles.
- **New / Browse:** data-driven discovery built from real catalog moods and genres with a
  featured hero and two-column artwork cards.
- **Library:** real Playlists, Artists, Albums and Songs collections; Recently Added;
  playlist creation/editing/import; downloaded folders; local music; sort, history and local
  folder import. Tap-to-play and Play All/Shuffle use the shared playback controller.
- **Search:** Apple Music-inspired two-stage search: a pure-black landing with a large
  Search heading, rounded field and two-column grid of real catalog mood/genre tiles, plus a
  dedicated full-screen search with auto-focused field/keyboard, persistent Recently Searched
  history (artwork, title, artist, red Clear and per-row remove), voice search, debounced
  typeahead and grouped results (Top Result, Songs, Artists, Albums, Videos, Playlists) with
  filter chips and paging.
- **Themes:** **AMOLED** pure black (default), **Original** dark charcoal, and **Paper** light
  editorial surfaces with automatic system-bar icon contrast. Settings → Appearance → Theme.

### Now Playing

- **Full-bleed artwork stage:** the validated square cover fills the portrait width from the
  very top edge, centre-cropped without stretching, and dissolves into a gradient derived from
  the current artwork palette.
- **Animated album artwork:** Tool's *Lateralus* uses Apple's full 20-second motion artwork
  (600 frames at 30 fps), not the short 2.83-second HLS preview: a 1080×1440 tall backdrop on
  the album page and a 1080×1080 square cover in Now Playing. Both loops are bundled offline as
  silent H.264 video and rendered through the existing motion video player. The full clip is
  cyclic by design, so the loop point is continuous with no jump or cut. Matching uses album +
  artist metadata, so every track from the album gets the animated cover; every other album
  keeps the static cover. The album page overlays the page-wash and top scrims above the video
  so the animated backdrop dissolves cleanly behind the title, credit and Play/Shuffle buttons
  with no hard cut.
- **Crisp metadata:** title, artist, favourite and a three-dot Options trigger aligned on the
  right over the lower artwork/gradient.
- **Minimal controls:** thin seek bar with elapsed/remaining time, centred Previous / larger
  Play-Pause / Next, and only Lyrics, Add to Playlist and Queue at the bottom.
- **Icon-only controls:** all six controls are clean white icons with no circular backgrounds,
  glass, borders, shadows or ripples, while keeping large invisible touch targets.
- **Options sheet:** Shuffle, Repeat/Repeat One, Sleep Timer, Download to Folder, Upgrade
  Quality and Original Audio.
- **Gestures:** swipe artwork for next/previous (Apple Music-style: title/artist fade first,
  then the cover crossfades in place), double-tap left/right for ±10 s seek,
  drag down to collapse to the mini-player. The mini-player morph, queue sheet, add-to-playlist
  sheet and drawing/panel animations remain connected to the single playback state.
- **No volume slider:** volume uses the device's hardware keys and system panel.

### Playback, streaming & library

- **Playback engine:** AndroidX Media3 / ExoPlayer, `MediaSessionService`,
  `PlaybackController`, queue sessions, continuous radio/AutoPlay, shuffle/repeat, crossfade /
  AutoMix, gapless support, audio focus, headset/Bluetooth controls and sleep timer.
- **Sources:** YouTube Music through PipePipe/BravePipe/NewPipe extractors, JioSaavn, Monochrome
  native lossless, Spotify Canvas metadata and configurable add-on sources. Source adapters,
  authentication/token refresh, retries, headers/cookies and stream fallbacks are preserved
  behind the playback/repository layers.
- **Quality & DSP:** streaming quality selection, Native Lossless session verification, native
  FLAC decoding (`libnocturne_flac.so`), audio pipeline upgrade, equalizer and DSP controls.
- **Downloads & offline:** background download manager, download folders, local metadata/tag
  embedding, offline playback, local folder scanning/import and data export/import.
- **Artwork:** validated square album-cover resolution across provider, YouTube Music square
  thumbnails and strict iTunes catalog matches, with disk/memory caching, prefetch, neutral
  placeholders and retained-cover crossfades; raw video thumbnails and unrelated imagery are
  rejected.
- **Lyrics:** multiple synced/plain providers (LRCLIB, BetterLyrics, BiniLyrics, PaxSenix,
  Genius, KuGou, LrcRed, LyricsPlus, Megalobiz, Musixmatch, YouTube lyrics, Apple Music TTML)
  with Dynamic, Timeline, Kinetic, Classic and Astel styles, word-level sync where
  available, translations and provider selection.
- **System integration:** media notification, lock-screen controls, home-screen widgets,
  Android Auto browse tree, handset/Bluetooth media buttons and in-app GitHub release updates
  with APK/SHA-256 verification.

## Project structure

```text
app/
  src/main/java/com/nocturne/music/
    MainActivity.kt                 Single-activity Compose host, navigation shell, player overlay
    core/
      playback/                     PlaybackController, QueueManager, MediaSessionService, crossfade
      music/                        MusicService catalog/search/stream resolver facade
      sources/                      YouTube, JioSaavn, Monochrome, add-on and remote stream sources
      artwork/                      AlbumArtworkRepository + strict artwork validation policy
      audio/                        AudioTrack sink, DSP, native FLAC bridge
      data/                         Room database, repositories, Canvas/lyrics/settings/history
      components/                   Shared UI including editorial design system
      download/ notifications/ settings/ shows/ updater/ utils/
    features/
      home/                         Listen Now + editorial Hot Picks (HomeViewModel, ListenNowScreen, HomeHotPicksSection)
      search/                       New/Browse + Search (EditorialBrowseScreen, EditorialSearchScreen)
      library/                      Library, Liked Songs, Playlists, dialog host
      album/ artist/ category/      Detail destinations
      player/                       PlayerScreen, Now Playing, lyrics, queue, fluid animation
      profile/ auth/ equalizer/ history/ widget/ ...
    theme/                          Palette, typography, motion, AMOLED/Original/Paper themes
  src/main/cpp/                     CMake + libFLAC JNI sources
  src/main/assets/                  Bundled offline assets (motion-artwork loops, recommendation DB)
  src/main/res/                     Drawables, fonts, raw assets, widgets, XML resources
  src/test/                         JVM unit tests
  src/androidTest/                  Instrumented Compose tests
docs/                               Design and implementation notes for recent releases
gradle/                             Version catalog and Gradle wrapper
licenses/                           Bundled font license texts
Preview/                            Current app screenshots
```

## Build

### Requirements

- **JDK 17** (Eclipse Temurin 17 recommended)
- **Android SDK** with platform 36 and build-tools 35
- **Android NDK** `27.0.12077973` and **CMake** `3.22.1` (native FLAC library)
- Windows, macOS or Linux

Set the Android SDK location in `local.properties` (ignored by Git):

```properties
sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
```

### Commands

```bash
# Unit tests
./gradlew testDebugUnitTest

# Debug APK
./gradlew assembleDebug

# Release APK (requires local release signing configuration)
./gradlew assembleRelease
```

On Windows PowerShell use `.\gradlew.bat` instead of `./gradlew`.

Outputs are written under `app/build/outputs/apk/debug/` and
`app/build/outputs/apk/release/`.

### Release signing

Release signing is intentionally **not** committed. To build a signed release, place your
keystore and a `keystore.properties` file in the project root (both are ignored by Git):

```properties
storeFile=keystore/astel-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

A template is available at [`keystore.properties.example`](keystore.properties.example). The
release build uses the configured keystore if present and falls back to the debug signing
configuration otherwise. For an in-place update over an installed Astel release (including
builds installed before the rebrand as Nocturne), keep the existing keystore and `applicationId`
(`com.nocturne.music`) unchanged.

The `dist/` folder, APKs/AABs, keystores, `keystore.properties`, `local.properties`, build
outputs and local IDE files are excluded by [`.gitignore`](.gitignore).

## Security & contributing

- Security reports: see [`SECURITY.md`](SECURITY.md). Please report vulnerabilities privately
  through GitHub Security Advisories instead of public issues.
- Contributions: see [`CONTRIBUTING.md`](CONTRIBUTING.md) and
  [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md).
- Maintainer: [`MAINTAINERS.md`](MAINTAINERS.md).

## Documentation

- [`FORK_NOTICE.md`](FORK_NOTICE.md) — GPLv3 modification notice and upstream attribution
- [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md) — third-party components and licenses
- [`docs/EDITORIAL_REDESIGN_V1.8.37.md`](docs/EDITORIAL_REDESIGN_V1.8.37.md) — editorial shell redesign
- [`docs/NOW_PLAYING_REDESIGN_V1.8.38.md`](docs/NOW_PLAYING_REDESIGN_V1.8.38.md) — full-bleed Now Playing
- [`docs/NOW_PLAYING_ICON_ONLY_V1.8.39.md`](docs/NOW_PLAYING_ICON_ONLY_V1.8.39.md) — icon-only controls
- [`docs/WIDGET_ARTWORK_V1.8.40.md`](docs/WIDGET_ARTWORK_V1.8.40.md) — full-bleed widget and media-session artwork
- [`docs/NOTHING_WIDGET_ARTWORK_V1.8.41.md`](docs/NOTHING_WIDGET_ARTWORK_V1.8.41.md) — Nothing OS media widget artwork URI fix
- [`docs/RAPID_ARTWORK_PIPELINE_V1.8.42.md`](docs/RAPID_ARTWORK_PIPELINE_V1.8.42.md) — race-safe artwork loading for rapid skips
- [`docs/INSTANT_CURRENT_ARTWORK_V1.8.43.md`](docs/INSTANT_CURRENT_ARTWORK_V1.8.43.md) — immediate per-track artwork and no previous-cover leakage
- [`docs/ARTIST_BLUR_SCROLL_V1.8.44.md`](docs/ARTIST_BLUR_SCROLL_V1.8.44.md) — scroll-driven artist hero blur transition
- [`docs/HOME_EDITORIAL_V1.8.45.md`](docs/HOME_EDITORIAL_V1.8.45.md) — editorial Listen Now (Home) redesign
- [`docs/ASTEL_REBRAND_V1.8.46.md`](docs/ASTEL_REBRAND_V1.8.46.md) — Astel rebrand: shooting-star identity, icons, splash and branding
- [`docs/HOME_HEADER_V1.8.47.md`](docs/HOME_HEADER_V1.8.47.md) — cleaner Home heading and subtitle-free Hot Picks shelf
- [`docs/REPO_RENAME_V1.8.48.md`](docs/REPO_RENAME_V1.8.48.md) — GitHub repository renamed to `Sloth2404/Astel` (updater, links and release URLs updated)
- [`docs/APPLE_SEARCH_REDESIGN_V1.8.52.md`](docs/APPLE_SEARCH_REDESIGN_V1.8.52.md) - Apple Music-inspired Search landing, dedicated search screen and persistent search history
- [`docs/HOT_PICKS_REDESIGN_V1.8.53.md`](docs/HOT_PICKS_REDESIGN_V1.8.53.md) - editorial Hot Picks carousel with real artist portraits, grounded recommendation mixes and queued mix playback
- [`docs/UI_NAV_ARTIST_SEARCH_V1.8.54.md`](docs/UI_NAV_ARTIST_SEARCH_V1.8.54.md) - refined bottom dock with standalone Search pill, browsing-screen navigation, direct recent-search actions, smooth artist scrolling, snapping Top Songs and Now Playing overlay suppression
- [`docs/NOW_PLAYING_MINIPLAYER_V1.8.55.md`](docs/NOW_PLAYING_MINIPLAYER_V1.8.55.md) - status-bar-free edge-to-edge Now Playing, full-width shorter mini-player and icon-only mini-player Play/Pause
- [`docs/HOT_PICKS_VARIANTS_MANUAL_RECENTS_V1.8.60.md`](docs/HOT_PICKS_VARIANTS_MANUAL_RECENTS_V1.8.60.md) - four genuinely distinct Hot Picks cover archetypes and manual-only Recently Played
- [`docs/NATIVE_LOSSLESS_ACTIVE_SESSION_FIX_V1.8.61.md`](docs/NATIVE_LOSSLESS_ACTIVE_SESSION_FIX_V1.8.61.md) - active Native Lossless session no longer opens the verification dialog/error
- [`docs/NATIVE_LOSSLESS_NEW_API_V1.8.62.md`](docs/NATIVE_LOSSLESS_NEW_API_V1.8.62.md) - Native Lossless migrated to the new Monochrome/Spectrima API (fixes HTTP 410 errors and restores playback)
- [`docs/SEEKBAR_BUFFERING_V1.8.51.md`](docs/SEEKBAR_BUFFERING_V1.8.51.md) - cleaner Now Playing top bar, thumb-less seekbar and seekbar buffering shimmer
- [`docs/SWIPE_TRANSITION_V1.8.50.md`](docs/SWIPE_TRANSITION_V1.8.50.md) - Apple Music-style swipe track transition (metadata fade first, stationary artwork crossfade)
- [`docs/UPDATE_BRIDGE_V1.8.49.md`](docs/UPDATE_BRIDGE_V1.8.49.md) — restored in-app installer and legacy v1.8.47 update bridge at `Sloth2404/Nocturne`

## License

Astel is free software: you can redistribute it and/or modify it under the terms of the
**GNU General Public License as published by the Free Software Foundation, either version 3 of
the License, or (at your option) any later version** (GPLv3). See [`LICENSE`](LICENSE) for the
full license text. Required upstream and third-party notices are preserved in
[`FORK_NOTICE.md`](FORK_NOTICE.md) and [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md).

## Google Play Protect warning

Because Astel is distributed outside the Google Play Store, Google Play Protect may show an "App scan recommended" warning when you install it, especially because Astel requests the *install unknown apps* permission so **Settings → Check Update** can install its own updates (and the legacy `Sloth2404/Nocturne` repository serves v1.8.49 as a migration bridge to pre-v1.8.48 installs). This is normal and the app is safe.

How to install:
1. When the warning appears, tap Scan app and wait for it to finish.
2. Once it says "No harmful apps found," tap Install anyway.
3. The warning will not appear again for this version.
