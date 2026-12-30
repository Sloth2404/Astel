# Astel v1.8.49 — In-App Update Recovery and Legacy v1.8.47 Update Bridge

## Why this release exists

Two update-path regressions appeared after the v1.8.48 repository rename:

1. **Legacy installs (≤ v1.8.47) stopped finding updates.** Those builds were compiled with
   `GitHubReleaseChannel.REPO = "Nocturne"` and only accept release assets whose URL starts with
   `https://github.com/Sloth2404/Nocturne/releases/`. After the rename GitHub serves asset URLs
   under `Sloth2404/Astel`, so the strict validation inside those already-installed apps rejects
   the release.
2. **v1.8.48 could not reliably install its own updates.** The Play Protect permission cleanup
   merged into v1.8.48 removed `REQUEST_INSTALL_PACKAGES` and the package-archive `<queries>`
   entries from `AndroidManifest.xml`, and removed the "Install unknown apps" prompt from
   `UpdateManager.installApk()`. Without them Android 8+ blocks self-installation and Android
   11+ cannot grant the installer URI permission for the downloaded APK.

## What changed

- **Manifest restored for in-app installation**
  - `android.permission.REQUEST_INSTALL_PACKAGES` is declared again.
  - `<queries>` again lists `VIEW` and `INSTALL_PACKAGE` intents for
    `application/vnd.android.package-archive`, so `queryIntentActivities()` can see the system
    installer and grant it read access to the `FileProvider` URI on Android 11+.
- **Unknown-sources prompt restored in `UpdateManager.installApk()`**
  - On Android 8+ if `canRequestPackageInstalls()` is false, Astel opens the per-app
    *Install unknown apps* screen (`ACTION_MANAGE_UNKNOWN_APP_SOURCES` for
    `package:com.nocturne.music`, falling back to Security settings) and keeps the update in
    `UpdateState.Downloaded`, so tapping **Install** again after enabling the permission
    proceeds with the system installer.
  - Other reported permissions removed by the Play Protect cleanup (battery-optimization,
    recovery-audio, data-sync, etc.) stay removed.
- **Legacy update bridge at `Sloth2404/Nocturne`**
  - The old repository name was recreated as a small public bridge repository containing a
    README that points to `Sloth2404/Astel` and one release: **v1.8.49**, with the exact Astel
    release assets `Astel-v1.8.49-release.apk` and `SHA256SUMS.txt`.
  - An installed v1.8.47 app queries
    `https://api.github.com/repos/Sloth2404/Nocturne/releases/latest`; the bridge returns the
    v1.8.49 release with download URLs under `github.com/Sloth2404/Nocturne/releases/...`, which
    passes the v1.8.47 trust check. Its package (`com.nocturne.music`), `versionCode` (58 > 56),
    `versionName` (`1.8.49`), signature (same release key) and SHA-256 all validate.
  - v1.8.47 still contains `REQUEST_INSTALL_PACKAGES` and the unknown-sources flow, so it can
    install v1.8.49. Once on v1.8.49, the updater points directly at `Sloth2404/Astel` for all
    future releases.
- **Version:** `1.8.49` (`versionCode 58`).
- No UI, playback, Media3, Home header or Astel branding changes.

## Trade-off

Declaring `REQUEST_INSTALL_PACKAGES` again can make Google Play Protect show its "scan
recommended" prompt when installing Astel; this is expected for an app that installs its own
updates outside the Play Store. Users can tap **Scan app**, then **Install anyway**, or ignore
in-app updating and install APK releases manually from GitHub. All other unnecessary permissions
remain removed.

## Verification

- **JVM tests:** 125 suites / 1074 tests, 0 failures.
- **Instrumented tests:** 15/15 pass.
- **Builds:** debug and signed release builds succeed for `1.8.49` (`versionCode 58`) with the
  unchanged release certificate and `com.nocturne.music` package; `aapt2 dump permissions`
  confirms `REQUEST_INSTALL_PACKAGES` is present in the release APK.
- **GitHub bridge checks:** `repos/Sloth2404/Nocturne/releases/latest` returns tag `v1.8.49`,
  asset `Astel-v1.8.49-release.apk` (67,129,491 bytes, SHA-256
  `6b4f4d797b4cf524f2ef0820a2f5433913c92e33af865bee01832582468e578f`) and `SHA256SUMS.txt`, with
  `browser_download_url` hosted under `Sloth2404/Nocturne/releases/download/v1.8.49/`.
- **Emulator (API 35):** v1.8.47 installed → Check Update finds v1.8.49 from the bridge →
  download + checksum validation + system installer upgrade → app reports v1.8.49 and subsequent
  Check Update requests target `Sloth2404/Astel`.
