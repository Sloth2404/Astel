# Astel v1.8.46 — Nocturne → Astel Rebrand

## Overview

The player is now **Astel**. The former moon-and-equalizer identity has been replaced end-to-end
with the supplied shooting-star artwork, and every user-visible Nocturne reference in the app,
launcher, splash, notifications, update screen and project documentation has been rebranded.
This is a branding-only release: UI layouts, playback, Media3, streaming, downloads, lyrics and
the other tabs are unchanged.

## Identity and artwork

- **Official mark:** the attached shooting-star artwork is the source for every brand asset. A
  transparent master was extracted from the supplied 1230×1278 artwork (luminance-to-alpha with
  colour unpremultiplication), preserving the pale-violet trail, soft glow, sparkles and exact
  proportions on any dark surface.
- **Adaptive launcher icon:** `mipmap-*/ic_launcher_foreground.png` is a transparent 108dp-layer
  logo (drawn at mdpi → xxxhdpi) sized to stay inside the adaptive-icon safe zone (63% of the
  canvas width, matching the visual weight of the previous logo). `@color/ic_launcher_background`
  remains AMOLED `#000000`; the logo is never stretched or cropped differently across masks.
- **Themed icon:** `mipmap-*/ic_launcher_monochrome.png` is a white-on-transparent silhouette
  (star, trail and sparkles) with a slight mid-tone lift so the trail stays readable when Android
  tints it.
- **Legacy launcher icons:** `mipmap-*/ic_launcher.png` (rounded-square 21% corner radius) and
  `ic_launcher_round.png` (circle) render the mark on black at every density (ldpi → xxxhdpi),
  with the mark sized at 76% / 78% width and fully contained inside the circular mask.
- **Notification icon:** `drawable/ic_notification.png` is a 512×512 white-on-transparent
  silhouette of the shooting star, replacing the old moon-and-bars glyph.
- **Splash screen:**
  - `drawable-nodpi/astel_splash_logo.png` is a 768px transparent mark used by the pre-Android-12
    starting window (`drawable/launch_screen.xml` layer-list: AMOLED black + centred 188dp mark).
  - `values-v31/themes.xml` explicitly configures the Android 12+ system splash
    (`windowSplashScreenBackground = #000000`, `windowSplashScreenAnimatedIcon = @mipmap/ic_launcher`).
  - Base / v27 / v28 / v29 theme files were made consistent so cold starts show the new splash
    background and logo across Android 7–15.
- **About screen:** now shows the shooting-star mark, the name **Astel**, version/build and
  "Astel Music (GPLv3)".
- **Update banner:** `drawable/update_banner_default.png` is a newly generated 1280×640 Astel
  banner (deep-indigo gradient, rounded icon tile with the shooting star, "Astel" wordmark and
  "Your music, after dark." tagline). `UpdateBannerManager` now tracks a bundled-banner revision
  so an existing install replaces its previously cached Nocturne banner on upgrade.
