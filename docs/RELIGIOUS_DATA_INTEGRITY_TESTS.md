# Religious Data Integrity Tests Specification & Phase 0 Results

**Audit Phase:** Phase 0 Read-Only Audit  
**Scratch Analysis Scripts Used:**
- `audit_religious_data.py` → `audit_results.json`
- `audit_deep.py` → `audit_deep.json`
- `audit_extra.py` → `audit_extra.json`
- `check_disjoint.py` → console stdout  
*(Stored in coordinator scratch directory `C:\Users\afnna\.gemini\antigravity\brain\cd16d21f-6b0b-4bed-925d-18c7f43d024b\scratch\`; repo remains completely unmodified except these 8 docs.)*  
**Audit Date:** 2026-12-21

> [!IMPORTANT]
> Automated integrity tests verify **structure, completeness, alignment, encoding hygiene, baseline checksums, and known-defect regressions**. They **never** substitute for qualified human scholarly verification of Qur'anic wording, Hadith authenticity, Tafsir accuracy, or *fiqh* rulings.

---

## 1. Phase 0 Test Execution Results (Actual Script Runs)

| Test ID | Dataset | Assertion (Exact Diacritics Preserved) | Expected | Actual (Phase 0) | Result |
|---|---|---|---|---|---|
| **Q-01** | `verses.json` | Exact ayah count & unique keys | 6,236 / 6,236 | `6,236` / `6,236` (`0` dups) | **PASS** |
| **Q-02** | `verses.json` | Exact 114 Surah ayah counts vs Kufan/Hafs canon | `0` diffs | `0` diffs | **PASS** |
| **Q-03** | `verses.json` | Zero empty fields across `ar`, `en`, `ref`, `words`, `surah`, `surahMeaning`, `ayah`, `context` | `0` | `0` | **PASS** |
| **Q-04** | `verses.json` | Zero `ref` vs `ayah` coordinate mismatches | `0` | `0` | **PASS** |
| **Q-05** | `verses.json` | Zero PUA glyphs in `ar` and `words[].ar`; zero HTML tags/entities; zero mojibake | `0` | `0` | **PASS** |
| **Q-06** | `verses.json` | No inter-Surah *tajwid* shadda `بِّسْمِ` (`U+0628 U+0651`) in Surah openings | `0` | **2** (`95:1`, `97:1`) | **FAIL (P0)** |
| **Q-07** | `verses.json` | `" ".join(words[].ar) == ar` (no missing/extra Bismillah or drift) | `6,236` exact | `6,126` exact / **110** diffs (`2:1..114:1` excl. `9, 95, 97`) | **FAIL (P0 — design asymmetry)** |
| **Q-08** | `verses.json` | Zero `words[].ar` containing internal spaces (merged/shifted words) | `0` *(excl. `37:130` documented)* | **6** (`2:181`, `8:6`, `13:37`, `37:130`, `95:1`, `97:1`) — **5 corrupted** | **FAIL (P0)** |
| **Q-09** | `verses.json` | Zero orphaned inline `[N]` footnote markers in `en` (or footnote bodies bundled) | `0` orphaned | **1,613** ayahs / **1,904** markers (no bodies) | **FAIL (P1)** |
| **Q-10** | `verses.json` | Consistent Surah Romanization between `surah` and `ref` | `0` diffs | **69** Surahs differ | **FAIL (P2)** |
| **M-01** | `malayalam_translation.json` | 114 chapters, 6,236 ayahs, sequential IDs, exact match vs `verses.json`, zero blanks/HTML/mojibake | `0` errors | `114` / `6,236` / `0` errors | **PASS** |
| **M-02** | `malayalam_translation.json` | Zero stray Arabic characters in Malayalam translation (excl. documented honorific `11:71`) | `0` stray | **2** (`15:68`, `26:15` — stray `ز` `U+0632`) | **FAIL (P1 — upstream)** |
| **M-03** | `malayalam_translation.json` | Every populated `footnotes` entry (`1,305`) either displayed or no orphaned `(N)` markers visible | `0` orphaned | **1,293** ayahs show **1,447** `(N)` markers; app discards `footnotes` | **FAIL (P1)** |
| **M-04** | `malayalam_translation.json` | Embedded edition/version/license metadata header present in JSON | Present | **Absent** | **FAIL (P2)** |
| **S-01** | `quran_structure.json` | Exact 6,236 key match, zero invalid values, monotonic progression | `0` errors | `6,236` / `0` errors / `0` non-monotonic | **PASS** |
| **S-02** | `quran_structure.json` | Continuous ranges: `604` pages, `30` juz, `60` hizb, `556` rukus; landmark `2:255` = `42/3/5/35` | Exact | `604` / `30` / `60` / `556`; `2:255` = `42/3/5/35` | **PASS** |
| **T-01** | `ayah_topics.json` | Zero invalid ayah keys, zero empty tag arrays, zero unused tags in `VerseTopicFilters.kt` | `0` | `0` (`2,341` ayahs, `22` tags, `2,757` assignments) | **PASS** |
| **T-02** | `ayah_topics.json` | Zero duplicate tags within the same ayah array | `0` | **2** (`39:68`, `54:7`) | **FAIL (P2)** |
| **T-03** | `ayah_topics.json` | `Hope & confidence` / `Love & compassion` / `Reminders` reviewed for `Divine Punishment` overlap | `0` unreviewed | **482** sole-punishment in `reminders`; `16` in `hope_trust`; `15` in `love_compassion` | **WARN (P2)** |
| **F-01** | `ayah_tafsir_mukhtasar_en.json` | 6,236 exact key match, zero empty, zero HTML tags/entities, zero double-spaces/newlines, zero mojibake | `0` errors | `6,236` / `0` errors (`6,138` unique; `41` shared groups) | **PASS** |
| **F-02** | `ayah_tafsir_mukhtasar_en.json` | Zero fabricated `"whoever recites this surah"` virtue claims | `0` | `0` | **PASS** |
| **F-03** | `ayah_tafsir_mukhtasar_en.json` | Terminal punctuation completeness & inline Arabic bidi check | `0` flagged | **26** mid-sentence continuations; **4** inline Arabic (`21:66`, `21:74`, `51:25`, `57:20`) | **WARN (P2)** |
| **D-01** | `dua_catalog.json` | 18 entries, zero PUA, zero mojibake, valid HTTPS URLs | `0` errors | `18` / `0` errors | **PASS** |
| **D-02** | `dua_catalog.json` | Complete `transliteration`, `notes`, primary `source_url` domain consistency | `0` missing/mismatch | `2` missing `transliteration` (`before_meal`, `journey`); `1` missing `notes` (`after_meal`); `journey` secondary link; `sneeze` `dorar.net` | **FAIL (P1)** |
| **D-03** | `dua_catalog.json` | Qur'anic excerpts match `verses.json` codepoint-for-codepoint (no diacritic stripping) | Exact match | **0 / 3 exact** (`enter_home` 4 diffs, `distress` 2 diffs, `journey` 7 diffs) | **FAIL (P1)** |
| **L-01** | App source (`MainActivity.kt`) | Required open-license attributions rendered offline in `About` (CC BY 3.0/4.0, ISC, MIT, SIL OFL) | All present | **Only Saheeh Int'l + QuranEnc partial line**; 6+ required notices absent offline | **FAIL (P0)** |
| **L-02** | `assets/` & `res/font/` | All 9 files match SHA-256 baseline manifest | Exact match | Baseline established (`ISLAMIC_CONTENT_SOURCE_REGISTER.md`) | **PASS (baseline)** |

---

## 2. Recommended Automated CI Gate Suite (Phase 1+)

Convert the Phase 0 Python checks into a deterministic CI step in `.github/workflows/build.yml` (runs before `assembleDebug`, **zero network access required**, exits non-zero on P0 regressions):

1. **`verify_checksums.py`**: Assert exact SHA-256 of every bundled dataset/font/license file against a committed `assets_manifest.sha256` (updated **only** via reviewed PR documenting scholarly approval).
2. **`verify_quran_integrity.py`**: Enforce `Q-01`..`Q-08`, `M-01`, `S-01`..`S-02`, preserving exact Unicode codepoints (never strip diacritics or run `NFC`/`NFKC` normalization during comparisons!).
3. **`verify_topics_tafsir_duas.py`**: Enforce `T-01`..`T-02`, `F-01`..`F-02`, `D-01`..`D-02`, checking duplicate keys, blank fields, HTML residue, PUA glyphs, mojibake, and `words[].ar` internal spaces (allowlisting only `37:130` `إِلْ يَاسِينَ` if retained).
4. **`verify_attributions.py`**: Assert that every required string token (`Tanzil`, `CC BY 3.0`, `tafsir.net`, `Tafsir Center`, `CC BY 4.0`, `QSAC`, `kmaslesa`, `quran-meta`, `quranenc.com`, `Noto Sans Malayalam`, `Adhan`) exists inside the app's offline Resources / About screen.
5. **Android JVM Unit Test (`app/src/test/`)**: Add tests verifying `VerseCatalog.load`, `DuaCatalog.load`, `PrayerTimesCalculator` (known Makkah/London/Kochi reference vectors), `QiblaDirection.bearingDegrees` (known city bearings), and `PrayerDndScheduler` Jummah end-time calculation.

---

## 3. Non-Automated Human Review Checklist (Mandatory Before Production)

- [ ] *Hafiz* / Arabic Qur'an reviewer inspects `95:1`, `97:1`, and 10 sampled Surah openings + 10 random ayahs against King Fahd Complex printed Mushaf.
- [ ] Hadith reviewer verifies all 16 Hadith-sourced entries in `dua_catalog.json` against primary Arabic editions (especially `break_fast`, `after_meal`, `journey`, `sneeze`, `bathroom_exit`, `leave_home`).
- [ ] Malayalam Islamic reviewer checks `malayalam_translation.json` `15:68`, `26:15`, `11:71`, and confirms footnote display matches QuranEnc v1.0.3 expectations.
- [ ] Tafsir reviewer spot-checks `1:7`, `15:19`, `2:62`, `34:6`, and the 14 Hadith-mentioning entries in `ayah_tafsir_mukhtasar_en.json`.
- [ ] Maintainer / legal reviewer confirms Saheeh International license rights and approves offline `About → Sources & Licenses` copy.
