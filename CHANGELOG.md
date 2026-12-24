# Changelog

All notable changes to **Quran Memorizer** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.7.0] - 2026-12-24

### Added
- **Personal Word Highlighting**: Long-press any visible Quran word on the memorization screen to open a compact color picker dialog with **Highlight** and **Remove Highlight** actions (no permanent toolbar controls added). Defaults to **Amber** (`#FFB74D`), persists per `surah:ayah:wordIndex` in DataStore across sessions/restarts, takes priority over automatic linking-word highlighting, never reveals or attaches to hidden words, preserves Arabic shaping/diacritics/RTL/Waqf marks, renders consistently in the Surah reader, and adds an enable/disable toggle and default color picker in Settings (**Display** tab).
- **Streak & Difficulty Statistics**: Added current/best streak calculation (`MemorizationStatsCalculator`) and difficulty rating breakdown (**Again / Hard / Good+**) to the Progress screen.
- **Backup Schema v3**: Exports and restores `dailyHistory` and personal word highlights while remaining backward compatible with v1 and v2 backups (preserving legacy repetition totals).

### Fixed
- **Repeat Button Behavior**: Pressing **Repeat** in Hifz/Muraja'a now increments the memorization repetition counter once, saves progress, pauses audio, and closes the unlock screen without advancing or marking verses completed/reviewed.
- **Repetition Counter Reset on Done**: Completing an ayah/passage saves its progress before advancing and initializes the next unseen ayah at `0` repetitions; in rolling multi-verse mode (`verseJumpStep < versesCount`), only the verses exiting the window are completed so the next passage's counter is not prematurely incremented.
- **Statistics Integrity & Audit**:
  - `Repeat` now records `1` memorization repetition per explicit press (even on multi-verse blocks) and `0` completed/reviewed ayahs.
  - Historical `totalRepetitions` now queries `daily_history` instead of mutable `ayah_progress.repetitionCount`, so resetting an ayah's repetition counter never erases historical stats (with automatic one-time legacy backfill when `daily_history` is empty).
  - Updated `_uiState.settings.currentAyahId` immediately inside `onDoneClicked` and deduplicated near-end-of-Quran ayah IDs (`6236`) to prevent duplicate counting.

## [1.6.3] - 2026-12-24

### Fixed
- **Unlock Screen Not Appearing**: Restored reliable unlock detection in `UnlockMonitorService` by registering the system broadcast receiver with `RECEIVER_EXPORTED` (preventing Android 14+/OEM silent blocking of `ACTION_USER_PRESENT`), re-enabling `ACTION_SCREEN_ON` for devices without a lockscreen PIN/swipe or instant biometric unlock (only when unlocked), calling `ServiceCompat.startForeground` with explicit `specialUse` type on Android 14+, removing the redundant `FLAG_ACTIVITY_REORDER_TO_FRONT` flag, and adding a 3-second duplicate-broadcast debounce in `QuranRepository`.

## [1.6.2] - 2026-12-24

### Changed
- **Compact Memorization Toolbar**: Moved the **1st Word** recall option inside the **Hide** dropdown menu and removed its standalone button to free horizontal space on the memorization screen; the Hide button updates to show **1st Word** when active.

## [1.6.1] - 2026-12-24

### Changed
- **Tabbed Settings Screen**: Organized Settings into four focused Material 3 tabs — **General** (test unlock, unlock behavior, quiet hours, daily plan, permissions), **Display** (theme, verses per block & jump step, font size, line spacing, linking words), **Audio** (reciter, speed, autoplay, repetition goal, pauses & block repeats), and **Data** (offline Quran download, cache limit, backup/restore, diagnostics, about, support) — with localized English/Arabic labels, persisted tab selection, and scroll-to-top on tab switch.

## [1.6.0] - 2026-12-24

### Added
- **Redesigned Memorization Screen (Flat Material 3)**: Minimal header (`Surah · range`, tappable `Repetitions: x/y` dialog, bookmark, overflow menu, single close button), compact one-row memorization toolbar (**Mode** dropdown, **Hide** dropdown with `Off / 20% / 40% / 60% / 80% / 100%` + New Random Exercise, **1st Word** toggle, **Linking Words** icon toggle), borderless scrollable Quran reading area with no automatic Bismillah, external **Previous / Next** navigation row, and compact single-row audio toolbar with an expandable **Audio Options** bottom sheet.
- **Meaningful Memorization Modes**: **Hifz** (word hiding, hints, SM-2 scheduling), **Tilawa** (full verses without hiding, Restart + Finish Reading actions that never alter progress), and **Muraja'a** (prioritizes scheduled due and bookmarked passages). Configurable default mode and **Arabic Line Spacing (`1.4x–2.6x`)** stored in DataStore and exposed in Settings.
- **Done Split Button**: Replaced the separate difficulty-rating row with a single **Done (Good)** split button (`Again / Hard / Good / Easy` dropdown updates label without submitting; duplicate submission guard).
- **Audio Improvements**: Added `0.75x` playback speed, previous/next verse audio buttons, and offline cached vs. streaming status indicator in the audio options sheet.

### Changed
- `UnlockAyahActivity` now enables edge-to-edge and respects the selected Light, Dark, or System theme with matching status/navigation bar icon colors.
- Expanded `wordHidePercent` range from `10..80%` to `10..100%` across UI, Repository, ViewModel, and Backup export/import while continuing to keep Quranic Waqf pause marks visible.
- Hidden-word positions, active mode, and selected recall quality persist across recompositions and configuration changes via `rememberSaveable` until explicitly shuffled or navigating to another passage.
- Added `Display Settings` navigation from the unlock overflow menu directly into the Settings tab.

