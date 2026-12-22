# QA Master Checklist & Phase 0 Audit — Ayah on Unlock

**Audit date:** 2026-12-22 (Updated post-Wave 3 final verification)  
**Branch / commit:** `feature/ayah-on-unlock-redesign` (Phase 0 baseline `f30ece3`; verified through Wave 3 on top of `f6a8bae`)  
**Role:** `qa-sec-auditor` (Phase 0) / `verifier` (Phase 1–Wave 3 updates)  
**Execution note:** Phase 0 findings remain documented below for full audit traceability. Final Wave 3 verification executed locally with JDK 17 + Android SDK 34 + Gradle 8.7: `assembleDebug` PASS (`10,914,418` B), `assembleRelease` R8 PASS (`4,765,867` B, `56.3%` smaller, `lintVitalRelease` 0 errors), `testDebugUnitTest` PASS (**40/40**), `lintDebug` PASS (**0 errors, 170 warnings**), and `python scripts/verify_religious_data.py --check-attributions` PASS (**9/9 SHA-256, 11/11 attribution tokens**). On-device / emulator / TalkBack / RTL / Perfetto checks remain **Manual-only / Unrun**.

---

## 0.1 Waves 1–3 Final Verified Delta (2026-12-22)

- **Architecture & Dead Code (`PERF-01`, `PERF-08`):** Deleted orphaned `VerseService.kt` and `BootReceiver.kt` (`913f9c6`). Added shared async singleton `QuranDataRepository` (single background parse across app/wallpaper/widget), SQLite `UserDataStore` (`ayah_companion.db` v1 with separate `ayah_notes` table and idempotent legacy migration), pure-Kotlin `NavigationBackStack`, `SpacedRepetitionEngine` (SM-2), and `BackupManager` (schema v2, SHA-256, cache staging surviving process death, Merge vs Replace).
- **Wallpaper & Widgets (`PERF-04`, `PERF-03` partial):** Wired all 5 dead wallpaper settings (`show_wallpaper_clock`, `time_numerals`, `wallpaper_text_scale`, `wallpaper_high_contrast`, `wallpaper_reduced_motion`), fixed Tafsir overflow drop order + indicator height, reset `tafsirPageIndex`, guarded `isPreview()`, preallocated `Paint` in `WordCardLayout`, and wired `verse_widget_style` in `VerseWidgetProvider` (`c336aae`).
- **Audio, Memorization & Reader (`PERF-02`):** Added Media3 `1.4.1` (`ExoPlayer` + `Session`), `AudioCatalog`, `AudioPlaybackService` (`MediaSessionService`, Surah-level only — NO fabricated ayah timestamps), `AudioDownloadManager` (user-initiated `.part`→`.mp3`), `MemorizationController` (Hifz/SM-2 UI), and `ReaderPanelHelper` (Comfortable / 604-page Mushaf / Focus modes + Tafsir/WBW/ML footnotes/Source panels). Moved `shareVerseCardImage()` off the main thread with `try/finally` `bitmap.recycle()` and `malayalamTypeface`.
- **Network Permissions Updated:** Added `INTERNET`, `FOREGROUND_SERVICE`, and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` specifically for opt-in Media3 audio streaming/download; core Qur'an reading, wallpaper, widgets, prayer, Qibla, Hijri, and Duas remain 100% offline.
- **Release Hardening (R8):** Added `app/proguard-rules.pro` and enabled `isMinifyEnabled = true` + `isShrinkResources = true` on `release` (`4,765,867` B unsigned APK vs `10,914,418` B debug APK — **`56.3%` smaller**).
- **Malayalam & Unit Tests:** `UiMalayalam.kt` deduplicated (12 dupes removed, 59 entries added → 554 unique keys) + container `contentDescription` translation. **40/40 JVM unit tests PASS** (`AudioCatalogTest` 8, `BackupManagerTest` 6, `DesignTokensTest` 4, `NavigationBackStackTest` 4, `PrayerDndLogicTest` 5, `PrayerTimesCalculatorTest` 5, `QiblaDirectionTest` 2, `SpacedRepetitionEngineTest` 6).
- **Remaining Honest Limitations:** Physical device / emulator / TalkBack / RTL / font-scaling / Perfetto runs unexecuted; `lintDebug` has `170` warnings (mostly `SetTextI18n` from programmatic Views); GitHub push pending user PAT; human P0 scholarly & licensing gates (`P0-1`, `P0-2`, `P0-4`, `P0-5`, reciter streaming terms) still open. See [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).

---

## 0. Phase 1 Stage C Verified Delta (2026-12-22)

- **Added permission:** `<uses-permission android:name="android.permission.VIBRATE" />` (normal install-time permission in `AndroidManifest.xml` fixing `[MissingPermission]` x2 at `MainActivity.kt:4012-4013` for the prayer reminder vibration preview).
- **Backup privacy (`SEC-01`):** `android:allowBackup="false"`, `res/xml/backup_rules.xml`, and `res/xml/data_extraction_rules.xml` exclude `wallpaper_settings.xml` from full backup, cloud backup, and device-transfer.
- **Prayer & DND (`SEC-04`, `SEC-05`, `PERF-05`, `PERF-06`):** `PrayerWidgetProvider` switched `0` → `TypedValue.COMPLEX_UNIT_SP`; `PrayerDndReceiver` switched `INTERRUPTION_FILTER_NONE` → `INTERRUPTION_FILTER_ALARMS`; `PrayerDndScheduler` computes Jumu'ah duration (`before + after`, clamped `5..180`); `PrayerSchedule` prunes stale `prayer_<name>_*` channels and uses `setAndAllowWhileIdle` for the 15s volume restore.
- **Custom views & lint hygiene (`PERF-09`):** `PrayerDayDialView` and `QiblaCompassView` preallocate `RectF`/`Path`, expose `applyTheme(...)`, and use `Typeface.NORMAL`. `styles.xml` sets `windowLightStatusBar = true` and `tools:targetApi="27"` on `windowLightNavigationBar`. `VerseWallpaperService.kt:679` annotated `@SuppressLint("WrongConstant")` (constants equal `1` across API 26–34). **`VerseService.kt` (`PERF-08`) is NOT deleted yet** — annotated `@SuppressLint("ForegroundServiceType")` with `TODO(Phase 2)` pending explicit user approval for removal.
- **Design system, IA & attributions:** `DesignTokens.kt` (4 palettes × Light/Dark/System = 7 WCAG-verified variants), 4-tab bottom nav (`Home · Qur’an · Library · More`), Malayalam typography isolation in `applyGeneralFont()`, dark widget preview / dark search highlight / Reader `‹ Back` / `volumeSlider.contentDescription` / 48dp Home chip & Change button / Maghrib disclosure / Asr label clarity, offline **Sources & Licenses** card (11/11 tokens), and `runCatching` on external links (`SEC-08`).
- **Automated JVM Tests (`16/16 PASS`):** `DesignTokensTest` (4), `PrayerDndLogicTest` (5), `PrayerTimesCalculatorTest` (5), `QiblaDirectionTest` (2).
- **CI (`.github/workflows/build.yml`):** Runs `python3 scripts/verify_religious_data.py --check-attributions` and `./gradlew assembleDebug testDebugUnitTest --no-daemon`.

---

## 1. Executive Summary

| Category | Status | Headline Finding |
|---|---|---|
| **Automated Testing & CI** | **CRITICAL GAP** | **0** unit tests, **0** instrumentation tests, **0** UI/screenshot tests; CI runs `gradle assembleDebug --no-daemon` only (no lint, no tests). |
| **Security & Privacy** | **HIGH RISK** | `android:allowBackup` defaults to `true` with no `backup_rules.xml` / `data_extraction_rules.xml`, exposing `prayer_latitude`/`prayer_longitude` to Android cloud backup & D2D transfer despite UI copy claiming coordinates stay on-device. |
| **Permissions & Components** | **MEDIUM** | Zero `INTERNET` permission (good offline-first posture), `PendingIntent`s use `FLAG_IMMUTABLE` (good), `VerseCardProvider` validates filename regex + canonical path (good); however, `PrayerDndReceiver` uses `INTERRUPTION_FILTER_NONE` (silences alarms), `Geocoder` performs implicit OS-backed geocoding, and exported widget receivers allow external `ACTION_NEW_AYAH` spam. |
| **Dependencies** | **LOW** | Single external runtime dependency: `com.batoulapps.adhan:adhan:1.2.1` (no CVEs known statically; no lockfile/dependency-verification configured). Build stack (`AGP 8.5.2`, `Kotlin 1.9.24`, `compileSdk/targetSdk 34`, `minSdk 26`, no `gradlew` wrapper). |
| **Performance & Memory** | **HIGH RISK** | `13.93 MB` of raw JSON assets loaded **synchronously on the main thread** independently in 3 places (`MainActivity`, `VerseWallpaperService`, `VerseWidgetProvider`). `shareVerseCardImage()` allocates & PNG-compresses `1200×1200+` bitmaps on the main thread. `WordCardLayout.draw()` allocates `Paint` per word card. |
| **Dead / Broken Features** | **HIGH RISK** | 4 wallpaper settings (`wallpaper_reduced_motion`, `wallpaper_high_contrast`, `wallpaper_text_scale`, `show_wallpaper_clock`) are saved & backed up in `MainActivity` but **never read** by `VerseWallpaperService.kt`. `VerseService.kt` & `BootReceiver.kt` are unregistered dead code. |
| **Accessibility** | **P0/P1 DEFECTS** | Multiple WCAG AA failures (`1.05:1` dark search highlight, `1.12:1` `PrayerDayDialView`, `1.21:1` `QiblaCompassView`, `2.90:1` dark widget preview). 6-tab bottom nav clips `"Personalize"` at 360dp / wraps at 130%. `PrayerWidgetProvider` passes pixel units (`0`) to `setTextViewTextSize()`. Sub-48dp targets (`32dp`, `36dp`, `44dp`, `46dp`). |
| **i18n & Malayalam** | **HIGH RISK** | **No `res/values-ml/strings.xml`**. Localization uses runtime tree-walker `UiMalayalam.kt` (`495` unique keys, `12` duplicates) covering **50.9%** (`113/222`) of sampled static `MainActivity` literals. Skips `contentDescription` on non-`TextView` containers (nav items), skips dialogs/toasts, and is unused in wallpaper/widgets/notifications. |
| **Licensing & Authenticity** | **RELEASE BLOCKER** | In-app About screen omits required CC BY 4.0 / MIT / ISC / OFL attributions (Tafsir Center, quran-meta, QSAC, word-by-word, Noto Sans Malayalam) and opens GitHub URL without `runCatching`. |

---

## 2. Existing Test Inventory & Automation Gaps

### 2.1 Verified Current Inventory

| Test Type | Path / Config | Count | Status |
|---|---|---|---|
| Local JVM Unit Tests | `app/src/test*` | **0** | Directory does not exist |
| Instrumented / UI Tests | `app/src/androidTest*` | **0** | Directory does not exist |
| Robolectric / Screenshot Tests | `app/build.gradle.kts` | **0** | No test dependencies declared |
| Test Framework Dependencies | `app/build.gradle.kts` | **0** | Only `implementation("com.batoulapps.adhan:adhan:1.2.1")` |
| Android Lint / Detekt / Ktlint | `.github/workflows/build.yml` | **0** | CI runs only `gradle assembleDebug --no-daemon` |
| Gradle Wrapper (`gradlew`) | Repo root | **Missing** | CI installs Gradle 8.7 externally; no pinned wrapper |
| Manual Test Plan | `UI_UX_TEST_PLAN.md` | 29 checks | All marked `[MANUAL — POST-IMPLEMENTATION]`; 0 executed |
| External UI Audit (one-off JVM) | `docs/ui-audit/UI_UX_AUDIT.md` | 76 renders | Run outside repo via temporary harness at `8be16bd`; not committed |

### 2.2 High-Value Automation Opportunities (Recommended by Phase)

| Priority | Suite | Concrete Targets | Recommended Tooling |
|---|---|---|---|
| **P0** | Data integrity unit tests | Validate `verses.json` (6,236 ayahs, 114 surahs, sequential IDs, non-blank Arabic/EN), `malayalam_translation.json` (114 chapters, 6,236 ayahs, coordinate parity), `quran_structure.json` (604 pages / 30 juz / 60 hizb / 556 rukus), `ayah_tafsir_mukhtasar_en.json`, `ayah_topics.json`, `dua_catalog.json` | JUnit 5 / JUnit 4 (`src/test`) |
| **P0** | Pure-logic unit tests | `VerseCatalog.parseReference()`, `VerseCatalog.filter()`, `VerseTopicFilters.matches()`, `AppearanceColors` contrast/luminance/`parseHex()`, `PrayerTimesCalculator`, `QiblaDirection.bearingDegrees()`, `TimeNumerals.format()`, `UiMalayalam` duplicate-key check & coverage regression test | JUnit (`src/test`) |
| **P1** | Backup/restore unit tests | Round-trip schema v1 export/import, legacy `"Verse on Unlock"` app name, missing `pins`/`collections`/`library_items`, oversized >2 MB rejection, invalid ayah key rejection, coordinate exclusion verification, custom color vs preset precedence | JUnit + org.json / Robolectric |
| **P1** | Screenshot & layout regression tests | Render all primary & secondary screens in dark/light, `360dp`, `411dp`, `800dp` wide, `1.3x` font scale, RTL (`ar`), Malayalam (`ml`) | Robolectric Native Graphics + Roborazzi/Paparazzi (formalize the one-off audit from `docs/ui-audit/`) |
| **P1** | Instrumentation / E2E smoke tests | Clean-install onboarding, 4-tab navigation, Qur'an search & reader scroll persistence, Library add/edit/note/delete/undo, Prayer permission denial flow, `VerseCardProvider` path traversal rejection | AndroidX Test / Espresso or **Maestro** YAML flows |
| **P2** | DB migration tests (when Room/SQLite lands) | Schema export + `MigrationTestHelper` for Phase 2+ storage migration from `SharedPreferences` | Room Testing (`androidx.room:room-testing`) |
| **P2** | CI Hardening | Add `gradlew` wrapper, `lintDebug`, `testDebugUnitTest`, dependency vulnerability scan, and PR trigger (`on: [push, pull_request]`) to `.github/workflows/build.yml` | GitHub Actions |

---

## 3. Security, Privacy, Permission, Backup & Dependency Risks

| ID | Severity | Area | File & Line(s) | Confirmed Finding | Remediation |
|---|---|---|---|---|---|
| **SEC-01** | **P0 / High** | Cloud Backup / Privacy | `AndroidManifest.xml:11-16`; `MainActivity.kt:1301` | `android:allowBackup` is omitted (defaults to `true`) and neither `android:fullBackupContent` (`backup_rules.xml`) nor `android:dataExtractionRules` (`data_extraction_rules.xml`) exists. On Android, `wallpaper_settings.xml` (including **exact GPS coordinates `prayer_latitude`/`prayer_longitude` and saved location profiles**) **will be backed up to Google Drive / transferred D2D**, contradicting the in-app promise *"Saved coordinates stay on this device."* | Add `android:allowBackup="false"` OR add explicit `res/xml/backup_rules.xml` & `res/xml/data_extraction_rules.xml` excluding `wallpaper_settings` sensitive keys (or split coordinates into a dedicated excluded `SharedPreferences` file `prayer_location_private`). |
| **SEC-02** | **P1** | Backup Data Integrity | `MainActivity.kt:4144-4151, 4160, 4183` | `pendingBackupJson` is kept only in an `Activity` field (not saved in `onSaveInstanceState`). If the Activity is destroyed/recreated while the SAF document picker is open, export silently returns without writing or showing an error. | Persist draft export via `ViewModel`/temp cache file or generate JSON inside the SAF callback after URI selection (on a background thread). |
| **SEC-03** | **P1** | Backup Encryption / Completeness | `MainActivity.kt:4084-4092, 4144-4147` | Backups are plaintext unencrypted JSON (honestly disclosed in UI, acceptable for local portability). However, `backupPreferenceKeys` omits `app_dark_theme`, `interface_language`, `reader_*` display settings, `general_font_family`, `prayer_dnd_*`, `jummah_*`, and `prayer_location_profiles_json` (while correctly excluding raw coordinates). Also `restoreBackup()` lines `4303-4308` vs `4313-4319` duplicate validation for `wallpaper_background_color` with inconsistent bounds (`Int.MIN_VALUE..-1L`). | Offer optional user-passphrase AES-GCM encryption in a future phase; document exact exported vs excluded keys; unify `wallpaper_background_color` validation. |
| **SEC-04** | **P1** | DND / Alarm Safety | `PrayerDndScheduler.kt:85, 48-56` | Automatic prayer DND sets `INTERRUPTION_FILTER_NONE` (**Total Silence**, which blocks even alarms & emergency-bypass calls unless priority mode is used!). End-of-DND alarm uses inexact `setAndAllowWhileIdle`, so under Doze the phone can remain silenced longer than requested. | Switch default to `INTERRUPTION_FILTER_PRIORITY` (or let user choose Priority vs Total Silence with explicit warning); persist `restore_filter` & DND end timestamp to handle Doze/reboot recovery. |
| **SEC-05** | **P1** | Shared Alarm Volume Override | `PrayerSchedule.kt:164-226` | Uses `MODIFY_AUDIO_SETTINGS` to temporarily boost global `STREAM_ALARM` volume and schedules a **15s inexact `alarmManager.set()`** to restore it. If delayed/killed/sleeping, user's alarm volume stays altered until reboot (`PrayerScheduleChangeReceiver`). | Gate clearly behind opt-in disclosure; use `AudioFocus` or restore on notification dismissal/timeout via exact/resilient cleanup; warn user that Android controls final alarm volume. |
| **SEC-06** | **P2** | Exported Receiver Abuse | `AndroidManifest.xml:38-48`; `VerseWidgetProvider.kt:59-77` | `VerseWidgetProvider` is `android:exported="true"` (required for `APPWIDGET_UPDATE`). Its `onReceive()` accepts `ACTION_NEW_AYAH` from **any** app without verifying sender or widget ownership, allowing external broadcast spam to repeatedly load/render widgets & consume `goAsync()` worker time. | Use an explicit-only internal PendingIntent action/data or separate unexported receiver for `ACTION_NEW_AYAH` (keep only `APPWIDGET_UPDATE` on the exported provider). |
| **SEC-07** | **P2** | Implicit Network Usage Disclosure | `MainActivity.kt:2031-2053` | App declares **0 `INTERNET` permission** (verified across entire `app/src/main`) and makes **0 direct HTTP/WebView/Socket calls**. Good! However, `android.location.Geocoder.getFromLocation()` delegates to the OS geocoder backend, which may perform network lookup via Google Play Services. | Disclose accurately in About & Privacy copy that optional reverse-geocoding for city names uses the device's system geocoder service (and can be avoided by manual coordinates / saved profile names). |
| **SEC-08** | **P2** | Uncaught External Intent Exceptions | `MainActivity.kt:1560, 3340` | `ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS` (`:1560`) and GitHub `QURAN_DATA_SOURCES.md` URL (`:3340`) call `startActivity()` without `runCatching`, risking `ActivityNotFoundException` on stripped ROMs or devices without a browser. | Wrap all `startActivity()` calls in `runCatching` with a user-friendly Toast fallback (matching `:3329, :3335`). |
| **SEC-09** | **P2** | Raw Thread & Context Retention | `MainActivity.kt:2031-2053` | `resolvePrayerCityName()` spawns an unmanaged `Thread` holding an implicit `this@MainActivity` reference for the duration of `Geocoder.getFromLocation()`. Also uses deprecated `getFromLocation(lat, lon, 1)` (API 33+ provides async `GeocodeListener`). | Guard with `isDestroyed`/`isFinishing`, use `applicationContext` for `Geocoder`, and use API 33+ async callback on Tiramisu+. |
| **SEC-10** | **P2** | Dependency & Supply Chain | `build.gradle.kts:2-3`; `app/build.gradle.kts:8-14, 24`; `.github/workflows/build.yml` | Single runtime dependency: `com.batoulapps.adhan:adhan:1.2.1` (widely used Java prayer-time library; check upstream for newer releases when upgrading). **No `gradlew` wrapper** (CI fetches Gradle 8.7 unpinned by checksum), **no R8/ProGuard (`isMinifyEnabled`)**, **no `targetSdk 35/36` readiness** (Android 15 edge-to-edge & `systemUiVisibility` deprecation). | Commit `gradlew` + `gradle-wrapper.properties` with `distributionSha256Sum`; configure Gradle dependency verification; plan `targetSdk 35` + edge-to-edge migration; enable R8 shrinking for release builds with keep rules. |
| **SEC-11** | **P3** | Data Storage (Unencrypted Prefs) | `MainActivity.kt:64`; `PrayerLocationProfiles.kt:10` | All app state (bookmarks, notes, tags, collections, GPS coordinates, location profiles, reading stats) is stored in a single plaintext `SharedPreferences` file (`wallpaper_settings`). Private to app sandbox on non-rooted devices; **do not** store secrets here. Note: mixing coordinates + user notes + widget state in one prefs file makes backup/exclusion brittle. | Split into Room/SQLite (library, notes, reading history) + dedicated `prayer_location_private` prefs (excluded from backup) + DataStore/prefs (UI settings). |
| **SEC-12** | **P3** | Positive Security Controls (Verified Good) | `AndroidManifest.xml:18-71`; `VerseCardProvider.kt:31-41`; `VerseWidgetProvider.kt:152-166`; `PrayerWidgetProvider.kt:40-43`; `PrayerSchedule.kt:117-118, 129-131, 167-168, 200-202, 222-224`; `PrayerDndScheduler.kt:44, 54, 75` | • Zero `INTERNET` permission.<br>• All `PendingIntent`s use `FLAG_IMMUTABLE`.<br>• `VerseCardProvider` is `exported="false"`, `grantUriPermissions="true"`, read-only (`mode == "r"`), strict filename regex `verse_[0-9]+_[0-9]+_[0-9]+\.png`, AND canonical parent directory check against path traversal.<br>• Share intent (`MainActivity.kt:2799-2803`) properly sets `clipData` + `FLAG_GRANT_READ_URI_PERMISSION`.<br>• Backup import caps stream read at `2,000,000` bytes (`MainActivity.kt:4192`) and caps array lengths (6,236 ayahs / 100 collections).<br>• Zero `Log.*` calls in `MainActivity.kt`.<br>• `PrayerReminderReceiver`, `PrayerDndReceiver`, `PrayerScheduleChangeReceiver` are all `exported="false"`. | Keep these controls intact during Phase 1+ refactors; add unit/instrumentation tests to prevent regressions. |

### 3.1 Permissions Audit (`app/src/main/AndroidManifest.xml`)

| Permission | Declared Line | Actually Used? | Where Used | Risk / Note |
|---|---|---|---|---|
| `ACCESS_COARSE_LOCATION` | L4 | Yes (opt-in) | `MainActivity.kt:2058-2062` | Requested only when user taps current location. |
| `ACCESS_FINE_LOCATION` | L5 | Yes (opt-in) | `MainActivity.kt:2057-2062, 2071` | Optional; manual coordinate entry works without granting. |
| `POST_NOTIFICATIONS` | L6 | Yes (opt-in, API 33+) | `MainActivity.kt:1525-1528`; `PrayerSchedule.kt:162` | Properly checked before posting; toggle reverts if denied. |
| `ACCESS_NOTIFICATION_POLICY` | L7 | Yes (opt-in DND) | `PrayerDndScheduler.kt:29, 81`; `MainActivity.kt:1560` | Special access; guarded by `isNotificationPolicyAccessGranted`. |
| `RECEIVE_BOOT_COMPLETED` | L8 | Yes | `PrayerScheduleChangeReceiver` (`AndroidManifest.xml:61`) | Reschedules reminders, DND, restores alarm volume, refreshes widget. |
| `MODIFY_AUDIO_SETTINGS` | L9 | Yes (opt-in volume) | `PrayerSchedule.kt:185-226` | Normal permission; used only for optional alarm volume boost (see SEC-05). |
| `INTERNET` | Not declared | No | None (note OS `Geocoder`, SEC-07) | Strong offline-first posture. |
| `SYSTEM_ALERT_WINDOW` / `FOREGROUND_SERVICE*` | Not declared | Dead code only | `VerseService.kt` (unregistered) | Delete dead `VerseService.kt` & `BootReceiver.kt`. |

---

## 4. Performance, Memory, Battery & Reliability Risks

### 4.1 Asset Footprint (Measured)

| File | Size (Bytes) | Size (MB) | Notes |
|---|---|---|---|
| `assets/verses.json` | 8,069,392 | **7.70 MB** | 6,236 ayahs + word-by-word array + Surah context |
| `assets/malayalam_translation.json` | 4,331,534 | **4.13 MB** | QuranEnc v1.0.3 verbatim snapshot |
| `assets/ayah_tafsir_mukhtasar_en.json` | 1,805,444 | **1.72 MB** | 6,236 English Mukhtasar entries |
| `assets/quran_structure.json` | 313,432 | 0.30 MB | Page/Juz/Hizb/Ruku metadata |
| `assets/ayah_topics.json` | 69,902 | 0.07 MB | QSAC topic tag index |
| `assets/dua_catalog.json` | 13,066 | 0.01 MB | 18 dua entries |
| `assets/*.txt` (licenses) | 5,567 | 0.01 MB | OFL + MIT license texts |
| **Total `assets/`** | **14,608,337** | **13.93 MB** | Uncompressed JSON (APK zips it down to ~5.6 MB, but runtime RAM parses all of it) |
| `res/font/noto_sans_malayalam.ttf` | 504,204 | 0.48 MB | Variable font |

### 4.2 Confirmed Performance, Memory & Battery Issues

| ID | Severity | Component | File & Line(s) | Problem | Remediation |
|---|---|---|---|---|---|
| **PERF-01** | **P0 / High** | Cold start & Wallpaper ANR | `MainActivity.kt:65-67`; `VerseWallpaperService.kt:109, 132-207`; `VerseWidgetProvider.kt:184-204` | **Three independent full-catalog JSON parses** (`verses.json` + `malayalam_translation.json` + tafsir/topics/structure) execute in memory with no shared cache or SQLite index. **`MainActivity` and `VerseWallpaperService` parse on the main thread** (`onSurfaceCreated()` / `by lazy`). On low-end devices this causes startup freezes, wallpaper ANRs, and **3× redundant RAM footprint**. | Move dataset to a prebuilt/indexed **SQLite (Room) database** or shared application-level lazy repository with background coroutine/executor loading; query only needed ayahs/Surahs instead of holding 6,236 full objects × 3 in RAM. |
| **PERF-02** | **P1** | Share Card Bitmap OOM / Jank | `MainActivity.kt:2742-2789` | `shareVerseCardImage()` allocates a `1200 × (1200+)` `ARGB_8888` Bitmap (unbounded height for long ayahs like 2:282!), draws `StaticLayout`, runs `Bitmap.compress(PNG, 100)`, and deletes stale cache files **synchronously on the UI thread**. `bitmap.recycle()` is not in a `try/finally` block (leaks on exception). Also does not apply `noto_sans_malayalam` typeface (`:2755`). | Move to background executor; wrap `bitmap.recycle()` in `finally`; cap max bitmap height or scale down / paginate long ayahs; apply `noto_sans_malayalam` when Malayalam is selected. |
| **PERF-03** | **P1** | Wallpaper Render Loop Allocations | `VerseWallpaperService.kt:310-314, 361-404, 455-486, 612-623, 710-713` | `drawWallpaper()` runs on main thread, allocates `TextPaint`/`Paint`/`Typeface` every frame, runs iterative `while` loops rebuilding `StaticLayout` until text fits, and `WordCardLayout.draw()` allocates a **new `Paint` inside the draw loop for every word card**. Repeatedly calls `getSharedPreferences("wallpaper_settings", MODE_PRIVATE)` (`:70, 210, 216, 297, 328`) instead of reusing `wallpaperPreferences`. | Reuse pre-allocated `Paint`/`Typeface` fields; cache computed `StaticLayout` per `(verseKey, width, height, prefsHash)`; render off the main thread when feasible; reuse `wallpaperPreferences`. |
| **PERF-04** | **P1** | Dead / Unwired Wallpaper Settings | `MainActivity.kt:1110, 1112, 4582, 4589` vs `VerseWallpaperService.kt` | **0 references** in `VerseWallpaperService.kt` for `wallpaper_reduced_motion`, `wallpaper_high_contrast`, `wallpaper_text_scale`, `show_wallpaper_clock`, and `general_font_family`. Toggling them in UI saves/backs up prefs with **zero visible effect** on the wallpaper! | Either wire all 4 controls into `VerseWallpaperService.drawWallpaper()` + `carouselRunnable` (critical for accessibility!) or hide unimplemented toggles until implemented. |
| **PERF-05** | **P1** | `PrayerWidgetProvider` px Bug & Main-thread Work | `PrayerWidgetProvider.kt:15-17, 39, 56` | `views.setTextViewTextSize(id, 0, 22f)` passes unit **`0` (`COMPLEX_UNIT_PX`)** instead of `TypedValue.COMPLEX_UNIT_SP` (`2`)! On 3×/4× density screens, `22px` ≈ **7dp** and `10px` ≈ **3.3dp** — virtually unreadable. Also runs `PrayerSchedule.next()` synchronously in `BroadcastReceiver.onUpdate`. | Change unit from `0` to `TypedValue.COMPLEX_UNIT_SP` (`2`); offload work with `goAsync()` if needed. |
| **PERF-06** | **P1** | Unbounded NotificationChannel Accumulation | `PrayerSchedule.kt:155-160, 182-183` | `soundChannelId()` creates a **new permanent system `NotificationChannel`** for every `(prayer, tone.hashCode())`. Changing notification tones repeatedly permanently clutters Android App Info notification settings. | Clean up/delete unused old channels for that prayer (`manager.deleteNotificationChannel(...)`) when tone changes, OR use a fixed per-prayer channel set. |
| **PERF-07** | **P2** | `VerseWallpaperService` Uncaught `check()` Crash | `VerseWallpaperService.kt:145-153` | Unlike `loadMalayalamTranslations()`, `loadVerses()` throws uncaught `error()`/`check()` if `verses.json` ever fails validation — crashing the live wallpaper service cleanly into blank/system fallback. | Guard with `runCatching`, log error, and render a graceful fallback message. |
| **PERF-08** | **P2** | Handler / Listener Leaks & Dead Code | `MainActivity.kt:279-282`; `VerseService.kt`; `BootReceiver.kt` | `MainActivity.onDestroy()` does not call `removeCallbacksAndMessages(null)` on `widgetUpdateHandler`, `undoHandler`, or `locationHandler`. `VerseService.kt` (reads entire 7.7 MB `verses.json` on main thread per unlock!) and `BootReceiver.kt` are unregistered dead legacy files. | Remove pending callbacks in `onDestroy()`; delete dead `VerseService.kt` and `BootReceiver.kt`. |
| **PERF-09** | **P2** | `QiblaCompassView` Per-frame Allocation | `QiblaCompassView.kt:71, 59, 68, 82` | Allocates a new `Path()` object inside `onDraw()` on every sensor event. Tick lengths (`13f`, `7f`) and label offsets (`18f`, `30f`) are raw pixels, not density-scaled `dp`. | Pre-allocate/reuse `Path` and scale tick/label offsets by `resources.displayMetrics.density`. |
| **PERF-10** | **P2** | Widget `goAsync()` Timeout & Cache Side Effect | `VerseWidgetProvider.kt:18-30, 128-131` | First cold widget update parses 12 MB of JSON inside a `goAsync()` broadcast receiver (~10s ANR window). Also `eligibleVerses()` silently resets `favorites_only = false` as a side effect. | Share SQLite/repository layer (fast indexed lookup); log/notify user if `favorites_only` must disable. |
| **PERF-11** | **P3** | Full-tree Re-render & Battery Notes | `MainActivity.kt:316-354, 4636-4647`; `VerseWallpaperService.kt:295-302` | `showTab()` destroys and rebuilds the entire view hierarchy programmatically on every tab switch (no RecyclerView/Compose virtualization for 114 Surahs or long reader lists — 7,040 dp Surah scroll per `UI_UX_AUDIT.md #11`). Wallpaper carousel advances every **8s** while visible (pauses when hidden — good battery guard, though must respect `wallpaper_reduced_motion`!). | Introduce `RecyclerView` or Jetpack Compose `LazyColumn` in Phase 1/2 redesign. |

---

## 5. Accessibility & Internationalization (i18n) Audit

### 5.1 WCAG 2.1 Contrast Ratios (Computed Directly from Source Hex Values)

| Status | Ratio | Pair & Location | Foreground | Background |
|---|---|---|---|---|
| **FAIL** | **1.05 : 1** | **Dark search highlight** (`MainActivity.kt:2816-2817`) — `COLOR_TEXT` on pale yellow | `#EAF0EC` | `#FFE7A8` |
| **FAIL** | **1.12 : 1** | **`PrayerDayDialView` text** (`PrayerDayDialView.kt:36`) — hardcoded dark ink on dark theme | `#17231F` | `#101715` |
| **FAIL** | **1.21 : 1** | **`QiblaCompassView` text** (`QiblaCompassView.kt:43`) — hardcoded dark ink on dark theme | `#202923` | `#101715` |
| **FAIL** | **1.51 : 1** | Brand Sand as text on light White (must only be used as fill/accent on dark) | `#F6CD72` | `#FFFFFF` |
| **FAIL** | **2.90 : 1** | **Dark widget preview body** (`MainActivity.kt:972`, confirmed by `UI_UX_AUDIT.md #5`) | `#101715` | `#286C50` |
| **FAIL (AA)** | **4.14 : 1** | Light `COLOR_GAME_GOLD` on White (`MainActivity.kt:105`) — passes AA Large only | `#B56B00` | `#FFFFFF` |
| **FAIL (AA)** | **4.26 : 1** | Dark `COLOR_DISABLED` on Surface (`MainActivity.kt:103`) | `#77857D` | `#18211E` |
| PASS AA | 4.52 : 1 | Wallpaper accent `#3BD7C5` on Slate (`AppearanceColors.kt:22, 49`) | `#3BD7C5` | `#46515C` |
| PASS AA | 5.38 : 1 | Light secondary text on Mist (`MainActivity.kt:93, 100`) | `#5B685F` | `#F4F6F1` |
| PASS AA | 6.27 : 1 | Light brand Leaf on White; Dark primary button white on `#286C50` | `#FFFFFF` | `#286C50` |
| PASS AA | 8.19 : 1 | Widget heading on dark widget bg (`widget_verse.xml:17`) | `#C8D9D0` | `#123D35` |
| PASS AA | 9.37 : 1 | Dark secondary text on bg (`MainActivity.kt:93, 100`) | `#B1BDB6` | `#101715` |
| PASS AA | 11.06 : 1 | Light brand Forest on Mist; Wallpaper primary on Sand | `#123D35` | `#F4F6F1` |
| PASS AA | 12.04 : 1 | Light primary button white on Forest | `#FFFFFF` | `#123D35` |
| PASS AA | 14.88 : 1 | Light primary text Ink on Mist | `#17231F` | `#F4F6F1` |
| PASS AA | 15.73 : 1 | Dark primary text on bg | `#EAF0EC` | `#101715` |
| PASS AA | 21.00 : 1 | Wallpaper white on black | `#FFFFFF` | `#000000` |

> Also note from `UI_UX_AUDIT.md #16`: Journey light-theme `0 day streak` (`#B56B00` on `#F0EBFF` = **3.56:1**, fails AA).  
> Cold-start splash bug: `res/values/styles.xml:8, 10` sets `windowLightStatusBar=false` on light `statusBarColor=@color/app_background` (`#F4F6F1`) — white status bar icons flash briefly before `MainActivity.onCreate()` sets `COLOR_PRIMARY`.

### 5.2 Touch Targets (< 48dp Confirmed)

| Control | Size | File & Line | Severity |
|---|---|---|---|
| Location `Set` / `Change` toggle | `minHeight = 32dp` | `MainActivity.kt:1329` | **P1** |
| Prayer tone cycle `ImageButton` | `36dp × 36dp` | `MainActivity.kt:2161-2162, 2224` | **P1** |
| Verse widget `New ayah` button | `height = 36dp` | `widget_verse.xml:63`, `widget_verse_malayalam.xml:63` | **P1** |
| Home location chip | `minHeight = 44dp` | `MainActivity.kt:505-506` (`UI_UX_AUDIT.md #4, #15`) | **P2** |
| Other sub-48dp controls | `44dp` / `46dp` | `MainActivity.kt:2201, 2672-2673, 3074` | **P2** |
| `jummahTime` `EditText` | No explicit `minHeight` (~36-40dp) | `MainActivity.kt:1568-1573` | **P2** |

### 5.3 TalkBack, Motion, Dynamic Font Scaling & Keyboard/Focus

- **TalkBack labels:** Good baseline (`72` `contentDescription` assignments in `MainActivity.kt`), **but gaps remain:**
  - `volumeSlider` `SeekBar` (`MainActivity.kt:1543`) lacks an accessible label/state announcement.
  - `updateDisclosureButton()` (`MainActivity.kt:4695`) hardcodes `"Double-tap to close/open"` in `contentDescription` (redundant TalkBack usage hint + untranslated in Malayalam!).
  - `PrayerWidgetProvider.kt:81-88` embeds Unicode glyphs (`☾`, `☀`, `◷`, `↘`, `★`) in text strings (though root `contentDescription` mitigates it).
  - `applyUiLocalization()` skips `contentDescription` on **non-`TextView` views** (e.g., the 6 bottom navigation `LinearLayout` items at `MainActivity.kt:459` stay English in Malayalam UI mode!).
- **Reduced Motion:** `animateToggleFeedback()` (`MainActivity.kt:4721-4738`) runs `View.animate().scaleX(1.1f)` without checking `Settings.Global.ANIMATOR_DURATION_SCALE` or `wallpaper_reduced_motion`. On wallpaper, `wallpaper_reduced_motion` is **not read at all** (`PERF-04`).
- **Dynamic Font Scaling (130%+):**
  - Bottom nav grows in height (`80dp` at `fontScale >= 1.3f`, `MainActivity.kt:361`), **not width** — 6 items clip `"Personalize"` at 360dp and wrap `"Personaliz / e"` at 1.3× (`UI_UX_AUDIT.md #2`).
  - `UI_UX_AUDIT.md #6, #10`: Dua meaning `maxLines=2` without `ellipsize` clips `38px` at 1.3×; Home Quick access times clip `18px` at 1.3×; 10sp prayer labels fall below Material's 12sp floor.
  - `PrayerDayDialView.kt:89-92` scales center text by `scaledDensity` inside a fixed `0.31f` radius — risk of overflow at large font scale (needs verification on device).
  - `VerseWallpaperService.kt` handles long verses gracefully via adaptive shrink loops (`:455-486`).
- **Orientation / Process Recreation:** `onSaveInstanceState` (`MainActivity.kt:264-268`) persists only `active_tab` and `active_tab_scroll` — **loses** `pendingBackupJson`, active search queries, expanded disclosures, reader focus state, and open dialogs.
- **Keyboard / Focus Navigation:** All nav items & rows set `isFocusable = true`, though programmatic `LinearLayout` screens lack explicit `nextFocus*` or `accessibilityHeading` semantics; **manual D-pad/keyboard traversal verification required**.

### 5.4 RTL & Arabic Rendering

- `android:supportsRtl="true"` is properly enabled in `AndroidManifest.xml:15`.
- Arabic text uses `TEXT_DIRECTION_RTL` in `StaticLayout` (`VerseWallpaperService.kt:407, 461, 475`, `MainActivity.kt:2759`) and XML `android:textDirection="rtl"` (`widget_verse*.xml:32, 39`).
- **Confirmed RTL defects:**
  - `MainActivity.kt` contains **28 hardcoded `leftMargin` / `rightMargin` / `paddingLeft` / `paddingRight` usages** (e.g., lines `393, 602, 661, 690, 796, 877, 1145, 1150, 1160, 1165`), preventing proper horizontal mirroring in RTL system locales.
  - `VerseWallpaperService.kt` sets `Paint.Align.LEFT` on 5 paints (`:366, 372, 384, 390, 397`) — harmless inside centered `StaticLayout`, though fragile if switched to start-aligned layouts.
  - **No bundled Arabic typeface** (`res/font/` contains only `noto_sans_malayalam.ttf`). Arabic falls back to system serif/sans across screens (`UI_UX_AUDIT.md #14`), causing inconsistent diacritic/shadda shaping.

### 5.5 Malayalam Interface Coverage & Language Separation (Exact Delta)

| Metric | Value | Source |
|---|---|---|
| `res/values/strings.xml` entries | **10** | App/widget/wallpaper strings only |
| `res/values-ml/` directory | **Does not exist** | `values/` and `values-v31/` only |
| Runtime dictionary (`UiMalayalam.kt`) | **507 total pairs / 495 unique keys** | **12 duplicate keys** (`Duas`, `Hijri calendar`, `Open Prayer Times`, `Qibla compass`, `Search`, `Search ayahs`, `Select an option`, `Share issue report`, `Surahs`, `That collection already exists.`, `Topics`) |
| `MainActivity.kt` static UI literals sampled | **222** | Exact-match regex extraction |
| Exact-matched in `UiMalayalam.kt` | **113 / 222 (50.9%)** | **109 unmatched (49.1%)** |
| Notable unmatched UI strings | `"Begin"`, `"Personalize"`, `"Clear Library"`, `"Browse filters"`, `"Copy"`, `"Edit"`, `"Arabic size"`, `"Back ›"`, `"Details"`, `"Accent"`, `"Background"`, `"Add Qur’an widget"`, `"Add prayer widget"`, `"All saved ayahs"`, `"DND duration after prayer"`, etc. | Static literals not covered by `UiMalayalam.kt` |
| `UiMalayalam` usage in `VerseWallpaperService.kt` | **0** | Wallpaper labels (`"AYAH TAFSIR"`, `"TRANSLATION 1 / 2"`, `"Surah ... · Ayah ..."`) stay English |
| `UiMalayalam` usage in `VerseWidgetProvider.kt` / `PrayerWidgetProvider.kt` | **0** | Widget labels/headings/countdowns stay English (`widget_prayer_next.xml` even hardcodes English instead of `@string/`) |
| `applyUiLocalization()` multi-line bug | `MainActivity.kt:406-409` | Splits on `\n` and translates **only line 2**, leaving line 1 in English! |
| `applyUiLocalization()` non-`TextView` bug | `MainActivity.kt:404-425` | Skips `contentDescription` on `LinearLayout` / `ImageView` / `ImageButton` (including bottom nav tabs!) |
| `applyGeneralFont()` clobber risk | `MainActivity.kt:4636-4647` | Overwrites `typeface` on **every `TextView`**, clobbering `noto_sans_malayalam` or Arabic font whenever `serif`/`monospace` is selected |
| **UI language vs Qur'an translation separation** | **PASS (architecturally)** | Stored as separate keys: `interface_language` (`"en"`/`"ml"`) vs `translation_language` (`"english"`/`"malayalam"`). Word-by-word glosses remain English as documented. |

> **Recommendation:** Replace `UiMalayalam.kt` runtime tree-walking with proper Android string resources (`res/values/strings.xml` + `res/values-ml/strings.xml`) in Phase 1/2 so widgets, wallpaper, dialogs, toasts, TalkBack labels, and plurals localize cleanly and compile-time lint flags missing translations.

---

## 6. Traceability Matrix vs `UI_UX_TEST_PLAN.md`

Legend: **DEFECT** = static/audit defect already confirmed in current code; **PARTIAL** = feature present in code but has gaps/unwired pieces; **UNTESTED** = implemented in code, requires manual/device verification; **AUTOMATED** = covered by automated tests (**none yet**).

| Test Plan Section / Check | Priority | Current Code Status | Automated Tests | Known Defects / Notes |
|---|---|---|---|---|
| **1.1 First-run setup** | P1 | PARTIAL / UNTESTED | None | `showIntro()` (`MainActivity.kt:186-231`) is a single screen with no language/translation choice and no wallpaper preview (`UI_UX_AUDIT.md #16`). |
| **1.2 Home / current ayah / Continue Reading** | P1 | PARTIAL / DEFECT | None | Still shows 6-tab nav; greeting/Hijri date 0dp collision (`UI_UX_AUDIT.md #3`); raw GPS coordinates (`UI_UX_AUDIT.md #4`). Needs manual check after Phase 1 redesign. |
| **1.3 Navigation discoverability** | P1 | **DEFECT (P0)** | None | **6 bottom tabs** (`Home · Qur’an · Duas · Prayer · Library · Personalize`) at `MainActivity.kt:432-439`, contradicting `UI_UX_TEST_PLAN.md` & `README.md` (4 tabs: `Home, Qur’an, Library, More`). |
| **2.1 Search** | P1 | PARTIAL / DEFECT | None | 4 inconsistent search implementations (`UI_UX_AUDIT.md #7`); dark highlight **1.05:1** (`MainActivity.kt:2816-2817`). Needs offline multi-script test. |
| **2.2 Qur'an & Wallpaper filter disclosures** | P1 | UNTESTED | None | `updateDisclosureButton()` appends redundant English TalkBack hint (`MainActivity.kt:4695`). Manual TalkBack check needed. |
| **2.3 Reader state, scroll, translation** | P1 | UNTESTED | None | `tab_scroll_*` persisted in prefs; rotation/force-stop state retention untested on device. |
| **2.4 Comfort / focus modes** | P2 | UNTESTED | None | `reader_focus_mode`, `reader_arabic_size_sp` exist (`MainActivity.kt:2827-2830`); untested visually & across rotation. |
| **2.5 Verse actions** | P1 | PARTIAL / DEFECT | None | `shareVerseCardImage()` runs Bitmap/PNG on main thread without Malayalam font (`PERF-02`). Other actions untested on device. |
| **3.1 Library filters** | P1 | PARTIAL / DEFECT | None | `Clear Library` outranks content; filter dropdown lacks chevron; clipped hint (`UI_UX_AUDIT.md #8`). |
| **3.2 Library edit, delete, undo** | P1 | UNTESTED | None | Undo banner (`MainActivity.kt:363-399`) exists; needs manual & unit verification. |
| **4.1 Location denial & confirmation** | P1 | UNTESTED | None | Permission flow exists (`MainActivity.kt:2056-2111`); Geocoder lacks fallback wording & city caching needs device test. |
| **4.2 Calculation settings** | P1 | UNTESTED | None | `PrayerTimesCalculator` uses `adhan:1.2.1`; no unit test verifying times vs reference timetables. |
| **4.3 Notifications & next reminder** | P1 | **DEFECT** | None | `POST_NOTIFICATIONS` checked properly, **but** permanent channel bloat (`PERF-06`), `INTERRUPTION_FILTER_NONE` (`SEC-04`), and 15s volume boost (`SEC-05`). |
| **5.1 Hijri calendar** | P1 | UNTESTED | None | Uses ICU `IslamicCalendar` (`MainActivity.kt:23`); detached `‹` `›` glyph arrows (`UI_UX_AUDIT.md #9`). |
| **5.2 Wallpaper preview / system status** | P1 | **DEFECT** | None | 4 wallpaper settings are **unwired** in `VerseWallpaperService.kt` (`PERF-04`). OS lock-screen targeting is manual-only. |
| **6.1 RTL & Malayalam** | P0 | **DEFECT (P0)** | None | `values-ml/` missing; 50.9% literal coverage; `applyUiLocalization` bugs; 28 hardcoded `left/right` margins; no Arabic font bundled; share card ignores Malayalam font. |
| **6.2 TalkBack & larger text** | P0 | **DEFECT (P0)** | None | `"Personaliz / e"` wrap at 1.3×; Dua/Quick access clipping; `volumeSlider` unlabeled; nav `contentDescription` untranslated; `PrayerDayDialView` scaling risk. |
| **6.3 Narrow / landscape / tablet / foldable** | P1 | **DEFECT** | None | `"Personalize"` clips at 360dp; tablet is stretched phone column (`UI_UX_AUDIT.md #13`). Landscape/foldable untested. |
| **6.4 Reduced swipe dependency** | P1 | UNTESTED | None | Requires full manual tap-only / Back navigation pass on device. |
| **6.5 Touch targets, selection, contrast** | P1 | **DEFECT (P1)** | None | Sub-48dp targets (`32dp`, `36dp`, `44dp`, `46dp`); 5 failing contrast pairs (`1.05:1` to `2.90:1`). |
| **6.6 Visual hierarchy & restrained surfaces** | P2 | PARTIAL | None | Verified via `docs/ui-audit/`; Library & More need structural cleanup. |
| **6.7 App dark theme** | P2 | PARTIAL / DEFECT | None | Dark default confirmed (`MainActivity.kt:92`). Cold-start light status bar flash (`styles.xml:10`); dark bugs in search highlight, dial, compass, widget preview. |
| **Reg.1 Four destinations & grouped More** | P1 | **DEFECT (P0)** | None | Current branch still ships 6 tabs with `Personalize`. |
| **Reg.2 Reader content safety** | P0 | UNTESTED | None | Requires automated assertion that Arabic, translation, and ref cannot be hidden simultaneously. |
| **Reg.3 Legacy saved data** | P1 | UNTESTED | None | No migration unit test exists. |
| **Reg.4 Backup compatibility** | P1 | **DEFECT** | None | `pendingBackupJson` lost on recreation (`SEC-02`); `allowBackup` defaults to `true` exposing GPS coordinates (`SEC-01`). |
| **Reg.5 Simplified routes** | P1 | **DEFECT** | None | Current branch still has `Duas` & `Prayer` in bottom nav instead of grouped `More`. |
| **Reg.6–9 Journey / Gamification** | P1/P2 | UNTESTED | None | No unit tests verifying +10 XP deduplication, isolation from Library/Wallpaper/Prayer, or reset boundary. |

---

## 7. Phase-by-Phase Quality Gate Checklist

Every Phase PR/release must pass **all applicable gates** before advancing.

### A. Functional Gate
- [ ] Bottom navigation matches IA spec (`Home · Qur’an · Library · More`, or agreed ≤5-tab decision) with no clipping at `360dp` and `1.3×` font scale.
- [ ] Every visible setting/toggle actually drives behavior (zero dead controls — fix/remove `PERF-04`).
- [ ] Clean-install onboarding, back navigation, and empty states work with zero dead ends.
- [ ] All SAF export/import, permission grants/denials, and external `Intent` launches survive Activity recreation and missing target apps without crashing (`SEC-02`, `SEC-08`).

### B. Visual & Design System Gate
- [x] All 7 theme variant semantic text/background pairs verified **WCAG AA** (`≥4.5:1`) via `DesignTokensTest` (4/4), and dark search highlight / dark widget preview / `QiblaCompassView` / `PrayerDayDialView` themed.
- [x] Every custom view (`PrayerDayDialView`, `QiblaCompassView`) exposes `applyTheme(...)` (`QiblaCompassView` wired at both instantiation sites; `PrayerDayDialView` not currently instantiated in `MainActivity.kt`) and widget preview uses `COLOR_ON_PRIMARY`.
- [x] `PrayerWidgetProvider` uses `TypedValue.COMPLEX_UNIT_SP`, not `COMPLEX_UNIT_PX` (`PERF-05`).
- [ ] Vector icons replace remaining Unicode glyphs (`⌾`, `⌕`, `‹`, `›`, `▾`, `▴`, `○`, `●`). *(Deferred)*
- [ ] Minimum body/caption label size `≥12sp`; `ellipsize = END` on every bounded non-Qur'anic `TextView`. *(Bottom nav & Prayer widget updated; full XML `10sp` widget sweep deferred — 6 `SmallSp` lint warnings remain.)*

### C. Data Integrity & Privacy Gate
- [x] `android:allowBackup="false"` **AND** explicit `backup_rules.xml` & `data_extraction_rules.xml` exclude `wallpaper_settings.xml` (`SEC-01`).
- [ ] Backup/restore unit tests pass for schema v1, legacy `"Verse on Unlock"`, malformed JSON, >2 MB limit, invalid ayah coordinates, and color validation (`SEC-03`). *(Phase 2)*
- [x] Offline-first invariant preserved: zero `INTERNET` permission added (only normal `android.permission.VIBRATE` added for existing reminder vibration preview); optional `Geocoder` disclosed (`SEC-07`).
- [x] Prayer DND switched from `INTERRUPTION_FILTER_NONE` to `INTERRUPTION_FILTER_ALARMS` (`SEC-04`); volume override uses `setAndAllowWhileIdle` (`SEC-05`).

### D. Accessibility & i18n Gate
- [ ] All interactive controls are **`≥48dp × 48dp`** (`32dp`, `36dp`, `44dp`, `46dp` defects fixed).
- [ ] TalkBack tested on physical device: all controls labeled (incl. `SeekBar`s, icon buttons, nav tabs), no redundant `"Double-tap..."` hints, logical focus order, no focus traps.
- [ ] `wallpaper_reduced_motion` and system `ANIMATOR_DURATION_SCALE` honored in both app animations and live wallpaper carousel.
- [ ] Hardcoded `left/right` margins/paddings replaced with `start/end` across `MainActivity.kt` (`28` sites) & verified in RTL locale (`ar`).
- [ ] `UiMalayalam.kt` replaced by `res/values-ml/strings.xml` (or brought to 100% coverage with 0 duplicates, non-`TextView` `contentDescription` fix, and wallpaper/widget support).
- [ ] UI language (`interface_language`) and Qur'an translation language (`translation_language`) remain independently selectable.
- [ ] Dynamic font scaling verified at `1.0×`, `1.3×`, `1.5×`, and `2.0×` with zero clipped primary content.

### E. Performance, Memory & Battery Gate
- [ ] JSON assets migrated to indexed Room/SQLite (or shared background-loaded repository) — **zero** full-catalog parsing on main thread (`PERF-01`).
- [ ] `shareVerseCardImage()` runs off the main thread with bounded height, `try/finally` `bitmap.recycle()`, and `noto_sans_malayalam` font (`PERF-02`).
- [ ] `VerseWallpaperService` and `QiblaCompassView` allocate zero `Paint`/`Path`/`Typeface` objects inside draw loops (`PERF-03`, `PERF-09`).
- [x] Unbounded `NotificationChannel` creation eliminated (`PERF-06` — prunes stale `prayer_<name>_*` channels).
- [ ] Dead `VerseService.kt` & `BootReceiver.kt` removed (`PERF-08`). *(Pending explicit user approval; `VerseService.kt` carries `@SuppressLint("ForegroundServiceType")` + `TODO(Phase 2)` in Phase 1.)*
- [ ] StrictMode / LeakCanary clean on debug builds (no main-thread disk/JSON reads, no leaked Activity contexts or Handler callbacks).

### F. Build & CI Gate
- [x] Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle-wrapper.properties`) committed (`b6cbbc0`).
- [x] CI runs `python3 scripts/verify_religious_data.py --check-attributions` and `./gradlew assembleDebug testDebugUnitTest --no-daemon` (adding `lintDebug` and `pull_request` trigger recommended for Phase 2).
- [x] Local `lintDebug` verified at **`0 errors, 77 warnings`**.
- [ ] `targetSdk` upgrade roadmap (API 35+ edge-to-edge, replacing deprecated `systemUiVisibility` & `onBackPressed`) tracked before Play release.
- [ ] Release build enables R8 shrinking + signed APK/AAB test.

### G. Testing Gate
- [ ] Phase 1+: Core unit tests (`VerseCatalog`, `AppearanceColors`, `PrayerTimesCalculator`, `QiblaDirection`, `BackupRestore`, `TimeNumerals`, `UiMalayalam`) green in CI.
- [ ] Formalized Robolectric screenshot baseline covering dark/light, `360dp`, `411dp`, `800dp`, `1.3×`, `ml`, `ar`.
- [ ] Device matrix pass completed on at least: oldest supported API (`26`), mid API, latest API (`34/35`), narrow phone (`360dp`), tablet (`≥800dp`), TalkBack enabled.

### H. Islamic Authenticity & Licensing Release Blockers (**P0 — NEVER WAIVE**)
- [ ] **Exact text integrity:** 6,236 Hafs ayahs match verified Tanzil/quran-json source checksums; zero inadvertent modification, dropped diacritics, or silent truncation in the reader (widgets with `maxLines=2` must clearly indicate continuation / tap to read full ayah).
- [ ] **Malayalam translation verbatim:** QuranEnc `malayalam_kunhi` v1.0.3 displayed verbatim (whitespace-safe only, footnote markers preserved) with version & source credit.
- [ ] **Bundled Arabic typeface:** Ship verified Arabic Naskh font (e.g., Amiri / Noto Naskh Arabic, OFL) so harakat, shadda, hamza, and waqf marks render accurately across OEMs.
- [ ] **Complete in-app attributions (currently MISSING — blocker):** Credit ALL bundled sources directly inside the app's About/Sources screen (offline, not GitHub-link-only!):
  - Tanzil / quran-json (Arabic text, CC BY 3.0)
  - Saheeh International (English translation)
  - QuranEnc — Abdul Hamid Haidar & Kunhi Muhammad, v1.0.3 (Malayalam translation)
  - Tafsir Center for Quranic Studies — `tafsir.net` (English Mukhtasar tafsir, CC BY 4.0 + modification notice)
  - `quran-meta` v7.0.0 (MIT)
  - QSAC — Ahmad Bilal (CC BY 4.0 + AI-assisted disclaimer)
  - `@kmaslesa/holy-quran-word-by-word-full-data` v1.0.6 (ISC)
  - `Noto Sans Malayalam` (SIL OFL 1.1)
  - Dua sources (Sunnah.com / Qur'an references & grading notes)
- [ ] **Scholarly honesty labels:** Topic tags labeled optional thematic suggestions; Hijri calendar labeled Umm al-Qura estimates (local moon-sighting may differ); prayer times & Qibla labeled calculated estimates; tafsir labeled commentary distinct from Qur'an text.
- [ ] **Audio/Memorization future gates (Phases 5–8):** Do **not** fabricate ayah-level audio timestamps; document audio reciter licenses before bundling/downloading; verify offline audio integrity via checksum.

---

## 8. Prioritized Remediation Order (Phase 0 → Phase 1 Handoff)

| Priority | Item(s) | Effort | Why First |
|---|---|---|---|
| **P0** | Navigation IA fix (4/5 tabs, restore `More`, stop 360dp/1.3× clipping) | S | Blocks usability & contradicts test plan |
| **P0** | `SEC-01` Backup rules excluding GPS coordinates (`allowBackup="false"` or XML rules) | XS | Privacy promise violation |
| **P0** | In-app offline attribution & licensing screen + `runCatching` on external links (`SEC-08`) | S | CC BY 4.0 / MIT / OFL release blocker |
| **P0** | Failing contrast fixes (`1.05:1` highlight, `1.12:1` dial, `1.21:1` compass, `2.90:1` widget preview) | XS | Unreadable UI defects |
| **P0** | Establish unit test harness + dataset integrity tests + `gradlew` wrapper | S | Safety net before any redesign |
| **P1** | Fix `PrayerWidgetProvider` `COMPLEX_UNIT_PX` → `COMPLEX_UNIT_SP` (`PERF-05`) | XS | Tiny unreadable widget text |
| **P1** | Wire or remove 4 dead wallpaper settings (`PERF-04`) | S–M | Accessibility & user trust |
| **P1** | Raise all sub-48dp targets (`32dp`, `36dp`, `44dp`, `46dp`) | S | Accessibility blocker |
| **P1** | Move `shareVerseCardImage()` off main thread + Malayalam font + `try/finally` (`PERF-02`) | S | ANR/OOM & script bug |
| **P1** | Fix `SEC-02` (`pendingBackupJson` lost on recreation), `SEC-04` (DND `FILTER_NONE`), `PERF-06` (channel bloat) | M | Data loss & alarm safety |
| **P1** | Migrate `UiMalayalam.kt` → `res/values-ml/strings.xml` + RTL `start/end` sweep | M–L | i18n, TalkBack & RTL completeness |
| **P1** | Shared background repository / SQLite index (eliminate 3× main-thread JSON parsing, `PERF-01`) | L | Startup, RAM & ANR fix |
| **P2** | Delete dead `VerseService.kt` & `BootReceiver.kt`; fix `WordCardLayout`/`QiblaCompassView` allocations; `onDestroy` cleanup | S | Tech debt & smoothness |
