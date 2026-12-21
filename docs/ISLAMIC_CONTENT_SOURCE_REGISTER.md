# Islamic Content Source & Licensing Register (Lens F)

**Audit Phase:** Phase 0 Read-Only Audit  
**Repository:** `C:\Users\afnna\.gemini\antigravity\scratch\ayah-on-unlock`  
**Branch:** `feature/ayah-on-unlock-redesign`  
**Audit Date:** 2026-12-21

> [!CAUTION]
> **Release-Blocking Licensing & Attribution Defect:**  
> `MainActivity.kt:3308–3344` (`buildAboutPage`) renders **only** one sentence crediting Saheeh International and QuranEnc Malayalam v1.0.3 (without URLs or license text) plus an **external GitHub link** (`QURAN_DATA_SOURCES.md`) that fails offline. **Required offline attribution notices for Tanzil (CC BY 3.0), Tafsir Center (CC BY 4.0), QSAC (CC BY 4.0), `@kmaslesa` (ISC), `quran-meta` (MIT), Noto Sans Malayalam (SIL OFL 1.1), and Adhan Java (MIT) are NOT displayed inside the app UI.**

---

## 1. Master Asset & Checksum Register (All 9 Bundled Data/Font/License Files)

All SHA-256 digests were computed directly from the repository working tree on 2026-12-21.

| # | Local Path | Size (bytes) | SHA-256 Digest | Content Type |
|---:|---|---:|---|---|
| 1 | `app/src/main/assets/verses.json` | 8,069,392 | `326e501e6a3dcdb5f5a1b6597eeda27580aa3abe8f82ebe2c6294acd0939aea7` | Arabic Qur'an + English translation + words + Surah contexts |
| 2 | `app/src/main/assets/malayalam_translation.json` | 4,331,534 | `0f33f7f45ac828ef3d10ed8dbb8f2de5a16d57d6ea7c5a3ea9bd4d2bc6cca710` | Malayalam translation + 1,305 footnotes |
| 3 | `app/src/main/assets/ayah_tafsir_mukhtasar_en.json` | 1,805,444 | `33877926a112a537121b854f1dcb11f30db12fc2273f06e3d80085ee98d7be07` | English Al-Mukhtasar commentary |
| 4 | `app/src/main/assets/quran_structure.json` | 313,432 | `f1c4dfa6209e594671c9fd431c52eb7f2a8bb5c6109bd661ef1b159dd1825731` | Mushaf page / juz / hizb / ruku index |
| 5 | `app/src/main/assets/ayah_topics.json` | 69,902 | `4465a27e78183f0d5b9b2838d7a5827cbc02b7df8b3ff77ab009ffe10d2f797b` | Thematic topic tags (2,341 ayahs) |
| 6 | `app/src/main/assets/dua_catalog.json` | 13,066 | `6b6eb1ccb9d66051af168b0711ec00f248abd7602afffd57132523916ae250ad` | 18 occasion-based Duas |
| 7 | `app/src/main/assets/NotoSansMalayalam-OFL.txt` | 4,477 | `0d0abde5698b27f3967b287af790721260f1776f89a02fb2f08ee88ffa90858f` | Font license notice |
| 8 | `app/src/main/assets/QURAN_META_LICENSE.txt` | 1,090 | `bae543d395b45f4ee9405e4c5acfa7b479d08ec756bde3ca2c41d0a59bf2f672` | `quran-meta` MIT license notice |
| 9 | `app/src/main/res/font/noto_sans_malayalam.ttf` | 504,204 | `312e0e7c3cc15fa09eb42a8f749eeb246b593ed420e3c81aafe8d910c3a6fb56` | Bundled Malayalam variable font |

> [!NOTE]
> **Checksum Limitation:** SHA-256 digests guarantee **integrity relative to this Phase 0 snapshot** (detecting accidental mutation/corruption). They do **not** establish upstream scholarly authenticity, original publisher authorization, or legal license validity.

---

## 2. Provenance, Licensing & Attribution Compliance Matrix

