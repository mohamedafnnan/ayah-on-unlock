# Tafsir & Scholarly Quotes Verification Report (Lens C)

**Audit Phase:** Phase 0 Read-Only Audit  
**Scope:** `app/src/main/assets/ayah_tafsir_mukhtasar_en.json`, `design/TAFSIR_SOURCE_RESEARCH.md`, `verses.json` (`context` field), `VerseWallpaperService.kt`, `MainActivity.kt`  
**Audit Date:** 2026-12-21  
**Method:** Automated read-only inspection (`audit_religious_data.py`, `audit_deep.py`, `check_disjoint.py`) + code inspection of UI labeling and attribution.

> [!CAUTION]
> **Release-Blocking Attribution Defect (CC BY 4.0):**  
> `QURAN_DATA_SOURCES.md:12` and `design/TAFSIR_SOURCE_RESEARCH.md:12` explicitly note that CC BY 4.0 requires:
> - Credit to **Tafsir Center for Quranic Studies (`https://tafsir.net`)**
> - A **link to CC BY 4.0**
> - An **indication of changes** (plain-text extraction, HTML decoding, whitespace normalization)
>
> **Currently, NONE of these appear offline in the app UI** (`MainActivity.kt:3308–3344` only links externally to GitHub `QURAN_DATA_SOURCES.md`, and `VerseWallpaperService.kt:565` renders only the generic heading `"AYAH TAFSIR"`).

---

## 1. File Integrity Baseline (SHA-256)

| Artifact | Size (bytes) | SHA-256 | Notes |
|---|---:|---|---|
| `app/src/main/assets/ayah_tafsir_mukhtasar_en.json` | 1,805,444 | `33877926a112a537121b854f1dcb11f30db12fc2273f06e3d80085ee98d7be07` | Bundled extracted JSON |
| Upstream provider DB (`design/TAFSIR_SOURCE_RESEARCH.md:14`) | (not in repo) | `10e61f615ab5e6a3440e8ecc8ba1dc2273d12cd9048752760fe53a44d191cc27` | Full upstream DB hash documented by provider |

> [!WARNING]
> **Provenance Reproducibility Gap:** The bundled JSON SHA-256 differs from the upstream DB SHA-256 (expected because it is an extracted plain-text subset of `Mukhtasaren`). However, **no reproducible extraction script or checksum manifest exists in the repository**, so auditors cannot independently verify that every extracted string matches the exact upstream SQLite row verbatim.

---

## 2. Dataset-Level Verification Summary

| Dataset | Total Records Inspected | VERIFIED | PARTIALLY VERIFIED | UNVERIFIED | DISPUTED | REJECTED | Missing Refs | Attribution / License Concerns | Human Review |
|---|---:|---:|---:|---:|---:|---:|---:|---|---|
| `ayah_tafsir_mukhtasar_en.json` | **6,236** | 0* | **6,191** | **44** | **1** | 0 | 14 (implicit Hadith refs); 0 missing ayah keys | **CC BY 4.0 attribution & changes notice missing offline in-app**; no metadata header inside JSON | Required (45 flagged entries + sample quality check) |
| `verses.json` `context` (NOT Tafsir!) | **114** Surahs (6,236 copies) | 0 | 35 | 79 | 0 | 0 | 114 (unattributed) | UI toggle `MainActivity.kt:1094` says `"Surah-wide context"` but controls Tafsir! | Required (fix UI label) |

*\*Zero marked scholarly `VERIFIED` because automated inspection cannot certify exegetical/theological correctness without qualified Tafsir-scholar sign-off.*

---

## 3. Structural & Hygiene Checks — `ayah_tafsir_mukhtasar_en.json`

- **Coordinate coverage:** `6,236 / 6,236` exact match with `verses.json` (`0` missing, `0` extra, `0` non-coordinate metadata keys).
- **Cleanliness:** `0` empty values, `0` HTML tags, `0` HTML entities, `0` double spaces/newlines/tabs, `0` mojibake/`U+FFFD`, `0` `(N)` or `[N]` numeric footnote markers.
- **Length range:**
  - Shortest: `20:26` (`18` chars: `"Make my task easy."`), `81:12` (`21` chars), `20:34` (`22` chars), `80:9` (`22` chars), `52:3` (`23` chars).
  - Longest: `2:196` (`2,078` chars), `2:282` (`2,021` chars), `4:11` (`1,714` chars), `33:53` (`1,589` chars), `58:22` (`1,522` chars).
- **Shared multi-ayah commentary texts:**
  - `6,138` unique strings across `6,236` ayahs.
  - **41 shared-passage groups covering 139 ayahs** (e.g., Surah Ar-Rahman refrain repeated `31` times, `7` ayahs sharing `"O Messenger! Indeed, your Lord is the almighty..."`, `6` *Ha-Mim* openings). This is expected and properly disclosed in `design/TAFSIR_SOURCE_RESEARCH.md:10`.

