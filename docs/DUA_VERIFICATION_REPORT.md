# Duas, Dhikr, Topic Classifications & Reflections Verification Report (Lens D)

**Audit Phase:** Phase 0 Read-Only Audit  
**Scope:** `app/src/main/assets/dua_catalog.json`, `app/src/main/assets/ayah_topics.json`, `VerseTopicFilters.kt`, `DuaCatalog.kt`, `MainActivity.kt` (`buildDuasPage`, `buildTopicsPage`, Journey/XP/Badges/`prayed_today`)  
**Audit Date:** 2026-12-21  
**Method:** Automated read-only Python verification (`audit_religious_data.py`, `audit_deep.py`, `audit_extra.py`, `check_disjoint.py`) preserving all Arabic diacritics.

---

## 1. File Integrity Baselines (SHA-256)

| File | Size (bytes) | SHA-256 |
|---|---:|---|
| `app/src/main/assets/dua_catalog.json` | 13,066 | `6b6eb1ccb9d66051af168b0711ec00f248abd7602afffd57132523916ae250ad` |
| `app/src/main/assets/ayah_topics.json` | 69,902 | `4465a27e78183f0d5b9b2838d7a5827cbc02b7df8b3ff77ab009ffe10d2f797b` |

---

## 2. Dataset Verification Summary

| Dataset | Total Inspected | VERIFIED | PARTIALLY VERIFIED | UNVERIFIED | DISPUTED | REJECTED | Missing Refs / Fields | Attribution / License Concerns | Human Review |
|---|---:|---:|---:|---:|---:|---:|---:|---|---|
| `dua_catalog.json` (all 18 entries) | **18** *(7 categories)* | 0* | **11** | **6** | **1** | 0 | 2 missing `transliteration`, 1 missing `notes` | No copyright/author/license declaration for English meanings & notes | Required (all 18) |
| `ayah_topics.json` (QSAC subset) | **2,341** tagged ayahs *(2,757 tag assignments; 3,895 untagged of 6,236)* | 0* | **1,857** | **482** | 0 | **2** (dup tags) | 0 invalid keys | **QSAC CC BY 4.0 attribution missing offline in-app**; no metadata header inside JSON | Required (thematic-safety review) |
| Standalone Dhikr / Reflections dataset | **0** *(no separate asset file)* | — | — | — | — | — | — | App page titled `"Duas & Zikr"` (`MainActivity.kt:3086`) contains **only** the 18 Duas — no separate Dhikr counter or reflection entries! | Product clarity |
| Journey / Gamification copy (`MainActivity.kt:820–922, 3027–3069`) | 3 badges + XP/Quest + Prayer check-in | — | Local-only telemetry (good!) | — | — | — | — | Confirm labels never imply spiritual reward (*ajr/hasanat*) | UX/theology review |

*\*Zero marked scholarly `VERIFIED` pending live source verification and qualified human scholarly sign-off.*

---

## 3. `dua_catalog.json` — Complete 18-Entry Audit

### 3.1 Category Distribution
`Daily routine`: 7 · `Home`: 2 · `Mosque`: 2 · `Travel`: 2 · `Wellbeing`: 2 · `Everyday moments`: 2 · `Fasting`: 1 (Total: **18 entries**, `0` PUA characters, `0` mojibake).

### 3.2 Complete Entry Table

