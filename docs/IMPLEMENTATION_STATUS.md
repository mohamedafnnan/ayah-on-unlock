# Ayah on Unlock — Implementation Status

**Last Updated:** 2026-12-22  
**Current Branch:** `feature/ayah-on-unlock-redesign`  
**Rollback Baseline (`main`):** `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`  
**Current Phase:** Phase 1 COMPLETE & Verified — Ready for Phase 2 Approval

---

## 1. Phase Status Tracker

| Phase | Name | Status | Notes |
|---|---|---|---|
| **Phase -1** | Environment & Capability Setup | **COMPLETE** | Portable Eclipse Temurin JDK `17.0.21.1+2`, Android SDK 34 (`platform-tools` 37.0.3, `platforms/android-34`, `build-tools/34.0.0`), Gradle `8.7` wrapper, Python `3.15.2`, Android CLI `1.1.17205650`, and 12 official Android skills verified. Emulator/AVD and `gh` CLI remain optional/uninstalled. |
| **Phase 0** | Read-Only Repository & Authenticity Audit | **COMPLETE** | All 5 parallel specialist Swarm audits finished; 16 `docs/*.md` deliverables committed (`70d8612`); zero tracked source/dataset files modified. |
| **Phase 1** | Design Foundation, Stability & Compliance | **COMPLETE & VERIFIED** | Unified `DesignTokens.kt` (4 palettes × Light/Dark/System = 7 WCAG-verified variants), 4-tab IA (`Home · Qur’an · Library · More`), Malayalam typography isolation, offline Sources & Licenses card (11/11 tokens), backup privacy rules (`allowBackup="false"` + XML exclusions), `VIBRATE` permission fix, `PrayerWidgetProvider` SP fix, DND `INTERRUPTION_FILTER_ALARMS` + Jumu'ah duration fix, notification channel pruning, `setAndAllowWhileIdle` alarm volume restore, custom view `applyTheme`/prealloc, Gradle 8.7 wrapper, 16/16 JVM tests, 0 lint errors (77 warnings), and CI integrity script (`--check-attributions`). |
| **Phase 2** | Core Architecture & Primary Screen Redesign | Not Started | Depends on Phase 1. |
| **Phase 3** | Live Wallpaper & App Widgets | Not Started | Depends on Phase 1–2. |
| **Phase 4** | Qur'an Reader Improvements | Not Started | Depends on Phase 2 + dataset P0 decisions. |
| **Phase 5** | Audio Recitation (Media3) | Not Started | Depends on reciter licensing + `INTERNET`/Media3 approval. |
| **Phase 6** | Memorization (Hifz + SRS) | Not Started | Depends on Room DB (Phase 2). |
| **Phase 7** | Daily Experience & Journey | Not Started | Depends on Phase 2. |
| **Phase 8** | Library, Backup/Restore, Dictionary, Duas & Topics | Not Started | Depends on Phase 2 + scholar review. |
| **Phase 9** | QA, Accessibility, Perf & Integrity CI | Not Started | Depends on JDK/SDK/emulator + Phases 1–8. |
| **Phase 10** | Production Release Prep | Not Started | Requires explicit user approval; never publish automatically. |

---

## 2. Phase 1 Stage C Build & Test Status (Honest Record)

| Check | Status | Evidence |
|---|---|---|
| **Git clone & rollback branch** | **PASS** | `main` untouched at `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`; work committed cleanly on `feature/ayah-on-unlock-redesign`. |
| **Assets immutability** | **PASS** | `git diff --name-only main -- app/src/main/assets/` returned 0 changes. |
| **Local Gradle debug build (`assembleDebug`)** | **PASS** | `BUILD SUCCESSFUL in 1m 10s`; APK `app/build/outputs/apk/debug/app-debug.apk` (`5,944,246` bytes). |
| **Local JVM unit tests (`testDebugUnitTest`)** | **PASS** | **16/16 passed** (`DesignTokensTest` 4/4, `PrayerDndLogicTest` 5/5, `PrayerTimesCalculatorTest` 5/5, `QiblaDirectionTest` 2/2; `0` failures/errors/skipped). |
| **Android Lint (`lintDebug`)** | **PASS** | **`0 errors, 77 warnings`** (all 11 initial lint errors resolved; `VerseService.kt` suppressed with `TODO(Phase 2)` pending user removal approval). |
| **Religious data & attribution integrity** | **PASS** | `python scripts/verify_religious_data.py --check-attributions` → `ALL CHECKS PASSED` (9/9 SHA-256, 6236/6236 ayahs, 11/11 attribution tokens). Wired in `.github/workflows/build.yml`. |
| **On-device / emulator / TalkBack testing** | **NOT RUN (Phase 2+)** | No physical device or AVD executed in Phase 1; runtime visual, TalkBack, widget, and DND checks remain manual/emulator tasks. |