### Fixed
- `ReviewQuality.AGAIN` now keeps the passage unmastered (`isCompleted = false`) and immediately due (`intervalDays = 0`) in the review queue instead of scheduling it as mastered.

## [1.5.0] - 2026-12-24

### Added
- **Separated Progress Schema & Lossless Room Migrations (v1 → v2 → v3)**: Moved mutable user progress (`ayah_progress`) and daily stats (`daily_history`) out of immutable Quran text (`ayahs`), enabled `exportSchema = true`, added database indexes, and replaced destructive fallback migrations with explicit tested migrations.
- **Spaced Repetition (SM-2) & Difficult-Verse Bookmarks**: Added `Again / Hard / Good / Easy` quality scheduling, a dedicated **Due** revision queue and **Saved** bookmarks tab in Progress, bookmark toggles on the unlock screen and Surah reader, and daily activity history.
- **Active Recall & Memorization Tools**: Added adjustable default and inline word-hiding percentages (`20% / 40% / 60% / 80%`), **1st Word** recall mode, **Verse Connection** (reveal next verse opening), and **Similar Verses** comparison over locally stored verses (never modifies or fabricates Quran text).
- **Audio Pauses, Block Repeats & Atomic Caching**: Added configurable recitation pauses between verses (`0–10s`), automatic verse-block repeats (`1–10x`), atomic `.tmp` write + `fd.sync()` + rename MP3 downloads, HTTP/MIME/size/MP3-header validation, in-flight deduplication, and configurable LRU cache limits (`20–500 MB`).
- **Daily Plans & Complete Offline Hafs Download**: Added daily new/revision targets with a compact **Daily Plan & Revision** card on Home and a cancellable **Download All 114 Hafs Surahs** (`quran-uthmani`) control in Settings. Warsh text is honestly omitted because `api.alquran.cloud` does not provide a verified Warsh text edition.
- **Quiet Hours, Snooze, Skip & Arabic Localization**: Added overnight-safe quiet hours, 15/30/60-minute snooze, skip-next-unlock controls, Arabic string resources (`res/values-ar/strings.xml`), and backup schema v2 with full v1 backward compatibility.

### Changed
- Refactored `MemorizeUnlockScreen` and `SettingsScreen` into reusable components (`MemorizeComponents.kt`, `SettingsSections.kt`) for cleaner layout, RTL safety, and zero overlap/crowding.
- Updated `HomeScreen` to show compact daily plan counts and active snooze/skip status with quick resume without duplicating Settings controls.

### Fixed
- Hardened `UnlockMonitorService` lifecycle, receiver registration (`RECEIVER_NOT_EXPORTED`), coroutine cleanup, concurrent trigger serialization (`Mutex`), clock-skew-safe cooldowns, and Android background-launch restrictions with notification snooze/skip actions.
- Fixed `BootReceiver` to use `goAsync()` and respect `unlockDisplayEnabled`.
- Prevented `QuranViewModel.onCleared()` from releasing the app-scoped singleton `QuranAudioPlayer` and prevented `UnlockAyahActivity` from pausing audio during configuration changes.
- Fixed `selectedSurahJob` leak and ensured Surah text updates never overwrite user progress.

## [1.4.0] - 2026-12-24

### Added
- Optional **Highlight Linking Words (أدوات الربط)** toggle in Settings (off by default) with a 7-color customizable palette (Red default `#EF5350`, contrast-adjusted on light surfaces) and a live RTL Uthmani preview.
- Context-aware matching for standalone and compound Quranic linking words as well as attached `وَ` / `فَ` particles (excluding common root words and bare Waqf `لا`), preserving original Uthmani script, diacritics, and Waqf marks untouched across the unlock memorization screen (normal, occluded, and revealed states) and Surah reader.
- JSON backup and restore support for linking-word highlighting preferences with full backward compatibility for existing v1 backups.
- Compact read-only **Active Configuration** summary card on the Home screen with an **Edit in Settings** button.

### Changed
- Consolidated all configuration controls into the **Settings** tab (including **Audio Playback Speed** and quick **Repetition Goal** chips) to eliminate duplicate settings between Home and Settings.
- Stacked title/description headers above the `Verses Shown Together` and `Progression Jump Step` steppers in Settings with generous value spacing so narrow screens never cramp.
- Updated `CompactStepper` and `OptionChip` styling to use proper `-` / `+` icons and single-line non-wrapping labels.

### Fixed
- Fixed `updateCurrentAyahRepetition` so multi-verse mode updates both `currentAyah` and the matching entry in `currentAyahs` instead of leaving the repetition badge stale.
- Fixed `setVersesCount` to clamp `verseJumpStep` optimistically in UI state to match Room persistence.
- Disabled the decrement button in `RepetitionStepperBadge` at `0` with dimmed icon tint.
- Disabled the Home Ayah `-` / `+` stepper buttons at Quran boundaries (Surah 1 Ayah 1 and Surah 114 Ayah 6).

## [1.3.1] - 2026-12-21

### Fixed
- Excluded standalone Quranic Waqf pause marks (`مـ`, `لا`, `ج`, `صلى`, `قلى`, `ۛ`) from random word occlusion and preserved trailing marks outside blank slots.
- Matched occluded blank slot widths to the underlying word using `rememberTextMeasurer()` to eliminate text-wrap shifts when hiding or revealing words.
- Lowered the minimum Arabic font size from `20sp` to `10sp` across Settings, Home, unlock screen controls, and backup validation.
- Pinned all GitHub Actions in `.github/workflows/release.yml` to verified commit SHAs.