| # | ID | Type | Source Ref | Translit Style | Notes? | Status | Audit Finding |
|---:|---|---|---|---|---|---|---|
| 1 | `waking` | Hadith | Bukhari 6312 | academic | Yes | `PARTIALLY VERIFIED` | Clean; pending live/scholar check. |
| 2 | `sleep` | Hadith | Bukhari 6324 | academic | Yes | `PARTIALLY VERIFIED` | Clean; pending live/scholar check. |
| 3 | `bathroom_enter` | Hadith | Bukhari 142 | academic | Yes | `PARTIALLY VERIFIED` | Clean; pending live/scholar check. |
| 4 | `bathroom_exit` | Hadith | Abu Dawud 30 | academic | Yes | `PARTIALLY VERIFIED` | Single-grader (Al-Albani); note classical context. |
| 5 | `ablution` | Hadith | Muslim 234a | **plain** | Yes | `PARTIALLY VERIFIED` | Plain Latin transliteration (no diacritics). |
| 6 | `before_meal` | Hadith | Bukhari 5376 | **EMPTY** | Yes | **`UNVERIFIED`** | Missing `transliteration`. Correctly discloses it is an instruction, not a fixed formula. |
| 7 | `after_meal` | Hadith | Ibn Majah 3285 | academic | **EMPTY** | **`UNVERIFIED`** | Missing `notes`; single-grader (Darussalam). |
| 8 | `leave_home` | Hadith | Abu Dawud 5094 (`5075`) | **ascii (`'`)** | Yes | `PARTIALLY VERIFIED` | Dual numbering disclosed (good!). ASCII transliteration style. |
| 9 | `enter_home` | **Qur'an** | Qur'an 24:61 | academic | Yes | **`UNVERIFIED`** | **4 codepoint diffs** vs `verses.json` Uthmani `24:61` (`U+06DF`, `U+0653` omitted; `ا` vs `ٱ`/`ٰ`). Correctly discloses no fixed spoken greeting formula is quoted. |
| 10 | `enter_mosque` | Hadith | Muslim 713a | academic | Yes | `PARTIALLY VERIFIED` | Clean; pending live/scholar check. |
| 11 | `leave_mosque` | Hadith | Muslim 713a | academic | Yes | `PARTIALLY VERIFIED` | Clean; pending live/scholar check. |
| 12 | `journey` | Hadith + Qur'an | Muslim 1342 / Riyad 972 | **EMPTY** | Yes | **`UNVERIFIED`** | Missing `transliteration`; links secondary `riyadussalihin:972`; **7 codepoint diffs** vs `verses.json` `43:13–14` Uthmani + Arabic comma `،`. |
| 13 | `return_journey` | Hadith | Muslim 1345a | academic | Yes | `PARTIALLY VERIFIED` | Clean; pending live/scholar check. |
| 14 | `distress` | **Qur'an** | Qur'an 21:87 | academic | Yes | **`UNVERIFIED`** | **2 codepoint diffs** vs `verses.json` Uthmani `21:87` (`ۡ` U+06E1 vs `ْ` U+0652; `ي` vs `ى`). |
| 15 | `visit_sick` | Hadith | Bukhari 5656 | academic | Yes | `PARTIALLY VERIFIED` | Clean; pending live/scholar check. |
| 16 | `rain` | Hadith | Nasa'i 1523 | academic | Yes | `PARTIALLY VERIFIED` | Single-grader (Darussalam); consider noting Bukhari 1032 parallel. |
| 17 | `sneeze` | Hadith | Bukhari 6224 | academic | Yes | **`UNVERIFIED`** | Links `dorar.net` instead of `sunnah.com/bukhari:6224` (domain inconsistency). |
| 18 | `break_fast` | Hadith | Abu Dawud 2357 | **ascii (`'`)** | Yes | **`DISPUTED`** | Al-Albani grades *Hasan*, classical critics differ on *isnad*; add grading-variance disclosure. ASCII transliteration. |

### 3.3 Exact Codepoint Differences on Qur'anic Passages (No Normalization Applied)
- **`enter_home` vs `verses.json` `24:61`:** `4` diffs — missing `۟` (`U+06DF`), missing `ٓ` (`U+0653`), `ا` (`U+0627`) vs `ٱ` (`U+0671`), `ا` (`U+0627`) vs `ٰ` (`U+0670`).
- **`distress` vs `verses.json` `21:87`:** `2` diffs — `ۡ` (`U+06E1`) vs `ْ` (`U+0652`), `ي` (`U+064A`) vs `ى` (`U+0649`).
- **`journey` vs `verses.json` `43:13–14`:** `7` diffs — `ا` vs `ٰ`/`ٱ`, `ي` vs `ى`, missing `ٰ`/`ۥ`/`ٓ`, inserted Arabic comma `،` (`U+060C`).
- **Root Cause:** `dua_catalog.json` mixes *Imla'i* spelling (from `sunnah.com`) and an alternate Uthmani snapshot (`quran.com`) with the bundled Tanzil-derived `verses.json`. Declare the script convention explicitly or align Qur'anic excerpts to the verified Qur'an dataset!

### 3.4 UI Naming Note — `"Duas & Zikr"`
`MainActivity.kt:3086` titles the page **`"Duas & Zikr"`**, whereas `QURAN_DATA_SOURCES.md` and `README.md` call it **`"Duas"`** and only 18 occasion-based supplications are bundled (no dedicated *tasbih/dhikr* sets such as morning/evening *adhkar* or post-prayer *tasbih*). Also, `UiMalayalam.kt` contains **no Malayalam translations** for the 18 Dua occasions, meanings, or notes.

---

## 4. `ayah_topics.json` & `VerseTopicFilters.kt` Audit

