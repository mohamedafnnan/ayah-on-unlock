# Feature Audit & Product Roadmap — Ayah on Unlock

**Audit scope:** Phase 0 READ-ONLY feature audit of `feature/ayah-on-unlock-redesign` *(historical baseline; see Wave 3 update banner immediately below for implemented status as of 2026-12-22)*  
**Repository:** `ayah-on-unlock` (`com.example.verses`, `versionName = "1.0"`, `minSdk = 26`, `targetSdk = 34`, `compileSdk = 34`)  
**Dependencies audited (Phase 0 baseline):** `com.batoulapps.adhan:adhan:1.2.1` *(Waves 1–3 added `androidx.core:core-ktx:1.13.1`, `androidx.media3:media3-exoplayer:1.4.1`, and `androidx.media3:media3-session:1.4.1`)*  

> [!IMPORTANT]
> **Waves 1–3 Implementation Update (2026-12-22):** Most high-priority gaps identified in this Phase 0 audit have now been implemented on `feature/ayah-on-unlock-redesign`: unified 4-tab IA + 4 theme palettes (`DesignTokens.kt`), async shared `QuranDataRepository`, SQLite `UserDataStore`, `NavigationBackStack`, Backup v2 (`BackupManager.kt`), dead `VerseService.kt`/`BootReceiver.kt` removed, all 5 dead wallpaper toggles wired + Tafsir overflow + `isPreview()` guard + `verse_widget_style`, `PrayerWidgetProvider` SP fix, DND/channel fixes, Reader 3 modes (Comfortable / 604-page Mushaf / Focus) + Tafsir/WBW/Malayalam footnotes panels, background share-card rendering, **Media3 Surah-level audio + user-initiated download manager** (`AudioPlaybackService`, `AudioDownloadManager`), **SM-2 Memorization (Hifz)** (`SpacedRepetitionEngine`, `MemorizationController`), Daily Ayah/Reflection + `hide_gamification`, Dictionary flashcards, Duas source/category cleanup, Topics debounce + punishment-only filter, **40/40 JVM unit tests**, **0 lint errors**, and **R8 release shrinking (`4,765,867` B — 56.3% smaller)**.
> **Still pending:** P0 human scholarly & licensing sign-off (`P0-1`, `P0-2`, `P0-4`, `P0-5`, reciter streaming terms), verified ayah-level timestamps (not fabricated), `res/values-ml/` resource migration, physical-device / TalkBack QA, and user-owned release signing. See [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) and [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).
**Method:** Static inspection of all 19 Kotlin source files, 5 widget XML layouts, 3 `res/xml` descriptors, `AndroidManifest.xml`, `README.md`, `QURAN_DATA_SOURCES.md`, `design/TAFSIR_SOURCE_RESEARCH.md`, `docs/ui-audit/UI_UX_AUDIT.md`, and live Python counts of all bundled JSON assets. No existing files were modified and no Gradle build/runtime test was executed.

> **Key finding:** The app already ships a remarkably rich offline dataset (6,236 ayahs, 77,429 word-by-word entries, 6,236 Mukhtasar English tafsir entries, 6,236 Malayalam ayahs, 6,236 division records, 2,341 topic-tagged ayahs, 18 sourced duas), a working Live Wallpaper engine, and two App Widgets. However, several settings exposed in UI are **unwired/dead**, several **README claims have drifted from shipped code**, **three separate ~14 MB JSON parses** exist across components, **Audio Recitation** and **Memorization/Hifz** have **zero code, assets, or dependencies**, and the **4,815-line `MainActivity.kt`** limits maintainability and feature velocity.

---

## 1. Existing Feature Inventory (Mapped to REMEMBER / READ / LEARN)

Verified asset counts (computed directly from `app/src/main/assets/`):
- `verses.json`: **6,236** ayahs, **77,429** word entries (`ar`, `en`, `tr`)
- `malayalam_translation.json`: **114** chapters, **6,236** ayahs
- `ayah_tafsir_mukhtasar_en.json`: **6,236** entries (**6,236** non-empty)
- `quran_structure.json`: **6,236** entries (pages `1–604`, juz `1–30`, hizb `1–60`, ruku `1–556`)
- `ayah_topics.json`: **2,341** tagged ayahs (mapped to 5 topic categories)
- `dua_catalog.json`: **18** entries across **7** categories (`Daily routine`, `Everyday moments`, `Fasting`, `Home`, `Mosque`, `Travel`, `Wellbeing`)