---

## 4. Flagged Content Requiring Human Scholarly Review (45 Union Entries)

| Flag Category | Count | Sample Keys | Why Flagged | Internal Status |
|---|---:|---|---|---|
| **Incomplete / mid-sentence continuation** (no terminal punctuation; ends in `–`, `,`, or clause) | **26** | `1:6`, `3:165`, `4:168`, `5:33`, `10:7`, `10:96` | When shown individually on the **Live Wallpaper**, readers see a hanging clause without the next ayah's continuation! | `UNVERIFIED` (UX/context disclosure needed) |
| **Implicit Hadith / narration references** (no citation number) | **14** | `2:112`, `2:178`, `2:221`, `3:113`, `4:15`, `4:93`, `5:106`, `9:56` | Require human reviewer to verify alignment with authentic narrations and consider citation notes if expanded in-app. | `UNVERIFIED` |
| **Inline Arabic script inside English text** | **4** | `21:66`, `21:74`, `51:25`, `57:20` | `VerseWallpaperService.kt:430` renders Tafsir with `TextDirectionHeuristics.LTR` — verify no bidi ordering defects! | `UNVERIFIED` (rendering + text check) |
| **Explicit scholarly-opinion phrasing** (`some scholars`) | **1** | `34:6` *(10 total matched broader `\bopinion\b`/`differ` scan)* | Check accurate contextualization of classical exegetical opinions (e.g., *Abdullah bin Salam* reference). | `DISPUTED` (interpretive nuance) |
| **Additional editorial / sensitivity checks** *(tracked alongside above)*: | | | | |
| • Brackets / cross-references `[...]` | **26** | `1:4` `[Sūrah Ghafir: 16]`, `2:62` `[ Sūrah Āl ͑Imrān: 85]`, `15:19` `[...]` | Minor inconsistent spaces inside brackets & U+0351-style `͑` character in `2:62`; confirm `[...]` in `15:19` is intentional, not truncation. | Review |
| • Mentions of reward / Paradise promises | **568** | `2:25`, `2:40`, `2:62`, `2:103`, `2:112` | Standard Qur'anic eschatological promises; **`0` hits** for fabricated `"whoever recites this surah"` virtue claims. | Spot-check |
| • **Interpretive sensitivity: `1:7`** | **1** | `1:7` | Attributes `"those who earned Your anger"` / `"those who lost their way"` specifically to *"the Israelites"* / *"the Christians"* — classical *tafsir* view, **flag for human editorial/sensitivity note** explaining Qur'anic context and avoiding generalization to modern people. | Human Review |

*(Note: Disjoint union of the 4 core flag sets `26 + 14 + 4 + 1 = 45`, leaving `6,191` clean entries.)*

---

## 5. UI Labeling & Product Coverage Defects

1. **Contradictory Toggle Label (`MainActivity.kt:1094` vs `VerseWallpaperService.kt:565`):**
   - Settings UI shows **`"Surah-wide context"`** (`show_context`).
   - Wallpaper actually renders **`ayah_tafsir_mukhtasar_en.json`** with heading **`"AYAH TAFSIR"`** (and **no** source attribution!).
   - Fix: Rename toggle to `"Ayah tafsir (English Mukhtasar)"` and display concise source credit (`"Al-Mukhtasar · Tafsir Center (tafsir.net) · CC BY 4.0"`).
2. **Not Exposed in Qur'an Reader:** Only `VerseWallpaperService.kt:136` loads `ayah_tafsir_mukhtasar_en.json`. The main in-app Qur'an Reader does not expose Tafsir yet — good candidate for Phase 2/3 expandable panel with full CC BY 4.0 attribution.
3. **No Metadata Block in JSON:** The file is a flat `{ "1:1": "..." }` dictionary with zero provenance fields.
4. **No Scholarly Quotes / Standalone Articles:** No third-party scholarly quotes dataset exists in the repository outside `ayah_tafsir_mukhtasar_en.json` and `verses.json` `context`.

---

## 6. Required Remediations

1. **P0 (Release Blocker):** Add offline CC BY 4.0 attribution for **Tafsir Center for Quranic Studies (`https://tafsir.net`)**, license link, and modification notice inside `More → About → Sources & Licenses` (and short attribution line on Tafsir UI panels).
2. **P1:** Fix the misleading `"Surah-wide context"` toggle label at `MainActivity.kt:1094`.
3. **P1:** Archive the reproducible extraction script (or document exact provenance verification) linking the bundled JSON SHA-256 to the upstream SQLite DB SHA-256 (`10e61f61...cc27`).
4. **P2:** Check bidi rendering of the 4 entries containing inline Arabic (`21:66`, `21:74`, `51:25`, `57:20`) and visually inspect `2:62` special diacritic (`͑`).
5. **P2:** Add human scholarly review of the 26 mid-sentence continuations, `1:7` phrasing, `15:19` `[...]`, and 14 implicit Hadith mentions.