- **README / store assets:** `Preview/app-icon.png` is the new 512px Astel icon, and the Preview
  screenshots were refreshed from the Astel build (including Radio's new "Astel keeps the music
  going." subtitle).
- **Removed obsolete assets:** the unreferenced old animated logo `res/raw/logo_animated.webp`
  was deleted. Old mipmaps, notification icon and app icon were overwritten at their existing
  resource names so no stale logo remains in the APK.

## Visible branding replaced

- App label: `Nocturne` → `Astel` (`strings.xml`), which also drives the launcher/recents label,
  system notification permission prompt ("Allow Astel to send you notifications?"), media
  notification channel name (`getString(R.string.app_name)`), Settings, widgets and Android Auto.
- Radio subtitle: "Pick a seed. Astel keeps the music going."
- About: "Astel", "Astel Music (GPLv3)" (the link still opens the existing repository).
- Check Update: "Astel version", Astel footer copy, "Astel V… is ready to install", "Downloaded
  file is not a valid Astel update", and the updates channel description.
- Settings: "Astel V… is ready • Tap to see what's new", "Default (Astel Music)" / "… / Astel Music"
  download location labels, and the lyrics style picker now shows **Astel Style**.
- History Listening Experience cards: "ASTEL LISTENER".
- Announcements channel: "Astel Announcements" / "Notifications from the Astel team".
- Widget / Android Auto / search placeholders: "Astel Music" (artist fallback, Auto browse root,
  search query filter also excludes the legacy value).
- Diagnostics: report header/footer now say ASTEL, and "Download App Logs" writes
  `Astel_Logs_<timestamp>.txt`. JSON data export uses `"appName": "Astel"` and the file picker
  suggests `astel_data_backup.json`.
- Add-on source rejection copy: "Astel requires search capability".
- Resume prompt: "Open Astel and press Play to resume playback."
- New downloads use the visible `Music/Astel Music/<folder>/` root (MediaStore, SAF and app
  storage) and the Vorbis/FLAC vendor string `AstelMusic`.

### Backward compatibility for existing installs

- The legacy lyrics-style value `"Nocturne Style"` is normalised to `"Astel Style"`
  (`LyricsStyleNormalizer`), so listeners who had chosen it keep the same lyrics layout.
- Download labels and new files use `Astel Music`. Existing downloads stay playable in place:
  pre-rebrand files remain in `Music/Nocturne Music/…` with their stored URIs untouched, and
  cleanup / folder-rename code understands both root folders.
- The player still treats the legacy "Nocturne Music" fallback artist as a non-artist token.

## Identifiers deliberately preserved

To keep in-place updates, existing installations and services working, these are **not**
renamed even though they contain the former name:

- `applicationId` and Kotlin namespace/package: `com.nocturne.music` (all class names, Activity,
  Application, PlaybackService, widget providers and providers unchanged).
- Release signing key, signing configuration and certificate.
- OAuth redirect scheme `nocturne`, deep-link/route IDs, intent actions and widget actions.
- Room database (`nocturne_db`), SharedPreferences names, notification channel IDs, artwork/media
  IDs, update temp-file prefix, native FLAC library `libnocturne_flac.so`.
- GitHub repository slug `Sloth2404/Nocturne` — required by the existing in-app updater and for
  release/download links. *(Update, v1.8.48: the repository was renamed to `Sloth2404/Astel` and
  the in-app updater now points to the new slug.)*
- Internal theme style name `Theme.Nocturne`, logs tags, protocol User-Agent strings and
  `c=Nocturne` add-on query parameters are non-visible technical identifiers and are unchanged.

## Build

- `versionName`: `1.8.46`, `versionCode`: `55` (increments from the shipped 1.8.45 / 54).
- `settings.gradle.kts`: Gradle project name is now `Astel`.
- No dependency, playback, Media3, UI-layout or resource-runtime changes beyond branding.

## Verification

- **JVM tests:** all unit suites pass (125 suites, 1075 tests, 0 failures), including updated
  lyrics-style persistence tests (Astel Style + legacy alias) and download path parsing tests.
- **Instrumented tests:** 15/15 pass on the API 35 emulator.
- **Builds:** debug and signed release APKs build successfully with the unchanged Astel
  `applicationId`, release signing configuration and certificate.
- **Emulator (API 35, 720×1560 @ 280dpi):**
  - Cold start shows the shooting-star splash on black (system splash, API 35).
  - Launcher shows the **Astel** label with the new rounded-square icon; the system notification
    prompt reads "Allow Astel to send you notifications?".
  - About shows the new logo, "Astel", version 1.8.46 and "Astel Music (GPLv3)".
  - Check Update shows the new Astel banner after upgrading from the previous build (cached old
    banner refreshed), with "Astel version" bullets.
  - Radio shows "Pick a seed. Astel keeps the music going."; playback, mini-player, Home sections
    and other tabs remain functional.
  - In-place upgrade from the installed v1.8.45 build preserves app data and updates the label.
- **Docs:** README, FORK_NOTICE, MAINTAINERS, CONTRIBUTING, SECURITY, CODE_OF_CONDUCT,
  THIRD_PARTY_LICENSES, issue templates, keystore example, `update.json` and Preview assets are
  updated to Astel. GPLv3, third-party notices and owner credit (Sloth2404) are preserved.
