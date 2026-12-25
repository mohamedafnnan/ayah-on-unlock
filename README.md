# Ayah on Unlock

[![Build APK](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build.yml/badge.svg)](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build.yml)
[![Build iOS IPA](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build-ios.yml/badge.svg)](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build-ios.yml)
[![Deploy GitHub Pages](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/deploy-pages.yml/badge.svg)](https://mohamedafnnan.github.io/ayah-on-unlock/)

**[Visit the Website & Direct Downloads → mohamedafnnan.github.io/ayah-on-unlock](https://mohamedafnnan.github.io/ayah-on-unlock/)**  
Direct 1-click links: **[Android `.apk`](https://github.com/mohamedafnnan/ayah-on-unlock/releases/download/latest/AyahOnUnlock-android.apk)** · **[iPhone `.ipa`](https://github.com/mohamedafnnan/ayah-on-unlock/releases/download/latest/AyahOnUnlock-ios-unsigned.ipa)** · **[Latest Release](https://github.com/mohamedafnnan/ayah-on-unlock/releases/tag/latest)**

An offline-first Android & iOS Qur’an companion built around three pillars — **REMEMBER**, **READ**, and **LEARN** — featuring a live unlock wallpaper (Android), Lock Screen & Home Screen `WidgetKit` widgets (iOS), a full offline Qur’an reader with English and Malayalam translations, ayah-level Tafsir, word-by-word meanings, Surah-level audio recitation, local Hifz memorization with spaced repetition, and on-device prayer times & Qibla.

Built by [Mohamed Afnnan](https://github.com/mohamedafnnan).

---

## Brand & Design System

The logo is a geometric open book beneath a crescent and star, text-free so it stays crisp as an adaptive launcher icon, widget accent, and monochrome system icon.

The unified `DesignTokens` system preserves the quiet editorial reading palette — **Forest** (`#123D35`), **Leaf** (`#2A6B5A`), **Sand** (`#F6CD72`), **Mist** (`#F4F6F1`), **Ink** (`#17231F`), and **Clay** (`#8A5A2B`) — across **4 themes** (**Contemporary**, **Editorial**, **Midnight**, **Calm**) and **System / Light / Dark** modes (7 theme variants, all programmatically verified WCAG 2.1 AA `≥ 4.5:1` for primary, secondary, muted, and accent contrast).

---

## Download & Install (Android APK & iOS IPA)

### Android (`.apk`)
**[Download the APK from the latest successful build](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build.yml)**

1. Open the [Build APK workflow](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build.yml) and choose its latest successful run.
2. Scroll to **Artifacts**, download **ayah-on-unlock-apk**, and extract `app-debug.apk`.
3. Open `app-debug.apk` on your Android device (Android 8.0 / API 26+) and allow **Install unknown apps** if prompted.

### iPhone / iPad (`.ipa`, native SwiftUI + WidgetKit)
**[Download the unsigned IPA from the latest successful build](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build-ios.yml)**

1. Open the [Build iOS IPA workflow](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build-ios.yml) and choose its latest successful run.
2. Scroll to **Artifacts**, download **ayah-on-unlock-ios-ipa**, and extract `AyahOnUnlock-unsigned.ipa` *(you can also download **ios-simulator-screenshots** from the same run to view automated iPhone Simulator captures)*.
3. Sideload onto your iPhone/iPad (iOS 17+) using **[SideStore](https://sidestore.io/)** or **[AltStore](https://altstore.io/)** with a free Apple ID (they automatically sign the `.ipa` on-device).
4. *About “Ayah on Unlock” on iOS:* Apple does not allow third-party Android-style live wallpapers, so the iOS app includes **Lock Screen & Home Screen `WidgetKit` widgets** (daily ayah right below your clock) plus a **Wallpaper Studio** that exports crisp `1290×2796` ayah wallpaper images directly to Photos.

The iOS app lives in `ios/` (generated via [XcodeGen](https://github.com/yonaskolb/XcodeGen) using [Adhan Swift](https://github.com/batoulapps/adhan-swift)) and syncs the exact same offline datasets & `Noto Sans Malayalam` font from `app/src/main/` at build time — zero duplication. Every push touching `ios/` runs **`AyahOnUnlockTests`** (6,236-ayah dataset decode, Daily Ayah determinism, SM-2 math, Adhan prayer/Qibla calculation) and **`AyahOnUnlockUITests`** (live iPhone Simulator walkthrough across Home, Qur’an Reader, Tafsir, Library, More, Memorize, and Wallpaper Studio) on `macos-15` before packaging the unsigned `.ipa`.

> **Offline & Privacy Guarantee:** Qur’an text, English & Malayalam translations, Tafsir, word-by-word glosses, Duas, Topics, Memorization progress, Prayer calculations, Qibla, and Hijri calendar all work **100% offline**. Saved coordinates stay on-device (`android:allowBackup="false"` with explicit backup/data-extraction exclusion rules). `INTERNET` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` are used **only** when you explicitly stream or selectively download Surah audio. No user accounts, analytics, or ads.

---

## Core Features (REMEMBER · READ · LEARN)

### 1. REMEMBER — Daily Presence, Live Wallpaper & Widgets
- **Home Companion:** Stacked Hijri & Gregorian date line below the greeting masthead, clean global search, a tappable **Daily Ayah** hero (`26sp` Arabic with `1.7×` leading, unboxed `Save` / `Listen` / `Share` actions, single primary `Read`), **Continue Reading** with Surah/Juz/Page progress, unboxed **Daily Reflection** (`Ayah Tafsir — Al-Mukhtasar`, Tafsir Center CC BY 4.0) directly on canvas under a hairline divider, compact clickable **Reading Goal** row, calm **Prayer Times** empty state, and sleek `52dp` 2×4 Quick Access rows.
- **Live Wallpaper (`VerseWallpaperService`):**
  - Loads bundled datasets asynchronously via the shared `QuranDataRepository` singleton (zero main-thread JSON stall).
  - Curated high-contrast presets: **Black, White, Forest, Navy, Plum, Sand, Slate**, presented in an unboxed preview hero above a single grouped vector-icon control card (zero nested cards).
  - Supports **English** or **Malayalam** (`Noto Sans Malayalam`), optional **Ayah Tafsir (English Mukhtasar)**, word-by-word cards, minimal mode, optional wallpaper clock with numeral styles (`TimeNumerals`), text scale (`0.85×–1.3×`), high-contrast mode, reduced motion, topic/Surah/favorites-only filters, and an optional filter to exclude `Divine Punishment`-only ayahs from gentle rotations.
  - Safe-area overflow drops optional blocks in priority order (`Tafsir → Words → Reference`) so primary Arabic and translation stay readable. Preview mode never overwrites persistent wallpaper state.
  - *Note:* Android’s system wallpaper preview — not the app — decides whether a live wallpaper applies to lock screen only, home screen, or both.
- **Home-Screen Widgets:**
  - **Qur’an Ayah Widget (`VerseWidgetProvider`):** Resizable compact/wide layouts, English & dedicated Malayalam XML layouts, dark/light styling (`verse_widget_style`), and a **New ayah** refresh action.
  - **Next Prayer Widget (`PrayerWidgetProvider`):** Compact or expanded `sp`-scaled typography, dark/light styling, and approximate countdown or daily schedule.

### 2. READ — Offline Qur’an Reader, Library & Sources
- **Complete Offline Qur’an (114 Surahs · 6,236 Ayahs):**
  - Bundled Arabic text, Saheeh International English translation, QuranEnc Malayalam translation (`Abdul Hamid Haidar & Kunhi Muhammad`, v1.0.3 — including its **1,305 bundled footnotes**), **Al-Mukhtasar English Tafsir** (`Tafsir Center`, CC BY 4.0), **77,429 word-by-word tokens**, and **quran-meta v7.0.0** structure metadata (604 Mushaf pages, 30 Juz, 60 Hizb, 556 Ruku).
  - **3 Reading Modes:** **Comfortable**, **Mushaf page** (3-column hairline margin header `Juz | Page / 604 | Hizb` + page navigation), and **Focus mode** (single ayah with `‹ Previous` / `Next ›`).
  - **Per-Ayah Study Drawers:** Collapsed by default behind quiet unboxed text links (`Tafsir`, `Words`, `Footnotes` when Malayalam is active, and `Source & Verification Info`), gaining a subtle tonal highlight only when expanded, with unboxed `Juz · p.` margin metadata.
  - **Verse Actions & Share Card:** Borderless horizontal action strip below a hairline divider for Bookmark, Pin, Mark Read, Personal Note (stored independently in SQLite so deleting a bookmark never deletes your note), Collections/Tags, Copy, Share (rendered off-main-thread as PNG with Malayalam font support), and Listen Surah.
- **Library & Backup v2 (`UserDataStore` + `BackupManager`):**
  - Local SQLite persistence (`ayah_companion.db`) with idempotent migration from legacy `SharedPreferences`.
  - Schema-v2 JSON backups with **SHA-256 integrity verification**, process-death-safe file staging, an import **Preview** dialog, and explicit **Merge vs. Replace** selection (coordinates excluded; unencrypted local JSON).
- **Offline Sources & Licenses:** Complete offline credits for all bundled texts, datasets, fonts, and libraries right inside **More → About Ayah on Unlock** (no internet required).

### 3. LEARN — Memorization (Hifz), Audio, Vocabulary, Duas & Prayer
- **Memorization / Hifz (`MemorizationController` + `SpacedRepetitionEngine`):**
  - Select any Surah & ayah range, practice with a **3-mode recall flashcard** (**Hidden** with `Tap to reveal`, **First word** opening-word cue per ayah, or **Revealed** with generous `1.8×` RTL line spacing), and rate recall (**Again / Hard / Good / Easy**) with live computed **SM-2** next-interval previews.
  - Local-only revision queue and a flat 4-column hairline stat strip (`New | Learning | Reviewing | Memorized`) with neutral study framing (*recall ratings are personal study notes, not religious evaluation*).
- **Surah-Level Audio Recitation (`AudioPlaybackService` + `AudioDownloadManager`):**
  - Built on **AndroidX Media3 (`ExoPlayer` + `MediaSessionService`)** with audio focus, becoming-noisy handling, background notification controls, repeat Surah, and a tonal segmented playback speed track (`0.75×`, `1.0×`, `1.25×`, `1.5×`).
  - **Surah-level playback (`1–114`)** with selective, user-initiated per-Surah offline downloads, progress/cancel, and storage management. *No ayah timestamps are fabricated.*
- **Dictionary & Vocabulary:** Search word-level Arabic, transliteration, and English glosses plus a Daily Vocabulary card, recall flashcard, and saved-words list (strictly from bundled word data; roots/lemmas are not auto-generated).
- **Duas, Topics & Journey:**
  - **Duas:** 18 sourced entries with clear borderless **Qur’anic Supplication** vs. **Prophetic Supplication (Hadith)** badges, tonal category chips with counts, and expandable citations/context notes.
  - **Topics:** Debounced thematic browsing (disclosed as QSAC suggestions, not tafsir).
  - **Journey:** Reading goals, weekly summaries, streaks, memorization counts, and a **Hide XP & gamification** opt-out toggle.
- **Prayer Times, Qibla & Hijri Calendar:**
  - On-device calculation via **Adhan Java 1.2.1** (10 calculation methods, high-latitude rules, `Shafi'i / Maliki / Hanbali` vs. `Hanafi` Asr, manual offsets, location profiles).
  - Best-effort reminders with stale notification-channel pruning, exact `setAndAllowWhileIdle` alarm-volume restore, and alarm-safe prayer/Jumu’ah DND (`INTERRUPTION_FILTER_ALARMS`, honoring `jummah_dnd_after_minutes`).
  - Sensor-assisted **Qibla compass** (themed for light/dark) and offline **Hijri calendar** (`islamic-umalqura` with Maghrib day-boundary & local moon-sighting disclosures).

---

## Information Architecture

Four equal bottom-navigation destinations keep primary flows visible without clipping at `360dp` or large font scales:

1. **Home** — Daily Ayah, Continue Reading, Daily Reflection, Reading Goal, Prayer summary, Quick Access.
2. **Qur’an** — Search, Browse filters, Reading Modes (Comfortable / Mushaf / Focus), 114-Surah Reader.
3. **Library** — Bookmarks, Pins, Personal Notes, Collections, Tags, Sorting & Undo.
4. **More** — Grouped into:
   - **Journey:** Reading progress
   - **Learn:** Memorize (Hifz), Audio
   - **Read & Reflect:** Topics, Dictionary, Duas, Hijri calendar
   - **Prayer:** Prayer times, Qibla compass
   - **Personalize:** Appearance (4 themes × System/Light/Dark), Language (Interface vs. Translation), Wallpaper, Widgets
   - **About & Data:** Backup & Restore v2, About & Offline Sources/Licenses

---

## Build, Test & Verify from Source

The repository includes a committed **Gradle 8.7 wrapper**, **40 JVM unit tests**, **R8 release shrinking**, a deterministic **Python religious-data integrity gate**, and a **GitHub Actions CI workflow** (`.github/workflows/build.yml`) enforcing `assembleDebug`, `testDebugUnitTest`, `lintDebug`, and dataset checks on both `push` and `pull_request` (JDK 17, Android Gradle Plugin 8.5.2, Kotlin 1.9.24, compile/targetSdk 34, minSdk 26).

```bash
# Build debug APK
./gradlew assembleDebug --no-daemon

# Run all 40 JVM unit tests
./gradlew testDebugUnitTest --no-daemon

# Run Android Lint (0 errors)
./gradlew lintDebug --no-daemon

# Build R8-minified unsigned release APK
./gradlew assembleRelease --no-daemon

# Verify bundled dataset SHA-256 checksums, 6,236-ayah structure, and offline license attributions
python3 scripts/verify_religious_data.py --check-attributions
```

On Windows PowerShell, use `.\gradlew.bat` and `python`.

- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk`
- **Unsigned Release APK (R8):** `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## Documentation, Audits & Release Gates

Comprehensive engineering, UX, and Islamic-authenticity documentation lives in `docs/`:

- [docs/REDESIGN_MASTER_PLAN.md](docs/REDESIGN_MASTER_PLAN.md) — Architecture & transformation roadmap
- [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) — Brand tokens, 7 WCAG-verified theme variants, Arabic/Malayalam typography
- [docs/FEATURE_ROADMAP.md](docs/FEATURE_ROADMAP.md) — Feature inventory & phased roadmap (Phases 1–10)
- [docs/TECHNICAL_AUDIT.md](docs/TECHNICAL_AUDIT.md) & [docs/ENVIRONMENT_SETUP.md](docs/ENVIRONMENT_SETUP.md) — Technical audit & toolchain guide
- [docs/CONTENT_VERIFICATION_STATUS.md](docs/CONTENT_VERIFICATION_STATUS.md) & [docs/ISLAMIC_AUTHENTICITY_POLICY.md](docs/ISLAMIC_AUTHENTICITY_POLICY.md) — Qur’an, Hadith, Tafsir, Dua, Fiqh & licensing verification dashboard (including open P0 human scholarly review & licensing gates)
- [docs/QA_MASTER_CHECKLIST.md](docs/QA_MASTER_CHECKLIST.md) & [UI_UX_TEST_PLAN.md](UI_UX_TEST_PLAN.md) — Automated test coverage, live emulator QA, and manual device checklist
- [docs/RELEASE_CHECKLIST.md](docs/RELEASE_CHECKLIST.md) — Play Store prep, permissions audit, signing guide, and release blockers
- [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) — Source URLs, editions, and license information
