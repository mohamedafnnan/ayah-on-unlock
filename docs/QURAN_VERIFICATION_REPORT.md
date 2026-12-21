# Qur'an Verification Report (Lens A)

**Audit Phase:** Phase 0 Read-Only Audit  
**Scope:** `verses.json`, `malayalam_translation.json`, `quran_structure.json`, `VerseCatalog.kt`, `VerseWallpaperService.kt`, `VerseWidgetProvider.kt`, `MainActivity.kt`  
**Audit Date:** 2026-12-21  
**Method:** Automated read-only Python verification scripts (`audit_religious_data.py`, `audit_deep.py`, `audit_extra.py`, `check_disjoint.py`) preserving all Arabic diacritics and Uthmani codepoints (zero normalization applied in comparisons).

> [!CAUTION]
> **Release-Blocking Defects Found:**
> 1. **`verses.json` — Corrupted word-by-word mappings in Surahs `95:1` and `97:1`** (7 word entries shifted due to unstripped Bismillah carrying *tajwid* shadda `بِّسْمِ`, U+0651).
> 2. **`verses.json` — Merged Arabic word pairs in `2:181`, `8:6`, and `13:37`** (3 word entries omit the first Arabic word's transliteration and English gloss).
> 3. **`malayalam_translation.json` — Stray Arabic glyph `ز` (U+0632)** in place of punctuation in `15:68` and `26:15` (upstream snapshot artifact; report upstream, do not silently alter verbatim text).
> 4. **Orphaned inline footnote markers** across both translations: **1,904 `[N]` markers in 1,613 Saheeh International ayahs** (no footnote text in repo) and **1,447 `(N)` markers in 1,293 Malayalam ayahs** (footnote text *is* bundled in `malayalam_translation.json` on 1,305 verses but ignored by all app loaders!).
> 5. **Missing offline in-app licensing/attribution** (see `ISLAMIC_CONTENT_SOURCE_REGISTER.md`).

---

## 1. File Integrity Baselines (SHA-256)

| File | Size (bytes) | SHA-256 |
|---|---:|---|
| `app/src/main/assets/verses.json` | 8,069,392 | `326e501e6a3dcdb5f5a1b6597eeda27580aa3abe8f82ebe2c6294acd0939aea7` |
| `app/src/main/assets/malayalam_translation.json` | 4,331,534 | `0f33f7f45ac828ef3d10ed8dbb8f2de5a16d57d6ea7c5a3ea9bd4d2bc6cca710` |
| `app/src/main/assets/quran_structure.json` | 313,432 | `f1c4dfa6209e594671c9fd431c52eb7f2a8bb5c6109bd661ef1b159dd1825731` |
| `app/src/main/assets/QURAN_META_LICENSE.txt` | 1,090 | `bae543d395b45f4ee9405e4c5acfa7b479d08ec756bde3ca2c41d0a59bf2f672` |

> [!NOTE]
> SHA-256 checksums prove **byte-level integrity against this Phase 0 baseline snapshot** only. They do **not** certify scholarly Qur'anic wording, orthography, translation accuracy, or licensing compliance.

---

## 2. Verification Status Summary (Every Sub-Dataset)

| Dataset / Field | Total Inspected | VERIFIED | PARTIALLY VERIFIED | UNVERIFIED | DISPUTED | REJECTED | Missing Refs | Attribution / License Concerns | Human Review |
|---|---:|---:|---:|---:|---:|---:|---:|---|---|
| `verses.json` — `ar` (Arabic text) | 6,236 ayahs | 0* | 6,234 | 0 | 2 | 0 | 0 | Tanzil CC BY 3.0 not shown offline in-app | Required (*hafiz* check + `95:1`/`97:1`) |
| `verses.json` — `words` (word-by-word) | 77,429 tokens | 0* | 77,418 | 0 | 1 | **10** | 0 | `@kmaslesa` v1.0.6 ISC notice not shown offline in-app | Required (fix 10 rejected + spot-check) |
| `verses.json` — `en` (Saheeh Int'l) | 6,236 ayahs | 0* | 4,623 | 1,613 | 0 | 0 | 1,613 (footnotes absent) | **No verified Saheeh Int'l license grant** | Required (legal + scholarly check) |
| `verses.json` — `context` (Surah themes) | 114 Surahs (6,236 copies) | 0 | 35 | 79 | 0 | 0 | 114 (no author/source) | Unattributed; UI toggle mislabels Tafsir as `"Surah-wide context"` | Required |
| `malayalam_translation.json` | 6,236 ayahs | 0* | 4,929 | 1,305 | 0 | **2** | 0 (1,305 footnotes ignored by UI) | Publisher/URL missing in-app; no metadata header inside JSON | Required (Malayalam scholar + upstream report) |
| `quran_structure.json` | 6,236 ayahs | 6,236 (structural only) | 0 | 0 | 0 | 0 | 0 | MIT license bundled (`QURAN_META_LICENSE.txt`), not surfaced in-app | Optional (ruku variance note verified) |

*\*Zero records marked scholarly `VERIFIED` because AI/automated scripts cannot certify sacred Qur'anic wording or translations without qualified human scholarly sign-off.*

---

## 3. Detailed Audit Findings — `verses.json`

### 3.1 Structural & Canonical Hafs Count Checks
- **Total records:** `6,236` (`unique_keys: 6,236`, `duplicate_keys: 0`).
- **Surah count:** `114`, **0 differences** against canonical Kufan/Hafs Surah ayah counts (`sum = 6,236`).
- **Fields present on all 6,236 records:** `ar`, `en`, `ref`, `words`, `surah`, `surahMeaning`, `ayah`, `context` (`0` empty fields).
- **Ref vs `ayah` consistency:** `0` mismatches.
- **Encoding hygiene:** `0` Private-Use Area (PUA) characters in `ar` or `words[].ar`; `0` HTML tags; `0` HTML entities; `0` mojibake/U+FFFD sequences.
- **Arabic orthographic markers preserved (Uthmani profile):**
  - Fatha (`U+064E`): 123,396 · Kasra (`U+0650`): 46,642 · Sukun (`U+0652`): 37,372 · Damma (`U+064F`): 37,320 · Shadda (`U+0651`): 23,016
  - Alef wasla (`U+0671`): 13,819 · Superscript alef (`U+0670`): 9,838 · Maddah above (`U+0653`): 5,376 · Small high rounded zero (`U+06DF`): 3,988
  - Small waw (`U+06E5`): 1,257 · Small yeh (`U+06E6`): 957 · Small high meem (`U+06E2`): 510 · Small low meem (`U+06ED`): 99 · Small high upright rectangular zero (`U+06E0`): 66 · Small high yeh (`U+06E7`): 38 · Small high seen (`U+06DC`): 2 · Small low seen (`U+06E3`): 1 · Stop/phonetic signs (`U+06EA`, `U+06EB`, `U+06EC`, `U+06E8`): 1 each.
- **Missing mushaf markers:** `0` prostration signs (`۩`) and `0` rub-el-hizb signs (`۞`) present in `verses.json`.

### 3.2 RELEASE BLOCKER — Bismillah Shadda Artifacts in `95:1` and `97:1` (`DISPUTED` in `ar`, `REJECTED` in `words`)
Across all 114 Surah openings (`s:1`):
- `1:1` (`Al-Fatihah`): Bismillah IS ayah 1 (`بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ`).
- `9:1` (`At-Tawbah`): No Bismillah (`بَرَآءَةٌ...`) — **correct**.
- **110 Surahs** (`2..114` excluding `9`, `95`, `97`): Prepend standard `بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ ` inside `ar` of ayah 1, **while omitting it from `words[]`** (causing the 110 token-count differences between `ar` and `" ".join(words[].ar)`). Neither Saheeh International `en` nor Malayalam `translation` includes Bismillah in ayahs `2:1..114:1` — creating a **script-vs-translation asymmetry** on 112 Surah openings.
- **`95:1` (`At-Tin`) & `97:1` (`Al-Qadr`)**: Opening word is **`بِّسْمِ`** (codepoints `U+0628 U+0651 U+0650...` — **shadda on baa**!), an upstream *idgham mutamathilayn* continuity artifact from `94:8` (`فَٱرْغَب`) and `96:19` (`وَٱقْتَرِب`). As standalone ayah 1 text, that shadda is **incorrect** (`DISPUTED` pending upstream correction & *hafiz* review).

### 3.3 RELEASE BLOCKER — Corrupted Word-by-Word Mappings (`REJECTED`: 10 tokens across 5 ayahs)
Total words inspected: **`77,429`** (`0` empty `ar`/`tr`/`en`, `0` PUA, `0` leading/trailing spaces). **6** word entries contain internal spaces (`" "`):

| Ayah | Index | Actual `ar` | Actual `tr` | Actual `en` | Status & Defect |
|---|---:|---|---|---|---|
| **`95:1`** | 0 | `بِّسْمِ` | `wal-tīni` | `By the fig` | **REJECTED** — Bismillah word mapped to "By the fig" |
| **`95:1`** | 1 | `ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ وَٱلتِّينِ وَٱلزَّيْتُونِ` | `wal-zaytūni` | `and the olive` | **REJECTED** — 5 Arabic words collapsed into "and the olive" |
| **`97:1`** | 0 | `بِّسْمِ` | `innā` | `Indeed, We` | **REJECTED** — Bismillah shifted onto verse 1 word 1 |
| **`97:1`** | 1 | `ٱللَّهِ` | `anzalnāhu` | `revealed it` | **REJECTED** — Shifted word mapping |
| **`97:1`** | 2 | `ٱلرَّحْمَٰنِ` | `fī` | `in` | **REJECTED** — Shifted word mapping |
| **`97:1`** | 3 | `ٱلرَّحِيمِ` | `laylati` | `(the) Night` | **REJECTED** — Shifted word mapping |
| **`97:1`** | 4 | `إِنَّآ أَنزَلْنَٰهُ فِى لَيْلَةِ ٱلْقَدْرِ` | `l-qadri` | `(of) Power` | **REJECTED** — Entire ayah collapsed into "(of) Power" |
| **`2:181`** | 12 | `سَمِيعٌ عَلِيمٌ` | `alimun` | `All-Knowing` | **REJECTED** — Merged two divine attributes; omits `samīʿun` / "All-Hearing" |
| **`8:6`** | 10 | `وَهُمْ يَنظُرُونَ` | `yanẓurūna` | `(were) looking` | **REJECTED** — Merged two tokens; omits `wa-hum` / "while they" |
| **`13:37`** | 18 | `وَلَا وَاقٍ` | `wāqin` | `defender` | **REJECTED** — Merged two tokens; omits `wa-lā` / "and not (any)" |
| `37:130` | 2 | `إِلْ يَاسِينَ` | `il yāsīna` | `Elijah` | `DISPUTED` (benign Uthmani two-part orthographic spelling of *Ilyāsīn*) |

**Impact:** These corrupted tokens appear in (a) the **Qur'an Reader** word-level transliteration (`VerseCatalog.kt:65`), (b) the **Live Wallpaper** word-by-word cards, and (c) the searchable **Dictionary**!

### 3.4 English Translation (`en` — Saheeh International)
- **Leading ayah numbers:** All **6,236 / 6,236** strings begin with `(N) ` (e.g., `(1) In the name of Allāh...`), duplicating the card reference header.
- **Orphaned footnote markers:** **1,613 ayahs** contain **1,904 `[N]` markers** (e.g., `[2]`, `[3]`, `[7]`, `[98]`, `[2017]`). **No footnote definitions exist anywhere in the repository or app.** Marked `UNVERIFIED` pending either footnote inclusion or clean edition handling + disclosure.
- **Romanized Surah-name inconsistency:** **69 of 114 Surahs** spell the Surah name differently between `surah` and `ref` (e.g., `Al-Fatihah` vs `Al-Faatiha`, `Al-Baqarah` vs `Al-Baqara`, `Ali 'Imran` vs `Aal-i-Imraan`, `An-Nur` vs `An-Noor`, `Al-Anbya` vs `Al-Anbiyaa`).

### 3.5 `context` Field (Surah Themes) & UI Label Contradiction
- Only **37 unique strings** across 114 Surahs:
  - **62 Surahs** share the identical boilerplate: `"a Makkan-revealed chapter about faith, guidance, and living with purpose"`.
  - **17 Surahs** share the identical boilerplate: `"a Madinan-revealed chapter about faith, guidance, and living with purpose"`.
  - **35 Surahs** have unique single-line descriptions (length 35–77 chars).
- **Zero** source/author attribution exists for `context`.
- **UI Mismatch Defect:** `MainActivity.kt:1094` labels the wallpaper toggle **`"Surah-wide context"`** (`show_context`), while `VerseWallpaperService.kt:565` actually renders **`ayah_tafsir_mukhtasar_en.json`** labeled **`"AYAH TAFSIR"`**!

---

## 4. Detailed Audit Findings — `malayalam_translation.json`

- **Source documented in `QURAN_DATA_SOURCES.md:6`:** QuranEnc Malayalam Translation — Abdul Hamid Haidar and Kunhi Muhammad, version **1.0.3** (via `quran-json`).
- **Structure & Alignment:** `114` chapters, `6,236` ayahs, `0` sequential ID errors, `0` missing/extra vs `verses.json`, `0` blank translations, `0` HTML tags/entities, `0` mojibake, `0` Latin words (≥3 letters).
- **Embedded Metadata Gap:** JSON contains only chapter `id`/`verses` and verse `id`/`translation`/`footnotes` — **no** embedded version, publisher, URL, or license metadata inside the file.
- **Hidden/Ignored Footnotes (`UNVERIFIED`: 1,305 ayahs):**
  - `1,305` verses contain a **non-empty `"footnotes"` field** inside `malayalam_translation.json`.
  - `1,293` verses display **1,447 inline `(N)` markers** in `translation` (e.g., `1:5 (1)`, `1:7 (2)(3)`, `2:255 (56)`).
  - **12 verses** (`26:19`, `38:6`, `41:37`, `71:26–28`, `72:1–6`) have non-empty `footnotes` with no inline `(N)` marker in `translation`.
  - All three app loaders (`MainActivity.kt:4385`, `VerseWallpaperService.kt:182`, `VerseWidgetProvider.kt:188`) **discard the `footnotes` field**, leaving orphaned `(N)` numbers visible to readers!
- **Arabic Script Inside Malayalam Translation (3 ayahs):**
  - `11:71`: `(عليه السلام)` — intentional honorific inside Malayalam text (check bidi rendering!).
  - **`15:68`** (`REJECTED` glyph defect): `...വഷളാക്കരുത്‌ز` — stray Arabic letter **`ز` (`U+0632`)** instead of period `.`.
  - **`26:15`** (`REJECTED` glyph defect): `...പോയിക്കൊള്ളുകز തീര്‍ച്ചയായും...` — stray Arabic letter **`ز` (`U+0632`)** instead of period `.`.
  - *Policy compliance:* Do **not** silently patch verbatim QuranEnc text locally; report upstream to QuranEnc and check for an updated version above `1.0.3`.
- **Bismillah Asymmetry:** `2:1..114:1` Malayalam translations omit Bismillah while `verses.json` prepends it to `ar`.

---

## 5. Detailed Audit Findings — `quran_structure.json`

- **Source:** `quran-meta` v7.0.0, Hafs edition (MIT license bundled at `app/src/main/assets/QURAN_META_LICENSE.txt`).
- **Records:** `6,236` (`0` missing, `0` extra vs `verses.json`, `0` invalid values, `0` non-monotonic transitions).
- **Division ranges verified continuous with zero gaps:**
  - `page`: `1..604` (604 unique)
  - `juz`: `1..30` (30 unique)
  - `hizb`: `1..60` (60 unique)
  - `ruku`: `1..556` (556 unique)
- **Landmark verification (12 spots checked):**

| Coordinate | Page | Juz | Hizb | Ruku |
|---|---:|---:|---:|---:|
| `1:1` | 1 | 1 | 1 | 1 |
| `2:1` | 2 | 1 | 1 | 2 |
| `2:142` | 22 | 2 | 3 | 18 |
| `2:253` | 42 | 3 | 5 | 34 |
| `2:255` (Ayat al-Kursi) | 42 | 3 | 5 | 35 |
| `3:93` | 62 | 4 | 7 | 51 |
| `4:24` | 82 | 5 | 9 | 65 |
| `18:1` | 293 | 15 | 30 | 252 |
| `36:1` | 440 | 22 | 44 | 381 |
| `67:1` | 562 | 29 | 57 | 496 |
| `78:1` | 582 | 30 | 59 | 518 |
| `114:6` | 604 | 30 | 60 | 556 |

- **Notes / Limitations:**
  - Ruku numbering (`556`) differs from Quran Foundation API (`558`); already transparently documented in `QURAN_DATA_SOURCES.md:9`.
  - No `rub-el-hizb` (240 quarters), `manzil` (7), or `sajda` (15) fields exist in `quran_structure.json`.
  - Mushaf pagination matches standard 604-page Madani Hafs layout landmarks checked above; full page-by-page verification against King Fahd Complex print edition remains a human-QA step for Phase 2+ Mushaf mode.

---

## 6. Required Remediations & Human Review

1. **P0 (Release Blocker):** Fix Bismillah shadda (`95:1`, `97:1`) and re-align `words[]` for `95:1`, `97:1`, `2:181`, `8:6`, and `13:37` from clean authoritative upstream sources (do NOT hand-patch sacred Arabic without *hafiz*/scholarly sign-off).
2. **P0 (Release Blocker):** Decide and standardize **Bismillah handling** for Surahs `2–114` (excl. `9`) — recommended: store ayah 1 Arabic **without** Bismillah and render a distinct Surah-opening Bismillah header in Reader/Wallpaper (matching `malayalam_translation.json` and Saheeh `en`).
3. **P1:** Surface bundled `malayalam_translation.json` `footnotes` in an expandable panel (or clearly inform users when hidden).
4. **P1:** Resolve orphaned `[N]` footnote markers in Saheeh International `en` and strip or format redundant leading `(N) ` ayah prefixes.
5. **P1:** Report `15:68` & `26:15` stray `ز` glyph to QuranEnc and check if a newer version than `1.0.3` exists.
6. **P2:** Normalize Surah-name spelling consistency between `surah` and `ref` (69 discrepancies).
7. **P2:** Rename wallpaper toggle `"Surah-wide context"` (`MainActivity.kt:1094`) to accurately reflect `"Ayah tafsir (English Mukhtasar)"`.