| Pillar | Feature | Status | Primary Source File(s) |
|---|---|---|---|
| **REMEMBER** | Live Wallpaper (`VerseWallpaperService`) | Implemented (with confirmed defects) | `VerseWallpaperService.kt`, `AppearanceColors.kt`, `res/xml/verse_wallpaper.xml`, `MainActivity.kt:977-1216` |
| **REMEMBER** | Qur'an Verse Home-Screen Widget | Implemented (missing style wiring & auto-sizing) | `VerseWidgetProvider.kt`, `res/layout/widget_verse*.xml`, `res/xml/verse_widget_info.xml` |
| **REMEMBER** | Next Prayer Home-Screen Widget | Implemented (confirmed `px` vs `sp` bug) | `PrayerWidgetProvider.kt`, `res/layout/widget_prayer_next.xml`, `res/xml/prayer_widget_info.xml` |
| **REMEMBER** | Legacy Overlay Service (`VerseService`) | Orphaned / dead code (unregistered in manifest) | `VerseService.kt`, `BootReceiver.kt` |
| **REMEMBER** | Prayer Times, Locations & Offsets | Implemented | `PrayerTimesCalculator.kt`, `PrayerSchedule.kt`, `PrayerLocationProfiles.kt`, `PrayerDayDialView.kt`, `MainActivity.kt:1303-1657` |
| **REMEMBER** | Prayer Reminders & Temporary Volume Override | Implemented (best-effort inexact alarms) | `PrayerSchedule.kt:87-255`, `MainActivity.kt:1507-1550` |
| **REMEMBER** | Prayer / Jumu'ah Auto-DND | Implemented (with confirmed scheduling defects) | `PrayerDndScheduler.kt`, `MainActivity.kt:1551-1590` |
| **REMEMBER** | Qibla Compass | Implemented inline in Prayer; standalone tab unreachable | `QiblaCompassView.kt`, `MainActivity.kt:1683-1728` |
| **REMEMBER** | Hijri Calendar & Observances | Implemented (offline ICU Umm al-Qura) | `MainActivity.kt:1730-1927` |
| **REMEMBER** | Shareable Verse Card PNG | Implemented | `VerseCardProvider.kt`, `MainActivity.kt:2710-2805` |
| **REMEMBER** | Daily Ayah / Reflection on Home | Partial (reuses Continue Reading; no daily rotation) | `MainActivity.kt:626-646` |
| **READ** | Qur'an Reader (114 Surahs / 6,236 ayahs) | Implemented (card-based; no Mushaf page view, no Tafsir/WBW) | `VerseCatalog.kt`, `MainActivity.kt:2229-2689` |
| **READ** | Divisions (Page / Juz / Hizb / Ruku) | Implemented as dropdown filter only | `VerseCatalog.kt:22-25,58-72`, `MainActivity.kt:2252-2314` |
| **READ** | Search (Home global, Reader, Library, Topics, Duas, Dictionary) | Implemented (4 inconsistent patterns; UI-thread scans) | `MainActivity.kt:733-773, 2341-2367, 2895-2927, 2963-3025, 3124-3133, 3738-3750` |
| **READ** | Library (Bookmarks, Pins, Notes, Tags, Collections) | Implemented | `MainActivity.kt:3448-3757, 4031-4051` |
| **READ** | Backup & Restore (Schema v1 JSON) | Implemented (unencrypted, partial prefs, replace-only) | `MainActivity.kt:4084-4329` |
| **READ** | Audio Recitation | **Not started** (0 code, 0 assets, 0 dependencies) | — |
| **LEARN** | Word-by-Word Arabic Glosses (77,429 tokens) | Bundled; shown in Wallpaper & Dictionary only (not Reader) | `verses.json`, `VerseWallpaperService.kt:582-720`, `MainActivity.kt:2931-3025` |
| **LEARN** | Ayah-Level English Tafsir (Mukhtasar, 6,236 entries) | Bundled; shown in Wallpaper only (not Reader) | `ayah_tafsir_mukhtasar_en.json`, `VerseWallpaperService.kt:135-170, 560-576` |
| **LEARN** | Topics (5 suggested categories, 2,341 tagged ayahs) | Implemented (with UI-thread typing jank) | `VerseTopicFilters.kt`, `ayah_topics.json`, `MainActivity.kt:2876-2929` |
| **LEARN** | Dictionary (Word search across 77,429 tokens) | Implemented (capped at 30, no pagination/root/save) | `MainActivity.kt:2931-3025` |
| **LEARN** | Duas & Zikr (18 entries / 7 categories) | Implemented (letter-only chips UX defect) | `DuaCatalog.kt`, `dua_catalog.json`, `MainActivity.kt:3085-3306` |
| **LEARN** | Journey (XP, Level, Streaks, 3 Badges, Daily Quest, Reading Time) | Implemented (hardcoded goals, no reminders, excluded from backup) | `MainActivity.kt:820-922, 3027-3083, 3367-3446` |
| **LEARN** | Memorization / Hifz & Spaced Repetition | **Not started** (0 code, 0 assets, 0 dependencies) | — |
| **CROSS** | App Theme (Light/Dark) & Custom Accent | **Confirmed defect:** Light/Dark toggle missing; stuck in Dark | `MainActivity.kt:92, 148, 1217-1239, 4810` |
| **CROSS** | Malayalam UI Localization (`UiMalayalam`) | Partial exact-match runtime rewrite (separate from Qur'an translation) | `UiMalayalam.kt`, `MainActivity.kt:401-429, 4512-4530` |

---

## 2. Feature-by-Feature Audit

Legend: **Priority** = P0 (release/UX blocker), P1 (high), P2 (medium), P3 (polish). **Complexity** = S (≤1 day), M (2–4 days), L (1–2 weeks), XL (2+ weeks).

### 2.1 Live Wallpaper (`VerseWallpaperService`)
- **Existing behavior:** Renders Arabic (RTL), English or Malayalam translation (LTR, bundled Noto Sans Malayalam), optional reference, optional word-by-word cards, and optional ayah-level English Mukhtasar tafsir inside a safe-area clip rect. Supports 7 named presets + legacy custom hex color, automatic light/dark contrast via luminance threshold `0.52`, interval rotation (`0..1440` min) paused when hidden, `next_ayah` queueing from the app, favorites-only intersection fallback, and 8-second carousel pagination for >4-line translations/tafsir.
- **Confirmed defects:**
  1. **Dead wallpaper settings (P0, S–M):** `MainActivity.kt:1110-1112` persists `show_wallpaper_clock`, `time_numerals`, `wallpaper_text_scale`, `wallpaper_high_contrast`, and `wallpaper_reduced_motion`, but `VerseWallpaperService.kt` reads **none** of them (0 references confirmed via code search).
  2. **Tafsir never dropped on tight screens (P1, S):** `VerseWallpaperService.kt:508-510` drops `includeWords`, then `includeReference`, and **never** sets `includeContext = false`, contradicting its comment and `README.md:101`. Long tafsir clips instead of yielding to Arabic/translation.
  3. **Tafsir page indicator height omitted from layout (P1, S):** `VerseWallpaperService.kt:443-445` computes `contextPanelHeight` without the `TAFSIR x / y` indicator height rendered at lines `568-573`, causing overlap/clipping on multi-page tafsir.
  4. **Stale `tafsirPageIndex` on verse rotation (P1, S):** `VerseWallpaperService.kt:224, 265` resets `translationPageIndex = 0`, but forgets `tafsirPageIndex = 0`.
  5. **Preview mutates live wallpaper state (P1, S):** `VerseWallpaperService.kt` never checks `isPreview()` before consuming `next_ayah` or persisting `last_ayah_key` / `last_ayah_refresh_ms`. Canceling Android's preview still consumes the user's queued verse.
  6. **Label mismatch for `show_context` (P2, S):** `MainActivity.kt:1094` calls the toggle `"Surah-wide context"`, while `VerseWallpaperService.kt:565` renders `verse.tafsir` titled `"AYAH TAFSIR"`.
  7. **README drift on custom hex color editor (P2, S):** `README.md:60` states *"no custom color editor is presented"*, yet `MainActivity.kt:1145-1146, 1185-1190` presents a `"Choose"` button opening `#RRGGBB` input.
  8. **Main-thread I/O & per-frame allocations (P1, M):** `loadVerses()` parses ~14 MB of JSON synchronously on the main thread inside `onSurfaceCreated()`; `drawFrame()` builds `StaticLayout`s and runs shrink loops on the main Looper; `WordCardLayout.draw()` allocates a `new Paint()` per word card (`VerseWallpaperService.kt:710`).
  9. **Missing `android:settingsActivity` (P2, S):** `res/xml/verse_wallpaper.xml` omits `android:settingsActivity`, preventing direct jump from Android's wallpaper picker to app settings.
  10. **In-app preview diverges from renderer (P2, M):** `MainActivity.kt:1007-1036` only draws Arabic + translation + reference at fixed sizes; ignores `show_arabic=false`, word cards, tafsir, minimal layout, carousel, and contrast settings.
- **Gaps:** No wallpaper-local font selector (Arabic Uthmani/Naskh), no subtle background patterns/gradients, no double-tap-to-next-ayah option, no lock-screen clock-clearance margin presets (Android 12–16 large clock overlap risk), no battery-saver guard for the `1 min` rotation interval (`MainActivity.kt:1041`).

### 2.2 Android App Widgets (`VerseWidgetProvider`, `PrayerWidgetProvider`)
- **Existing behavior:** Classic `RemoteViews` providers (no Jetpack Glance). `VerseWidgetProvider` selects compact vs wide (`minWidth >= 250dp`) and English vs Malayalam static XML layouts (4 layouts total), keeps a per-widget current ayah key, supports `"New ayah"` broadcast action, and uses `goAsync()` + single-thread executor. `PrayerWidgetProvider` supports `dark`/`light`, `compact`/`expanded`, and `countdown`/`time`/`schedule` variants.
- **Confirmed defects:**
  1. **`PrayerWidgetProvider` uses raw `px` instead of `sp` (P0, S):** `PrayerWidgetProvider.kt:39` calls `setTextViewTextSize(R.id.prayer_widget_name, 0, if (expanded) 27f else 22f)` and line `56` uses `12f`/`10f`. Unit `0` is `TypedValue.COMPLEX_UNIT_PX` (should be `2` = `COMPLEX_UNIT_SP`). On a 3× density screen, `22px` ≈ **7.3 sp** and `10px` ≈ **3.3 sp**!
  2. **Dead `verse_widget_style` preference (P1, S):** `MainActivity.kt:932, 964` saves and previews dark/light for the Qur'an widget, but `VerseWidgetProvider.kt` **never** reads `verse_widget_style` (always dark background).
  3. **Prayer widget countdown goes stale (P1, M):** `"About X min"` is computed once per `updatePeriodMillis` (30 min minimum) or prayer alarm; no `Chronometer` / `WorkManager` / `AlarmManager` tick keeps it accurate.
  4. **Prayer widget lacks `onAppWidgetOptionsChanged` & `minResizeWidth`/`minResizeHeight` (P2, S):** `PrayerWidgetProvider.kt`, `res/xml/prayer_widget_info.xml`.
  5. **Verse widget tap target & truncation (P2, S):** `widget_new_ayah` height is `36dp` on compact layouts (`widget_verse.xml:63`, below 48dp minimum); `maxLines="2"` + `ellipsize="end"` truncates longer ayahs in both Arabic and translation; Malayalam layouts have no extra `lineSpacingExtra` or auto-size to guard tall vowel glyphs.
  6. **Redundant widget refreshes on search keystrokes (P2, S):** `MainActivity.kt:70-82` listens to *all* preference keys in `"wallpaper_settings"` and fires `VerseWidgetProvider.refreshAll` 120 ms after typing in `reader_query`, `dua_search`, `topics_query`, `library_query`, or updating `reading_seconds_total`. Writing `prayer_widget_*` also unnecessarily calls `PrayerReminderScheduler.schedule(this)`.
  7. **Hardcoded widget colors & Unicode glyphs (P2, S):** `widget_verse*.xml` hardcode hex colors instead of `@color/` tokens or Material You dynamic colors (`values-v31`); `PrayerWidgetProvider.kt:81-88` uses Unicode symbols (`☾ ☀ ◷ ↘ ★ ○`) instead of vector/bitmap icons; `targetCellWidth`/`targetCellHeight` are missing for Android 12+ pickers.
  8. **Unshared static caches (P2, M):** `VerseWidgetProvider`, `VerseWallpaperService`, and `MainActivity` each parse `verses.json` / `malayalam_translation.json` separately into their own in-memory collections.

### 2.3 Qur'an Reader
- **Existing behavior:** Surah-name directory (114 Surahs), collapsed **Browse filters** disclosure (All/Surah/Page/Juz/Hizb/Ruku + 5 topic categories + English/Malayalam translation + transliteration toggle + focus mode + reading comfort dialog + 6 quick links), reference/text search (`VerseCatalog.parseReference` + NFD substring match), pagination in chunks of 20, per-ayah actions (Save, Mark read today, Set Continue Reading, More actions: copy, share ref, share PNG card, add to collection, report issue, flag topic).
- **Confirmed defects & gaps:**
  - **Bundled Tafsir & Word-by-Word missing from Reader (P1, M):** `ayah_tafsir_mukhtasar_en.json` (6,236 entries) is loaded only by `VerseWallpaperService`, not `VerseCatalog` or Reader. Word-by-word (`77,429` tokens) is loaded in `CatalogAyah.words` but never rendered in Reader cards!
  - **No Surah-to-Surah prev/next navigation (P1, S):** Opening a Surah shows only a `"Back ›"` button (note: **right-pointing chevron** on a Back control, `MainActivity.kt:2379`).
  - **No "Load previous ayahs" when jumping mid-Surah (P2, S):** `MainActivity.kt:2399` slices from `contextIndex - 3` forward only.
  - **No Mushaf continuous/page-flip reading mode (P2, L):** `"Mushaf page"` is only a card-list filter; no page-by-page RTL swipe reader or 15-line Madani page rendering.
  - **UI-thread search across 6,236 ayahs (P1, M):** `renderResults()` runs `Normalizer.normalize(..., NFD)` + multi-field string joins synchronously on the UI thread.
  - **Touch targets below 48dp (P2, S):** `compactAyahActionLayout()` uses `dp(44)` (`MainActivity.kt:2662`).
  - **No direct Note/Tag/Pin action in Reader (P2, S):** Notes, tags, and pins require navigating to Library.
  - **No Surah metadata header (P2, S):** Directory rows show only `001 Al-Fatiha` (no Arabic Surah name, meaning, Makki/Madani, ayah count).
  - **Transliteration source nuance (P3, S):** `VerseCatalog.kt:65` joins word-level transliterations with spaces (no tajweed/pause cues).
  - **No audio playback or memorization controls (P2/P3 — see Sections 4–5).**

### 2.4 Library (Bookmarks, Pins, Notes, Tags, Collections)
- **Existing behavior:** Unified "Saved ayahs" view combining `favorite_ayahs` (bookmarks), `pinned_ayahs`, and `library_collections` (JSON map, max 100 collections, max 40 chars). Supports notes (1,000 chars), comma-separated tags (max 12 × 32 chars), filter spinner (`all`, `recent`, `annotated`, per-collection, per-tag), live search, per-item remove with undo (preserves notes/tags), collection delete with undo, and favorites-only wallpaper rotation toggle.
- **Confirmed defects & gaps:**
  - **`"Clear Library"` hidden when only pins/collections exist & lacks Undo (P1, S):** `MainActivity.kt:3639` checks `if (saved.isNotEmpty())` instead of `libraryKeys.isNotEmpty()`, and clears without calling `showUndoBanner`.
  - **No sort selector (P2, S):** Always sorted by `recent_ayah_<key>` descending (`MainActivity.kt:3666`). Users cannot sort by Surah order, date added, or pinned-first.
  - **Bookmark vs Pin actions incomplete in UI (P2, S):** `togglePin()` is defined (`MainActivity.kt:3450`) and referenced on removal, yet there is no obvious "Pin/Unpin" button on Reader or Library cards.
  - **Storage scalability (P2, M):** Notes and tags are stored as up to 12,472 individual `SharedPreferences` keys (`favorite_note_<key>`, `favorite_tags_<key>`); migrating to Room/SQLite is needed before adding memorization records, audio bookmarks, and fast indexed search.
  - **No `"Save"` empty-state CTA button** or multi-select batch actions.

### 2.5 Backup & Restore
- **Existing behavior:** Schema-version-1 unencrypted JSON export/import via Android SAF (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`), 2 MB import size cap, validates `app` name (`Ayah on Unlock` / `Verse on Unlock`), `schema_version == 1`, ayah coordinates against catalog, collection limits, and selected preference ranges. Intentionally excludes GPS coordinates and reading history.
- **Confirmed defects:**
  1. **`prayer_tone_*` exported but never restored (P1, S):** Listed in `backupPreferenceKeys` (`MainActivity.kt:4091`) and `backupDefaultPreference` (`4106`), omitted from the `when` block in `restoreBackup()` (`4270-4311`).
  2. **Post-restore refresh incomplete (P1, S):** Calls `PrayerWidgetProvider.refreshAll` (`4325`), but forgets `VerseWidgetProvider.refreshAll` and `PrayerDndScheduler.schedule`.
  3. **Process-death loss during export (P1, S):** `pendingBackupJson` (`4160`) is held only in Activity memory; if the OS kills the app while SAF picker is open, export silently drops on return.
  4. **Main-thread file I/O (P2, S):** `openOutputStream`/`openInputStream` (`4185, 4190`) run synchronously on the UI thread.
  5. **Duplicate keys silently overwrite (P2, S):** `favorites` and `library_items` arrays (`4212-4229`) do not validate against duplicate ayah keys; last entry wins for notes/tags.
  6. **Missing backup coverage & merge option (P2, M):** Excludes Journey/reading progress (user-visible gap — should be opt-in), `continue_reading_key`, reader font/spacing/transliteration/focus prefs, `verse_widget_style`, `prayer_widget_variant`, `jummah_*`, `prayer_dnd_*`, `general_font_family`, `interface_language`, and `topic_mismatch_reports`. No **Merge vs Replace** mode, no SHA-256 checksum inside envelope, no optional passphrase encryption (AES-GCM), and no schema migration framework beyond v1.

### 2.6 Journey / XP / Streaks / Goals / Reminders
- **Existing behavior:** Local-only progress in `MainActivity.kt:820-922, 3027-3083, 3367-3446`. 10 XP per distinct ayah explicitly marked as read (`read_ayah_keys`), level every 100 XP, daily quest `0..3` ayahs, current & best day streaks from `reading_dates`, cumulative reader time (`reading_seconds_total`), 3 badges (`First light`, `3-day spark`, `Week warrior`), and private `"I prayed today"` checkbox.
- **Confirmed defects & gaps:**
  - **Hardcoded daily goal (3 ayahs) & only 3 badges (P2, S–M):** Not user-configurable; no Surah completion tracking, Juz progress ring, weekly/monthly calendar heatmap, or khatam planner.
  - **No reading/streak reminder notifications (P2, M):** Reminders exist only for prayer times.
  - **Unmarking today retains lifetime XP silently (P3, S):** Intentional (`3396`), but not explained in the UI.
  - **Streak timezone fragility (P3, S):** Uses `LocalDate.now()` with no explicit UTC/timezone rollover policy.
  - **No export/restore option** for Journey history (excluded from backup v1).

### 2.7 Prayer Times, Alarms, DND, Qibla & Hijri Calendar
- **Existing behavior:** Fully offline calculation via `com.batoulapps.adhan:adhan:1.2.1` (9 methods, Shafi/Hanafi Asr, 3 high-latitude rules, ±30 min per-prayer sliders), up to 20 saved location profiles (`PrayerLocationProfiles.kt`), one-time GPS or manual coordinates, best-effort `setAndAllowWhileIdle` reminders with per-prayer tone channels & lead times, optional 15s alarm-volume override, optional Prayer/Jumu'ah DND, true-north Qibla bearing with `GeomagneticField` declination and `TYPE_ROTATION_VECTOR` compass, and offline ICU `islamic-umalqura` Hijri calendar with 5 upcoming observances.
- **Confirmed defects:**
  1. **DND chain breaks if user already in DND (P1, S):** `PrayerDndScheduler.kt:83` returns early without calling `PrayerDndScheduler.schedule(context)`, halting all future auto-DND until next app open or reboot.
  2. **`jummah_dnd_after_minutes` saved but ignored (P1, S):** `MainActivity.kt:1578` stores it, `PrayerDndScheduler.kt:41` always uses `prayer_dnd_duration_minutes`.
  3. **`QiblaCompassView` shrinks `"N"` label after frame 1 & mixes `px` with `dp`/`sp` (P2, S):** `QiblaCompassView.kt:59, 68, 81-82` mutates `textPaint.textSize` from `17sp` to `13sp` at the end of `onDraw`, leaving `"N"` at `13sp` on all subsequent redraws.
  4. **`PrayerDayDialView` hardcodes light-mode colors (P2, S):** `PrayerDayDialView.kt:14-39` ignores dark theme.
  5. **Home `"Qibla"` tile routes to `TAB_PRAYER`; `TAB_QIBLA` is dead (P2, S):** `MainActivity.kt:653`; `showTab(TAB_QIBLA)` has 0 callers.
  6. **Home Isha progress bar broken (P2, S):** `MainActivity.kt:593` searches only today's events, so `following` is `null` for Isha (missing tomorrow's Fajr).
  7. **Alarm volume restore uses inexact `set()` (P1, S):** `PrayerSchedule.kt:203` may leave alarm volume raised under Doze/OEM throttling until next unlock/boot/app open.
  8. **Notification channel leak (P3, S):** `PrayerSchedule.kt:155, 182` creates a new channel per tone URI hash without deleting obsolete channels.
  9. **DND uses `INTERRUPTION_FILTER_NONE` (P2, S):** Total silence blocks alarms too; `INTERRUPTION_FILTER_ALARMS` or `PRIORITY` is safer as default.
  10. **Missing `README` disclosures & OEM guidance (P2, S):** No local-mosque timetable comparison, no in-app OEM battery-optimization / `SCHEDULE_EXACT_ALARM` guidance card, and Hijri calendar omits common dates like `10 Muharram` (Ashura) and `9 Dhu al-Hijjah` (Arafah) while keeping balanced phrasing on `12 Rabi al-Awwal`.

### 2.8 Duas, Topics, Dictionary & Daily Ayah / Reflections
- **Duas (`dua_catalog.json`, 18 entries / 7 categories):**
  - Clean source references, links, status notes, 220 ms debounced search, copy/share, single-expanded entry.
  - **Confirmed UX defect (P1, S):** `duaOccasionButton` (`MainActivity.kt:3297-3305`) renders only a **single uppercase letter** in a 40dp circle (`D`, `E`, `F`, `H`, `M`, `T`, `W`) with no visible category name or count — contradicting `README.md:50`.
  - **Gap:** No favorite/bookmarking of duas, no tasbih/dhikr counter, no curated morning/evening adhkar sets (requires scholarly verification before adding — coordinate with `islamic-auditor`).
- **Topics (`ayah_topics.json`, 2,341 entries / 5 categories):**
  - **Confirmed defect (P1, S):** `buildTopicsPage` (`MainActivity.kt:2923-2927`) searches all 6,236 ayahs synchronously on **every keystroke** (no debounce, repeated 5× per keystroke). Line `2908` calls `.toString()` on `highlightText(...)`, discarding the highlight span.
  - **Gap:** Only 5 broad buckets; no topic detail list before jumping to Reader.
- **Dictionary (77,429 word tokens):**
  - Submit-only search (good!), capped at 30 items.
  - **Gaps (P2, M):** No "Load more" pagination, no word frequency count, no root-letter grouping (requires verified Arabic root dataset), no audio pronunciation, no save-to-vocabulary/flashcards.
- **Daily Ayah / Reflections:**
  - **Gap (P1, S):** Home's reflection card (`MainActivity.kt:626-646`) displays only `continue_reading_key` translation (no Arabic, contradicting `README.md:62`) or a static `"A quiet moment"` string. No deterministic daily-ayah rotation, no personal reflection journal, no share button right on Home.

### 2.9 Cross-Cutting Defects & Legacy Code
- **Confirmed P0 — App light/dark theme toggle missing:** `PREF_DARK_THEME` (`MainActivity.kt:92, 148, 4810`) defaults to `true` and is **never written anywhere** in the repo. Users cannot switch to light mode despite `README.md:63`.
- **Confirmed P0 — Navigation IA & `buildMorePage` drift:** `buildMorePage` (`MainActivity.kt:1217-1239`) is titled `"Personalize"`, omits **Prayer Times** and **Duas**, and does not match the 4-tab IA documented in `README.md:67` (also flagged in `docs/ui-audit/UI_UX_AUDIT.md`).
- **Confirmed P1 — Orphaned legacy overlay service:** `VerseService.kt` (160 lines) and `BootReceiver.kt` (13 lines) are unregistered in `AndroidManifest.xml`, reference `TYPE_APPLICATION_OVERLAY` / `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` without manifest permissions, and parse `verses.json` from scratch on every unlock. Recommend removing in Phase 1 cleanup after confirming no rollback dependency.
- **Confirmed P2 — `README.md` drift:** At least 6 claims in `README.md` disagree with shipped code (4 vs 6 nav tabs, no custom hex editor, More contains Prayer/Duas/Appearance, Home reflection shows Arabic, Dua category rows show names & counts, wallpaper drops context first).

---

## 3. Live Wallpaper & Widget Deep-Dive + OEM Restrictions

### 3.1 Live Wallpaper Architecture Improvements
1. **Shared Data Repository (Phase 2):** Extract a singleton/DI `QuranRepository` backed by Room (with pre-packaged SQLite asset or one-time import) so `MainActivity`, `VerseWallpaperService`, and `VerseWidgetProvider` stop maintaining three ~14 MB JSON copies in RAM.
2. **Off-Main-Thread Rendering Prep:** Load verse + tafsir + Malayalam text on a background thread; cache `StaticLayout`s keyed by `(verseKey, width, height, fontScale, prefsHash)`; move `divider` `Paint` out of `WordCardLayout.draw()`.
3. **Wire All Exposed Settings:** Implement `show_wallpaper_clock` (respecting `time_numerals`), `wallpaper_text_scale`, `wallpaper_high_contrast`, and `wallpaper_reduced_motion`, or hide unfinished toggles until implemented. Add `isPreview()` guard so previews never consume `next_ayah`.
4. **Correct Layout Priority:** Drop `includeContext` (tafsir) first, then `includeWords`, then `includeReference`, while keeping Arabic + translation unclipped. Include `tafsirIndicator` height in `contextPanelHeight` and reset `tafsirPageIndex` on verse change.
5. **Lock-Screen Clock Safe Zones:** Add top/bottom margin presets (`Standard`, `Large clock top clearance`, `Gesture bar bottom`) for Android 12–16, Pixel, One UI, and HyperOS lock screens.
6. **Wallpaper Picker Integration:** Add `android:settingsActivity="com.example.verses.MainActivity"` (or dedicated lightweight settings Activity) to `res/xml/verse_wallpaper.xml` with intent-extra routing to the Wallpaper tab.
7. **Battery & Lifecycle:** Cap or warn on `1 min` rotation interval; pause carousel/timers when `onVisibilityChanged(false)` or `PowerManager.isPowerSaveMode` is true (already pauses when hidden — add power-save awareness). Never acquire wake locks or run a foreground service for wallpaper rotation.

### 3.2 App Widget Improvements
1. **Immediate Fixes (Phase 1):** Fix `PrayerWidgetProvider` `COMPLEX_UNIT_PX` → `COMPLEX_UNIT_SP`; wire `verse_widget_style` (dark/light) in `VerseWidgetProvider`; add `onAppWidgetOptionsChanged` + `minResizeWidth`/`minResizeHeight` to `PrayerWidgetProvider`; increase `widget_new_ayah` height to `>= 48dp`.
2. **Modernization (Phase 3 — Glance vs RemoteViews):**
   - *Option A (Recommended short-term):* Stay on `RemoteViews` with clean `@color/` tokens, `values-v31` Material You dynamic color variant, `targetCellWidth`/`targetCellHeight`, auto-sized text (`autoSizeTextType="uniform"`), proper vector-rendered prayer icons, and `Chronometer` (countdown mode) for zero-battery live countdown.
   - *Option B (Phase 3+ optional):* Adopt **Jetpack Glance** (`androidx.glance:glance-appwidget`) *only* after migrating UI to Compose/AndroidX — avoids dual UI stacks while adding Compose-like responsive `SizeMode.Responsive` layouts (`2×2`, `4×1`, `4×2`).
3. **New Widget Candidates:** Daily Ayah + Reflection (no manual button needed), Compact Juz/Streak Progress widget (links to Journey), and Memorization Review Due count widget (after Phase 8).
4. **Refresh Filtering:** Narrow `MainActivity`'s `OnSharedPreferenceChangeListener` to an explicit allowlist of wallpaper/widget-affecting keys so typing in search never refreshes widgets.

### 3.3 OEM Background Restrictions Matrix
Android live wallpapers and widgets run without persistent foreground services, but **prayer reminders, auto-DND, and scheduled widget refreshes** are heavily affected by OEM battery policies:

| OEM / Skin | Known Restriction | Impact | Mitigation (No Policy Abuse) |
|---|---|---|---|
| **Xiaomi / HyperOS / MIUI** | Autostart off by default; aggressive background kill & alarm batching | Missed prayer alarms, frozen widget updates, DND end skipped | In-app "Check reliability" guide linking to App Info / Battery ("No restrictions") + honest status badge |
| **Samsung / One UI** | Sleeping / Deep sleeping apps list; Adaptive battery | Delayed alarms (>15 min), deferred `APPWIDGET_UPDATE` | Link user to Battery settings ("Unrestricted") when reminders are enabled |
| **OnePlus / Oppo / Realme (ColorOS)** | Aggressive Doze & app freeze | Missed reminder alarms, delayed volume restore | Fix volume-restore design first (use `AudioAttributes` notification stream instead of mutating `STREAM_ALARM`!); add OEM checklist |
| **Huawei / Honor (EMUI/MagicOS)** | App Launch manual management | Alarms & `BOOT_COMPLETED` receivers blocked | Educational guidance row only; no hidden APIs or silent bypass |
| **Stock Android / Pixel (API 31–35)** | `SCHEDULE_EXACT_ALARM` denied by default on API 33+; App Standby Buckets | `setAndAllowWhileIdle` may drift ±10–15 min in Doze | Document best-effort timing; optionally offer user-initiated `USE_EXACT_ALARM`/exact-alarm permission flow *only* if Google Play justification is accepted (note: prayer apps should typically use `SCHEDULE_EXACT_ALARM` opt-in, NOT `USE_EXACT_ALARM`) |

> **Critical safety note:** Do not add `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` silently (Play Store policy restricts it). Provide a transparent, optional troubleshooting card in **Prayer → Reminders → Reliability** explaining OS limits and linking to standard system settings.

---

## 4. Audio Recitation Feasibility, Architecture & Licensing

**Current state:** **0%** implemented. No `INTERNET` permission in `AndroidManifest.xml`, no `media3`/ExoPlayer dependency in `app/build.gradle.kts`, no audio assets, no audio storage manager.

### 4.1 Recommended Architecture (Android Media3)
- **Dependencies:** `androidx.media3:media3-exoplayer`, `androidx.media3:media3-session`, `androidx.media3:media3-ui` (optional custom mini-player), `androidx.media3:media3-database` / `media3-datasource` (for offline caching/downloads).
- **Permissions required:** `INTERNET` (explicitly opt-in, clearly disclosed so offline core remains trustworthy), `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK` (internal to Media3), plus existing `POST_NOTIFICATIONS`.
- **Components:**
  - `RecitationPlaybackService : MediaSessionService` (background playback, lock-screen & Bluetooth/Android Auto media controls, audio focus & noisy-receiver handling, sleep timer).
  - `RecitationDownloadManager` (selective per-Surah / per-Juz downloads via `WorkManager` or Media3 `DownloadService` into `getExternalFilesDir("audio")` or `filesDir/audio`, resumable, Wi-Fi-only toggle, SHA-256 checksum check on completed files).
  - `AudioStorageScreen` (per-reciter & per-Surah disk usage, free-space guard, one-tap delete Surah / delete all, never auto-downloads).
  - **Mini-player bar** docked above bottom navigation across tabs (play/pause, Surah/ayah label, speed `0.75×–1.5×`, repeat mode: single ayah / range / Surah).

### 4.2 Surah-Level vs Ayah-Level Timestamps (HONESTY CONSTRAINT)
| Approach | Sync Capability | Risks & Trade-offs |
|---|---|---|
| **Option 1: Surah-level MP3 + verified timestamp JSON** | Exact ayah highlighting & repeat-ayah (A–B) | **Requires licensed, verified per-reciter millisecond timestamp data.** *Never fabricate, interpolate, or evenly divide durations as ayah timestamps.* |
| **Option 2: Ayah-by-ayah audio files** (`001001.mp3`…`114006.mp3`) | Native ayah sync & effortless repeat-ayah/memorization loops without timestamps | 6,236 small files per reciter (higher HTTP/filesystem overhead; needs gapless concatenation via Media3 `ConcatenatingMediaSource`/playlist and careful zip-bundle or batch download UX). **Best match for Memorization loops!** |
| **Option 3: Surah-level audio only (v1 MVP)** | Plays full Surah with seek bar; no auto ayah highlight | Lowest risk & fastest ship, clearly labeled `"Surah recitation (ayah sync not enabled for this reciter)"`. |

**Recommendation:** Start Phase 7 with **Option 3** (Surah-level streaming/download) OR **Option 2** (ayah-by-ayah files, e.g., EveryAyah / QUL-verified reciters) if licensing permits bulk redistribution/streaming. Adopt **Option 1** only when a provider supplies audited millisecond segment files with matching audio SHA-256 hashes.

### 4.3 Licensing & Provenance Prerequisites (Release-Blocking Gate)
Before adding a single reciter or audio URL:
1. Verify explicit redistribution/streaming license for **each reciter** (commercial vs non-commercial, attribution requirements, no-modification rules, hotlinking policies).
2. Confirm whether the app may bundle sample Surah(s) (e.g., Al-Fatiha) or stream-only from a CDN/API (e.g., check terms of King Fahd Glorious Qur'an Printing Complex, Quran.com / QUL, MP3Quran, or EveryAyah — **do not assume public URLs imply redistribution rights**).
3. Record reciter name, riwayah (**must match Hafs 'an 'Asim** to align with the bundled 6,236-ayah text!), source URL, license, and checksum in `docs/ISLAMIC_CONTENT_SOURCE_REGISTER.md`.
4. Confirm offline-first promise remains accurate: core Qur'an reading, wallpaper, widgets, prayer, Qibla, Hijri, and duas must continue working identically with **zero network calls**.

---

## 5. Memorization (Hifz) System Feasibility & Design

**Current state:** **0%** implemented. Prerequisite: **Room database migration** (Phase 2) so memorization state is relational, indexed, atomic, and cleanly backed up — do **not** put SRS state into `SharedPreferences`.

### 5.1 Workflow & State Model
- **Units:** Support both **Ayah-level** (short/medium review, fine-grained) and **Passage/Surah-level** ranges (e.g., `67:1-5`, `112:1-4`).
- **Four explicit states:**
  1. `NEW` — Not yet started / queued in a plan.
  2. `LEARNING` — Actively memorizing (loop ayah audio, hide/reveal translation, mask Arabic words progressively, first-letter hint).
  3. `REVIEWING` — Scheduled by spaced repetition (rating: *Again / Hard / Good / Easy* — or gentle Islamic UX labels: *Need practice / Almost / Recalled clearly*).
  4. `MEMORIZED` — Graduated to long-interval maintenance queue (never disappears forever — periodic muraja'ah).
- **Daily Queue Structure:** Separate tabs/sections for **Sabaq** (new ayahs today), **Sabqi** (recent 7-day learning), and **Manzil** (older memorized revision), capped by user's daily target (e.g., 3/5/10 ayahs or 1 page).

### 5.2 Local Spaced Repetition Schema (Room / SQLite Draft)

```sql
CREATE TABLE memorization_items (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    ayah_key TEXT NOT NULL UNIQUE,           -- "chapter:ayah", FK-validated against bundled catalog
    chapter_number INTEGER NOT NULL,
    ayah_number INTEGER NOT NULL,
    state TEXT NOT NULL,                     -- 'NEW' | 'LEARNING' | 'REVIEWING' | 'MEMORIZED'
    ease_factor REAL NOT NULL DEFAULT 2.5,   -- SM-2 starting ease (floor 1.3)
    interval_days INTEGER NOT NULL DEFAULT 0,
    repetitions INTEGER NOT NULL DEFAULT 0,
    lapses INTEGER NOT NULL DEFAULT 0,
    due_at_epoch_day INTEGER NOT NULL,       -- LocalDate.toEpochDay()
    last_reviewed_at INTEGER,                -- epoch millis
    added_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);
CREATE INDEX idx_mem_due ON memorization_items(state, due_at_epoch_day);
CREATE INDEX idx_mem_chapter ON memorization_items(chapter_number, ayah_number);

CREATE TABLE memorization_reviews (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    ayah_key TEXT NOT NULL,
    rating INTEGER NOT NULL,                 -- 1=Again, 2=Hard, 3=Good, 4=Easy
    previous_state TEXT NOT NULL,
    new_state TEXT NOT NULL,
    previous_interval INTEGER NOT NULL,
    new_interval INTEGER NOT NULL,
    reviewed_at INTEGER NOT NULL,
    mode TEXT NOT NULL                       -- 'HIDE_TEXT' | 'FIRST_WORD' | 'AUDIO_PROMPT' | 'SELF_CHECK'
);
CREATE INDEX idx_mem_rev_ayah ON memorization_reviews(ayah_key, reviewed_at);

CREATE TABLE memorization_plans (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,                      -- e.g., "Juz Amma", "Surah Al-Mulk"
    start_ayah_key TEXT NOT NULL,
    end_ayah_key TEXT NOT NULL,
    daily_new_limit INTEGER NOT NULL DEFAULT 3,
    is_active INTEGER NOT NULL DEFAULT 1,
    created_at INTEGER NOT NULL
);
```

- **Algorithm choice:** Start with deterministic, transparent **SM-2** (simple to unit-test, zero dependencies, explainable intervals, easy JSON backup/restore). Can upgrade to FSRS later if user telemetry/feedback justifies it.
- **Privacy & Integrity:** 100% local on-device, included in Backup schema v2 (opt-in toggle). **Strict XP rule preserved:** Keep Memorization stats separate or explicitly disclosed (do not silently inflate Reading XP without clear policy).
- **Audio Synergy:** Once Phase 7 provides ayah-level audio, Phase 8 gains loop-N-times and hide-Arabic-listen-only drills. Without audio, Phase 8 is still fully viable using text masking, first-word hints, and self-grading.

---

## 6. Phased Roadmap (Phases 1–10)

### Overview Table

| Phase | Name | Pillars | Dependencies | Primary Complexity |
|---|---|---|---|---|
| **1** | Stabilization, IA Alignment & Design System Foundation | Cross + All P0/P1 bugs | Phase 0 audits signed off | L |
| **2** | Architecture Refactor, Room DB & Shared Data Layer | Cross (Foundation) | Phase 1 build baseline green | XL |
| **3** | Live Wallpaper & App Widget Overhaul | REMEMBER | Phases 1–2 | L |
| **4** | Qur'an Reader & Study Depth (Tafsir, WBW, Mushaf Mode) | READ / LEARN | Phases 1–2 + Islamic audit sign-off | XL |
| **5** | Library, Search Unification & Backup v2 | READ / Cross | Phase 2 | L |
| **6** | Prayer, Qibla, Hijri & Daily Companion Polish | REMEMBER | Phases 1–2 | M |
| **7** | Audio Recitation (Media3 + Selective Offline Downloads) | READ / LEARN | Phase 2 + Reciter licensing sign-off | XL |
| **8** | Memorization (Hifz) & Spaced Repetition System | LEARN | Phase 2 (+ Phase 7 optional for audio drills) | L–XL |
| **9** | Journey, Reflections, Duas & Arabic Learning Expansion | LEARN / REMEMBER | Phases 2, 4, 5 + Scholarly review | L |
| **10** | Release Hardening, Accessibility, Performance & Play Readiness | Cross | Phases 1–9 | L |

---

### Phase 1 — Stabilization, IA Alignment & Design System Foundation
**Goal:** Establish a green, reproducible build baseline, fix all P0/P1 defects in existing shipped features, align bottom navigation & docs, and introduce unified design tokens/theme switching.  
**Exact Phase 1 Scope:**
- Fix Gradle wrapper (`gradlew`) / CI parity and add unit-test execution to GitHub Actions (coordinate with `arch-auditor`).
- **Restore 4-tab (or agreed 5-tab) IA** (`Home`, `Qur'an`, `Library`, `More` — per `README.md` / `DESIGN_SYSTEM.md`), rename `Personalize` → `More`, route `Prayer Times`, `Duas`, `Appearance` (light/dark toggle!), `Journey`, `Topics`, `Dictionary`, `Hijri calendar`, `Wallpaper`, `Widgets`, `Backup`, and `About` cleanly.
- **Fix P0/P1 confirmed defects:**
  - Expose working **Light / Dark theme toggle** (`PREF_DARK_THEME`).
  - Fix **`PrayerWidgetProvider`** `px` → `sp` (`PrayerWidgetProvider.kt:39, 56`) + `onAppWidgetOptionsChanged`.
  - Wire **`verse_widget_style`** (dark/light) in `VerseWidgetProvider.kt` and bump `widget_new_ayah` height to `>= 48dp`.
  - Fix **`VerseWallpaperService`**: drop `includeContext` first on overflow (`509-510`), include `tafsirIndicator` in `contextPanelHeight` (`443-445`), reset `tafsirPageIndex = 0` on verse change (`224, 265`), guard `isPreview()`, fix `"Surah-wide context"` → `"Ayah tafsir (English)"` label (`MainActivity.kt:1094`), remove or clearly label unimplemented toggles (`show_wallpaper_clock`, `wallpaper_text_scale`, `wallpaper_high_contrast`, `wallpaper_reduced_motion`) until Phase 3 wires them.
  - Fix **`PrayerDndScheduler.kt:83`** to reschedule next alarm even if already in DND; wire **`jummah_dnd_after_minutes`**; avoid leaving alarm volume boosted via safer restoration.
  - Fix **`restoreBackup()`**: restore `prayer_tone_*`, call `VerseWidgetProvider.refreshAll` + `PrayerDndScheduler.schedule`, persist pending export safely across process death.
  - Fix **`buildHomePage`**: route `"Qibla"` tile directly (or remove dead `TAB_QIBLA`), fix Isha progress bar using tomorrow's Fajr, add Arabic + reference to Continue Reading card.
  - Fix **`buildTopicsPage`**: debounce live search + preserve `highlightText` span.
  - Fix **`buildDuasPage`**: show category **names and counts** instead of single-letter circles (`duaOccasionButton`).
  - Fix **`QiblaCompassView`**: stop mutating `textPaint.textSize` across frames, use density-scaled ticks; fix **`PrayerDayDialView`** dark-mode colors.
  - Fix **`buildSavedPage`**: show `"Clear Library"` for pins/collections too, with Undo.
  - Fix Reader `"Back ›"` chevron direction; bump `compactAyahActionLayout()` touch targets to `48dp`.
  - Narrow `MainActivity.widgetPreferenceListener` allowlist so search typing never refreshes widgets.
  - Remove orphaned `VerseService.kt` and `BootReceiver.kt` (confirming rollback safety first).
  - Sync `README.md` with actual shipped behavior (including custom hex dialog decision).
- Apply Phase 1 unified Design System tokens (Forest, Leaf, Sand, Mist, Ink, Clay + 4 themes per `DESIGN_SYSTEM.md`).
- **Dependencies:** Sign-off on Phase 0 audits (`TECHNICAL_AUDIT.md`, `DESIGN_SYSTEM.md`, `ISLAMIC_AUTHENTICITY_POLICY.md`, `QA_MASTER_CHECKLIST.md`).
- **Quality Gates:** Clean `assembleDebug` + unit tests in CI; 0 P0 defects; 360dp / 411dp / wide / font-130% screenshot re-audit passing; TalkBack label pass on updated nav, widgets, and Dua categories; `Qibla`/`PrayerWidget` verified on real device or emulator.

### Phase 2 — Architecture Refactor, Room DB & Shared Data Layer
**Goal:** Break up the 4,815-line `MainActivity.kt`, introduce ViewModels/Repositories + AndroidX/Room (or SQLDelight), and eliminate triple JSON parsing.  
**Scope:** Package-by-feature modularization (`core/data`, `core/design`, `feature/reader`, `feature/library`, `feature/wallpaper`, `feature/widgets`, `feature/prayer`, `feature/duas`, `feature/journey`, `feature/backup`), single `QuranRepository` serving App + Wallpaper + Widgets, Room schema v1 (Library items, notes, tags, collections, reading history, future-ready migrations), FTS4/FTS5 search index off the main thread, coroutine-based I/O, and baseline unit/DAO migration tests. Decide View-binding vs progressive Jetpack Compose migration here.  
**Dependencies:** Phase 1 green baseline.  
**Quality Gates:** Peak RAM reduced (single catalog load); zero main-thread JSON parsing or DB queries (StrictMode clean); Room migration tests passing; 100% feature parity with Phase 1.

### Phase 3 — Live Wallpaper & App Widget Overhaul
**Goal:** Make REMEMBER surfaces best-in-class, responsive, customizable, and battery-friendly.  
**Scope:** Implement `show_wallpaper_clock` (+ `time_numerals`), `wallpaper_text_scale`, `wallpaper_high_contrast`, `wallpaper_reduced_motion`; lock-screen clock clearance presets; off-main-thread `StaticLayout` caching; remove per-card `Paint` allocation; `android:settingsActivity` in `verse_wallpaper.xml`; faithful in-app live preview matching canvas renderer; `targetCellWidth`/`targetCellHeight` + Material You dynamic-color widget option (`values-v31`); `Chronometer` live countdown on Prayer widget; optional Daily Ayah & Streak widgets; `1 min` rotation battery warning.  
**Dependencies:** Phases 1–2.  
**Quality Gates:** Wallpaper jank-free frame times (`<16ms` redraw); preview matches live canvas; verified on ≥2 Android API levels (e.g., API 26/29 + API 34/35) and large-font/narrow launchers.

### Phase 4 — Qur'an Reader & Study Depth
**Goal:** Bring bundled Tafsir & Word-by-Word into the Reader and deliver a world-class offline reading experience.  
**Scope:** Ayah-level English Mukhtasar Tafsir expandable sheet (with CC BY 4.0 Tafsir Center attribution), inline/expandable Word-by-Word English glosses (all 77,429 tokens), Surah-to-Surah prev/next navigation, Surah directory metadata (Arabic name, meaning, Makki/Madani, ayah count), `"Load previous ayahs"` when deep-linking mid-Surah, direct Pin/Note/Tag sheet inside Reader, Mushaf page-by-page RTL swipe reading mode (following bundled 604-page index), and Arabic font selector (licensed Uthmani/Naskh font with license verification).  
**Dependencies:** Phases 1–2; `islamic-auditor` sign-off on Tafsir attribution, WBW, and Arabic font glyph shaping.  
**Quality Gates:** All 6,236 ayahs & diacritics intact (dataset integrity test passing); zero clipping on Arabic harakat & Malayalam conjuncts; smooth scrolling on mid-range device; Reader session time & Continue Reading persisted accurately.

### Phase 5 — Library, Unified Search & Backup v2
**Goal:** Unify search UX across all screens and make user data durable, portable, and safely migratable.  
**Scope:** Single shared SearchBar component + FTS-backed instant debounced search (Home global, Reader, Library, Topics, Dictionary, Duas); Library sort options (Surah order, recently added, recently opened, pinned-first), batch actions, explicit Pin/Bookmark toggles; Backup schema v2 with SHA-256 integrity checksum, duplicate-key rejection, **Merge vs Replace** dialog, optional AES-GCM passphrase encryption, opt-in inclusion of Journey/Reader/Prayer/Jummah/DND/Memorization prefs, v1 → v2 import migration, and automated background-thread export/import.  
**Dependencies:** Phase 2 (Room DB).  
**Quality Gates:** Search `<100ms` p95 across 6,236 ayahs & 77,429 words; Backup v1 backward-compatibility & corruption-rejection unit tests passing; zero data loss on simulated process death.

### Phase 6 — Prayer, Qibla, Hijri & Daily Companion Polish
**Goal:** Maximize reliability and clarity of daily worship utilities.  
**Scope:** Safer DND default (`INTERRUPTION_FILTER_ALARMS`/`PRIORITY` option), replace `STREAM_ALARM` mutation with standard notification/alarm audio channel best practices, clean up stale notification channels, in-app OEM battery/alarm reliability guide card, `Qibla` dedicated quick-access route + sensor calibration overlay, expand Hijri observance notes (balanced/sourced, keeping moon-sighting disclaimers), and true rotating Daily Ayah + Home share/save actions (with Arabic + translation).  
**Dependencies:** Phases 1–2; `islamic-auditor` review of Hijri observance wording & prayer fiqh disclosures.  
**Quality Gates:** DND/reminder reschedule verified across reboot/time-change/timezone/already-in-DND scenarios; Qibla accuracy & dark mode verified visually.

### Phase 7 — Audio Recitation (Media3)
**Goal:** Add optional, offline-first Qur'an recitation without sacrificing zero-network privacy for core features.  
**Scope:** Legal/licensing clearance for initial Hafs 'an 'Asim reciter(s); Media3 `MediaSessionService` + `DownloadService`; `INTERNET` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permissions with clear user disclosure; Surah-level playback (MVP) or ayah-by-ayah playback (preferred for memorization); **no fabricated timestamps**; selective per-Surah/Juz download, Wi-Fi-only toggle, SHA-256 verification, storage usage & delete UI; persistent mini-player, speed control, repeat ayah/range/Surah, sleep timer.  
**Dependencies:** Phase 2 + **completed reciter licensing & source-register approval**.  
**Quality Gates:** Core app works 100% in Airplane Mode; playback survives screen off / lock / call interruption / Bluetooth disconnect; audio file checksum & partial-download recovery verified; attribution visible in player & About.

### Phase 8 — Memorization (Hifz) & Spaced Repetition
**Goal:** Provide a calm, effective offline Hifz & muraja'ah companion.  
**Scope:** Room schema (`memorization_items`, `memorization_reviews`, `memorization_plans`), SM-2 scheduler with unit tests, `NEW` / `LEARNING` / `REVIEWING` / `MEMORIZED` workflow, Sabaq/Sabqi/Manzil daily queue, learning modes (hide/reveal text, first-word hint, progressive word masking, optional audio loop when Phase 7 is ready), preset plans (e.g., Juz 'Amma, Al-Mulk, Al-Kahf first/last 10), daily reminder notification (opt-in), and Backup v2 integration.  
**Dependencies:** Phase 2 (Phase 7 enhances with audio drills, not strictly blocking).  
**Quality Gates:** SM-2 edge cases covered by unit tests (lapses, ease floor, timezone rollover); zero loss of progress across restart/restore; clear separation from Reading XP.

### Phase 9 — Journey, Reflections, Duas & Arabic Learning Expansion
**Goal:** Deepen the LEARN pillar with authentic, scholarly-verified content and gentle habit tools.  
**Scope:** Configurable daily reading goal, Surah/Juz completion map & calendar heatmap, opt-in reading streak reminders, personal reflection notes linked to ayahs, expanded Duas collection (morning/evening adhkar, tasbih counter, bookmarking) **only after scholarly verification**, Dictionary pagination + word frequency counts + save-to-vocabulary flashcards + optional licensed Arabic root index, and expanded Malayalam UI string coverage (moving from `UiMalayalam` exact-match map to standard `res/values-ml/strings.xml`).  
**Dependencies:** Phases 2, 4, 5 + human scholarly review of any new duas/adhkar/topic tags/Malayalam strings.  
**Quality Gates:** Every new religious entry carries source ref, grading/status, and `VERIFIED` sign-off in `CONTENT_VERIFICATION_STATUS.md`; `values-ml` coverage metric tracked automatically.

### Phase 10 — Release Hardening, Accessibility, Performance & Distribution
**Goal:** Prepare for broad public distribution (Play Store / F-Droid / signed GitHub Releases).  
**Scope:** Release signing & R8/ProGuard shrinking rules, baseline profile generation, full TalkBack & Switch Access manual test pass (completing `UI_UX_TEST_PLAN.md`), WCAG AA contrast verification across all 4 themes, automated UI/screenshot regression tests (Robolectric/Paparazzi or Maestro), memory/ANR/battery profiling on low-end API 26 device, privacy policy & Data Safety form, Play policy compliance review (permissions, exact alarms, media foreground service), and release-blocking Islamic authenticity sign-off.  
**Dependencies:** Phases 1–9.  
**Quality Gates:** Zero release-blocking authenticity/security/P0/P1 defects; signed release APK/AAB smoke-tested on physical devices (narrow, normal, tablet, Android 8–15, English & Malayalam).

---

## 7. Summary of Outstanding Risks & Decisions Needed
1. **Product decision (Coordinator/Owner):** Confirm **4-tab** (`Home`, `Qur'an`, `Library`, `More`) vs **5-tab** (`Home`, `Qur'an`, `Prayer`, `Library`, `More`) bottom navigation before Phase 1 coding starts (`README.md` specifies 4; `docs/ui-audit/UI_UX_AUDIT.md` suggested 5).
2. **Product decision:** Decide whether the `#RRGGBB` custom wallpaper hex dialog stays (update `README.md`) or is removed (match `README.md`).
3. **Architecture decision:** Confirm Phase 2 migration target — **Room + ViewModel** with progressive Compose vs View-binding only.
4. **Licensing gate (Phase 7 blocker):** No audio reciter or timestamp dataset may be selected until explicit redistribution/streaming terms and Hafs alignment are verified in `docs/ISLAMIC_CONTENT_SOURCE_REGISTER.md`.
5. **Unverified runtime items:** Because this Phase 0 audit is read-only and no JDK/Android SDK build ran here, physical-device tests remain unverified for wallpaper lock-screen clock overlap, OEM alarm/DND timing, Qibla magnetic sensor accuracy, Malayalam conjunct rendering in widgets across launchers, and TalkBack traversal.