| Content / Dependency | Upstream Source & Version | License / Terms | Bundled Notice File? | Shown Offline In-App? | Compliance Status & Concerns |
|---|---|---|---|---|---|
| **Arabic Qur'an text** (`verses.json` `ar`) | `risan/quran-json` (`quran-json.risanb.com`), carrying **Tanzil** attribution | **CC BY 3.0** (per `QURAN_DATA_SOURCES.md:5`) | No standalone Tanzil license file | **NO** | **NON-COMPLIANT (P0)** — Add Tanzil CC BY 3.0 credit, license link, and note on any modifications/formatting offline in `About`. Also verify exact Tanzil text edition/version (`uthmani`, exact release date). |
| **English translation** (`verses.json` `en`) | **Saheeh International**, distributed via `risan/quran-json` | **UNKNOWN / UNVERIFIED** *(not explicitly documented in `QURAN_DATA_SOURCES.md`!)* | **NO** | Partial name only (`MainActivity.kt:3312`) | **LEGAL BLOCKER (P0)** — Verify written redistribution rights / copyright terms of Saheeh International (Abul-Qasim Publishing House / Dar Abul-Qasim) or replace with an unambiguously open-licensed translation if permission cannot be verified. |
| **Malayalam translation** (`malayalam_translation.json`) | **QuranEnc** — Abdul Hamid Haidar & Kunhi Muhammad, **v1.0.3** (via `quran-json`) | **QuranEnc republication conditions** (verbatim, credit publisher & `quranenc.com`, state version, preserve source transcript, keep current, report notes, no inappropriate ads) | No embedded version metadata inside JSON | Partial (`MainActivity.kt:3312` credits names + v1.0.3; **missing `quranenc.com` URL & footnote access**) | **PARTIAL / REVIEW (P1)** — Add `quranenc.com` link + publisher notice offline; check for newer edition than `1.0.3`; report `15:68` & `26:15` stray `ز`; verify whether omitting `footnotes` display satisfies "preserve source transcript information". |
| **Word-by-word glosses & transliterations** (`verses.json` `words[]`) | `@kmaslesa/holy-quran-word-by-word-full-data`, **v1.0.6** (npm) | **ISC License** | **NO** | **NO** | **NON-COMPLIANT (P0)** — Bundle ISC copyright & permission notice and display offline in `About`. Also clarify data provenance behind the npm package! |
| **Qur'an Surah contexts** (`verses.json` `context`) | Undocumented (appears bundled with `verses.json` generator) | **UNKNOWN / UNVERIFIED** | **NO** | **NO** | **UNVERIFIED (P1)** — No author, source, or license declared anywhere in repo. 79/114 Surahs share boilerplate copy. |
| **Qur'an divisions** (`quran_structure.json`) | `quran-center/quran-meta`, **v7.0.0**, Hafs | **MIT License** | **Yes** (`QURAN_META_LICENSE.txt`) | **NO** | **PARTIAL (P1)** — License file is bundled (good), surface in `About → Sources & Licenses`. |
| **Ayah topic tags** (`ayah_topics.json`) | `dev-ahmadbilal/quran-semantic-annotation-corpus` (**QSAC**), accessed `2026-11-29` | **CC BY 4.0** | **NO** | **NO** | **NON-COMPLIANT (P0)** — Add required QSAC attribution, author name (Ahmad Bilal), CC BY 4.0 link, and modification notice (subset of 2,341 ayahs grouped into 5 categories) offline in `About`. |
| **English Ayah Tafsir** (`ayah_tafsir_mukhtasar_en.json`) | **Tafsir Center for Quranic Studies** (`tafsir.net`), `tafsircenter/tafsir-mcp` / HF dataset (`mukhtasar_en`) | **CC BY 4.0** | **NO** | **NO** | **NON-COMPLIANT (P0)** — Required attribution `"Tafsir Center for Quranic Studies (https://tafsir.net)"`, CC BY 4.0 link, and indication of plain-text extraction missing in-app! Also add reproducible extraction manifest linking to provider DB SHA-256 (`10e61f61...cc27`). |
| **Occasion-based Duas** (`dua_catalog.json`) | Custom compilation linking `sunnah.com` (15), `quran.com` (2), `dorar.net` (1) | **UNKNOWN / UNVERIFIED** (translations/notes lack authorship & license declaration) | **NO** | Per-entry source link only | **UNVERIFIED (P1)** — Document who authored/translated/reviewed the 18 English meanings & notes and verify terms of use for excerpts copied from `sunnah.com` / `dorar.net`. |
| **Malayalam font** (`noto_sans_malayalam.ttf`) | Google Fonts — **Noto Sans Malayalam** (The Noto Project Authors, 2022) | **SIL OFL 1.1** | **Yes** (`NotoSansMalayalam-OFL.txt`) | **NO** | **PARTIAL (P1)** — License file is bundled (good); surface copyright/OFL notice in `About → Open-Source Licenses`. |
| **Prayer & Qibla library** (`com.batoulapps.adhan:adhan:1.2.1`) | Batoul Apps — Adhan Java, **v1.2.1** (Maven Central) | **MIT License** | **NO** | **NO** | **NON-COMPLIANT (P1)** — Not listed in `QURAN_DATA_SOURCES.md` at all! Add to both `QURAN_DATA_SOURCES.md` and offline `About → Open-Source Licenses`. |
| **Android Icons & UI** (`design/icon-system.svg`, `res/drawable/*.xml`) | Custom project artwork | Project repository (note: **no top-level `LICENSE` file in repo!**) | **NO** | N/A | **GAP (P2)** — Repo lacks a root `LICENSE` file clarifying app source-code license vs bundled third-party religious dataset licenses. |

