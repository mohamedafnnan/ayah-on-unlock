# Content Verification Status Dashboard (All Lenses A–F)

**Project:** Ayah on Unlock  
**Audit Phase:** Phase 0 Read-Only Baseline Audit  
**Branch:** `feature/ayah-on-unlock-redesign`  
**Audit Date:** 2026-12-21  
**Scholarly Certification Status:** **NOT CERTIFIED FOR PRODUCTION** *(pending P0 defect fixes, offline licensing compliance, and qualified human scholarly sign-off)*

---

## 1. Consolidated Verification Table (All Religious Datasets)

Every row count below is disjoint and directly produced by automated read-only scripts (`audit_religious_data.py`, `audit_deep.py`, `audit_extra.py`, `check_disjoint.py`).

| Lens | Dataset / Feature | Total Inspected | VERIFIED | PARTIALLY VERIFIED | UNVERIFIED | DISPUTED | REJECTED | Primary Release-Blocking Issues |
|---|---|---:|---:|---:|---:|---:|---:|---|
| **A** | `verses.json` — `ar` (Arabic ayahs) | 6,236 | 0 | 6,234 | 0 | 2 | 0 | `95:1` & `97:1` shadda `بِّسْمِ` artifact; 110 other Surah openings prepend Bismillah inside `ar`; Tanzil CC BY 3.0 missing in-app |
| **A** | `verses.json` — `words` (word-by-word) | 77,429 | 0 | 77,418 | 0 | 1 | **10** | **10 corrupted word mappings** (`95:1`×2, `97:1`×5, `2:181`×1, `8:6`×1, `13:37`×1); ISC license missing in-app |
| **A** | `verses.json` — `en` (Saheeh Int'l) | 6,236 | 0 | 4,623 | 1,613 | 0 | 0 | 1,904 orphaned `[N]` markers in 1,613 ayahs; **unverified Saheeh Int'l license grant** |
| **A** | `verses.json` — `context` (Surah themes) | 114 *(6,236 copies)* | 0 | 35 | 79 | 0 | 0 | 79 Surahs boilerplate; unattributed; UI toggle `MainActivity.kt:1094` mislabels Tafsir as `"Surah-wide context"` |
| **A** | `malayalam_translation.json` | 6,236 | 0 | 4,929 | 1,305 | 0 | **2** | **`15:68`, `26:15` stray `ز` (`U+0632`)**; 1,305 populated `footnotes` ignored by app (1,447 orphaned `(N)` markers in 1,293 ayahs) |
| **A** | `quran_structure.json` | 6,236 | 6,236 *(structural)* | 0 | 0 | 0 | 0 | None (MIT bundled; surface in-app; ruku 556 vs 558 disclosed) |
| **B** | `dua_catalog.json` — Hadith entries (incl. `journey`) | 16 | 0 | 11 | 4 | 1 | 0 | `journey` secondary link + missing translit; `before_meal` missing translit; `after_meal` missing notes; `sneeze` `dorar.net` link; `break_fast` grading variance |
| **B** | Hadith mentions in `ayah_tafsir_mukhtasar_en.json` | 14 | 0 | 0 | 14 | 0 | 0 | Implicit narration references without primary Hadith numbers |
| **C** | `ayah_tafsir_mukhtasar_en.json` | 6,236 | 0 | 6,191 | 44 | 1 | 0 | **CC BY 4.0 offline attribution missing in-app**; 26 mid-sentence continuations; 4 inline-Arabic bidi checks; `1:7` sensitivity review; no extraction script |
| **D** | `dua_catalog.json` — Qur'an-only entries (`enter_home`, `distress`) | 2 | 0 | 0 | 2 | 0 | 0 | Exact codepoint diffs vs `verses.json` Uthmani (`24:61`: 4 diffs, `21:87`: 2 diffs) |
| **D** | `ayah_topics.json` (QSAC subset) | 2,341 *(3,895 untagged)* | 0 | 1,857 | 482 | 0 | **2** | **CC BY 4.0 missing in-app**; 2 dup tags (`39:68`, `54:7`); 482 `Divine Punishment`-only entries in `Reminders & reflection` |
| **E** | Fiqh / Prayer / Qibla / Hijri Calendar code | 4 modules | 0 | 3 | 0 | 1 | 0 | See Section 2 below (madhhab disclosure, twilight angles, Maghrib transition, Jummah DND bug) |
| **F** | Licensing / Attribution Register | 12 items | 0 | 3 | 4 | 0 | **5** | Missing offline notices for Tanzil, Saheeh Int'l grant, `@kmaslesa`, QSAC, Tafsir Center (see `ISLAMIC_CONTENT_SOURCE_REGISTER.md`) |

*Note: `verses.json` `context` (114 Surahs) is listed once under Lens A above (not double-counted). `dua_catalog.json` splits cleanly into `16` Hadith-sourced + `2` Qur'an-only = **`18` total entries**.*

---

## 2. Lens E Audit — Fiqh, Prayer Times, Qibla & Hijri Calendar

| Feature / File | Existing Behavior | Audit Finding & Disclosure Gap | Status | Required Action |
|---|---|---|---|---|
| **Prayer Calculation** (`PrayerTimesCalculator.kt:21–45`, `MainActivity.kt:1398–1456`) | Uses `com.batoulapps.adhan:adhan:1.2.1` with 10 methods (`MWL` default), 3 high-latitude rules, `±30 min` manual offsets (Sunrise fixed), and `"Calculated times can vary by method and local practice."` | **Missing:** (1) Fajr/Isha twilight angle summary per method; (2) explicit note that **`Madhab.SHAFI` (earlier Asr, 1× shadow)** also covers **Maliki & Hanbali**, while **`Madhab.HANAFI` (later Asr, 2× shadow)** covers Hanafi; (3) Adhan Java MIT license credit. | `PARTIALLY VERIFIED` | Expand UI help line to `"Shafi'i, Maliki, Hanbali · earlier Asr"` and add short method-angle summary + Adhan MIT credit. |
| **Prayer Reminders & DND** (`PrayerSchedule.kt`, `PrayerDndScheduler.kt`, `MainActivity.kt:1507–1590`) | Best-effort inexact alarms; per-prayer sound/vibrate/silent; optional DND & Jummah DND. Clearly discloses Android controls delivery. | **Bug noted (functional/fiqh):** `MainActivity.kt:1578` collects and saves `jummah_dnd_after_minutes`, but `PrayerDndScheduler.kt:41,68–70` ignores it and uses `prayer_dnd_duration_minutes` (default `20` min) instead! | `PARTIALLY VERIFIED` | Fix `PrayerDndScheduler` to honor `jummah_dnd_after_minutes` (coordinate with `@arch-auditor` / `@features-auditor`). |
| **Qibla Compass** (`QiblaCompassView.kt:14–26`, `MainActivity.kt:1683–1728`) | Great-circle true-north bearing using Kaaba `(21.4225, 39.8262)` + `GeomagneticField` declination + rotation-vector sensor. Clear calibration & estimate disclaimers. | Kaaba coordinate slightly rounded (< 2 m from `21.422487, 39.826206`; negligible outside Masjid al-Haram vicinity). Does **not** note magnetic interference inside steel buildings / vehicles. | `PARTIALLY VERIFIED` | Optional precision refinement & concise disclaimer enhancement. |
| **Hijri Calendar & Observances** (`MainActivity.kt:1730–1927`) | Uses Android ICU `islamic-umalqura` offline. Discloses `"Offline estimate"` and `"Local observance may differ"`. Lists 5 observances, neutrally labeling `12 Rabi al-Awwal` as `"Observed by some communities"`. | **Disclosures missing:** (1) Islamic lunar day begins at **Maghrib (sunset)**, whereas ICU date flips at midnight; (2) Eid al-Adha spans **10–13 Dhu al-Hijjah** (only 10th shown); (3) notable widely observed dates missing: **Day of Arafah (9 Dhu al-Hijjah)**, **Ashura (10 Muharram)**, **Laylat al-Qadr (last 10 nights of Ramadan)**. | `DISPUTED` *(moon-sighting & community practice variance)* | Add Maghrib day-boundary disclosure; review adding Arafah/Ashura/Eid span with neutral wording. |

---

## 3. Release-Blocking Authenticity & Compliance Checklist (P0)

Before shipping any production/public release of **Ayah on Unlock**, ALL 5 P0 blockers must be cleared:

- [ ] **P0-1 (`verses.json`):** Replace corrupted `words[]` entries in `95:1` (2), `97:1` (5), `2:181` (1), `8:6` (1), and `13:37` (1) — **10 total word tokens**.
- [ ] **P0-2 (`verses.json`):** Remove upstream *tajwid* shadda artifact `بِّسْمِ` (`U+0651`) in `95:1` & `97:1`, and standardize Bismillah storage vs display across Surahs `2–114` (excl. `9`).
- [ ] **P0-3 (Licensing — Offline In-App Notices):** Add complete offline `More → About → Sources & Licenses` page displaying Tanzil (CC BY 3.0), Tafsir Center (CC BY 4.0 + changes), QSAC (CC BY 4.0 + changes), `@kmaslesa` v1.0.6 (ISC), `quran-meta` v7.0.0 (MIT), Noto Sans Malayalam (SIL OFL 1.1), Adhan Java v1.2.1 (MIT), and QuranEnc v1.0.3 (`quranenc.com`).
- [ ] **P0-4 (Licensing — Saheeh International):** Confirm legal redistribution authorization for Saheeh International English translation (or transition to a verifiably open-licensed edition).
- [ ] **P0-5 (Human Scholarly Review Sign-Off):** Obtain documented sign-off from qualified human reviewer(s) on Qur'an text/Bismillah fix, all 18 Duas/16 Hadith citations (`break_fast`, `after_meal`, `journey`, `sneeze`), Malayalam `15:68`/`26:15` & `1,305` footnotes, and Tafsir flagged items (`1:7`, 14 Hadith mentions, 26 continuations).

---

## 4. Prioritized P1 / P2 Backlog

- **P1:** Surface `malayalam_translation.json` bundled `footnotes` (`1,305` records) in Reader/detail view; resolve `1,904` orphaned Saheeh `[N]` markers and redundant `(N) ` prefixes.
- **P1:** Report `15:68` & `26:15` stray Arabic `ز` (`U+0632`) upstream to QuranEnc and check if a newer version than `1.0.3` exists.
- **P1:** Rename wallpaper toggle `"Surah-wide context"` (`MainActivity.kt:1094`) to `"Ayah tafsir (English Mukhtasar)"` and include concise CC BY 4.0 attribution.
- **P1:** Fix `dua_catalog.json` missing `transliteration` (`before_meal`, `journey`), missing `notes` (`after_meal`), primary URL (`muslim:1342`), domain consistency (`sunnah.com/bukhari:6224`), and `dua_catalog.json` authorship/license notice.
- **P1:** Archive reproducible dataset build/extraction scripts (linking `ayah_tafsir_mukhtasar_en.json` to upstream DB hash `10e61f61...cc27`).
- **P2:** Deduplicate `ayah_topics.json` (`39:68`, `54:7`); consider optional toggle excluding `Divine Punishment`-only ayahs (`482`) from gentle wallpaper rotations; unify 69 Surah-name spellings (`surah` vs `ref`); unify `"Duas & Zikr"` title vs `"Duas"`; refine Asr madhhab & Hijri Maghrib disclosures; fix `PrayerDndScheduler` `jummah_dnd_after_minutes`.