### 4.1 Coverage & Tag Frequency (All 22 Tags Used)
- **Tagged ayahs:** `2,341 / 6,236` (`37.54%`); **untagged:** `3,895` (`62.46%`).
- **Total tag assignments:** `2,757`; **Unique tags:** `22`; **Unused tags:** `0`; **Invalid coordinates:** `0`.
- **Top tags:** `Divine Punishment` (536), `Reckoning` (346), `Divine Mercy` (310), `Resurrection` (282), `Divine Signs` (216), `Guidance from Allah` (173), `Trust in Allah` (158), `Supplication` (155), `Guidance of the Quran` (125), `Patience` (112), `Seeking Forgiveness` (91), `Divine Wisdom` (87), `Remembrance of Allah` (47), `Trials through Hardship` (26), `Hope in Allah's Mercy` (23), `Forgiveness` (19), `Kindness to Parents` (18), `Love of Allah` (14), `Wisdom` (10), `Compassion for Creation` (4), `Love of the Prophet` (3), `Patience in Hardship` (2).

### 4.2 Category Counts (`VerseTopicFilters.kt:10–27`)
| Category ID | UI Label | Matching Ayahs | Audit Notes |
|---|---|---:|---|
| `hope_trust` | Hope & confidence in Allah | **588** | **16** also carry `Divine Punishment` (e.g., `2:126`, `6:147`, `6:165`, `11:94`, `12:110`, `13:6`, `16:47`, `17:8`). |
| `patience` | Patience & resilience | **278** | Overlaps `Trust in Allah` with `hope_trust`. |
| `love_compassion` | Love & compassion | **419** | **15** also carry `Divine Punishment`. |
| `reminders` | Reminders & reflection | **1,309** | **482 ayahs (36.8%!)** appear solely due to `Divine Punishment` — important UX/spiritual-tone consideration for unlock-screen wallpapers! |
| `guidance` | Guidance & wisdom | **538** | Overlaps `Supplication` with `hope_trust`. |

### 4.3 Defects Found in `ayah_topics.json`
1. **Duplicate tags within the same ayah (`REJECTED`: 2 records):**
   - `39:68`: `["Resurrection", "Resurrection"]`
   - `54:7`: `["Resurrection", "Resurrection"]`
   *(Harmless at runtime because `VerseCatalog.kt:68` converts to `Set`, but violates raw data hygiene.)*
2. **Missing CC BY 4.0 in-app attribution:** `QURAN_DATA_SOURCES.md:10` credits QSAC (Ahmad Bilal, CC BY 4.0, accessed `2026-11-29`), noting AI-assisted + human-reviewed tags — **not shown offline in `More → About`**, though `MainActivity.kt:2878` rightly displays `"Suggested themes, not tafsir"`.
3. **No metadata header inside JSON:** No version, access date, or license field inside `ayah_topics.json`.

---

## 5. Reflections & Gamification Framing (`MainActivity.kt:820–922, 3027–3069`)

- **Strength:** XP (`10 XP` per distinct ayah marked read), Reading Level, Daily Quest (`3 ayahs`), Streak, and optional `"I prayed today"` check-in stay strictly local and **never claim *hasanat*, *thawab*, *ajr*, or spiritual acceptance**. `"I prayed today"` is excluded from XP and backup.
- **Minor Sensitivity Note:** Add one brief line in Journey noting that XP/badges (`First light`, `3-day spark`, `Week warrior`) measure **personal reading-habit consistency only**, not religious merit.

---

## 6. Required Remediations

1. **P0 (Release Blocker):** Add **QSAC CC BY 4.0** offline attribution + modification note in `More → About → Sources & Licenses`.
2. **P1:** Deduplicate `39:68` and `54:7` in `ayah_topics.json`; add a `dua_catalog.json` authorship/license notice.
3. **P1:** Fix missing `transliteration` (`before_meal`, `journey`), missing `notes` (`after_meal`), primary URL for `journey` (`muslim:1342`), domain consistency for `sneeze` (`sunnah.com/bukhari:6224`), and orthographic alignment/disclosure for `enter_home`, `distress`, and `journey`.
4. **P2:** Offer an optional toggle or separate sub-filter separating warning/punishment verses (`Divine Punishment`, 482 sole-tagged in `reminders`) from comforting/encouraging wallpaper rotations.
5. **P2:** Rename `"Duas & Zikr"` to `"Duas"` until verified *adhkar/dhikr* content is added; standardize transliteration across all 18 entries.
