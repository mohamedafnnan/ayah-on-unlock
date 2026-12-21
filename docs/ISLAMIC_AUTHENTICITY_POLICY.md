# Islamic Authenticity Policy

**Project:** Ayah on Unlock  
**Audit Phase:** Phase 0 (Read-Only Baseline Audit)  
**Branch:** `feature/ayah-on-unlock-redesign`  
**Audit Date:** 2026-12-21  
**Policy Owner:** Project Maintainer + Qualified Human Scholarly Reviewer (to be appointed prior to production release)

> [!IMPORTANT]
> This policy governs all Qur'anic text, translations, word-by-word glosses, transliterations, Hadith citations, Tafsir commentary, Duas/Dhikr, thematic topic classifications, reflections, gamification framing, prayer calculations, Qibla guidance, and Hijri calendar statements shipped in **Ayah on Unlock**. Automated scripts and AI agents **never** certify religious authenticity, narrator reliability (*'ilm al-rijal*), *isnad* chains, Qur'anic wording/orthography, Tafsir correctness, or *fiqh* rulings.

---

## 1. Core Principles (Non-Negotiable)

1. **Source Primacy & Verbatim Preservation**
   - Sacred Arabic text (Qur'an) must never be edited, trimmed, paraphrased, or normalized to remove diacritics (*tashkil*), *alif wasla* (`ٱ`), dagger alif (`ٰ`), or Uthmani marks in canonical storage or integrity checks.
   - If a dataset uses *Imla'i* spelling (e.g., certain Hadith or supplication texts), the orthographic convention must be explicitly declared and never silently conflated with Uthmani mushaf text.
   - Translations (English Saheeh International, Malayalam QuranEnc v1.0.3) must preserve verbatim source wording and disclose any edition/version details and omitted footnote bodies.

2. **Separation of Reference Verification from Grading & Consensus**
   - **Reference verification** asks: *Does the cited book, chapter, Surah:ayah, or external URL correspond accurately to the quoted text?*
   - **Grading / Consensus status** asks: *What do recognized qualified scholars say about the authenticity (*sahih*, *hasan*, *da'if*, *mawdu'*) or *fiqh* ruling/consensus of this item?*
   - These two dimensions must **never** be merged into a single vague string (e.g., `"Reported in Sahih al-Bukhari"` vs `"Graded Hasan by Darussalam"`).

3. **No Unsupported Virtue, Reward, or *Fada'il* Claims**
   - The app must never fabricate or present unverified claims of spiritual reward (*ajr/thawab*, *hasanat*), guaranteed forgiveness, or specific recitation virtues (e.g., *"whoever recites this Surah receives X"*).
   - App-level gamification (XP, Reading Level, Daily Quest, Streak, Badges such as `First light`, `3-day spark`, `Week warrior` in `MainActivity.kt:820–922`) must explicitly remain **local reading-habit telemetry** (`10 XP` per distinct ayah marked read) and never imply spiritual acceptance, merit, or religious obligation.

4. **Mandatory Attribution & License Compliance Offline**
   - Required attributions and open-license notices (CC BY 4.0, CC BY 3.0, MIT, ISC, SIL OFL 1.1, QuranEnc republication terms) must be visible **inside the app offline** (e.g., `More → About → Sources & Licenses`), not solely via an external GitHub URL (`MainActivity.kt:3340`).

5. **Fiqh Neutrality & Madhhab Transparency**
   - Prayer time calculations, Asr shadow-ratio options, high-latitude rules, Qibla bearing, and Hijri date estimates must clearly disclose the underlying mathematical/astronomical model, applicable *madhhab* alignment, and that local mosque timetables and moon-sighting decisions remain authoritative.

6. **Checksum Limits**
   - Cryptographic hashes (SHA-256) prove **byte-level integrity against a baseline snapshot**. They detect accidental corruption or tampering during builds/updates, **not** scholarly authenticity, translation accuracy, or legal license validity.

---

## 2. Internal Verification Status Taxonomy

Every religious content record in Ayah on Unlock must use one of five standardized internal statuses:

| Status | Meaning | Permitted in Release? |
|---|---|---|
| **`VERIFIED`** | Structural/technical invariants verified against a documented primary baseline **and** (where scholarly content is concerned) signed off by a qualified human reviewer with matching attribution and license. | Yes |
| **`PARTIALLY VERIFIED`** | Structurally intact and traceable to a known source snapshot, but **missing** independent human scholarly sign-off, live primary-source verification, complete metadata, or full in-app licensing disclosure. | Conditional (non-blocking only with explicit disclosures and reviewer sign-off plan) |
| **`UNVERIFIED`** | Missing key metadata (e.g., transliteration, footnote text, author/license, or exact source link), boilerplate/unattributed copy, orphaned footnote markers, or unverified orthographic discrepancy. | **No** for core sacred text / broken references; requires remediation or clear temporary disclaimer |
| **`DISPUTED`** | Subject to documented variation in scholarly grading, *fiqh* opinion, edition numbering, calendar/moon-sighting convention, or standalone orthographic artifact. Must present neutral disclosure. | Yes **only** with neutral scholarly context / source attribution |
| **`REJECTED`** | Confirmed corrupted mapping, wrong word-to-meaning alignment, stray/garbled glyph, fabricated/mislabeled attribution, or unapproved license. Must be quarantined/fixed before release. | **NO — Release Blocker** |

---

## 3. Content-Category Rules

### 3.1 Qur'an Text & Metadata (Lens A)
- Canonical reference standard: Hafs 'an 'Asim, 114 Surahs, 6,236 ayahs (`quran_structure.json` from `quran-meta 7.0.0`).
- **Bismillah Policy:** Clearly separate Surah-opening Bismillah display from ayah 1 textual content for Surahs 2–114 (excluding Surah 9). Never retain inter-Surah *tajwid* assimilation artifacts (e.g., shadda on `بِّسْمِ` in `95:1`, `97:1`) in standalone ayah strings or word-by-word tokens.
- **Word-by-Word Integrity:** Every entry in `words[]` must correspond 1-to-1 to an Arabic word token, transliteration, and English gloss. Merged multi-word tokens or Bismillah-shifted indices are **release-blocking defects**.
- **Division Metadata:** State the source edition (`quran-meta 7.0.0`, Hafs) and disclose convention variance (e.g., 556 rukus vs 558 in Quran Foundation API).

### 3.2 Hadith (Lens B)
- Every Hadith must store structured fields: `collection`, `primary_number`, `book_hadith_number`, `edition_numbering_note` (e.g., Darussalam vs Arabic numbering), `arabic_text`, `translation`, `reference_status`, `grading_status`, `grader_or_source`, `primary_url`, and `context_note`.
- Do not present instructional commands (e.g., Sahih al-Bukhari 5376, "mention Allah's name") as verbatim fixed formulas unless the narration specifies one.
- Secondary compilations (e.g., *Riyad as-Salihin*) must cite and link to the primary collection (*Sahih Muslim 1342*) wherever available.

### 3.3 Tafsir & Scholarly Commentary (Lens C)
- Never label Surah-level theme boilerplate (`verses.json` `context`) as Tafsir, *asbab al-nuzul*, or ayah-specific commentary.
- Label Tafsir clearly with source name, author/institution, license, and language (e.g., *"English Al-Mukhtasar — Tafsir Center for Quranic Studies (tafsir.net), CC BY 4.0"*).
- Disclose when commentary spans multiple consecutive ayahs or ends mid-sentence as a continuation (`1:6`, `3:165`, etc.).
- Render inline Arabic terms inside English commentary with proper bidirectional isolation.

### 3.4 Duas, Dhikr, Topics & Reflections (Lens D)
- Distinguish **Qur'anic supplications**, **Prophetic/Hadith supplications**, and **general remembrance/reflections**.
- Maintain one consistent transliteration standard across all entries (avoid mixing academic diacritics, ASCII `'`, and unmarked text).
- **Topic Classifications:** Clearly state that QSAC topic tags are AI-assisted, human-reviewed browsing suggestions — **not** Tafsir or authoritative theology. Review sensitive intersections (e.g., `Divine Punishment` appearing inside `Reminders & reflection`, `Hope & confidence in Allah`, or `Love & compassion`).

### 3.5 Fiqh, Prayer Times, Qibla & Hijri Calendar (Lens E)
- **Asr Madhhab Disclosure:** Clarify that the earlier 1× shadow rule (`Madhab.SHAFI`) applies to **Shafi'i, Maliki, and Hanbali** schools, whereas the 2× shadow rule (`Madhab.HANAFI`) applies to the **Hanafi** school.
- **Prayer Calculation Transparency:** Document the Fajr/Isha twilight angles for each `CalculationMethod` and explain that `±30 min` manual offsets and inexact Android alarms mean reminders are best-effort.
- **Qibla Transparency:** Disclose the Kaaba coordinate precision (`21.4225, 39.8262` in `QiblaCompassView.kt:15–16`), magnetic declination usage (`GeomagneticField`), and sensor calibration caveats.
- **Hijri Calendar Transparency:** Explicitly disclose `islamic-umalqura` ICU calculation as an **offline estimate**, note that the Islamic day traditionally begins at **Maghrib** (whereas ICU date flips at midnight), and label community-specific observances neutrally (as already done for `12 Rabi al-Awwal` in `MainActivity.kt:1792,1896`).

### 3.6 Provenance, Privacy & Licensing (Lens F)
- Maintain an up-to-date `ISLAMIC_CONTENT_SOURCE_REGISTER.md` recording upstream URL, version, snapshot date, SHA-256 hash, license identifier, redistribution conditions, and in-app attribution location.
- No third-party copyrighted translation may ship without documented permission or verified open license.

---

## 4. Mandatory Release Gate & Human Scholarly Review Workflow

Before any **production** release (beyond personal debug testing), the following must occur:

1. **Zero `REJECTED` defects** in Qur'an Arabic text, word-by-word tokens, translations, Tafsir, or Duas.
2. **All orphaned footnote references resolved** — either display bundled footnote texts (`malayalam_translation.json` already contains 1,305 non-empty `footnotes` entries!) or clearly disclose/link source editions.
3. **All required attributions and licenses rendered offline** inside `More → About → Sources & Licenses`.
4. **Human Scholarly Review Sign-Off:**
   - Qualified *hafiz*/Arabic specialist reviews Surah-opening Bismillah handling (`95:1`, `97:1`, and 110 other Surah 2–114 openings) and Uthmani rendering.
   - Qualified Hadith reviewer verifies all 15 Hadith entries in `dua_catalog.json` (plus `after_meal`, `break_fast`, `bathroom_exit`, `leave_home`, `journey`, `sneeze`) against primary Arabic editions.
   - Qualified Malayalam Islamic reviewer verifies QuranEnc v1.0.3 snapshot notes (`15:68`, `26:15` stray `ز`, `11:71` inline Arabic).
   - Qualified Tafsir reviewer checks flagged entries in `ayah_tafsir_mukhtasar_en.json` (14 hadith mentions, 1 dispute mention, `1:7` polemical phrasing, 26 mid-sentence continuations).
   - Legal/license check confirms **Saheeh International** redistribution terms and **QuranEnc** republication checklist.

---

## 5. Reporting & Issue Escalation

- Users can report possible text, translation, source, or topic-tag issues locally via the app's issue-report share sheet (`MainActivity.kt:4362–4377`) without transmitting data automatically.
- All confirmed upstream data errors must be documented in the repo, reported to the upstream maintainer, and tracked with a regression test in `RELIGIOUS_DATA_INTEGRITY_TESTS.md`.