---

## 3. Repository Documentation Consistency Check

| Check | Result |
|---|---|
| `QURAN_DATA_SOURCES.md` exists and matches bundled assets | Yes — lists 7 asset items accurately, **except** omits (a) Adhan Java 1.2.1, (b) Saheeh International copyright/license terms, (c) `verses.json` orphaned `[N]` footnotes & `95:1`/`97:1` Bismillah shadda/word misalignment, (d) `malayalam_translation.json` contains a populated `footnotes` field (`1,305` verses) ignored by app, (e) `dua_catalog.json` translation authorship. |
| `design/TAFSIR_SOURCE_RESEARCH.md` consistency | Consistent with `QURAN_DATA_SOURCES.md`; explicitly rejected QUL English Al-Mukhtasar due to missing copyright info (commendable!). |
| Top-level `LICENSE` file | **Missing.** |
| Reproducible data-build scripts in repo | **Missing** — no script generates `verses.json`, `quran_structure.json`, `ayah_topics.json`, or `ayah_tafsir_mukhtasar_en.json`, preventing independent rebuild/audit against upstream hashes. |

---

## 4. Recommended Offline `About → Sources & Licenses` Structure (Phase 1)

1. **Qur'an Text & Translations** — Tanzil (CC BY 3.0), Saheeh International (pending legal check), QuranEnc Malayalam v1.0.3 (`quranenc.com`, full publisher credit).
2. **Word-by-Word & Commentary** — `@kmaslesa` v1.0.6 (ISC), Tafsir Center for Quranic Studies (`tafsir.net`, CC BY 4.0 + modification note), QSAC by Ahmad Bilal (CC BY 4.0 + subset/grouping note).
3. **Supplications & References** — `dua_catalog.json` compilation notice + link-out note (`sunnah.com`, `quran.com`, `dorar.net`).
4. **Metadata, Calculation & Fonts** — `quran-meta` v7.0.0 (MIT), Adhan Java v1.2.1 (MIT), Noto Sans Malayalam (SIL OFL 1.1).
5. **View Bundled License Texts Offline** — Open `QURAN_META_LICENSE.txt`, `NotoSansMalayalam-OFL.txt`, and newly added CC BY 3.0 / CC BY 4.0 / ISC / MIT texts directly from `assets/` with zero internet required.
