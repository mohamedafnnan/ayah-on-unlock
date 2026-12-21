# Ayah on Unlock — Redesign Master Plan

**Project:** Ayah on Unlock (`mohamedafnnan/ayah-on-unlock`)  
**Branch:** `feature/ayah-on-unlock-redesign`  
**Rollback Baseline (`main`):** `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`  
**Date:** 2026-12-22  
**Status:** Phase 0 Read-Only Audit Complete — Awaiting User Approval for Phase 1

---

## 1. Product Vision & Three Pillars

Ayah on Unlock is being transformed into an offline-first, trustworthy, contemporary editorial Qur'an companion organized around three pillars:

1. **REMEMBER** — Qur'anic verses on every unlock (live wallpaper + preview), Daily Ayah, gentle reminders, widgets, and optional reflections with clear source labels.
2. **READ** — Complete offline Qur'an (114 Surahs, 6,236 ayahs), comfortable/Mushaf/focus modes, English & Malayalam translations (with footnotes surfaced), word-by-word meanings, Tafsir Mukhtasar (EN), search, bookmarks, pins, and notes.
3. **LEARN** — Arabic vocabulary & root-aware learning, Audio Recitation (Media3, Surah-first until verified timestamps exist), Memorization/Hifz spaced repetition, reading goals, and Journey tracking.

**Non-negotiable rule:** *Authenticity before aesthetics. Evidence before attribution. Scholarly care before automated confidence.*

---

## 2. Summary of Phase 0 Audit Findings

| Domain | Headline Findings | Primary Evidence Doc |
|---|---|---|
| **Environment & Build** | `git`, `python 3.15.2`, `node v24.18.0`, `npm 12.0.2`, Android CLI `1.1.17205650`, and 12 official Android skills installed. **Blocked locally:** no JDK 17/`javac`, no `gradle`/`gradlew`, no Android SDK packages, no `adb`, no `gh`. | [ENVIRONMENT_SETUP.md](ENVIRONMENT_SETUP.md) |
| **Architecture & Technical** | Pure Android Framework + Kotlin (AGP `8.5.2`, Kotlin `1.9.24`, `compile/targetSdk 34`, `minSdk 26`), single dep (`com.batoulapps.adhan:adhan:1.2.1`), no AndroidX/Compose/Room/DI/tests/`gradlew`/R8. 19 Kotlin files (7,503 LOC); `MainActivity.kt` alone is **4,815 LOC** hosting 15 screens in one `ScrollView` with no back stack. 3× duplicate ~14 MB JSON parsers on main thread. `com.example.verses` placeholder `applicationId`. | [TECHNICAL_AUDIT.md](TECHNICAL_AUDIT.md) |
| **UI/UX & Design System** | 6-tab bottom nav mislabeled `"Personalize"` clips at 360dp / wraps at 1.3× font scale; Light/Dark toggle missing (stuck dark); `applyGeneralFont()` clobbers Arabic/Malayalam/monospace typefaces; `noto_sans_malayalam.ttf` never loaded in `MainActivity.kt`; splash white icons on `#F4F6F1` (`1.09:1`); `QiblaCompassView`/`PrayerDayDialView` hardcode light colors (`1.07:1` dark); dark widget preview `2.90:1`; `ic_home_topics.xml` smiley-heart; reversed Reader `"Back ›"` chevron. | [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) |
| **Features, Wallpaper & Widgets** | **5 dead wallpaper toggles** (`show_wallpaper_clock`, `time_numerals`, `wallpaper_text_scale`, `wallpaper_high_contrast`, `wallpaper_reduced_motion`); `PrayerWidgetProvider.kt:39,56` passes `COMPLEX_UNIT_PX` (`0`) instead of `SP`; `VerseWidgetProvider` ignores `verse_widget_style`; Tafsir & word-by-word bundled but absent from Reader; `TAB_QIBLA` unreachable; `PrayerDndScheduler` ignores `jummah_dnd_after_minutes` & stalls when DND active; **0%** Audio, **0%** Memorization. | [FEATURE_ROADMAP.md](FEATURE_ROADMAP.md) |
| **Islamic Authenticity & Licensing** | **5 P0 release blockers:** (1) 10 corrupted `words[]` tokens across 5 ayahs (`95:1`, `97:1`, `2:181`, `8:6`, `13:37`); (2) `95:1`/`97:1` upstream tajwid shadda `بِّسْمِ` + 110 Bismillah storage/display asymmetry; (3) 6+ required offline license notices missing in-app; (4) Saheeh Int'l redistribution grant unverified; (5) qualified human scholarly sign-off absent. Plus 1,305 ignored ML footnotes, 2 stray ML `ز` typos (`15:68`, `26:15`), 1,904 orphaned EN `[N]` markers, 45 flagged Tafsir items, 3/3 Qur'an-excerpt codepoint diffs in `dua_catalog.json`. | [CONTENT_VERIFICATION_STATUS.md](CONTENT_VERIFICATION_STATUS.md) |
| **QA, Security & Accessibility** | 0 automated tests (`app/src/test`, `app/src/androidTest` absent). `android:allowBackup` omitted (defaults `true` — GPS coords eligible for cloud backup). `PrayerDndReceiver` uses `INTERRUPTION_FILTER_NONE` (blocks alarms). Unbounded `NotificationChannel` proliferation. `UiMalayalam.kt` covers 113/222 (`50.9%`) sampled static literals (495 unique keys, 12 duplicates). 28 hardcoded `left/right` margins. Multiple WCAG AA contrast & sub-48dp touch-target failures. | [QA_MASTER_CHECKLIST.md](QA_MASTER_CHECKLIST.md) |