---

## 3. Release Blockers Status

### Resolved in Phase 1
- ~~**Toolchain Blocker:**~~ Resolved — JDK 17, Android SDK 34, and committed Gradle `8.7` wrapper (`b6cbbc0`) verified locally.
- ~~**Licensing P0-3 (Offline In-App Notices):**~~ Resolved — Offline **Sources & Licenses** card added in `MainActivity.kt` (`buildAboutPage`) with all 11 required attribution tokens checked by CI (`--check-attributions`).
- ~~**Security P0 (`allowBackup`):**~~ Resolved — `android:allowBackup="false"`, `backup_rules.xml`, and `data_extraction_rules.xml` exclude `wallpaper_settings.xml` from full backup, cloud backup, and device transfer.
- ~~**Functional/UI P0 (partial):**~~ Resolved — 4-tab IA (`Home · Qur’an · Library · More`), `PrayerWidgetProvider` `COMPLEX_UNIT_SP` fix, Light/Dark/System + 4 theme palettes (`DesignTokens.kt`), dark search highlight / dark widget preview / custom view theming, `VIBRATE` permission added for prayer reminder vibration preview, DND switched from `INTERRUPTION_FILTER_NONE` to `INTERRUPTION_FILTER_ALARMS`, Jumu'ah duration fix, notification channel pruning, `setAndAllowWhileIdle` volume restore, and 16/16 JVM unit tests.

### Active Release Blockers (Must Clear Before Production)
1. **Authenticity P0-1:** 10 corrupted `words[]` tokens across 5 ayahs in `verses.json` (`95:1`, `97:1`, `2:181`, `8:6`, `13:37`).
2. **Authenticity P0-2:** Upstream tajwid shadda `بِّسْمِ` (`U+0651`) in `95:1` & `97:1` plus 110 Bismillah storage/display asymmetry.
3. **Licensing P0-4:** No verified Saheeh International copyright/redistribution grant documented in repository.
4. **Scholarly P0-5:** No qualified human scholarly sign-off yet on Qur'an text, 16 Hadith entries, Malayalam `15:68`/`26:15`, or 45 flagged Tafsir items.
5. **Dead Code Removal Approval (`PERF-08`):** `VerseService.kt` (orphaned unregistered service) and `BootReceiver.kt` remain intact with lint suppression pending explicit user approval for deletion in Phase 2.
6. **Remaining Functional/Perf/i18n P0–P1:** Synchronous 3× main-thread ~14 MB JSON parsing (Room migration in Phase 2), 4–5 unwired wallpaper toggles in `VerseWallpaperService.kt`, `UiMalayalam.kt` migration to `res/values-ml/strings.xml`, RTL `start/end` sweep, bundled Arabic font, and on-device/TalkBack QA pass.

---

## 4. Phase 0 Deliverables Inventory (16 / 16 Complete)

- [ENVIRONMENT_SETUP.md](ENVIRONMENT_SETUP.md)
- [SWARM_ORCHESTRATION.md](SWARM_ORCHESTRATION.md)
- [REDESIGN_MASTER_PLAN.md](REDESIGN_MASTER_PLAN.md)
- [TECHNICAL_AUDIT.md](TECHNICAL_AUDIT.md)
- [FEATURE_ROADMAP.md](FEATURE_ROADMAP.md)
- [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md)
- [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) *(this file)*
- [QA_MASTER_CHECKLIST.md](QA_MASTER_CHECKLIST.md)
- [ISLAMIC_AUTHENTICITY_POLICY.md](ISLAMIC_AUTHENTICITY_POLICY.md)
- [QURAN_VERIFICATION_REPORT.md](QURAN_VERIFICATION_REPORT.md)
- [HADITH_VERIFICATION_REPORT.md](HADITH_VERIFICATION_REPORT.md)
- [TAFSIR_VERIFICATION_REPORT.md](TAFSIR_VERIFICATION_REPORT.md)
- [DUA_VERIFICATION_REPORT.md](DUA_VERIFICATION_REPORT.md)
- [ISLAMIC_CONTENT_SOURCE_REGISTER.md](ISLAMIC_CONTENT_SOURCE_REGISTER.md)
- [CONTENT_VERIFICATION_STATUS.md](CONTENT_VERIFICATION_STATUS.md)
- [RELIGIOUS_DATA_INTEGRITY_TESTS.md](RELIGIOUS_DATA_INTEGRITY_TESTS.md)
