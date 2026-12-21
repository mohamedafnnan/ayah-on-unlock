# Hadith Verification Report (Lens B)

**Audit Phase:** Phase 0 Read-Only Audit  
**Scope:** All Hadith citations and references across `app/src/main/assets/dua_catalog.json` (15 Hadith entries + 1 combined Qur'an/Hadith entry), `app/src/main/assets/ayah_tafsir_mukhtasar_en.json` (14 entries mentioning Hadith/narration terms), and `app/src/main/assets/verses.json` `context` field.  
**Audit Date:** 2026-12-21  
**Offline Constraint:** No live network requests were made to `sunnah.com`, `dorar.net`, or `quran.com` during this Phase 0 read-only audit.

> [!IMPORTANT]
> **Scholarly Boundary Notice:** Neither automated scripts nor AI reviewers can certify *isnad* chains, narrator reliability (*jarh wa ta'dil*), text variants (*riwayat*), or final authenticity grades (*sahih*, *hasan*, *da'if*). All statuses below distinguish **bundled reference/metadata completeness** from **scholarly grading/consensus**. Every Hadith entry requires qualified human Hadith-scholar review against primary Arabic editions prior to production certification.

---

## 1. Dataset-Level Verification Summary

| Location | Total Hadith Items Inspected | VERIFIED | PARTIALLY VERIFIED | UNVERIFIED | DISPUTED | REJECTED | Missing Refs | Attribution / Link Concerns | Human Review |
|---|---:|---:|---:|---:|---:|---:|---:|---|---|
| `dua_catalog.json` (Hadith-sourced entries, incl. `journey`) | **16** *(2 others are Qur'an-only)* | 0 | 11 | 4 | 1 | 0 | 0 | `journey` links secondary `riyadussalihin:972`; `sneeze` links `dorar.net`; `before_meal` & `journey` lack transliteration; `after_meal` lacks notes | Required for all 16 |
| `ayah_tafsir_mukhtasar_en.json` (Hadith/narration keyword hits) | **14** | 0 | 0 | 14 | 0 | 0 | 14 (no primary hadith numbers cited) | Commentary references narrations implicitly without citation numbers | Required (Tafsir/Hadith reviewer) |
| `verses.json` — `context` (keyword scan) | 0 explicit Hadith citations *(79 Surahs use generic boilerplate)* | — | — | — | — | — | — | Not Hadith content; broad Surah themes | None for Hadith |

*(Note: See `DUA_VERIFICATION_REPORT.md` for the full 18-entry table combining both the 16 Hadith-sourced entries and 2 Qur'an-only entries `enter_home` & `distress`.)*

---

## 2. Entry-by-Entry Audit — Hadith Entries in `dua_catalog.json`

| ID | Category | Cited Reference | URL Domain | Bundled Grading / Status String | Reference Status | Grading / Consensus Status | Internal Status | Key Findings & Human Review Items |
|---|---|---|---|---|---|---|---|---|
| `waking` | Daily routine | Sahih al-Bukhari 6312 (Book 80, Hadith 9) | `sunnah.com` | Reported in Sahih al-Bukhari. | Present | Collection-level Sahih | `PARTIALLY VERIFIED` | Verify live URL & Arabic diacritics vs primary edition. |
| `sleep` | Daily routine | Sahih al-Bukhari 6324 (Book 80, Hadith 21) | `sunnah.com` | Sahih al-Bukhari (Sahih collection). | Present | Collection-level Sahih | `PARTIALLY VERIFIED` | Good note distinguishing bedtime vs waking phrase. |
| `bathroom_enter` | Daily routine | Sahih al-Bukhari 142 (Book 4, Hadith 8) | `sunnah.com` | Sahih al-Bukhari; graded authentic as part of Sahih al-Bukhari. | Present | Collection-level Sahih | `PARTIALLY VERIFIED` | Confirm variant wording (`الْخُبُثِ` vowel) with scholar. |
| `bathroom_exit` | Daily routine | Sunan Abi Dawud 30 (Book 1, Hadith 30) | `sunnah.com` | Hadith graded Sahih by Al-Albani on the source page. | Present | Single-grader cited (Al-Albani) | `PARTIALLY VERIFIED` | Non-Sahihayn collection; recommend adding classical grading / scholarly consensus note. |
| `ablution` | Daily routine | Sahih Muslim 234a (Book 2, Hadith 20) | `sunnah.com` | Reported in Sahih Muslim; authenticated by its inclusion in Sahih Muslim. | Present | Collection-level Sahih | `PARTIALLY VERIFIED` | Good note disclosing shorter wording; **transliteration lacks diacritics** (plain Latin). |
| `before_meal` | Daily routine | Sahih al-Bukhari 5376 (Book 70, Hadith 4) | `sunnah.com` | Reported in Sahih al-Bukhari. | Present | Collection-level Sahih | **`UNVERIFIED`** | **Missing `transliteration`**. Good honesty note: command (`سَمِّ اللَّهَ`) to mention Allah's name, not a standalone prescribed formula. |
| `after_meal` | Daily routine | Sunan Ibn Majah 3285 (Book 29, Hadith 35) | `sunnah.com` | Hasan (graded by Darussalam). | Present | Single-grader cited (Darussalam) | **`UNVERIFIED`** | **Missing `notes`**. Also cross-check *isnad* across *Tirmidhi 3458* / *Abu Dawud 4023* variants with human Hadith scholar. |
| `leave_home` | Home | Sunan Abi Dawud 5094 (Book 43, Hadith 322; English numbering 5075) | `sunnah.com` | Graded Sahih by Al-Albani on the source page. | Present (dual numbering disclosed!) | Single-grader cited (Al-Albani) | `PARTIALLY VERIFIED` | Good numbering note (`5094` / `5075`). **Transliteration uses ASCII `'`** instead of academic diacritics. |
| `enter_mosque` | Mosque | Sahih Muslim 713a (Book 6, Hadith 82) | `sunnah.com` | Reported in Sahih Muslim; included in the Sahih collection. | Present | Collection-level Sahih | `PARTIALLY VERIFIED` | Good note separating enter vs leave phrases. |
| `leave_mosque` | Mosque | Sahih Muslim 713a (Book 6, Hadith 82) | `sunnah.com` | Reported in Sahih Muslim. | Present | Collection-level Sahih | `PARTIALLY VERIFIED` | Verify whether *salawat* prefix appears in parallel narrations for context note. |
| `journey` | Travel | Sahih Muslim 1342 (Book 15, Hadith 479); Riyad as-Salihin 972 | `sunnah.com` (`riyadussalihin:972`) | Reported in Sahih Muslim; Riyad as-Salihin 972 attributes the narration to Muslim. | Secondary link | Collection-level Sahih (via primary claim) | **`UNVERIFIED`** | **Missing `transliteration`**. **Links secondary compilation** `riyadussalihin:972` instead of primary `muslim:1342`. Quotes Q 43:13–14 with **7 codepoint diffs** vs `verses.json` Uthmani text and Arabic comma `،`. |
| `return_journey` | Travel | Sahih Muslim 1345a, Book 15, Hadith 484 | `sunnah.com` | Sahih Muslim (Ṣaḥīḥ collection). | Present | Collection-level Sahih | `PARTIALLY VERIFIED` | Minor punctuation inconsistency (`comma` instead of parentheses). |
| `visit_sick` | Wellbeing | Sahih al-Bukhari 5656 (Book 75, Hadith 16) | `sunnah.com` | Reported in Sahih al-Bukhari, a Sahih collection. | Present | Collection-level Sahih | `PARTIALLY VERIFIED` | Clear, accurate note. |
| `rain` | Everyday moments | Sunan an-Nasa'i 1523 (Book 17, Hadith 20) | `sunnah.com` | Hadith graded Sahih (Darussalam) on the cited source. | Present | Single-grader cited (Darussalam) | `PARTIALLY VERIFIED` | Non-Sahihayn; recommend noting parallel *Bukhari 1032* wording context (`اللَّهُمَّ صَيِّبًا نَافِعًا`). |
| `sneeze` | Everyday moments | Sahih al-Bukhari 6224 (Book 78, Hadith 248) | **`dorar.net`** | Reported in Sahih al-Bukhari; the hadith is in the authentic collection. | External mismatch | Collection-level Sahih | **`UNVERIFIED`** | **URL domain inconsistency**: links `https://dorar.net/h/8MqekQMv?osoul=1` instead of `sunnah.com/bukhari:6224`; verify live redirect & wording match. |
| `break_fast` | Fasting | Sunan Abi Dawud 2357 (Book 14, Hadith 45) | `sunnah.com` | Graded Hasan (Al-Albani) on Sunnah.com. | Present | **Scholarly grading variance** | **`DISPUTED`** | Al-Albani grades *Hasan*, while classical/modern Hadith critics differ regarding its *isnad* (requires human scholarly note disclosing grading variance; **not** rejected). Uses ASCII `'` transliteration. |

---

## 3. Systemic Findings Across Hadith Metadata

1. **Free-Text Conflation of Reference vs Grading:** The JSON schema has a single free-text `status` field combining inconsistent phrasings (`"Reported in Sahih al-Bukhari."`, `"Sahih Muslim (Ṣaḥīḥ collection)."`, `"Hadith graded Sahih by Al-Albani on the source page."`). Per `ISLAMIC_AUTHENTICITY_POLICY.md`, split this into structured fields: `reference_status`, `collection`, `primary_number`, `book_number`, `hadith_number`, `english_numbering`, `grading_status`, `grader_name`, `grading_variance_note`.
2. **No Narrator (*Sahabi*) Attribution:** None of the 16 entries record the Companion narrator (e.g., *Hudhayfah ibn al-Yaman*, *Anas ibn Malik*, *Ibn 'Umar*). Adding narrator attribution improves scholarly traceability.
3. **Edition / Numbering Ambiguities:** Only `leave_home` (Abu Dawud `5094` / English `5075`) discloses dual Arabic/English numbering. Other Sunan entries (`abudawud:30`, `abudawud:2357`, `ibnmajah:3285`, `nasai:1523`) should record exact numbering edition (e.g., Darussalam vs `Sunnah.com`).
4. **No In-App Hadith Source/Translation Attribution:** `dua_catalog.json` does not state who authored/verified the English translations and notes.
5. **No Unsupported Reward Claims:** Automated scan confirmed **zero** fabricated reward/virtue claims (*"recite X times for Y forgiveness"*) across all 16 entries.

---

## 4. Hadith References Mentioned Inside `ayah_tafsir_mukhtasar_en.json`

Regex scan (`\b(hadith|bukhari|muslim|tirmidhi|abu dawud|ibn majah|authentic|narrated)\b`, case-insensitive) identified **14 ayahs** in the bundled English Al-Mukhtasar commentary that reference Prophetic narrations/Hadith terminology without primary citation numbers (sample keys: `2:112`, `2:178`, `2:221`, `3:113`, `4:15`, `4:93`, `5:106`, `9:56`). All **14** are marked `UNVERIFIED` pending human scholarly review of the upstream Tafsir Center edition (see `TAFSIR_VERIFICATION_REPORT.md`).

---

## 5. Required Human Scholarly Review Actions

- **Priority 1:** Live-verify all 16 URLs (especially `dorar.net/h/8MqekQMv?osoul=1` and `riyadussalihin:972` → replace with primary `muslim:1342` if confirmed exact wording match).
- **Priority 1:** Qualified Hadith reviewer checks `break_fast` (Abu Dawud 2357), `after_meal` (Ibn Majah 3285), `bathroom_exit` (Abu Dawud 30), `leave_home` (Abu Dawud 5094), and `rain` (Nasa'i 1523) for grading-variance disclosure.
- **Priority 2:** Add missing `transliteration` to `before_meal` and `journey`, missing `notes` to `after_meal`, and unify transliteration conventions.
- **Priority 2:** Split `status` field into structured reference vs grading fields.