---

## 3. Unified Implementation Roadmap (Phases 1–10)

| Phase | Scope | Key Dependencies & Gates |
|---|---|---|
| **Phase 1 — Foundation, Stability, Design Tokens & Compliance** | Commit Gradle wrapper (`gradlew`), establish test harness + Python integrity CI gate, install JDK 17/SDK (or verify via CI), fix manifest backup privacy (`allowBackup`/rules), introduce Phase 1 Design System tokens & 4 themes (Contemporary, Editorial, Midnight, Calm) + Light/Dark toggle, fix `applyGeneralFont()` & load `noto_sans_malayalam.ttf` in app UI, replace 6-tab nav with 4-tab IA (`Home`, `Qur'an`, `Library`, `More`), fix P0 `PrayerWidgetProvider` px→sp bug, add complete offline `About → Sources & Licenses` page, fix `PrayerDndScheduler` Jumu'ah bug. | User approval required to begin. Do NOT modify Qur'an/Hadith datasets without explicit approval (P0-1/P0-2/P0-4/P0-5 tracked separately with scholar review). |
| **Phase 2 — Core Architecture & Primary Screen Redesign** | Async shared singleton repository for JSON assets (eliminate 3× main-thread ~14 MB parsing), Room/SQLite persistence layer (with safe migration from `SharedPreferences("wallpaper_settings")`), navigation back stack, redesign Home, Qur'an directory, Library, More, Settings, Appearance, unified search, dark-mode `PrayerDayDialView` & `QiblaCompassView`, splash contrast fix, `48dp` targets & RTL `start/end` sweep. | Phase 1 design tokens & `gradlew`/test harness. User decision on **View-based + AndroidX vs Jetpack Compose migration** & **Room introduction**. |
| **Phase 3 — Live Wallpaper & App Widgets** | Wire all 5 dead wallpaper toggles (`show_wallpaper_clock`, `time_numerals`, `wallpaper_text_scale`, `wallpaper_high_contrast`, `wallpaper_reduced_motion`), fix overflow drop of Tafsir/context, reset `tafsirPageIndex`, add `isPreview()` guard, preallocate `Paint` objects, wire `verse_widget_style`, refine compact/expanded Qur'an & Prayer widgets, verify OEM battery/launcher limits. | Phase 1–2 design tokens & async data repository. |
| **Phase 4 — Qur'an Reader Upgrades** | Surface bundled Tafsir Mukhtasar (`ayah_tafsir_mukhtasar_en.json` with proper label & CC BY 4.0 credit), word-by-word meanings, Malayalam footnotes (1,305 entries), resolve EN `[N]` marker display, Comfortable / Mushaf (verified 604-page metadata) / Focus reading modes, reader controls, verse action sheet, reliable position persistence, source-transparency expandable panel. | Approved resolution of `verses.json` P0-1/P0-2 & Saheeh Int'l P0-4 licensing. |
| **Phase 5 — Audio Recitation** | Media3 `MediaSessionService` architecture, Surah-level playback first (NO fabricated ayah timestamps), reciter selector, background playback, notification/headphone controls, audio focus, selective offline downloads with cancellation & storage manager. | Verified reciter audio licensing, explicit approval to add `INTERNET` + Media3 + `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. |
| **Phase 6 — Memorization (Hifz)** | Surah/ayah-range selector, target setting, Listen/Repeat/Hide/Recall/Reveal workflow, New/Learning/Reviewing/Memorized states, local SM-2 spaced repetition Room schema, revision queue, reset/edit controls. | Room DB (Phase 2) + optional Audio (Phase 5). |
| **Phase 7 — Daily Experience & Journey** | Verified Daily Ayah consistency, sourced Daily Reflection (clearly labeled), reading goals, weekly/monthly summaries, streaks, optional reminders, opt-out toggle for gamification/XP. | Phase 2 Room DB & Prayer/Notification cleanup. |
| **Phase 8 — Library, Backup/Restore, Dictionary, Duas & Topics** | Collections, tags, notes separated from bookmarks, undo for destructive actions, versioned/validated/safe restore (fix `pendingBackupJson` loss, refresh widgets/DND/tones on restore, investigate encryption), Arabic vocabulary flashcards/history, Duas source/grading/transliteration cleanup, Topics deduplication & optional `Divine Punishment`-only filter toggle, expanded Malayalam UI coverage (`res/values-ml/`). | Phase 2 Room DB + scholar review of `dua_catalog.json` / `ayah_topics.json`. |
| **Phase 9 — Comprehensive QA & Authenticity Verification** | Unit, instrumentation, UI, DB migration, screenshot (Roborazzi/Paparazzi), Maestro E2E, TalkBack, font scaling (`1.3×–2.0×`), RTL, Arabic/Malayalam rendering, battery/Perfetto profiling, offline verification, complete `UI_UX_TEST_PLAN.md` traceability, automated CI religious integrity suite (`verify_checksums.py`, `verify_quran_integrity.py`, etc.). | JDK 17 + SDK + emulator/device. |
| **Phase 10 — Production Release Preparation** | Replace `com.example.verses` applicationId (with user approval on package name), R8/ProGuard rules, signed AAB/APK pipeline (user-owned signing keys), Privacy Policy & Play Data Safety verification, store assets & release notes, final human scholarly sign-off on all P0 authenticity gates. | Explicit user approval before signing changes, merging to `main`, or publishing. |

---

## 4. High-Priority Implementation Order (Phase 1 Immediate Priorities)

1. **Toolchain & Safety Net:** Add Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`), configure CI to run unit tests + lint + Python religious-data integrity checks, install local JDK 17 + Android SDK packages (or confirm CI-only builds until installed).
2. **P0 Security & Privacy:** Set explicit `android:allowBackup` + `backup_rules.xml` + `data_extraction_rules.xml` (exclude precise GPS coordinates); fix `PrayerDndReceiver` interruption filter (`INTERRUPTION_FILTER_PRIORITY` / alarms allowed) and `PrayerDndScheduler` Jumu'ah timing; fix `PrayerSchedule` alarm-volume restore exactness.
3. **P0 Legal & Source Transparency:** Add complete offline `More → About → Sources & Licenses` page covering all 8 bundled sources/libraries/fonts; rename mislabeled `"Surah-wide context"` toggle (`MainActivity.kt:1094`) to `"Ayah tafsir (English Mukhtasar)"`.
4. **P0 UI/Navigation & Typography Fixes:**
   - Replace 6-tab bottom nav with 4-tab IA (`Home`, `Qur'an`, `Library`, `More`) + clear More grouping.
   - Fix `PrayerWidgetProvider.kt:39,56` (`COMPLEX_UNIT_PX` → `TypedValue.COMPLEX_UNIT_SP`).
   - Fix `applyGeneralFont()` so Arabic, Malayalam, and monospace/weight styles are preserved.
   - Load `noto_sans_malayalam.ttf` in `MainActivity.kt` for Malayalam UI/translations.
   - Fix splash icon contrast (`styles.xml` & `values-v31/styles.xml`).
