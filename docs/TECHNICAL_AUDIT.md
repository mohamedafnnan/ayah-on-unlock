# Technical & Architectural Audit — Ayah on Unlock

**Audit date:** 2026-12-22  
**Repository:** `C:\Users\afnna\.gemini\antigravity\scratch\ayah-on-unlock`  
**Branch audited:** `feature/ayah-on-unlock-redesign` (rollback baseline `main` SHA: `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`)  
**Audit mode:** Strictly read-only inspection of source, resources, Gradle configuration, manifest, and CI workflow. No local build or runtime execution was possible (see [ENVIRONMENT_SETUP.md](ENVIRONMENT_SETUP.md)).

---

## 1. Existing Architecture Overview

The app is a **pure Android Framework + Kotlin** project with **zero AndroidX libraries**, no Jetpack Compose, no ViewBinding/XML screen layouts, no Fragments, no ViewModels, no Room/SQLite database, no WorkManager, no DI framework, and no automated tests.

### Build & Project Configuration

| File | Current Configuration |
|---|---|
| `settings.gradle.kts` | `rootProject.name = "VerseOnUnlock"`, single module `:app`, Google + Maven Central + Gradle Plugin Portal |
| `build.gradle.kts` | AGP `8.5.2`, Kotlin Android `1.9.24` (note: outdated vs AGP 9 / Kotlin 2.x; no version catalog `libs.versions.toml`) |
| `gradle.properties` | `org.gradle.jvmargs=-Xmx2g`, `kotlin.code.style=official` (no `android.useAndroidX` / non-transitive R flags) |
| `app/build.gradle.kts` | `namespace` & `applicationId`: `com.example.verses`; `compileSdk = 34`, `minSdk = 26`, `targetSdk = 34`, `versionCode = 1`, `versionName = "1.0"`; Java/Kotlin target 17 |
| Dependencies | **Single external dependency:** `com.batoulapps.adhan:adhan:1.2.1` |
| Build types / flavors | None configured (no `release` block, no `isMinifyEnabled`, no `isShrinkResources`, no `proguard-rules.pro`, no `signingConfigs`, no product flavors) |
| Gradle Wrapper | **Missing** (`gradlew`, `gradlew.bat`, `gradle/wrapper/*` absent) |
| Tests | **None** (`app/src/test/` and `app/src/androidTest/` do not exist) |

### Source Inventory (19 Kotlin files, 7,503 lines total)

