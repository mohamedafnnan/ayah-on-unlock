# Ayah on Unlock — Implementation Status

**Last Updated:** 2026-12-22  
**Current Branch:** `feature/ayah-on-unlock-redesign`  
**Rollback Baseline (`main`):** `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`  
**Current Phase:** Phase 0 Complete — **Awaiting Approval for Phase 1**

---

## 1. Phase Status Tracker

| Phase | Name | Status | Notes |
|---|---|---|---|
| **Phase -1** | Environment & Capability Setup | **COMPLETE (with local build blocker)** | `git`, `python`, `node`, `npm`, Android CLI `1.1.17205650`, and 12 official Android skills verified. JDK 17, Gradle/`gradlew`, Android SDK packages, `adb`, and `gh` are not installed locally. |
| **Phase 0** | Read-Only Repository & Authenticity Audit | **COMPLETE** | All 5 parallel specialist Swarm audits finished; 16 `docs/*.md` deliverables created; zero tracked source/dataset files modified. |
| **Phase 1** | Design Foundation, Stability & Compliance | **PENDING APPROVAL** | Ready to begin once user approves plan & architectural decisions in [REDESIGN_MASTER_PLAN.md](REDESIGN_MASTER_PLAN.md). |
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

## 2. Baseline Build & Test Status (Honest Record)

| Check | Status | Evidence |
|---|---|---|
| **Git clone & rollback branch** | **PASS** | Cloned `main` @ `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`; checked out `feature/ayah-on-unlock-redesign`. |
| **Source cleanliness (Phase 0 read-only)** | **PASS** | `git status --short` shows only untracked `docs/*.md` files; zero modifications to app source, resources, Gradle files, datasets, or `docs/ui-audit/`. |
| **Local Gradle debug build (`assembleDebug`)** | **BLOCKED (unrun)** | No `gradlew.bat`, `gradle`, JDK 17/`javac`, or Android SDK packages installed locally. Exact errors recorded in [ENVIRONMENT_SETUP.md](ENVIRONMENT_SETUP.md). |
| **Local unit/instrumentation tests** | **BLOCKED (none exist + no toolchain)** | `app/src/test` and `app/src/androidTest` do not exist in repo; CI only runs `gradle assembleDebug --no-daemon`. |
| **Static religious dataset integrity scripts** | **EXECUTED (read-only Python)** | 4 scripts executed against all bundled assets (`verses.json`, `malayalam_translation.json`, `quran_structure.json`, `ayah_tafsir_mukhtasar_en.json`, `ayah_topics.json`, `dua_catalog.json`, `noto_sans_malayalam.ttf`). Results recorded in [RELIGIOUS_DATA_INTEGRITY_TESTS.md](RELIGIOUS_DATA_INTEGRITY_TESTS.md). |
| **Static WCAG contrast & i18n coverage scripts** | **EXECUTED (read-only Python)** | Exact WCAG 2.1 contrast ratios and `UiMalayalam.kt` key/duplicate/literal coverage computed. Results in [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) and [QA_MASTER_CHECKLIST.md](QA_MASTER_CHECKLIST.md). |
| **Visual screenshot inspection** | **EXECUTED** | All 17 existing screenshots under `docs/ui-audit/screens/` inspected via `read_file`. |

---

## 3. Active Release Blockers (Must Clear Before Production)

1. **Toolchain Blocker:** Local JDK 17 + Android SDK + committed Gradle wrapper required for local builds and automated tests.
2. **Authenticity P0-1:** 10 corrupted `words[]` tokens across 5 ayahs in `verses.json` (`95:1`, `97:1`, `2:181`, `8:6`, `13:37`).
3. **Authenticity P0-2:** Upstream tajwid shadda `بِّسْمِ` (`U+0651`) in `95:1` & `97:1` plus 110 Bismillah storage/display asymmetry.
4. **Licensing P0-3:** Missing offline in-app license notices for Tanzil, Tafsir Center, QSAC, `@kmaslesa`, `quran-meta`, Noto Sans Malayalam, and Adhan Java.
5. **Licensing P0-4:** No verified Saheeh International copyright/redistribution grant documented in repository.
6. **Scholarly P0-5:** No qualified human scholarly sign-off yet on Qur'an text, 16 Hadith entries, Malayalam `15:68`/`26:15`, or 45 flagged Tafsir items.
7. **Security P0:** `android:allowBackup` omitted (defaults `true` without exclusion rules), exposing GPS coordinates in OS backup.
8. **Functional/UI P0:** 6-tab clipped bottom nav, `PrayerWidgetProvider` `COMPLEX_UNIT_PX` bug, missing Light/Dark toggle, 5 dead wallpaper toggles, synchronous 3× main-thread ~14 MB JSON parsing, missing automated tests.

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
