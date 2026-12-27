# Sora

**Sora** is a unified, offline-first media library, comic & webtoon reader, novel reader, and personal video player for Android — built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, and **DataStore**.

Inspired by the workflow and multi-media vision of [SCANCORE](https://github.com/medium-gh/scancore), Sora is an independent implementation with its own architecture, AMOLED liquid-glass design system, and authorized-only sources.

## Highlights

- **Application ID**: `io.github.shadowguarda.sora`
- **Version**: `1.0.0`
- **Zero forced accounts / Zero runtime AI dependency**
- **Least-privilege storage**: uses Android Storage Access Framework (`OpenDocument` / `OpenMultipleDocuments`) and the zero-permission Photo Picker (`PickVisualMedia`).
- **Readers & Player**:
  - **Comic / Webtoon / PDF Reader**: CBZ, ZIP (with Zip-Slip protection & natural page sorting), multi-image sets, and PDF (`PdfRenderer`). Modes: Webtoon, Continuous Vertical, LTR, RTL, Single Page, Double Page. Bounded LRU bitmap cache, pinch zoom/pan, tap zones, bookmarks, progress tracking.
  - **Novel Reader**: EPUB (OPF spine & manifest parsing), TXT, HTML. AMOLED, Slate, Sepia, and Paper themes; serif (`Newsreader`) & sans (`Plus Jakarta Sans`) font options; spacing, margin, letter spacing, line height, Table of Contents, in-chapter search, highlights & notes, and native Android Text-to-Speech (`TextToSpeech`).
  - **Personal Video Player**: Native playback with speed control (`0.5x`–`2.0x`), double-tap seeking, lock mode, local SRT/VTT subtitles, Picture-in-Picture (API 26+), honest codec error feedback, and auto-resume progress persistence.
- **Discover & Authorized Providers**:
  - Live metadata search & trending via the public **AniList GraphQL API** (no API key required).
  - Extensible connectors for user-configured **OPDS** Atom XML feeds, **Komga**, **Kavita**, and **Jellyfin** servers.
- **Backup & Restore**: Versioned `sora-backup` JSON export/import with schema validation, preview, merge, and replace modes (provider API tokens/secrets are intentionally excluded).

## Project Structure

```text
.
├── .github/workflows/
│   ├── ci.yml                # Unit tests & report upload
│   ├── android-debug.yml     # Debug APK + SHA-256 checksum
│   └── android-release.yml   # Signed release APK + verification + GitHub Release
├── app/
│   ├── build.gradle.kts
│   └── src/main/java/com/example/
│       ├── core/             # ArchiveUtils, LocalMediaImporter, MediaCatalogClient, AppContainer
│       ├── data/             # Room entities/DAO/DB, DataStore prefs, Repository
│       └── ui/               # Theme, components, ViewModel, screens & readers
├── scripts/
│   └── verify-version.sh
├── CHANGELOG.md
├── CONTRIBUTING.md
├── SECURITY.md
└── LICENSE
```

## Build Locally

Prerequisites: JDK 17 and Android SDK configured via `ANDROID_SDK_ROOT`.

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

## GitHub Release Signing Setup

Configure these repository secrets in **Settings → Secrets and variables → Actions**:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded JKS release keystore (key alias `upload`)
- `ANDROID_KEYSTORE_PASSWORD`: Keystore password
- `ANDROID_KEY_PASSWORD`: Private key password

Then push a version tag matching `versionName` in `app/build.gradle.kts`:

```bash
git tag v1.0.0
git push origin v1.0.0
```

## License

MIT — see [LICENSE](LICENSE).