| File | Lines | Responsibility |
|---|---|---|
| `MainActivity.kt` | 4,815 | Monolithic god-Activity (`android.app.Activity`) hosting **all 15 screens**, UI construction, navigation, state, JSON loading, backup/restore, share-card rendering, search, reading stats, location/geocoding, Qibla sensors, dialogs, and custom localization |
| `VerseWallpaperService.kt` | 738 | Live `WallpaperService` with custom Canvas renderer, Arabic/translation/tafsir pagination carousel, word cards, contrast styling, and its own JSON loader/cache |
| `UiMalayalam.kt` | 540 | Exact-match `Map<String, String>` English→Malayalam UI phrase table |
| `PrayerSchedule.kt` | 255 | `PrayerSchedule`, `PrayerReminderScheduler`, `PrayerReminderReceiver`, `PrayerScheduleChangeReceiver` |
| `VerseWidgetProvider.kt` | 208 | Resizable home-screen Qur'an verse `AppWidgetProvider` with `goAsync()` + single-thread executor and its own JSON loader/cache |
| `VerseService.kt` | 160 | **Dead/unregistered** legacy foreground overlay service (`TYPE_APPLICATION_OVERLAY`, `FOREGROUND_SERVICE_TYPE_SPECIAL_USE`) |
| `VerseCatalog.kt` | 103 | Loads `verses.json` + `ayah_topics.json` + `quran_structure.json`, reference parsing, filtering |
| `PrayerDndScheduler.kt` | 94 | `PrayerDndScheduler` + `PrayerDndReceiver` (inexact AlarmManager DND toggling for daily prayers and Jumu'ah) |
| `PrayerDayDialView.kt` | 94 | Custom `View` rendering daily prayer progression dial |
| `PrayerWidgetProvider.kt` | 90 | Next-prayer `AppWidgetProvider` (dark/light, compact/expanded, countdown/schedule/time variants) |
| `QiblaCompassView.kt` | 84 | Custom `View` + `QiblaDirection` true-north bearing math |
| `AppearanceColors.kt` | 74 | Named wallpaper presets, legacy custom hex handling, luminance/contrast helpers |
| `PrayerLocationProfiles.kt` | 60 | Up to 20 saved location profiles serialized as JSON inside `SharedPreferences` |
| `PrayerTimesCalculator.kt` | 46 | Thin wrapper over `com.batoulapps.adhan.PrayerTimes` |
| `VerseCardProvider.kt` | 42 | Read-only `ContentProvider` serving generated PNG share cards from `cacheDir/verse_cards` (regex-guarded filename + canonical path check) |
| `DuaCatalog.kt` | 38 | Loads `dua_catalog.json` (18 entries) |
| `VerseTopicFilters.kt` | 35 | Hardcoded 5-category topic taxonomy mapping to QSAC tags |
| `TimeNumerals.kt` | 25 | Optional Western→Arabic-Indic digit formatting |
| `BootReceiver.kt` | 13 | **Dead/unregistered** receiver launching unregistered `VerseService` |

### Bundled Offline Assets (`app/src/main/assets/`, ~14.6 MB total)

| Asset | Size | Notes |
|---|---|---|
| `verses.json` | 8,069,392 B | 6,236 ayahs: Arabic, English (Saheeh), words, Surah meta, unused `context` |
| `malayalam_translation.json` | 4,331,534 B | QuranEnc Malayalam Kunhi v1.0.3 (114 chapters, 6,236 ayahs) |
| `ayah_tafsir_mukhtasar_en.json` | 1,805,444 B | English Mukhtasar tafsir (CC BY 4.0) — loaded **only** by `VerseWallpaperService` |
| `quran_structure.json` | 313,432 B | `quran-meta` 7.0.0 Hafs page/juz/hizb/ruku (556 rukus) |
| `ayah_topics.json` | 69,902 B | QSAC subset |
| `dua_catalog.json` | 13,066 B | 18 occasion-based Duas |
| `NotoSansMalayalam-OFL.txt` | 4,477 B | OFL 1.1 notice for bundled `res/font/noto_sans_malayalam` |
| `QURAN_META_LICENSE.txt` | 1,090 B | MIT notice |

### Component & Lifecycle Architecture

- **No `Application` subclass:** No shared dependency container, process-wide data cache, or crash/StrictMode setup.
- **Activity (`MainActivity`):** Extends legacy `android.app.Activity` (not `ComponentActivity`/`AppCompatActivity`). Builds every screen imperatively via `LinearLayout` inside a single `ScrollView` (`pageHost.removeAllViews()` on every tab switch). No `RecyclerView` or view recycling — large lists (114 Surahs, dictionary, search, library) inflate all rows directly.
- **Services:** Only `VerseWallpaperService` is registered (`BIND_WALLPAPER`, exported). `VerseService` is NOT registered in `AndroidManifest.xml`.
- **BroadcastReceivers (manifest-registered):**
  - `VerseWidgetProvider` (exported, `APPWIDGET_UPDATE`; custom `NEW_WIDGET_AYAH` handled internally)
  - `PrayerWidgetProvider` (exported, `APPWIDGET_UPDATE`)
  - `PrayerReminderReceiver` (not exported)
  - `PrayerDndReceiver` (not exported)
  - `PrayerScheduleChangeReceiver` (not exported; `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`)
- **ContentProvider:** `VerseCardProvider` (not exported, `grantUriPermissions="true"`, authority `com.example.verses.versecards`). Strong path-traversal guard on `openFile()`.
- **Workers:** **None** (no `WorkManager` / `JobScheduler`). Scheduling uses `AlarmManager.setAndAllowWhileIdle` (inexact) and a `Handler` inside `VerseWallpaperService` (visibility-gated).
- **Networking:** No `INTERNET` permission in `AndroidManifest.xml`. Only outbound network-adjacent call is `android.location.Geocoder.getFromLocation()` in `resolvePrayerCityName()` (which depends on platform backend).

### Data Persistence, Database & Migration Strategy

- **No SQLite / Room / DataStore.** Every single piece of app state lives in **one untyped `SharedPreferences` file**: `"wallpaper_settings"` (`MODE_PRIVATE`).
- Stored data includes: theme/appearance, wallpaper settings, active/queued verse keys, translation language, prayer settings/offsets/tones/lead times, **GPS coordinates & up to 20 location profiles (JSON string)**, favorites (`StringSet`), pins (`StringSet`), notes (`favorite_note_<key>`), tags (`favorite_tags_<key>`), collections (`library_collections` JSON string), **read history** (`read_ayah_keys` `StringSet` up to 6,236 items + unbounded daily `read_ayahs_YYYY-MM-DD` keys + unbounded `recent_ayah_<key>` timestamps), scroll positions (`tab_scroll_<tab>`), topic mismatch reports, and per-widget verse keys.
- **Migration strategy:** None beyond ad-hoc boolean flags (`library_saved_migration_v2`, `intro_seen_v1`).
- **Android Auto Backup:** `android:allowBackup` is NOT set in `AndroidManifest.xml` (defaults to `true` on Android) and no `dataExtractionRules` / `fullBackupContent` XML is defined. **GPS coordinates and personal notes are therefore eligible for OS cloud backup**, contradicting the privacy statement on the in-app Backup page ("Saved coordinates stay on this device").

### Navigation, DI & State Management

- **Navigation:** String-constant switch statement in `MainActivity.showTab(tab)` (`15` tabs: `home`, `wallpaper`, `quran`, `library`, `topics`, `dictionary`, `stats`, `backup`, `prayer`, `qibla`, `calendar`, `widgets`, `more`, `duas`, `about`). **No back stack** — `onBackPressed()` jumps straight to `TAB_MORE` from any non-primary destination.
- **DI:** None. Components access `getSharedPreferences("wallpaper_settings", MODE_PRIVATE)` directly (22 call sites across 7 files) and instantiate their own JSON parsers/caches.
- **State management:** Mutable fields on `MainActivity` + direct `SharedPreferences` reads/writes + `OnSharedPreferenceChangeListener` side effects (e.g., changing any `prayer_*` pref re-schedules alarms and refreshes widgets). `onSaveInstanceState` saves `active_tab` and `active_tab_scroll`, but `active_tab_scroll` is never read back in `onCreate()`.

### CI/CD

- Single workflow `.github/workflows/build.yml`: runs on every `push` and `workflow_dispatch` on `ubuntu-latest` with Temurin Java 17 + Gradle 8.7 (`gradle assembleDebug --no-daemon`), uploading `app-debug.apk` as artifact `ayah-on-unlock-apk`.
- **Missing from CI:** no unit tests, no Android lint, no Kotlin compiler warning checks, no asset/JSON schema validation, no PR-specific checks, no release build verification, no caching/wrapper consistency (`gradle-version: 8.7` hardcoded in workflow).

---

## 2. Baseline Build & Test Results

- **Local build (`gradle assembleDebug` / `.\gradlew.bat`):** **BLOCKED / NOT RUN** — JDK 17 (`javac`), Gradle, Gradle Wrapper, and Android SDK are not installed locally (exact errors recorded in [ENVIRONMENT_SETUP.md](ENVIRONMENT_SETUP.md)).
- **Unit tests / Instrumentation tests:** **NONE EXIST** (`app/src/test/` and `app/src/androidTest/` are absent).
- **Prior CI / audit evidence (not re-verified by this audit):** `docs/ui-audit/UI_UX_AUDIT.md` states `app-debug.apk` built cleanly (5.6 MB) at commit `8be16bd` (prior to `de3e87e` and `f30ece3`). This audit did **not** re-build commit `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`.

---

## 3. Confirmed Defects

Every item below was verified directly in source code (no speculation).

### D1. Bottom navigation ships 6 tabs ("Personalize") vs documented 4 tabs ("More")
- **Affected file(s):** `app/src/main/java/com/example/verses/MainActivity.kt:431-485`, `README.md:67,73`
- **Existing behavior:** `renderBottomNavigation()` renders 6 tabs (`Home`, `Qur’an`, `Duas`, `Prayer`, `Library`, `Personalize`), mapping `Personalize` to `TAB_MORE`.
- **Problem:** Exceeds Material 3–5 item ceiling, clips at 360 dp and wraps at 1.3× font scale (also confirmed in `docs/ui-audit/UI_UX_AUDIT.md`), contradicts README and IA.
- **Proposed solution:** Restore 4 (or 5 max) top-level tabs matching final Phase 1 IA (`Home`, `Qur'an`, `Library`, `More`), with proper Navigation component / Compose NavigationBar.
- **Priority:** **P0**
- **Dependencies:** Phase 1 Design System IA sign-off.
- **Complexity:** Small (immediate fix) / Medium (as part of Compose/Navigation migration).

### D2. Synchronous 12–14 MB JSON parsing on the main thread (ANR risk)
- **Affected file(s):** `MainActivity.kt:65-67`, `VerseCatalog.kt:32-75`, `VerseWallpaperService.kt:109,132-207`
- **Existing behavior:** `MainActivity` lazily parses `verses.json` (8.07 MB), `malayalam_translation.json` (4.33 MB), `quran_structure.json` (313 KB), `ayah_topics.json` (70 KB), and `dua_catalog.json` (13 KB) on the UI thread on first access. `VerseWallpaperService.onSurfaceCreated()` parses all of those **plus** `ayah_tafsir_mukhtasar_en.json` (1.81 MB) synchronously on the main thread.
- **Problem:** High cold-start latency, dropped frames, and real ANR risk on low/mid-end devices. Unwrapped `check(...)` / `error(...)` in `VerseWallpaperService.loadVerses()` will crash the wallpaper service if an asset is malformed.
- **Proposed solution:** Move catalog storage into a pre-packaged or lazily indexed SQLite/Room database (with FTS for search) and/or load asynchronously on `Dispatchers.IO` with a single process-wide repository cache and safe error handling.
- **Priority:** **P0**
- **Dependencies:** `Application` container or DI + Room/Coroutines (or executor cache as interim).
- **Complexity:** Medium–Large.

### D3. Three duplicate in-memory parsers/caches for the same ~14 MB Qur'an dataset
- **Affected file(s):** `MainActivity.kt:65-67,4385-4398`, `VerseWallpaperService.kt:33-34,132-207`, `VerseWidgetProvider.kt:86-87,184-204`
- **Existing behavior:** Activity, WallpaperService, and VerseWidgetProvider each parse and retain separate full copies of `verses.json` and `malayalam_translation.json` using different data classes (`CatalogAyah` vs `Verse`, `Map<String, String>` vs `Map<Pair<Int, Int>, String>`).
- **Problem:** Up to 3× memory bloat in the same process, inconsistent text/tafsir access (only WallpaperService loads tafsir), and duplicated validation logic.
- **Proposed solution:** Centralize in a single `QuranRepository` (backed by Room/SQLite with FTS4/FTS5 or shared lazy cache) accessible from UI, WallpaperService, and Widgets.
- **Priority:** **P1**
- **Dependencies:** D2.
- **Complexity:** Medium.

### D4. Wallpaper layout never drops `AYAH TAFSIR` when space is tight; `tafsirPageIndex` not reset; `1f` px shrink loop
- **Affected file(s):** `VerseWallpaperService.kt:224,265,470-486,508-511,560-576`
- **Existing behavior:**
  1. Lines 509–510 only drop `includeWords` and `includeReference`; `includeContext` (`AYAH TAFSIR`) is never dropped even when `totalHeight() > safeHeight`, contradicting README line 101 ("context first, then word cards, then the reference").
  2. Lines 224 and 265 reset `translationPageIndex = 0` on verse change, but never reset `tafsirPageIndex = 0`.
  3. Lines 471–486 repeatedly rebuild `StaticLayout` inside a `while` loop shrinking text down to `1f` px (unreadable, main-thread CPU spike).
- **Problem:** Clipped or overlapping tafsir panel on compact/landscape viewports, stale tafsir page index on new ayah, potential jank/unreadable micro-text.
- **Proposed solution:** Enforce strict drop order (`context` -> `words` -> `reference` or configurable priority while guaranteeing no clip), reset both page indices in one `setCurrentVerse()` helper, and cap minimum readable font size with safe pagination fallback.
- **Priority:** **P1**
- **Dependencies:** None (isolated to `VerseWallpaperService.kt`).
- **Complexity:** Small.

### D5. `PrayerWidgetProvider` passes raw pixels (`COMPLEX_UNIT_PX`) to `setTextViewTextSize` & runs on main thread
- **Affected file(s):** `PrayerWidgetProvider.kt:15-17,20-25,39,45,56`
- **Existing behavior:** `views.setTextViewTextSize(R.id.prayer_widget_name, 0, if (expanded) 27f else 22f)` and line 56 (`12f`/`10f`) pass unit `0` (`TypedValue.COMPLEX_UNIT_PX`) instead of `TypedValue.COMPLEX_UNIT_SP` (`2`). `onUpdate()` also calculates schedules synchronously on the main thread.
- **Problem:** Text renders tiny (unscaled px) on xxhdpi/xxxhdpi devices and ignores system font scaling.
- **Proposed solution:** Switch to `TypedValue.COMPLEX_UNIT_SP` (or migrate widgets to Jetpack Glance) and move calculation off main thread with `goAsync()`.
- **Priority:** **P1**
- **Dependencies:** None (for quick fix); Glance migration optional later.
- **Complexity:** Small.

### D6. `PrayerDndScheduler.nextJummahStart()` skips today's Friday Jumu'ah & stalls on active DND
- **Affected file(s):** `PrayerDndScheduler.kt:58-72,83-85`
- **Existing behavior:**
  1. `nextJummahStart()` sets `DAY_OF_WEEK = FRIDAY` and resets time to `00:00:00.000`, then checks `if (timeInMillis <= nowMillis) add(DAY_OF_YEAR, 7)`. On any Friday after midnight, today's upcoming Jumu'ah is skipped until next Friday.
  2. In `PrayerDndReceiver.onReceive()`, `ACTION_START` returns early when `currentInterruptionFilter != INTERRUPTION_FILTER_ALL` without calling `PrayerDndScheduler.schedule(context)`, leaving future prayer DND unscheduled until reboot/time change/app open.
- **Problem:** Missed Jumu'ah DND every Friday; DND chain silently breaks after one conflict.
- **Proposed solution:** Add `jummah_time_minutes - before_minutes` **before** comparing `<= nowMillis`, and always call `PrayerDndScheduler.schedule(context)` when `ACTION_START` skips.
- **Priority:** **P1**
- **Dependencies:** None.
- **Complexity:** Small.

### D7. `AndroidManifest.xml` omits `allowBackup` / `dataExtractionRules` (privacy mismatch)
- **Affected file(s):** `app/src/main/AndroidManifest.xml:11-16`, `MainActivity.kt:1296-1301`
- **Existing behavior:** `android:allowBackup` is omitted (defaults to `true`) with no backup exclusion rules, so Android Auto Backup can copy `wallpaper_settings.xml` (including **saved GPS coordinates** and location profiles) to Google Drive.
- **Problem:** Contradicts in-app privacy statement ("Saved coordinates stay on this device") and fails privacy hygiene.
- **Proposed solution:** Explicitly set `android:allowBackup="false"` or add `android:dataExtractionRules` + `android:fullBackupContent` excluding sensitive keys/prefs, and separate location prefs from portable user settings.
- **Priority:** **P1**
- **Dependencies:** Split preferences/Room schema makes rules cleaner.
- **Complexity:** Small.

### D8. `pendingBackupJson` lost on process death; SAF I/O & restore run on main thread; unsigned color range bug
- **Affected file(s):** `MainActivity.kt:4148-4160,4182-4202,4205-4329`
- **Existing behavior:**
  1. `exportBackup()` launches `ACTION_CREATE_DOCUMENT` and stores serialized JSON in an Activity field (`pendingBackupJson`). Process death while the file picker is open drops the payload silently.
  2. Both export write and import read/parse (up to 2 MB JSON + 6,236-ayah validation) run synchronously on the main thread.
  3. Line 4315 validates `AppearanceColors.PREFERENCE_KEY` as `value in Int.MIN_VALUE.toLong()..-1L`, rejecting valid positive unsigned ARGB `Long` representations (`0xFF000000L..0xFFFFFFFFL`).
  4. `restoreBackup()` does not call `PrayerDndScheduler.schedule(this)` or explicitly refresh `VerseWidgetProvider` if only `force_refresh` changes, and reading history / location profiles / DND settings are excluded from backups.
- **Problem:** Silent export data loss under memory pressure, main-thread jank/ANR on restore, fragile color validation.
- **Proposed solution:** Write to a temp cache file (or stream JSON inside the ActivityResult callback on an IO coroutine after URI selection), move backup I/O off the main thread, normalize color validation via `(value and 0xFFFFFFFFL).toInt()`, and add versioned schema migration support.
- **Priority:** **P1**
- **Dependencies:** Async/coroutines or executor helper.
- **Complexity:** Small–Medium.

### D9. `applyGeneralFont()` clobbers Arabic/Malayalam typefaces; `shareVerseCardImage()` ignores Malayalam font & runs on main thread
- **Affected file(s):** `MainActivity.kt:2742-2805,4636-4647`
- **Existing behavior:**
  1. `applyGeneralFont()` recursively sets `Typeface.create(family, style)` on **every** `TextView` in `pageHost` after `showTab()`, overwriting custom Malayalam (`R.font.noto_sans_malayalam`) and Arabic typefaces.
  2. `shareVerseCardImage()` allocates an unbounded-height 1200 px wide `ARGB_8888` bitmap, compresses PNG, and writes to disk synchronously on the main thread; uses `sans-serif` instead of `R.font.noto_sans_malayalam` for Malayalam text.
- **Problem:** Broken script typography on share cards and whenever general font is changed; UI freeze or OOM risk on very long ayahs (e.g., 2:282).
- **Proposed solution:** Tag/exclude Arabic and Malayalam `TextView`s from `applyGeneralFont()` (better: solve via design-system Typography styles in Compose/XML), render share cards asynchronously on a background thread with `noto_sans_malayalam` and bounded bitmap height/scaling.
- **Priority:** **P1**
- **Dependencies:** Design System typography tokens.
- **Complexity:** Small.

### D10. Dead legacy overlay service & boot receiver retained in codebase
- **Affected file(s):** `BootReceiver.kt:1-13`, `VerseService.kt:1-160`
- **Existing behavior:** Unregistered in `AndroidManifest.xml`, yet compiled into the APK. `VerseService` uses `TYPE_APPLICATION_OVERLAY`, `FOREGROUND_SERVICE_TYPE_SPECIAL_USE`, and synchronously reads the 8 MB `verses.json` on the main thread on every screen unlock.
- **Problem:** Dead code, confusing onboarding/maintenance surface, Play Policy risk if accidentally re-enabled.
- **Proposed solution:** Remove both files (still recoverable from git baseline `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`).
- **Priority:** **P2**
- **Dependencies:** Confirm no external intent references.
- **Complexity:** Trivial.

### D11. No back stack; `active_tab_scroll` saved but ignored; deprecated Android APIs
- **Affected file(s):** `MainActivity.kt:130,150-154,264-277,285,348-349,4163`, `AndroidManifest.xml:18`
- **Existing behavior:**
  - `onBackPressed()` always jumps to `TAB_MORE` from any non-primary destination (e.g., Qibla opened from Prayer jumps to More instead of Prayer).
  - `onSaveInstanceState()` saves `active_tab_scroll`, which is never read in `onCreate()`.
  - Uses deprecated `statusBarColor`, `navigationBarColor`, `systemUiVisibility`, `onBackPressed()`, `onRequestPermissionsResult()`, `onActivityResult()`, `defaultDisplay.rotation`, `Geocoder.getFromLocation()` (sync).
- **Problem:** Broken back navigation UX; unprepared for `targetSdk 35` enforced edge-to-edge and predictive back gesture.
- **Proposed solution:** Introduce proper back-stack navigation (Jetpack Navigation / Navigation 3), `ComponentActivity` with `ActivityResultContracts`, `OnBackPressedCallback`, and `enableEdgeToEdge()` with proper window insets.
- **Priority:** **P1**
- **Dependencies:** AndroidX adoption / `targetSdk 35` readiness.
- **Complexity:** Medium.

### D12. Notification channel proliferation & fragile alarm-volume boost restore
- **Affected file(s):** `PrayerSchedule.kt:145-160,182-226`
- **Existing behavior:** Creates a permanent `NotificationChannel` per `(prayer, tone.hashCode())` without pruning obsolete channels. Uses `AudioAttributes.USAGE_ALARM` on an `IMPORTANCE_DEFAULT` channel. Temporary alarm-volume boost (`MODIFY_AUDIO_SETTINGS`) schedules an **inexact** `AlarmManager.set()` 15 s later to restore volume.
- **Problem:** Cluttered system notification settings over time; alarm volume can remain stuck boosted under Doze/battery optimization.
- **Proposed solution:** Prune unused prayer tone channels on tone change; disclose inexact restore limitation or remove stream-volume mutation in favor of user-controlled channel sound (also reduces Play Policy scrutiny around `MODIFY_AUDIO_SETTINGS`).
- **Priority:** **P2**
- **Dependencies:** Product decision on volume override.
- **Complexity:** Small.

### D13. Activity-leaking geocoder thread & redundant prayer calculations
- **Affected file(s):** `MainActivity.kt:2031-2053`, `PrayerSchedule.kt:51-84`
- **Existing behavior:**
  - `resolvePrayerCityName()` spawns a raw `Thread` holding an implicit strong reference to `this@MainActivity` with no cancellation on `onDestroy()`.
  - `PrayerSchedule.currentName()` invokes `events()` and `PrayerTimesCalculator.calculate()` multiple times per call (4+ Adhan calculations per refresh).
- **Problem:** Minor Activity leak during rotation/exit; unnecessary CPU work on prayer screen & widget updates.
- **Proposed solution:** Use lifecycle-scoped coroutine/executor with `applicationContext` + API 33+ async `Geocoder` listener; compute `CalculatedPrayerTimes` once per day in `PrayerSchedule.currentName()`.
- **Priority:** **P2**
- **Dependencies:** None (quick fix).
- **Complexity:** Small.

### D14. Unbounded `SharedPreferences` growth for reading history & recent ayahs
- **Affected file(s):** `MainActivity.kt:3353,3371-3397,3442-3446`
- **Existing behavior:** Adds a new preference key for every distinct calendar day (`read_ayahs_YYYY-MM-DD`) and every opened ayah (`recent_ayah_X:Y`), plus a `read_ayah_keys` `StringSet` up to 6,236 strings — all inside the single `wallpaper_settings.xml` loaded at process start.
- **Problem:** Progressive startup/memory slowdown and XML serialization overhead over months of use.
- **Proposed solution:** Migrate user reading history, bookmarks, pins, notes, tags, collections, and future memorization SM-2/review state to **Room/SQLite**; reserve `DataStore` / `SharedPreferences` for compact scalar settings.
- **Priority:** **P1**
- **Dependencies:** Room adoption.
- **Complexity:** Medium.

### D15. Missing `gradlew`, R8/ProGuard release config, tests, and CI verification gates
- **Affected file(s):** Repository root, `app/build.gradle.kts`, `.github/workflows/build.yml`
- **Existing behavior:** No Gradle Wrapper; no `release` build type, R8 minification, resource shrinking, or signing config; zero unit/UI tests; CI only runs `gradle assembleDebug --no-daemon`.
- **Problem:** Non-reproducible builds, no automated regression safety net, unoptimized debug-only packaging.
- **Proposed solution:** Commit Gradle Wrapper pinned to repo version; add JUnit + Robolectric/unit tests (starting with `PrayerSchedule`, `PrayerDndScheduler`, `VerseCatalog`, `AppearanceColors`, backup round-trip/validation); add `release` config with R8 + keep rules (verify with `r8-analyzer`); expand CI to run tests + `lintDebug` + JSON asset schema validation.
- **Priority:** **P0** (for tests + wrapper before major refactors) / **P2** (for R8 release pipeline).
- **Dependencies:** Local JDK 17 + Android SDK setup for verification.
- **Complexity:** Small–Medium.

---

## 4. Unverified Assumptions (Need Runtime / Device Verification)

Because local builds and devices were unavailable, the following could **not** be verified and must be tested in Phase 1+:

1. **Exact build status of HEAD (`f30ece3ce67c8695c2960f69dc9fe2782042a3ce`):** Last documented successful build in repo (`UI_UX_AUDIT.md`) was `8be16bd` (2 commits before `f30ece3`).
2. **Actual cold-start & wallpaper-load timing / ANR rate** on low-end ARM devices with 14+ MB JSON synchronous parsing.
3. **TalkBack focus order, announcements, and touch-target metrics** across custom programmatic views (`PrayerDayDialView`, `QiblaCompassView`, bottom nav, disclosure panels).
4. **Live wallpaper lock-screen targeting & OEM background killing** (Xiaomi/Samsung/OnePlus/Pixel behavior for `WallpaperService`, `AlarmManager.setAndAllowWhileIdle`, and widget update throttling).
5. **Malayalam font glyph rendering & dynamic scaling** inside `VerseWidgetProvider` static layouts and `VerseWallpaperService` `StaticLayout`.
6. **Geocoder offline/no-GMS behavior** (de-Googled devices / airplane mode).
7. **Notification channel behavior across API 26–35** when changing tones or revoking `POST_NOTIFICATIONS` / `ACCESS_NOTIFICATION_POLICY`.

---

## 5. Incomplete Features & Technical Debt Summary

| Category | Item | Priority | Complexity |
|---|---|---|---|
| **Architecture** | Monolithic 4,815-line `MainActivity.kt` with zero separation of concerns (UI, navigation, persistence, domain, rendering) | P1 | Large |
| **UI Stack** | Programmatic `android.widget.*` views + `ScrollView` (no `RecyclerView`, no Compose, no Design System tokens) | P1 | Large |
| **Localization** | `UiMalayalam.kt` exact-match map (540 lines) misses interpolated/dynamic strings; no `res/values-ml/strings.xml` | P2 | Medium |
| **Data** | `ayah_tafsir_mukhtasar_en.json` only wired into `VerseWallpaperService` (not reader/cards) | P2 | Small |
| **Data** | Unused `context` field in `verses.json` still occupies asset size and parse memory | P3 | Small |
| **Build** | No Gradle version catalog (`libs.versions.toml`), AGP 8.5.2 / Kotlin 1.9.24 behind current toolchain | P2 | Small |
| **Performance** | `MainActivity.recentSurahs()` calls `catalog.groupBy { it.chapterNumber }` (6,236 items) per render; `topicLabels()` filters all 6,236 ayahs repeatedly per topic | P2 | Small |
| **Security/Privacy** | `backup` exports unencrypted JSON (documented); OS Auto Backup lacks explicit exclusions (D7) | P1 | Small |
| **Release** | `applicationId = "com.example.verses"` placeholder namespace/package ID — must decide before any Play Store publication (note: changing after sideload breaks in-place updates) | P2 | Medium |

---

## 6. Recommended Architectural Target (Incremental, No Big-Bang Rewrite)

1. **Stabilize First (Phase 0→1 gate):**
   - Set up JDK 17 + Android SDK + committed `gradlew`.
   - Fix low-cost P0/P1 bugs (`PrayerWidgetProvider` px→sp, `PrayerDndScheduler` Friday bug & reschedule, `VerseWallpaperService` drop order + `tafsirPageIndex` reset, `allowBackup` / `dataExtractionRules`, delete dead `BootReceiver`/`VerseService`, fix `pendingBackupJson` + color range bug).
   - Add unit tests for `PrayerSchedule`, `PrayerDndScheduler`, `VerseCatalog`, `AppearanceColors`, and backup import/export.
2. **Core Data & DI Layer (Phase 1 foundation):**
   - Introduce `Application` subclass (manual DI or Hilt) + single `QuranRepository` backed by Room/SQLite (with FTS for instant Arabic/English/Malayalam/word search) + `DataStore` for scalar preferences.
   - Migrate `SharedPreferences` bookmarks, pins, notes, tags, collections, reading history, and location profiles into Room with an idempotent one-time migrator and round-trip unit tests.
3. **Incremental UI & Navigation Modernization:**
   - Adopt AndroidX + Jetpack Compose (Material 3) + proper back-stack navigation + `enableEdgeToEdge()`, implementing the Phase 1 Design System tokens (4 themes: Contemporary, Editorial, Midnight, Calm; Arabic/English/Malayalam typography scales).
   - Migrate bottom navigation to the agreed 4-tab IA (`Home`, `Qur'an`, `Library`, `More`) first, then screen-by-screen using `ViewModel` + immutable `StateFlow` UI state.
   - Migrate widgets cleanly (fixing existing XML RemoteViews immediately; evaluating Glance for richer responsive layouts in a later phase).
4. **Release & CI Hardening:**
   - Expand `.github/workflows/build.yml` with `testDebugUnitTest`, `lintDebug`, asset validation, and signed release/R8 build checks.
   - Prepare module seams for future Media3 audio playback and local spaced-repetition memorization tables in Room without bundling speculative dependencies early.
