# Quran Memorizer — Android Hifz & Unlock Screen Companion

![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-0B281E)
![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2F%20Material%203-0D6E4E)
![Storage](https://img.shields.io/badge/Data-Offline--First%20Room%20%2B%20DataStore-3B5BDB)
![CI](https://img.shields.io/badge/Releases-Automated%20GitHub%20Actions-24292F)

**Quran Memorizer** is an offline-first Android Hifz memorization app built with Kotlin, Jetpack Compose, and Material 3. It turns everyday phone unlocks into focused, distraction-free Quran revision moments with authentic Uthmani script, random word occlusion practice, multi-verse blocks, configurable jump stride, and verse-level audio recitation controls.

## Key Features

- **Dedicated Unlock Memorization Screen**: Opens cleanly above the lock screen/unlock event (configurable cooldown: Every unlock, 1 min, 5 min, 15 min, 30 min, 1 hour) and lets you mark **Done** or **Repeat** and dismiss without launching into the full app.
- **Multi-Verse Blocks & Jump Stride**: Display 1 to 10 consecutive verses together and advance by 1 to 5 verses (rolling review or next block) on Next/Previous and unlock.
- **Random Fill-in-the-Blank / Occlusion Practice**: Toggle a single button to randomly hide ~40% of Arabic words for active recall; each re-toggle shuffles a fresh set of blanks, and tapping any blank reveals that word inline.
- **Verse-Selectable Audio Recitation**: Choose reciters (Al-Hussary, Al-Afasy, Abdul Basit), playback speed (1.0x, 1.25x, 1.5x, 2.0x, 3.0x), which displayed verse to start from, and toggle between **Repeat 1** (loop the chosen verse) and **To End** (continue through the end of the block).
- **Offline-First Text & Audio Caching**: Stores authentic verses locally in Room with automatic caching for smooth offline review and background fetch guards to prevent duplicate/placeholder verses.
- **Adaptive Themes & Accessibility**: Light (default), Dark, and System theme modes persisted via Jetpack DataStore Preferences, matching light startup theme, accessible 48 dp touch targets, and responsive layouts.
- **Local JSON Backup & Restore**: Export and import memorization progress and preferences through Android's Storage Access Framework with strict schema and bounds validation (no credentials included).
- **Persistent Diagnostics**: Local capped (500 KB) diagnostic log with deduplication, occurrence counts, secret scrubbing, and one-tap view, copy, export, share, and clear controls inside Settings.

## Requirements

- **Minimum Android Version:** Android 7.0 (API 24)
- **Target Android Version:** API 36
- **Package Name:** `com.aistudio.quranmemorize.hifzqk`
- **Network:** Optional — used only to fetch missing Quran text or stream/cache audio recitation.

## Installation

1. Open the repository's **Releases** page on GitHub and download the latest signed APK:
   `quran-memorizer-v<version>-release.apk`
2. Download the matching `.sha256` checksum file alongside it.
3. Verify the checksum (optional, recommended).
4. Open the APK on your Android device and allow installation from your browser or file manager if prompted.

## Verify APK Checksum

**Linux:**
```bash
sha256sum -c quran-memorizer-v1.3.1-release.apk.sha256
```

**macOS:**
```bash
shasum -a 256 -c quran-memorizer-v1.3.1-release.apk.sha256
```

**Windows (PowerShell):**
```powershell
Get-FileHash .\quran-memorizer-v1.3.1-release.apk -Algorithm SHA256
Get-Content .\quran-memorizer-v1.3.1-release.apk.sha256
```

## Privacy & Security

- **No accounts, analytics, or ads**: Memorization progress, preferences, cached verses, and diagnostics stay on your device.
- **No embedded developer API keys**: The app requires no backend secrets or third-party API keys.
- **Android permissions**: Uses foreground/unlock monitoring permissions strictly for the unlock memorization flow, `POST_NOTIFICATIONS` on Android 13+, `INTERNET`/`ACCESS_NETWORK_STATE` for Quran text and audio caching, and Storage Access Framework (zero broad storage permissions) for backups and log exports.
- **Local diagnostics safety**: Diagnostic logs scrub common token/key patterns automatically, are capped at 500 KB, and are excluded from Android cloud backups.

## Local Build & Tests

Prerequisites: **JDK 21** and the **Android SDK** (compileSdk 36).

```bash
# Assemble debug APK
./gradlew :app:assembleDebug

# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Run Android Lint
./gradlew :app:lintDebug
```

Debug builds work without release signing credentials. Automated signed releases run through `.github/workflows/release.yml` when `versionName` and `versionCode` are increased in `app/build.gradle.kts` and the following four GitHub Secrets are configured:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

## License

No license file is currently specified in this repository. All rights reserved by the repository owner unless a license is added.

## Support

Found this useful? A coffee goes a long way ☕

<a href="https://ko-fi.com/P5P21ZQGK2" target="_blank"><img src="https://storage.ko-fi.com/cdn/kofi2.png?v=3" alt="Buy Me a Coffee at ko-fi.com" height="36" /></a>