5. **P1 Design System Token Layer:** Add centralized color/typography/spacing/theme token definitions for all 4 themes (**Contemporary**, **Editorial**, **Midnight**, **Calm**) + Light/Dark toggle (`PREF_DARK_THEME`), ensuring all 11 semantic pairs meet WCAG `≥ 4.5:1` (verified in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md)).
6. **P1 Dead Cleanup:** Remove or document orphaned `VerseService.kt` / `BootReceiver.kt` (approval before deletion) and clean dead code (`accentColorPicker`, `showCustomAccentDialog`, `moreRoute`).

---

## 5. Affected Files (Phase 1 Scope)

| Area | Files |
|---|---|
| **Build / CI** | `gradlew`, `gradlew.bat`, `gradle/wrapper/*` (new), `.github/workflows/build.yml`, `app/build.gradle.kts`, `scripts/verify_*.py` (new) |
| **Manifest / Backup** | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/backup_rules.xml` (new), `app/src/main/res/xml/data_extraction_rules.xml` (new) |
| **Design System / Theme** | `app/src/main/res/values/colors.xml`, `app/src/main/res/values/styles.xml`, `app/src/main/res/values-v31/styles.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/java/.../AppearanceColors.kt`, new token/theme helper Kotlin file |
| **Navigation / UI / Typography** | `app/src/main/java/.../MainActivity.kt` (bottom nav, More page, About licenses, Light/Dark toggle, `applyGeneralFont`, Malayalam typeface, tafsir label, search/empty/back fixes), `app/src/main/java/.../PrayerDayDialView.kt`, `app/src/main/java/.../QiblaCompassView.kt`, `app/src/main/res/drawable/ic_home_topics.xml` |
| **Widgets / Prayer / DND** | `app/src/main/java/.../PrayerWidgetProvider.kt`, `app/src/main/java/.../PrayerDndScheduler.kt`, `app/src/main/java/.../PrayerSchedule.kt`, `app/src/main/java/.../PrayerDndReceiver.kt` (if separate) |
| **Tests** | `app/src/test/java/.../*Test.kt` (new baseline unit tests for Prayer calculation, Qibla bearing, DND Jumu'ah schedule, JSON catalog counts) |

*Note: Religious datasets (`app/src/main/assets/*.json`) are **excluded** from unapproved Phase 1 edits pending scholarly verification & user approval.*

---

## 6. Explicit User Decisions Needed Before Starting Phase 1

1. **UI Framework Strategy:** Keep pure Android Views + gradually introduce AndroidX (`AppCompat`, `Material 3`, `ViewModel`, `Room`) **vs.** adopt Jetpack Compose incrementally for new/redesigned screens? *(Recommendation: add AndroidX + Room first while keeping stable Views; adopt Compose incrementally for newly redesigned screens only after baseline builds pass.)*
2. **Bottom Navigation:** Confirm the 4-tab IA (`Home`, `Qur'an`, `Library`, `More`) replacing the current 6-tab bar (retiring standalone `Prayer` & `Duas` tabs into `More` + Home Quick Access).
3. **Custom Wallpaper Hex Dialog:** Confirm whether to keep or remove the undocumented custom hex accent dialog mentioned in `README.md` drift.
4. **Build Environment:** Install JDK 17 + Android SDK packages locally via `android sdk install` (with user OK for disk download) **or** rely on GitHub Actions CI until local Android Studio/SDK is installed?
5. **Religious Dataset Fixes & Licensing:** Approve remediation plan for:
   - P0-1/P0-2: Fixing the 10 corrupted `words[]` tokens & `95:1`/`97:1` shadda + Bismillah policy after human/upstream verification.
   - P0-4: Confirming Saheeh International redistribution permission or selecting an open-licensed alternative.
6. **Package Name (`applicationId`):** Plan whether/when to migrate from placeholder `com.example.verses` (breaking change for existing installs if changed after release).

---

## 7. Rollback Strategy

- **Git Baseline:** `main` branch remains untouched at `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`.
- **Active Development Branch:** All Phase 0 docs and future approved changes stay on `feature/ayah-on-unlock-redesign`.
- **Rollback Steps:**
  1. Discard uncommitted edits: `git checkout -- .` (or `git restore .`) and remove untracked files with care.
  2. Reset branch to baseline: `git switch main` (or `git reset --hard f30ece3ce67c8695c2960f69dc9fe2782042a3ce` on a scratch branch).
  3. Never force-push or merge to `main` without explicit user approval.
  4. Dataset changes (when approved in later phases) will be committed separately with updated SHA-256 baseline manifests and rollback instructions.
