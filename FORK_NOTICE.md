# Nocturne — GPLv3 Modification Notice

**Nocturne** is owned and developed by **Sloth2404** ([@Sloth2404](https://github.com/Sloth2404)).

Nocturne is a modified version of **Obsidian Music**, a GPLv3-licensed Android music player by
[Varun7009](https://github.com/Varun7009) and contributors. The original GNU GPLv3 license text
is preserved in [`LICENSE`](LICENSE). Nocturne is not affiliated with or endorsed by the upstream
authors. This upstream attribution is retained for GPLv3 compliance and describes the origin of
the covered work; it does not list the upstream authors as current maintainers or contributors
to Nocturne.

Complete corresponding source for this version is available at:
<https://github.com/Sloth2404/Nocturne>

## Summary of modifications

- **Identity and branding:** renamed the application to **Nocturne** with package/namespace
  `com.nocturne.music` and OAuth redirect scheme `nocturne`; created an original Nocturne icon,
  splash, notification and banner set; replaced bundled fonts with open-source **Inter** and
  **Nunito** under SIL OFL 1.1 (notices in [`licenses/`](licenses)); renamed the native FLAC
  library/JNI to `libnocturne_flac.so` / `com.nocturne.music...`.
- **Product cleanup:** removed upstream developer support/payment and community links from the
  app; the About screen links only to Nocturne's GPLv3 source project.
- **UI evolution:** added the AMOLED/Original/Paper themes, editorial Listen Now / New / Radio /
  Library / Search surfaces, full-bleed portrait Now Playing with artwork-derived gradient and
  crisp metadata, icon-only Now Playing controls, and preserved the shared playback state,
  queue/radio logic, lyrics interface, widgets and Android Auto integration.
- **Playback and library work:** retained and adapted the existing Media3/ExoPlayer playback and
  MediaSessionService architecture while adding/extending native lossless support, crossfade /
  AutoMix, sleep timer, artwork validation and loading, download/local-library features,
  multi-provider synced lyrics, search/history, and in-app GitHub release updates.
- **Repository maintenance:** cleaned obsolete UI implementations and template files, and
  established a fresh repository history for Nocturne in December 2026. Required third-party,
  font, codec and upstream license notices remain in
  [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md), [`LICENSE`](LICENSE) and source files.

Nocturne-specific code and documentation are distributed under the GNU General Public License
v3.0. Upstream and third-party components remain the property of their respective copyright
holders and are used under their respective licenses.
