# Astel v1.8.47 — Cleaner Home Header

## What changed

- **Home title simplified.** The time-of-day greeting and its subtitle ("Good afternoon, …" /
  "Your soundtrack for the afternoon") are gone. The top of Home now shows a single **"Home"**
  heading beside the profile avatar shortcut, keeping the same typography and spacing as the
  other editorial tabs.
- **Hot Picks subtitle removed.** "Hot Picks for You" now appears as a clean section title with no
  secondary line underneath; the shelf's server-generated subtitle is no longer shown or carried
  through the editorial model.
- **Removed now-unused greeting code.** `HomeGreeting`, `HomeGreetingPeriod`,
  `homeGreetingPeriod`, `buildHomeGreeting`, the `HomeHotPicks.subtitle` field and the
  clock/account-name calculation in `ListenNowScreen` were removed, along with their test. Other
  sections (Recently Played, Made for You, Favourite Artists, Albums You Might Like, Continue
  Listening) are unchanged.
- **Preview screenshots refreshed.** `Preview/home.jpg` and `Preview/paper.jpg` now reflect the
  new **Home** heading and subtitle-free Hot Picks shelf.

## Verification

- **JVM tests:** 125 suites / 1074 tests, 0 failures (the obsolete greeting unit test was removed
  alongside the code it covered).
- **Builds:** debug and signed release builds succeed for `1.8.47` (`versionCode 56`) with the
  unchanged `com.nocturne.music` application ID and release certificate.
- **Emulator (API 35, 720×1560 @ 280dpi):** Home shows **Home** with no greeting subtitle,
  **Hot Picks for You** with no subtitle, and the rest of the feed, mini-player, playback and tabs
  behave as before; AMOLED and Paper themes both render the clean header correctly.
