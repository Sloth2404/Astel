# Third-Party Licenses & Notices

Nocturne incorporates and builds upon open-source libraries, codecs, fonts, upstream code and
algorithms. The notices below summarize the third-party components present in this repository
and build configuration. Full license texts are retained in the repository and in dependency
artifacts as required.

## 0. Upstream project

- **Obsidian Music** — GPLv3-licensed Android music player by Varun7009 and contributors
  (<https://github.com/Varun7009/Obsidian-Music>). Nocturne is a modified version; see
  [`FORK_NOTICE.md`](FORK_NOTICE.md) and [`LICENSE`](LICENSE). GPLv3 requires preservation of
  the license and appropriate copyright/attribution notices; the upstream project is not
  affiliated with Nocturne.

## 1. Native codecs

- **libFLAC** ([`app/src/main/cpp/flac/`](app/src/main/cpp/flac/))
  - Copyright (C) 2000-2009 Josh Coalson; Copyright (C) 2011-2025 Xiph.Org Foundation
  - Licenses: **GNU LGPL v2.1** ([`COPYING.LGPL`](app/src/main/cpp/flac/COPYING.LGPL)) and
    **Xiph BSD-style License** ([`COPYING.Xiph`](app/src/main/cpp/flac/COPYING.Xiph))

## 2. Extractors & streaming libraries (`app/build.gradle.kts`)

- **PipePipeExtractor / BravePipeExtractor / NewPipeExtractor**
  (`com.github.maxrave-dev:PipePipeExtractor`, `com.github.maxrave-dev:BravePipeExtractor`,
  based on `TeamNewPipe/NewPipeExtractor`)
  - License: **GNU General Public License v3.0 (GPL-3.0)**
- **nanojson** (`com.github.TeamNewPipe:nanojson`)
  - License: **The Unlicense**

## 3. Android, Kotlin & UI libraries

- **AndroidX (`Core KTX`, `Lifecycle`, `Activity Compose`, `Navigation`, `Navigation 3`,
  `Paging`, `WorkManager`, `Startup`, `DocumentFile`, `Room`, `Palette`) & AndroidX Media3
  (`ExoPlayer`, `HLS`, `DASH`, `Session`, `UI`, `OkHttp DataSource`)**
  - License: **Apache License 2.0**
- **Jetpack Compose, Material, Material Icons Extended & Desugar JDK Libs**
  - License: **Apache License 2.0**
- **Kotlin Standard Library, Coroutines & `kotlinx.serialization`**
  - License: **Apache License 2.0**
- **Dagger Hilt** (`com.google.dagger:hilt-android`)
  - License: **Apache License 2.0**
- **OkHttp & Retrofit** (`com.squareup.okhttp3`, `com.squareup.retrofit2`) and **Gson**
  (`com.google.code.gson`)
  - License: **Apache License 2.0**
- **Coil** (`io.coil-kt:coil-compose`)
  - License: **Apache License 2.0**
- **Haze** (`dev.chrisbanes.haze`)
  - License: **Apache License 2.0**
- **Cupertino Compose** (`io.github.alexzhirkevich:cupertino*`)
  - License: **MIT / Apache-2.0**
- **AppAuth for Android** (`net.openid:appauth`)
  - License: **Apache License 2.0**
- **jsoup** (`org.jsoup:jsoup`)
  - License: **MIT License**
- **JSON-java** (`org.json:json`)
  - License: **The JSON License**
- **JUnit 4** (unit tests)
  - License: **Eclipse Public License 1.0**

## 4. Graphics, motion, typography & audio credits

- **Spring Physics** ([`SpringSimulation.kt`](app/src/main/java/com/nocturne/music/features/player/fluid/animation/SpringSimulation.kt))
  - Ported from Fraktality's `spr.lua` (**MIT License**).
- **Fluid Warp Shader Core** ([`features/player/fluid/canvas/warp/`](app/src/main/java/com/nocturne/music/features/player/fluid/canvas/warp/))
  - Domain-warped blur/blend shader architecture based on `@kawarp/core` (**MIT License**).
- **Fluid Lyrics Layout & Emphasis Physics** ([`features/player/fluid/`](app/src/main/java/com/nocturne/music/features/player/fluid/))
  - Design and timing ideas originally derived from `spikerko/spicy-lyrics` (originally
    published under **AGPL-3.0**).
- **Cubic Spline Interpolation** ([`CubicSplineInterpolator.kt`](app/src/main/java/com/nocturne/music/features/player/fluid/animation/CubicSplineInterpolator.kt))
  - Based on `cubic-spline` (**MIT License**).
- **Bundled Font Assets** ([`app/src/main/res/font/`](app/src/main/res/font/))
  - **Inter** by The Inter Project Authors — SIL Open Font License 1.1
    ([`licenses/OFL-Inter.txt`](licenses/OFL-Inter.txt)).
  - **Nunito** by The Nunito Project Authors — SIL Open Font License 1.1
    ([`licenses/OFL-Nunito.txt`](licenses/OFL-Nunito.txt)).
- **DSP Engine Credit**
  - Audio processing credits **JadOO DSP** (`JadooDspManager`).
