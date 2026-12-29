# Nocturne — GPLv3 Notice

**Nocturne** is owned and developed by **Sloth2404** ([@Sloth2404](https://github.com/Sloth2404)).

Nocturne is a GPLv3-licensed Android music player. The complete GNU GPLv3 license text is
preserved in [`LICENSE`](LICENSE). Third-party libraries, native codecs, fonts and other
open-source components retain their respective copyright notices and licenses in
[`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md) and under [`licenses/`](licenses).

Nocturne is not affiliated with or endorsed by any other music player project.

Complete corresponding source for this version is available at:
<https://github.com/Sloth2404/Nocturne>

## Nocturne implementation

- **Identity and branding:** application name **Nocturne**, package/namespace
  `com.nocturne.music`, OAuth redirect scheme `nocturne`, and original Nocturne icon, splash,
  notification and banner artwork; bundled open-source **Inter** and **Nunito** fonts under SIL
  OFL 1.1 (notices in [`licenses/`](licenses)); native FLAC library/JNI renamed to
  `libnocturne_flac.so` / `com.nocturne.music...`.
- **Product surfaces:** AMOLED, Original and Paper themes; editorial Listen Now / New / Radio /
  Library / Search screens; full-bleed portrait Now Playing with artwork-derived gradients,
  centred metadata and icon-only controls; preserved playback state, queue/radio logic, lyrics
  interface, widgets and Android Auto integration.
- **Playback and library:** Media3/ExoPlayer playback and MediaSessionService architecture,
  native lossless support, crossfade/AutoMix, sleep timer, validated artwork loading,
  downloads/local-library support, multi-provider synced lyrics, search/history and in-app GitHub
  release updates.
- **Artwork delivery:** full-bleed `CENTER_CROP` widget rendering and a signed session artwork
  endpoint that exposes normalized 512×512 artwork to system media widgets without changing
  Nocturne's original full-resolution artwork in the app.

Nocturne-specific code and documentation are distributed under the GNU General Public License
v3.0. Third-party components remain the property of their respective copyright holders and are
used under their respective licenses.
