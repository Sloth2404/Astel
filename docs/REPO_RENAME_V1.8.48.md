# Astel v1.8.48 — GitHub Repository Renamed to `Sloth2404/Astel`

## What changed

- The GitHub repository was renamed from **`Sloth2404/Nocturne`** to
  **`Sloth2404/Astel`**. GitHub keeps redirects from the old web, git and release URLs to the new
  repository.
- **In-app updater retargeted:** `GitHubReleaseChannel.REPO` is now `"Astel"`, so Check Update
  queries `https://api.github.com/repos/Sloth2404/Astel/releases/latest` and only accepts release
  assets hosted under `Sloth2404/Astel`. APK/download checksum validation is unchanged.
- **About link:** the "Astel Music (GPLv3)" row now opens `https://github.com/Sloth2404/Astel`.
- **Local remote:** `origin` now points to `https://github.com/Sloth2404/Astel.git`.
- **Docs & metadata:** repository links in README/FORK_NOTICE/CONTRIBUTING/SECURITY/
  CODE_OF_CONDUCT/issue templates/config, `update.json` download URL, Preview/release docs and
  updater unit-test fixtures now use `Sloth2404/Astel`. The v1.8.46 rebrand doc carries an update
  note; historical release notes remain historical records.
- No UI, playback, Media3 streaming or Astel branding changed in this release. All identifiers
  intentionally retained at the rebrand (`com.nocturne.music`, signing key, OAuth scheme,
  database/preferences, `libnocturne_flac.so`) remain unchanged.
- This release also rolls up the `main` changes merged after v1.8.47: the Play Protect permission
  cleanup (removing battery-optimization, unknown-sources/install-packages, recovery-audio and
  data-sync permissions plus the related startup/update prompts), the associated search-screen
  fixes, and removal of unreferenced dead source files and unused drawables.

## Upgrade notes for existing installations

- **v1.8.48 and newer** use `Sloth2404/Astel` directly for Check Update and About.
- Installs from **v1.8.47 and older** were compiled with the old repository path in their updater
  and only trust download URLs under `Sloth2404/Nocturne`. After the repository rename GitHub's
  API serves release asset URLs under `Sloth2404/Astel`, so those older builds may report the
  update check as unavailable. A one-time manual install of `Astel-v1.8.48-release.apk` over the
  existing app (same signing key) restores in-app updates. User data is preserved.
- APKs and checksums of all earlier releases remain available through their original release
  pages / GitHub redirects.

## Verification

- **JVM tests:** all unit suites pass, including updated `GitHubReleaseTest` fixtures that now
  validate release URLs under `Sloth2404/Astel` and reject untrusted hosts/other repositories.
- **Instrumented tests:** 15/15 pass on the API 35 emulator.
- **Builds:** debug and signed release builds succeed for `1.8.48` (`versionCode 57`) with the
  unchanged release certificate.
- **Repository checks:** `https://github.com/Sloth2404/Astel` resolves, `git ls-remote` works on
  the new remote, the v1.8.48 release is published from the renamed repo, and the old
  `Sloth2404/Nocturne` URLs redirect to `Sloth2404/Astel`.
- **Emulator (API 35, 720×1560 @ 280dpi):** v1.8.48 installs over v1.8.47, launches normally,
  About opens the new repository URL and Check Update reads the latest v1.8.48 release directly
  from `Sloth2404/Astel`.
