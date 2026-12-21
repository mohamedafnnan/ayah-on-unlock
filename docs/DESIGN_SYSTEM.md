# Ayah on Unlock — Phase 0 UI/UX Audit & Phase 1 Design System

**Status:** Phase 0 Read-Only Audit + Phase 1 Design System Specification  
**Repository:** `ayah-on-unlock` (`feature/ayah-on-unlock-redesign`)  
**Audited Codebase:** Native Android Kotlin (programmatic Views in `MainActivity.kt` + XML RemoteViews widgets + Canvas live wallpaper). No Jetpack Compose is currently present.  
**Constraint:** Read-only audit. No application source, resources, datasets, Gradle files, or existing `docs/ui-audit/` files were modified.

---

## 1. Audit Scope, Evidence & Verification Limits

### 1.1 Files Inspected
- **Kotlin UI & Custom Views (`app/src/main/java/com/example/verses/`):**
  - `MainActivity.kt` (4,815 lines — all 15 app tabs, onboarding, dialogs, theme tokens, navigation, font/localization passes)
  - `AppearanceColors.kt` (74 lines — wallpaper presets and contrast helpers)
  - `PrayerDayDialView.kt` (94 lines — custom Canvas prayer dial)
  - `QiblaCompassView.kt` (84 lines — custom Canvas Qibla compass)
  - `VerseWidgetProvider.kt` (208 lines — Qur'an ayah widget rendering)
  - `PrayerWidgetProvider.kt` (90 lines — next-prayer widget rendering)
  - `VerseWallpaperService.kt` (738 lines — live wallpaper Canvas renderer, Malayalam font, tafsir carousel)
  - `UiMalayalam.kt` (540 lines — exact-match Malayalam UI phrase map)
- **Android Resources & Manifest (`app/src/main/`):**
  - `AndroidManifest.xml`, `app/build.gradle.kts`
  - `res/values/colors.xml`, `res/values/strings.xml`, `res/values/styles.xml`, `res/values-v31/styles.xml`
  - `res/layout/widget_prayer_next.xml`, `widget_verse.xml`, `widget_verse_malayalam.xml`, `widget_verse_wide.xml`, `widget_verse_wide_malayalam.xml`
  - `res/xml/verse_widget_info.xml`, `res/xml/prayer_widget_info.xml`
  - `res/drawable/widget_verse_background.xml`, `widget_prayer_light_background.xml`, `widget_refresh_background.xml`, `ic_home_topics.xml`, `ic_home_prayer.xml`, `ic_home_dictionary.xml`, `ic_home_dua.xml`, `ic_nav_quran.xml` (full drawable listing checked)
  - `res/font/noto_sans_malayalam.ttf` (confirmed present; no bundled Arabic font exists)
- **Design & Documentation:**
  - `design/ICON_HANDOFF.md`, `docs/ui-audit/UI_UX_AUDIT.md`, `README.md`
  - **Rendered Screenshots Inspected (all 17 under `docs/ui-audit/screens/`):** `01-dark-home.jpg` through `17-dark-wallpaper.jpg`

### 1.2 Confirmed Evidence vs. Assumptions
- **Confirmed defects** below cite exact source file + line numbers and/or rendered screenshot filenames. Contrast ratios were computed directly via WCAG 2.1 relative luminance formula against exact hex values.
- **Note on prior Robolectric captures:** `docs/ui-audit/UI_UX_AUDIT.md` rendered screens on JVM Robolectric (UTC timezone explains odd prayer times like `Fajr 11:47 PM` for Kozhikode coordinates in `05-dark-prayer.jpg` and `12-wide-home.jpg`). Physical-device checks remain unverified (**assumptions until device-tested**):
  - TalkBack focus traversal order and live-region announcements on real Android devices.
  - Physical notch / cutout / gesture-bar `WindowInsets` (edge-to-edge behavior on Android 14/15).
  - Real-device Malayalam OpenType shaping across OEM font engines (`HarfBuzz` versions) and Arabic harakat rendering across Samsung/Pixel/Xiaomi ROMs.
  - Actual launcher widget resizing & periodic refresh rendering (especially with `PrayerWidgetProvider.kt` `px` vs `sp` bug).
  - Haptics, transition smoothness, and Qibla rotation-vector sensor accuracy.

---

## 2. Executive Summary & New Findings Beyond Prior Audit

The core brand palette (**Forest / Leaf / Sand / Mist / Ink / Clay**) and the **Wallpaper** screen (`17-dark-wallpaper.jpg`) establish a genuinely calm, readable aesthetic. However, structural defects—several **newly uncovered in code inspection beyond `docs/ui-audit/UI_UX_AUDIT.md`**—undermine consistency, script rendering, accessibility, and trust:

| ID | Severity | New? | Defect | Exact Evidence |
|---|---|---|---|---|
| **D-01** | **P0** | Prior | 6-item bottom nav contradicts README (4 tabs) & IA; `Personalize` is a mislabeled catch-all containing non-personalization tools. | `MainActivity.kt:431–447, 1217–1239`; `01-dark-home.jpg`, `06-dark-more.jpg` |
| **D-02** | **P0** | Prior | `Personalize` clips at 360dp and wraps to `Personaliz / e` at 1.3× font scale (`maxLines = 2`, no `ellipsize`). | `MainActivity.kt:466–474`; `10-360dp-duas-nav-clip.jpg`, `11-font130-home.jpg` |
| **D-03** | **P0** | **NEW** | `PrayerWidgetProvider` passes unit `0` (`COMPLEX_UNIT_PX`) to `setTextViewTextSize`, shrinking prayer name to `22px`/`27px` and countdown to `10px`/`12px` (~3.8–8dp on 420dpi!). | `PrayerWidgetProvider.kt:39, 56` |
| **D-04** | **P0** | **NEW** | `applyGeneralFont()` unconditionally overwrites `view.typeface` on every `TextView` in `pageHost` and `navigationItems`, destroying `sans-serif-medium`, `sans-serif-black`, `monospace`, Arabic shaping choices, and any future Malayalam typeface. | `MainActivity.kt:350–351, 4636–4647` |
| **D-05** | **P1** | **NEW** | Bundled `noto_sans_malayalam.ttf` is **never loaded in `MainActivity.kt`**—only in `VerseWallpaperService.kt:35` and `widget_verse*_malayalam.xml`. In-app Malayalam relies on system fallback. | Codebase search across `app/src/main/java/`; `UiMalayalam.kt` |
| **D-06** | **P1** | **NEW** | **No Light/Dark theme switcher exists in the UI.** `PREF_DARK_THEME` (`"app_dark_theme"`) is only read at lines 92 & 148, never written (not even in backup), contradicting README line 63. | `MainActivity.kt:92, 148, 1217–1239, 4085, 4810` |
| **D-07** | **P1** | Prior | Arabic greeting `السلام عليكم` collides with Hijri date at **0dp gap** on 360dp, 411dp, 1.3×, **and** 800dp wide screens. | `MainActivity.kt:550–565`; `01-dark-home.jpg`, `11-font130-home.jpg`, `12-wide-home.jpg` |
| **D-08** | **P1** | Prior + **Code** | `QiblaCompassView` and `PrayerDayDialView` hardcode light-theme colors. In dark mode, `N` and `QIBLA` (`#202923` on `#142521`) measure **1.07:1** contrast (nearly invisible). | `QiblaCompassView.kt:29–47`; `PrayerDayDialView.kt:14–39`; `05-dark-prayer.jpg` |
| **D-09** | **P1** | Prior | Dark widget preview renders translation in `COLOR_BACKGROUND` (`#101715`) on `COLOR_PRIMARY` (`#286C50`) = **2.90:1** contrast (fails AA & large-text). Eyebrow `#C8D9D0` on `#286C50` = **4.26:1**. | `MainActivity.kt:963–974`; `07-dark-widgets.jpg` |
| **D-10** | **P1** | **NEW** | Cold-launch light-theme splash uses `@color/app_background` (`#F4F6F1`) with `windowLightStatusBar = false` → white status-bar icons on Mist (**1.09:1**, invisible). | `res/values/styles.xml:8,10`; `res/values-v31/styles.xml:8,10` |
| **D-11** | **P1** | Prior | Raw GPS coordinates (`11.2588, 75.7804 · pinned`) shown as primary Home header control (44dp height); Prayer shows `Locating city…` indefinitely with 32dp `Change`. | `MainActivity.kt:490, 503–509, 1312–1345`; `01-dark-home.jpg`, `05-dark-prayer.jpg` |
| **D-12** | **P1** | Prior | Search has **4 visual patterns and 2 interaction models** across 5 screens; Home search hint clips mid-word (`…or dict` / `…topics`); oversized `Clear` button steals hierarchy. | `MainActivity.kt:512–548, 2231–2250, 2931–2960, 3673–3686`; `01`, `02`, `03`, `04`, `09`, `11` |
| **D-13** | **P1** | Prior | Library puts `Rotate favorites only` (wallpaper setting), `Collections + detached +`, and full-width `Clear Library` above saved ayahs; filter spinner has no chevron and search hint truncates without ellipsis. | `MainActivity.kt:3553–3686`; `03-dark-library.jpg` |
| **D-14** | **P1** | Prior | `maxLines = 2` set **without** `ellipsize = END` on Dua meaning rows, bottom nav labels, and `addHomeCascadeRow`. Home Quick access times overflow at 1.3× font. | `MainActivity.kt:469, 808, 3215, 672–692`; `04-dark-duas.jpg`, `10`, `11` |
| **D-15** | **P2** | **NEW** | Raw Saheeh International footnote markers (`[2]`, `[3]`, `[98]`, `[99]`) and verse prefix (`(1)`, `(255)`) leak into Wallpaper preview, Library, and Reader text with no footnote affordance. | `03-dark-library.jpg`, `17-dark-wallpaper.jpg` |
| **D-16** | **P2** | **NEW** | `ayah_tafsir_mukhtasar_en.json` is wired only into `VerseWallpaperService.kt:135–136, 565`, **absent from `MainActivity.kt`** (Reader, Library, and About credits). Wallpaper toggle also mislabels it `"Surah-wide context"`. | `MainActivity.kt:1094, 2572–2660, 3308–3344`; `VerseWallpaperService.kt:135–136, 565` |
| **D-17** | **P2** | **NEW** | `Back ›` button in Surah reader points **right** (`›`) instead of left (`‹`). | `MainActivity.kt:2379` |
| **D-18** | **P2** | **NEW** | `ic_home_topics.xml` renders a heart with horizontal eyes & mouth (reads like a smiley face!). `Qibla` reuses Prayer dome icon; `Dictionary` mirrors `Qur'an` book icon. | `res/drawable/ic_home_topics.xml:2`, `ic_home_prayer.xml:2`, `ic_home_dictionary.xml:2`; `01-dark-home.jpg` |
| **D-19** | **P2** | Prior + **Code** | Unicode glyphs (`⌾ ⌕ › ‹ ▾ ▴ ○ ● ⋯ ☾ ☀ ◷ ↘ ↗ ★ ⌁ ▣ ↻ ♡ ◈ ✦`) still used across UI **and** `PrayerWidgetProvider.kt:81–88`. | `MainActivity.kt:503, 532, 676, 812, 996, 1040, 1073, 1088, 1098, 1105, 1114, 1133, 1374, 1389, 1600, 1775–1777, 2133–2141, 2408, 2412, 3198, 4686` |
| **D-20** | **P2** | Prior | Arabic text mixes `serif` (Home greeting, Share card PNG, live wallpaper, all 4 verse widget XMLs) with system sans (Reader, Library, Duas, Dictionary), and **no Arabic font is bundled**. | `MainActivity.kt:555, 2752`; `VerseWallpaperService.kt:364`; `res/layout/widget_verse*.xml:30–39` |
| **D-21** | **P2** | Prior + **Code** | Sub-48dp touch targets & sub-12sp typography across app and XML widgets (full tables in Sections 4.9–4.10). | `MainActivity.kt:468, 603, 914, 1329, 1344, 2161–2162, 2224, 2662–2678`; `widget_verse*.xml:18,25,55,63` |
| **D-22** | **P2** | Prior | Off-brand Journey card uses hardcoded purple (`#6941C6` / `#C7A6FF`, bg `#27213A` / `#F0EBFF`) & gold `#B56B00` (**3.56:1** light-theme contrast fail!). | `MainActivity.kt:104–105, 833–864`; `08-dark-journey.jpg` |
| **D-23** | **P3** | **NEW** | Dead / fragile code in UI layer: `accentColorPicker()`, `showCustomAccentDialog()`, and `moreRoute()` are unreferenced; `Language` row in `More` passes `TAB_ABOUT` as dummy route then overrides click via `findViewWithTag`. | `MainActivity.kt:1156–1183, 1221, 1228, 1273–1292` |
| **D-24** | **P3** | **NEW** | Copy/naming drift: `"Dua & Zikr"` (Home) vs `"Duas & Zikr"` (page title); `"Personalize"` (tab) vs `"More"` (README); `ic_app_icon` sharp square on onboarding (`15-onboarding.jpg`). | `MainActivity.kt:652, 194–197`; `docs/ui-audit/UI_UX_AUDIT.md` |

---

## 3. Complete Screen & Surface Inventory

| # | Route / Surface | Entry Function / File | Current Nav Bucket | Screenshot |
|---|---|---|---|---|
| 1 | Onboarding / Intro | `showIntro()` (`MainActivity.kt:186`) | Pre-nav overlay | `15-onboarding.jpg` |
| 2 | Home | `buildHomePage()` (`MainActivity.kt:486`) | Tab: Home | `01-dark-home.jpg`, `11-font130-home.jpg`, `12-wide-home.jpg`, `13-light-home.jpg` |
| 3 | The Qur'an (Directory + Reader + Focus Mode) | `buildQuranPage()` (`MainActivity.kt:2229`) | Tab: Qur'an | `02-dark-quran.jpg` |
| 4 | Library (Saved Ayahs + Collections) | `buildSavedPage()` (`MainActivity.kt:3543`) | Tab: Library | `03-dark-library.jpg` |
| 5 | Duas & Zikr | `buildDuasPage()` (`MainActivity.kt:3085`) | Tab: Duas *(to move)* | `04-dark-duas.jpg`, `10-360dp-duas-nav-clip.jpg` |
| 6 | Prayer Times | `buildPrayerPage()` (`MainActivity.kt:1303`) | Tab: Prayer *(to move)* | `05-dark-prayer.jpg` |
| 7 | More / Personalize | `buildMorePage()` (`MainActivity.kt:1217`) | Tab: Personalize *(rename More)* | `06-dark-more.jpg` |
| 8 | Qibla Compass | `buildQiblaPage()` (`MainActivity.kt:1683`) | Sub-route (Prayer) | Inline on `05-dark-prayer.jpg` |
| 9 | Islamic (Hijri) Calendar | `buildCalendarPage()` (`MainActivity.kt:1730`) | Sub-route (More / Home) | `16-dark-calendar.jpg` |
| 10 | Wallpaper Settings | `buildWallpaperPage()` (`MainActivity.kt:977`) | Sub-route (More) | `17-dark-wallpaper.jpg` |
| 11 | Widgets Preview & Config | `buildWidgetsPage()` (`MainActivity.kt:924`) | Sub-route (More) | `07-dark-widgets.jpg`, `14-light-widgets.jpg` |
| 12 | Reading Progress (Journey) | `buildStatsPage()` (`MainActivity.kt:3027`) | Sub-route (More) | `08-dark-journey.jpg` |
| 13 | Topics | `buildTopicsPage()` (`MainActivity.kt:2876`) | Sub-route (More / Home) | — *(code inspected)* |
| 14 | Dictionary | `buildDictionaryPage()` (`MainActivity.kt:2931`) | Sub-route (More / Home) | `09-dark-dictionary.jpg` |
| 15 | Backup & Restore | `buildBackupPage()` (`MainActivity.kt:1294`) | Sub-route (More) | — *(code inspected)* |
| 16 | About Ayah on Unlock | `buildAboutPage()` (`MainActivity.kt:3308`) | Sub-route (More) | — *(code inspected)* |
| 17 | Verse More Actions / Share Card / Display / Comfort / Surah Picker / Notes / Collections / Hex / Reminder Dialogs | `AlertDialog` builders (`MainActivity.kt:1192, 1941, 1974, 2680, 2710, 2821, 2842, 3482, 3498, 3526, 3892, 3980, 4051`) | Modal dialogs | — *(code inspected)* |
| 18 | Live Wallpaper Canvas | `VerseWallpaperService.kt` | Android WallpaperService | — *(code inspected)* |
| 19 | Verse Home Widget (4 variants) | `widget_verse*.xml` + `VerseWidgetProvider.kt` | AppWidget | `widget_verse_preview.png` |
| 20 | Next Prayer Home Widget | `widget_prayer_next.xml` + `PrayerWidgetProvider.kt` | AppWidget | `widget_prayer_preview.png` |
| 21 | Undo Banner | `showUndoBanner()` (`MainActivity.kt:363`) | Transient bottom overlay | — *(code inspected)* |

---

## 4. Screen-by-Screen & Cross-Cutting UI/UX Audit

### 4.1 Onboarding (`showIntro`, `15-onboarding.jpg`)
- **Hierarchy & Empty Space:** Logo + eyebrow + 2-line headline + 1-line subtitle + `Begin` button leaves ~45% bottom screen empty and never shows the defining feature (an ayah live-wallpaper/reading preview).
- **Icon Polish:** `ic_app_icon` renders inside a sharp square `#0E2A25` frame (`0dp` corners) against `#101715` (`MainActivity.kt:194–197`).
- **Direction:** Keep single calm screen, add a rounded 24dp preview card showing a live ayah mockup (Arabic + translation + quiet clock), round the icon container (`24dp`), and offer optional quick script/language selection (`English / മലയാളം`).

### 4.2 Home (`buildHomePage`, `01`, `11`, `12`, `13`)
- **Header & Location (`503–509`):** `⌾  11.2588, 75.7804 · pinned` exposes raw GPS decimals + internal enum jargon `pinned`; button height is **44dp** (< 48dp).
- **Search (`512–548`):** Outlined shell with Unicode `⌕`, text button `Search`, no clear `✕`, hint `"Search Qur’an, duas, topics, or dictionary"` truncates mid-word at 411dp (`…or dict`) and 1.3× (`…topics`).
- **Greeting / Hijri Date Collision (`550–565`):** `السلام عليكم` (27sp `serif`, RTL) collides directly with `24 Jumada al-Thani, 1448` (14sp `sans`) with **0dp gap** on *every* tested width including 800dp (`12-wide-home.jpg`).
- **Prayer Card (`567–624`):** Clear hero concept (`6:48 AM · Dhuhr · About 3h 15m`), but segment labels `Fajr/Dhuhr/Asr/Maghrib/Isha` are **10sp** (`603`), countdown uses bold `monospace` (`614`, overwritten by `applyGeneralFont`), and **duplicates** the prayer strip below.
- **Continue Reading (`626–646`):** Strong calm placement. Truncates via hard `.take(190)` (`637`) with no ellipsis and omits Arabic verse text on the card.
- **Explore Grid (`648–665`):** 3×2 tiles with misleading icons (`Topics` smiley-heart, `Qibla` bell/dome, `Dictionary` duplicate book). On 800dp wide (`12-wide-home.jpg`), icons float ~150dp away from labels. Label `"Dua & Zikr"` differs from `"Duas & Zikr"`.
- **Quick Access (`667–694`):** Entirely **redundant** with the top Prayer card (`○ Fajr 11:47 PM` … `○ Isha 1:43 PM`). At 1.3× font scale (`11-font130-home.jpg` + prior audit dump), meridiem times clip by ~18px inside 92dp columns. Replace with actual quick-resume / recently read / pinned ayahs or remove.

### 4.3 The Qur'an (`buildQuranPage`, `02-dark-quran.jpg`)
- **Search (`2231–2250`):** Uses square-cornered (`radius = 0dp`!) `EditText` + oversized `Clear` button (88×52dp) + full-width filled `Search` button.
- **Surah Directory (`2430–2440`):** 114 rows at high vertical spacing (~7,040dp scroll, ~8 viewports), left-aligned padded digits (`001    Al-Fatihah`), no Arabic Surah name, no verse count, no Meccan/Medinan chip, no Juz/alphabet jump rail, and no pinned Continue Reading shortcut.
- **Reader View (`2379, 2572–2660`):**
  - Back button reads `"Back ›"` (wrong chevron direction, line `2379`).
  - Ayah action bar uses **44×44dp** `ImageButton`s (`compactAyahActionLayout`, line `2662`)—below 48dp minimum.
  - Raw Saheeh markers `(1)`, `[2]`, `[3]` appear in translations without clean superscript styling or footnotes.
  - No inline **Source / Tafsir** expandable panel despite `ayah_tafsir_mukhtasar_en.json` already being bundled in `app/src/main/assets/`.
  - `Focus mode` (`2406–2423`) uses Unicode `‹ Previous` / `Next ›` plus a duplicate full-width `Next ayah` button right underneath.

### 4.4 Library (`buildSavedPage`, `03-dark-library.jpg`)
- **Action Hierarchy Inverted (`3553–3651`):** Above the very first saved ayah sit: `Rotate favorites only` (belongs in Wallpaper!), `Collections · 0` (styled like a primary button) + detached `+`, and full-width `Clear Library` button (destructive action at primary visual weight).
- **Filter Dropdown (`3623, 3669`):** Bordered box looks like a text field with no trailing chevron icon.
- **Search (`3673–3686`):** Underline field + 88dp `Clear` button; hint cuts off (`"Search references, translations, notes, or t"`).
- **Saved Card (`3688–3741`):** Nice Arabic + translation hierarchy, though raw `[98]`, `[99]` footnotes appear inline and Malayalam text lacks `Noto Sans Malayalam`. `More actions` is a full-width secondary button on every single card instead of a compact overflow icon or verse action sheet.

### 4.5 Duas & Zikr (`buildDuasPage`, `04-dark-duas.jpg`, `10-360dp-duas-nav-clip.jpg`)
- **Category Chips (`3283–3306`):** 52×52dp rounded squares wrapping 40×40dp circles displaying only single letters (`D E F H M T V`)—unreadable without tapping, double-bordered, and `V` clips right off the screen edge with no scroll indicator/padding fade.
- **Rows (`3192–3223`):** Chevron `›` sits on the **leading left edge** instead of trailing right. Meaning `TextView` uses `maxLines = 2` **without `ellipsize = END`** (`3215`) + hard `.take(110)` (`3212`), cutting sentences mid-word.
- **Expanded Detail (`3224–3260`):** Good content (Arabic, transliteration, meaning, source reference, status, context note dialog, Copy/Share/Source), though should be presented via the unified expandable card style with proper Arabic font & spacing.

### 4.6 Prayer Times & Qibla (`buildPrayerPage`, `buildQiblaPage`, `05-dark-prayer.jpg`)
- **Location Header (`1312–1346`):** `Locating city…` stalls when Geocoder is unavailable; `Change` target is **32dp tall** (`1329, 1344`) and **11sp** text (`1314, 1325`).
- **Qibla Canvas (`QiblaCompassView.kt:29–47`):** Hardcoded light colors render `N` and `QIBLA` at **1.07:1** on dark cards (`#202923` on `#142521`). No compass fallback illustration when rotation-vector sensor is absent.
- **Competing Primaries (`1626–1641`):** Header repeats `☀ Dhuhr · 6:48 AM · About 3h` / `15m` (awkward mid-value wrap at 23sp), above 6 prayer rows with Unicode icons (`☾ ↗ ☀ ◷ ↘ ★`) and **36×36dp** tone cycle buttons (`2161–2162, 2224`).
- **`PrayerDayDialView.kt` (`14–39`):** Hardcoded light colors (`#17231F`, `#D9E0DA`, `#2A6B5A`, `#F0B84B`).

### 4.7 More / Personalize (`buildMorePage`, `06-dark-more.jpg`)
- Titled `Personalize`, yet 7 of 10 rows are Reading progress, Topics, Dictionary, Calendar, Backup, About, and Widgets.
- Missing entries for **Prayer Times** and **Duas & Dhikr** (required once bottom nav returns to 4 tabs) and missing **Appearance / Theme** selector!
- Renders as flat uncarded left-aligned text stack with no leading icons, no trailing chevrons, and on 800dp tablet leaves the right half empty.
- Fragile `findViewWithTag("more_language_row")` override (`1221, 1228`).

### 4.8 Secondary Screens
- **Wallpaper (`17-dark-wallpaper.jpg`, `977–1117`):** **Best screen in the app — use as the Phase 1 settings template.** Fixes needed: replace Unicode row glyphs (`↻ ⌕ ♡ ◈ ✦ ⋯ ›`), swap `"Surah-wide context"` label (`1094`) to accurately describe ayah-level Mukhtasar tafsir, absorb `"Rotate favorites only"` from Library, and remove raw `[2] [3]` markers in preview.
- **Widgets (`07-dark-widgets.jpg`, `14-light-widgets.jpg`, `924–975`):** Dark preview contrast **2.90:1** (`COLOR_BACKGROUND` on `COLOR_PRIMARY`). Fix by routing text through semantic `onPrimary`. **Critical widget provider bug:** `PrayerWidgetProvider.kt:39, 56` uses `COMPLEX_UNIT_PX` (`0`) instead of `COMPLEX_UNIT_SP` (`2`).
- **Reading Progress / Journey (`08-dark-journey.jpg`, `826–922, 3027–3069`):** Off-brand purple/lavender card & **3.56:1** gold streak text in light mode; sparse single card + oversized `Details` button hides badges, reading time, and prayer check-in.
- **Islamic Calendar (`16-dark-calendar.jpg`, `1730–1795`):** Tiny detached `‹` and `›` text arrows flanking an oversized `Today` button; selected date cell (`24`) works well.
- **Dictionary (`09-dark-dictionary.jpg`, `2931–2960`):** Submit-only search + ~1,200dp empty space. Needs starter word/root suggestions (e.g., *rahma*, *sabr*, *huda*, *nur*) and instant/debounced filtering.
- **Topics (`2876–2930`):** Consistent disclaimer (`"Suggested themes, not tafsir"`), needs unified search bar and topic cards with counts.
- **About & Backup (`1294–1302, 3308–3344`):** Clear privacy honesty (`"Exports are not encrypted"`). Add missing Mukhtasar tafsir attribution (CC BY 4.0) to `buildAboutPage()` and use a consistent expandable Source Transparency panel.

### 4.9 RTL, Arabic Shaping & Malayalam Rendering
- **RTL Support:** `AndroidManifest.xml:15` sets `android:supportsRtl="true"`, and Arabic `TextView`s set `textDirection = View.TEXT_DIRECTION_RTL`. **Defects:** Programmatic layouts mix `leftMargin`/`rightMargin` and `Gravity.START`/`END` inconsistently (`MainActivity.kt:507, 661, 1349–1350, 2247, 2663`). Use `marginStart`/`marginEnd` and `paddingStart`/`paddingEnd` everywhere for true RTL mirroring.
- **Arabic Shaping & Diacritics:** No Arabic font is bundled. `serif` is applied to Arabic in 4 places (`MainActivity.kt:555, 2752`, `VerseWallpaperService.kt:364`, `widget_verse*.xml:30–39`), hurting harakat/shadda/hamza positioning. `lineSpacingMultiplier` of `1.15–1.20` is tight for stacked Qur'anic diacritics (e.g. fatha + shadda + superscript alef).
- **Malayalam Rendering:** `res/font/noto_sans_malayalam.ttf` exists but is **unused in `MainActivity.kt`**. Malayalam tall vowel signs & conjuncts (`ൂ`, `ൈ`, `ൃ`, `്വ`) require `Noto Sans Malayalam`, `includeFontPadding = true` (or generous `lineHeight >= 1.55×`), and `letterSpacing = 0f` (never tracked out). `UiMalayalam.kt` covers exact-match phrases only—disclose partial localization cleanly in the Language sheet.

### 4.10 Responsive Layout, Dynamic Scaling, Contrast & Touch Targets
- **Sub-48dp Touch Targets (Confirmed):**
  - Prayer `Change` / `Set`: **32dp height** (`MainActivity.kt:1329, 1344`)
  - Prayer tone cycle `ImageButton`: **36×36dp** (`MainActivity.kt:2161–2162, 2224`)
  - Verse widget `New ayah` button: **36dp height** (`res/layout/widget_verse*.xml:63`)
  - Color swatch chips: **42–44dp** (`MainActivity.kt:1145, 1150, 1160, 1165`)
  - Home location chip: **44dp height** (`MainActivity.kt:505–506`)
  - Qur'an ayah action icons (`save/read/continue/more`): **44×44dp** (`MainActivity.kt:2662–2673`)
  - `statLine` / prayer row heights: **44–46dp** (`MainActivity.kt:2201, 3074`)
- **Sub-12sp Typography (Confirmed):**
  - Home prayer segment labels: **10sp** (`MainActivity.kt:603`)
  - Journey compact badge labels: **10sp** (`MainActivity.kt:914`)
  - Bottom nav labels: **11sp** (`MainActivity.kt:468`)
  - Prayer location header & `Change`: **11sp** (`MainActivity.kt:1314, 1325`)
  - Verse widgets `heading` & `reference`: **10sp** (`widget_verse*.xml:18, 25, 55, 63`)
  - Prayer widget `heading`: **11sp** (`widget_prayer_next.xml:18`)
- **360dp / Font 1.3× / 800dp Wide:**
  - `360dp`: nav clips `"Personalize"` (`10-360dp-duas-nav-clip.jpg`); Dua meaning overflows ~29px.
  - `1.3× font`: nav wraps `"Personaliz / e"` (`11-font130-home.jpg`); Home search placeholder clips mid-letter; Quick access times overflow ~18px; Dua meaning overflows ~38px.
  - `800dp tablet`: full-width stretched bottom bar (`266dp` per item) and uncarded left-only `More` list; Explore tiles stretch awkwardly (`12-wide-home.jpg`).
- **Confirmed Contrast Failures (WCAG 2.1 Computed):**
  - `QiblaCompassView` dark `N` / `QIBLA` (`#202923` on `#142521`): **1.07:1**
  - Splash status bar icons light theme (`#FFFFFF` on `#F4F6F1`): **1.09:1**
  - Dark widget preview translation (`#101715` on `#286C50`): **2.90:1**
  - Journey light streak (`#B56B00` on `#F0EBFF`): **3.56:1**
  - Dark widget preview eyebrow (`#C8D9D0` on `#286C50`): **4.26:1**
  - Dark disabled/locked label (`#77857D` on `#18211E`): **4.26:1**

---

## 5. Phase 1 Unified Design System

### 5.1 Core Brand Palette (Retained)
| Brand Name | Hex | Role & Guardrails |
|---|---|---|
| **Forest** | `#123D35` | Primary brand anchor, light-theme CTA fill, launcher/wordmark identity. **White on Forest = 12.04:1.** |
| **Leaf** | `#2A6B5A` | Supportive emphasis, light-theme links/active icons, progress fills. |
| **Sand** | `#F6CD72` | Crescent/star mark, warm highlights, Midnight theme accent. **On Forest = 7.96:1.** *Never use Sand as text on light surfaces!* |
| **Mist** | `#F4F6F1` | Contemporary light reading canvas / scaffold background. |
| **Ink** | `#17231F` | Primary light-theme text (**14.88:1 on Mist**). |
| **Clay** | `#8A5A2B` | Restrained warm secondary accent (streaks, editorial cues, footnotes; **5.39:1 on Mist**, **5.87:1 on White**). |

### 5.2 Complete 4-Theme Semantic Token Matrix
Every theme maps cleanly to **System Light / Dark** preference (`Follow system` default, plus explicit `Light` / `Dark` override—restoring the missing toggle!). **Midnight** is dark-only; selecting `Follow system` with Midnight pairs it with **Contemporary Light** during daylight or keeps **Midnight** pinned when explicitly chosen.

All semantic pairs below are mathematically verified **≥ 4.5:1 (WCAG AA)** for body text:

| Semantic Token | **Contemporary Light** *(Default Light)* | **Contemporary Dark** *(Default Dark)* | **Editorial Light** *(Warm Parchment)* | **Editorial Dark** *(Sepia Night)* | **Midnight Dark** *(Dark Emerald)* | **Calm Light** *(Neutral Soft)* | **Calm Dark** *(Charcoal Sage)* |
|---|---|---|---|---|---|---|---|
| `bgCanvas` | `#F4F6F1` | `#101715` | `#F7F1E3` | `#191612` | `#0A1714` | `#F3F4F2` | `#151817` |
| `surfaceCard` | `#FFFFFF` | `#18211E` | `#FFFBF2` | `#221E18` | `#102420` | `#FAFBFA` | `#1E2221` |
| `surfaceElevated` | `#EAF0EA` | `#202B27` | `#EDE3CE` | `#2C271F` | `#16312B` | `#E8ECE9` | `#272C2A` |
| `surfaceSelected` | `#E0EFE7` | `#243A32` | `#E6ECDF` | `#2A332B` | `#1D4239` | `#DFE8E4` | `#263530` |
| `borderSubtle` | `#CED8D0` | `#35433D` | `#D6C8AE` | `#423A2F` | `#284A42` | `#D5DCD7` | `#363E3B` |
| `primary` | `#123D35` | `#286C50` | `#1B4338` | `#2A6B5A` | `#246352` | `#234840` | `#2F6254` |
| `onPrimary` | `#FFFFFF` | `#FFFFFF` | `#FFFBF2` | `#FFFBF2` | `#FFFFFF` | `#FFFFFF` | `#FFFFFF` |
| `accent` | `#2A6B5A` | `#89D5B5` | `#2A6B5A` | `#E5BE75` | `#F6CD72` | `#346256` | `#98CEB8` |
| `accentWarm` | `#8A5A2B` | `#E2B26B` | `#7E4F22` | `#D9A86C` | `#E8B968` | `#7C5630` | `#CFA66E` |
| `textPrimary` | `#17231F` | `#EAF0EC` | `#231D15` | `#F3ECE0` | `#EDF4F0` | `#1E2523` | `#E6EAE8` |
| `textSecondary` | `#4A5750` | `#B6C2BB` | `#594E40` | `#C7BAA4` | `#B5C9C1` | `#525C58` | `#B2BBB7` |
| `textMuted` | `#5B685F` | `#93A29A` | `#665A4B` | `#A69984` | `#8FA89E` | `#606A66` | `#909B96` |
| `statusSuccess` | `#1F6D4A` | `#7AD0A6` | `#216645` | `#84CFA6` | `#7ED8B2` | `#2B6A4F` | `#87C9AB` |
| `statusDanger` | `#B42318` | `#F59B94` | `#9E2A2B` | `#F29E96` | `#F7A199` | `#A63232` | `#EFA29C` |
| `statusDangerBg` | `#FDECEC` | `#381C1B` | `#FBE9E7` | `#3B1E1B` | `#381A1A` | `#F9ECEC` | `#331E1D` |
| **Verified `textPrimary/bg`** | **14.88:1** | **15.73:1** | **14.82:1** | **15.35:1** | **16.41:1** | **14.16:1** | **14.72:1** |
| **Verified `onPrimary/primary`** | **12.04:1** | **6.27:1** | **10.66:1** | **6.07:1** | **7.04:1** | **10.13:1** | **7.01:1** |
| **Verified `accent/surfaceCard`** | **6.27:1** | **9.61:1** | **6.07:1** | **9.44:1** | **10.73:1** | **6.69:1** | **9.08:1** |
| **Verified `textSecondary/card`** | **7.58:1** | **8.96:1** | **7.85:1** | **8.67:1** | **9.33:1** | **6.68:1** | **8.18:1** |

> **All 11 semantic pairs pass ≥ 4.5:1 across all 7 theme variants.**  
> Remove hardcoded purple (`#6941C6`, `#C7A6FF`, `#27213A`, `#F0EBFF`) from Journey; use `accent` + `accentWarm` + `surfaceSelected` + `Sand` badge fills on dark surfaces (or `Clay` on light).

#### System Bar & Mode Mapping
- Light variants (`Contemporary Light`, `Editorial Light`, `Calm Light`): `statusBarColor = bgCanvas`, `windowLightStatusBar = true`, `navigationBarColor = surfaceCard`, `windowLightNavigationBar = true`. Fix `styles.xml` and `values-v31/styles.xml` so splash screen matches!
- Dark variants (`Contemporary Dark`, `Editorial Dark`, `Midnight Dark`, `Calm Dark`): `statusBarColor = bgCanvas`, `windowLightStatusBar = false`, `navigationBarColor = surfaceCard`, `windowLightNavigationBar = false`.
- **Mode Preference:** `theme_mode` ∈ `{ "system", "light", "dark" }` (default: `"system"`, or `"dark"` on first launch if retaining current default; migrate legacy `app_dark_theme`).
- **Palette Preference:** `app_theme_palette` ∈ `{ "contemporary", "editorial", "midnight", "calm" }` (default: `"contemporary"`).

---

### 5.3 Multi-Script Typography System

**Architectural Rule (fixes D-04, D-05, D-20):**  
Replace `applyGeneralFont()` with script-aware typography helper styles (`TextRole`): **never** override Arabic, Malayalam, or numeric tabular-mono `Typeface` with the user's Latin font choice. Bundle one clean Qur'anic Arabic font (**Amiri Quran** or **Noto Naskh Arabic**, SIL OFL) alongside existing **`res/font/noto_sans_malayalam.ttf`**, and apply `noto_sans_malayalam` inside `MainActivity` whenever text contains Malayalam code points (`U+0D00–U+0D7F`) or `interface_language == "ml"` / `translation_language == "ml"`.

| Role | Script | Typeface | Size (sp) | Weight | Line Height / Mult | Letter Spacing | Notes |
|---|---|---|---|---|---|---|---|
| `displayHero` | Latin | Sans / Editorial Serif* | 30 | SemiBold | 36sp (1.20×) | `-0.015em` | Countdown uses `fontFeatureSettings = "tnum"` (tabular numerals) |
| `pageTitle` | Latin / ML | Sans / Noto Sans ML | 24 | Medium | 32sp / 36sp | `0` | One per screen |
| `sectionTitle` | Latin / ML | Sans / Noto Sans ML | 17 | Medium | 24sp / 27sp | `0` | Section headings |
| `cardTitle` | Latin / ML | Sans / Noto Sans ML | 16 | Medium | 22sp / 25sp | `0` | Surah name, route title, prayer name |
| `bodyPrimary` | Latin | Sans (or user Latin) | 15 | Regular | 23sp (1.53×) | `0` | English ayah translation (reader default 16sp, user 12–30sp) |
| `bodyMalayalam` | **Malayalam** | **`Noto Sans Malayalam`** | **15** | Regular | **25sp (1.65×)** | **`0`** | Mandatory `includeFontPadding = true`; never `< 1.55×` |
| `arabicGreeting` | **Arabic** | **Bundled Naskh (never Serif)** | 22 | Regular | 34sp (1.55×) | **`0`** | RTL, separated from Hijri date |
| `arabicAyahReader` | **Arabic** | **Bundled Amiri / Naskh** | **26** *(20–44)* | Regular | **1.65–1.80×** | **`0`** | Prevents stacked harakat/shadda clipping |
| `arabicAyahCompact` | **Arabic** | **Bundled Amiri / Naskh** | 22 | Regular | 1.55× | **`0`** | Library cards, Dua expansion, Widgets |
| `arabicWord` | **Arabic** | **Bundled Amiri / Naskh** | 24 | Regular | 1.50× | **`0`** | Dictionary & word-by-word cards |
| `transliteration` | Latin | Sans Italic | 14 | Italic | 20sp (1.43×) | `0.005em` | `textSecondary` |
| `labelNav` | Latin / ML | Sans / Noto Sans ML | **12** | Medium | 15sp / 18sp | `0.01em` | Hard floor: **never < 12sp**, `maxLines = 1`, `ellipsize = END` |
| `labelSection` | Latin / ML | Sans / Noto Sans ML | **12** | Medium | 16sp / 19sp | `0.06em` *(Latin only)* | `0em` for Malayalam! |
| `caption` | Latin / ML | Sans / Noto Sans ML | **12** | Regular | 17sp / 20sp | `0` | **Hard minimum across entire app & widgets = 12sp** |
| `numeralMono` | Numeric | Sans (`tnum`) | 14–22 | Medium | 1.25× | `0.02em` | Surah numbers (`001`), prayer times, Qibla bearing |

*\*Editorial theme may switch `displayHero` & `pageTitle` Latin headings to Serif; Arabic and Malayalam remain strictly on their dedicated script faces.*

#### Dynamic Scaling Rules (`fontScale` 0.85× to 2.0×)
- Do **not** lock critical labels in fixed-height containers (`dp(28)`, `dp(30)`, `dp(92)`). Use `wrap_content` + `minHeight`.
- Navigation bar grows dynamically: `64dp` default, `72dp` at ≥ 1.15×, `80dp` at ≥ 1.3×.
- Prayer time rows switch from single-line `[icon · name | time · tone]` to two-line stacked `[icon · name / time | tone]` at `fontScale >= 1.3f` or width `< 360dp`.
- Every `maxLines` declaration **must** pair with `ellipsize = TextUtils.TruncateAt.END`.

---

### 5.4 Spacing, Radius, Elevation, Borders & Responsive Layout

#### Spacing Scale (4dp base grid)
`xs = 4dp` · `sm = 8dp` · `md = 12dp` · `lg = 16dp` · `xl = 20dp` · `2xl = 24dp` · `3xl = 32dp`  
- Screen horizontal padding: `16dp` (phone), `24dp` (tablet ≥ 600dp).  
- Card internal padding: `16dp` (`14dp` compact).  
- Vertical gap between cards/sections: `12dp` intra-group, `20dp` inter-section.

#### Corner Radius Tokens
| Token | Value | Use |
|---|---|---|
| `radiusXs` | `6dp` | Progress tracks, inline badges, footnote pills |
| `radiusSm` | `10dp` | Search inputs (fix `0dp` in Qur'an!), text buttons, ripples |
| `radiusMd` | `14dp` | Action buttons, active nav pill, widget refresh button, explore tiles |
| `radiusLg` | `18dp` | Primary cards, widget containers, wallpaper workspace |
| `radiusXl` | `24dp` | Bottom sheets, launcher icon showcase on onboarding, modal dialogs |
| `radiusFull` | `999dp` | Category filter pills, circular tone icon ripples, color swatches |

#### Elevation & Border Rules ("Quiet Reading" Philosophy)
- **Level 0 (Canvas):** `bgCanvas`, `0dp` elevation.
- **Level 1 (Card / Section):** `surfaceCard`, `0dp` elevation in Dark/Midnight (1dp `borderSubtle` only when contrast against canvas is low or card is interactive/selected); `1dp` soft hairline `borderSubtle` or `surfaceElevated` in Light themes. **Never** nest bordered boxes inside bordered boxes.
- **Level 2 (Persistent Nav / Sticky Bar):** `surfaceCard` + top `1dp` `borderSubtle`.
- **Level 3 (Sheets / Undo Banner / Dialogs):** `surfaceElevated` + `6dp–8dp` elevation + subtle `borderSubtle` in dark themes.

#### Responsive Breakpoints
| Breakpoint | Shell | Layout |
|---|---|---|
| **Compact `< 600dp`** *(360dp, 411dp)* | 4-item Bottom Nav Bar | Single column, `16dp` horizontal margin; `Explore` grid 2-column at `360dp` if Malayalam/1.3× else 3-column |
| **Medium `600–839dp`** *(foldables, 7–8" tablets)* | **72dp Leading `NavigationRail`** (4 items) | Centered `680dp` content column; `More` becomes 2-column grouped cards |
| **Expanded `≥ 840dp`** *(tablets, landscape)* | **80dp `NavigationRail`** | Centered `760–960dp` reading width (max `65ch` for prose); Qur'an supports **2-pane Surah directory + Reader** |

---

### 5.5 Iconography System
Extend `design/icon-system.svg` (`24dp` viewport, `128-unit` grid, `10-unit` stroke for 24dp / `8-unit` stroke for 32dp, round caps & joins, single-color runtime tint, **no Unicode glyphs anywhere**):
- **Add missing vectors to `res/drawable/`:** `ic_search`, `ic_clear_close`, `ic_location`, `ic_chevron_end` (`autoMirrored="true"` for RTL!), `ic_chevron_start` (`autoMirrored="true"`), `ic_chevron_down`, `ic_chevron_up`, `ic_dot_filled`, `ic_dot_outline`, `ic_refresh`, `ic_heart`, `ic_palette`, `ic_layers`, `ic_more_horiz`, `ic_calendar`, `ic_compass` (Qibla), `ic_settings`, `ic_info`, `ic_shield_backup`, `ic_prayer_fajr`, `ic_prayer_sunrise`, `ic_prayer_dhuhr`, `ic_prayer_asr`, `ic_prayer_maghrib`, `ic_prayer_isha`, `ic_prayer_jummah`.
- **Replace flawed drawables:**
  - `ic_home_topics.xml`: replace smiley-heart with **tag / layered cards / bookmark-cluster** icon.
  - `ic_home_dictionary.xml`: differentiate from `ic_nav_quran.xml` (e.g., open book with `A`/search magnifier or index tabs).
  - `ic_home_prayer.xml` (when used for Qibla tile): use dedicated **`ic_compass`** (needle inside circle).
- **Widget Icons:** Replace Unicode `prayerGlyph()` in `PrayerWidgetProvider.kt:81–88` with tinted vector drawables or bitmap-rendered icons compatible with `RemoteViews`.

---

### 5.6 Motion Guidelines
Honor **both** system Animator duration scale and in-app `wallpaper_reduced_motion` toggle (collapse all durations to `0ms` / instant state swap when reduced motion is active):
- **Tap / Toggle Feedback:** `scale` `1.0 → 1.08 → 1.0` (`90ms` out / `130ms` Decelerate). Keep from `MainActivity.kt:4721`.
- **Expandable Panels & Disclosures:** Height fade-in (`180ms` FastOutSlowIn) + chevron `0° ↔ 180°` rotation (`150ms`).
- **Tab Transitions:** Subtle cross-fade (`140ms`) + zero sliding jank.
- **Bottom Sheets / Verse Actions:** Slide up (`240ms` EmphasizedDecelerate), dismiss down (`180ms`).
- **Undo Banner:** Fade + slide up `16dp` (`200ms`); persist `5,000ms` (extend to `8,000ms` when TalkBack / accessibility services are enabled).

---

### 5.7 Reusable Component Specifications

1. **Bottom Navigation Bar (`Compact`) & Navigation Rail (`≥ 600dp`)**
   - Strictly **4 destinations**: `Home · Qur’an · Library · More`.
   - Active indicator: **pill (`56×32dp`, `radiusFull`, `surfaceSelected`) behind icon** (no full-item box border!), active icon & label tinted `accent` (`primary` in light mode); inactive `textSecondary`.
   - Label: `12sp`, `maxLines = 1`, `ellipsize = END`. Min touch item width = `80dp` (at 360dp → `90dp` each — zero clipping even at 1.3× font!).

2. **Unified Search Bar** *(replaces 4 divergent patterns across Home, Qur'an, Duas, Topics, Dictionary, Library)*
   - Container: `surfaceElevated`, `radiusMd` (`14dp`), `minHeight = 52dp`, `1dp` `borderSubtle` when focused.
   - Anatomy: Leading `ic_search` (`20dp`, `textSecondary`) → `EditText` (`15sp`, `singleLine`, `ellipsize = END`, concise scoped placeholder e.g. `"Search Qur’an & ayahs"`) → Trailing `ic_clear_close` (`48×48dp` target, visible **only** when query is non-empty). **No separate oversized `Clear` button.**
   - Interaction: Live debounced (`220ms`) filtering + IME Search action; shows concise result summary (`"Showing 14 results for ‘patience’"`) right beneath the field.

3. **Content Card (`AyahCard`, `SurfaceCard`, `RouteGroupCard`)**
   - `surfaceCard`, `radiusLg` (`18dp`), `16dp` padding, hairline `borderSubtle` in light themes.
   - **Ayah Card:** Top row = reference (`13sp Medium`, `textSecondary`) + optional Surah/Juz chip + trailing `48×48dp` overflow/more button. Body = Arabic (`arabicAyahReader`, RTL, centered or start-aligned per reading setting) → optional Transliteration → Translation (with styled superscript footnote markers `[2]` tappable or toggleable, never jarring raw brackets) → **Expandable Source/Tafsir Panel** (collapsed by default) → Bottom action strip (`48×48dp` targets: `Save`, `Mark Read`, `Continue Reading`, `Share/More`).

4. **Verse Action Sheet (`Modal Bottom Sheet`)** *(replaces plain `AlertDialog` list)*
   - `radiusXl` (`24dp` top corners), drag handle (`32×4dp`), header preview (`2:255 · Al-Baqarah`).
   - Primary icon row (4× `48dp+` tiles): `Save`, `Pin`, `Mark read`, `Collection`.
   - Grouped list rows (`52dp` height, leading vector icon): `Copy Arabic`, `Copy translation`, `Copy Arabic + translation`, `Share verse card image`, `Add note / tags`, `Open Tafsir & source`, `Flag topic tag / Report text issue`.

5. **Source-Transparency Expandable Panel** *(used in Ayah Card, Duas, Topics, Wallpaper Preview, About)*
   - Collapsed pill/row (`48dp` min height): leading `ic_info` (`18dp`) + concise label (`"Source · Saheeh International"` / `"Tafsir · Mukhtasar (CC BY 4.0)"` / `"Suggested topic · not tafsir"`) + trailing `ic_chevron_down`.
   - Expanded body (`surfaceElevated`, `radiusSm`, `12dp` padding): Edition name, Translator/Author, License badge (`CC BY 4.0` / `QuranEnc 1.0.3` / `Offline estimate`), concise scope/limitation note, and optional external link button (`48dp`).

6. **Empty State Component** *(used in Dictionary, Library empty, Search zero-results, Qibla no-sensor, Journey 0-state)*
   - Centered inside card/viewport with generous `32dp` vertical breathing room: Tinted vector spot illustration (`64dp`, `accent` at 80% on `surfaceSelected` circle) → concise Title (`17sp Medium`, `textPrimary`) → 1–2 line Guidance (`14sp`, `textSecondary`, max `36ch`) → **one** Primary CTA button (or 3–4 starter chips for Dictionary: *Rahma*, *Sabr*, *Huda*, *Nur*).

7. **Grouped Route Row & Settings Card** *(modeled on `17-dark-wallpaper.jpg`)*
   - Inside a `surfaceCard` (`radiusLg`), separated by `1dp` inset `borderSubtle` dividers (`56dp` start inset when icon present).
   - `minHeight = 60dp`: Leading `24dp` vector icon (`accent`) → Title (`15sp Medium`) + 1-line subtitle (`12–13sp`, `textSecondary`, `ellipsize = END`) → Trailing `ic_chevron_end` (`20dp`, `textMuted`).

8. **Prayer Row & Compact Qibla Dial**
   - `PrayerDayDialView` & `QiblaCompassView` accept theme color tokens (`trackColor`, `progressColor`, `markerColor`, `labelColor`, `arrowColor`) via setter/update method—**zero hardcoded hex**.
   - Prayer rows: `minHeight = 56dp`, vector prayer icon + name (`16sp`) + tabular time (`15sp Medium`) + **`48×48dp`** tone cycle button. Current prayer = filled `primary` + `onPrimary` text; Next prayer = `surfaceSelected` + `1.5dp` `accent` border.

9. **Hijri Calendar Header Strip**
   - Compact single row: `48×48dp` `ic_chevron_start` | centered `Month Year AH` (`17sp Medium`) | `48×48dp` `ic_chevron_end` + quiet pill `Today` button right-aligned (only shown when `monthOffset != 0`).

10. **Widget Preview & RemoteViews**
    - Preview card mirrors real widget palette using `onPrimary` on `primary` (dark) or `textPrimary` on `surfaceCard` (light).
    - Fix `PrayerWidgetProvider.kt` to pass `TypedValue.COMPLEX_UNIT_SP` (`2`), raise XML minimum text size to `12sp`, `widget_new_ayah` height to `48dp` (or `44dp` min inside constrained 2×2 with full-width tap padding), and replace `serif` Arabic with bundled Arabic font or system Naskh fallback.

---

### 5.8 Token Migration Mapping (Current Code → Phase 1 Tokens)

| Current Source | Current Value | Phase 1 Semantic Token |
|---|---|---|
| `res/values/colors.xml:3` | `icon_background` `#0E2A25` | Retain (launcher icon brand backdrop) |
| `res/values/colors.xml:4,9` | `app_background` / `brand_mist` `#F4F6F1` | `bgCanvas` (Contemporary Light) |
| `res/values/colors.xml:5,6` | `app_green` / `brand_forest` `#123D35` | `primary` (Contemporary Light) |
| `res/values/colors.xml:7` | `brand_leaf` `#2A6B5A` | `accent` (Light) / `primary` (Editorial Dark) |
| `res/values/colors.xml:8` | `brand_sand` `#F6CD72` | `brandSand` (Midnight `accent`, marks, dark badges) |
| `res/values/colors.xml:10` | `brand_ink` `#17231F` | `textPrimary` (Contemporary Light) |
| `res/values/colors.xml:11` | `brand_clay` `#8A5A2B` | `accentWarm` (Contemporary Light) |
| `MainActivity.kt:93` | `COLOR_BACKGROUND` `#101715` / `#F4F6F1` | `bgCanvas` |
| `MainActivity.kt:94` | `COLOR_SURFACE` `#18211E` / `#FFFFFF` | `surfaceCard` |
| `MainActivity.kt:95` | `COLOR_SURFACE_ALT` `#202B27` / `#F7FAF6` | `surfaceElevated` (`#EAF0EA` light) |
| `MainActivity.kt:96` | `COLOR_PRIMARY` `#286C50` / `#123D35` | `primary` |
| `MainActivity.kt:97–98,107–110` | `COLOR_GREEN` / `COLOR_ACCENT` `#89D5B5` / `#123D35` | `accent` (`#2A6B5A` light, `#89D5B5` dark) |
| `MainActivity.kt:99` | `COLOR_TEXT` `#EAF0EC` / `#17231F` | `textPrimary` |
| `MainActivity.kt:100` | `COLOR_SECONDARY` `#B1BDB6` / `#5B685F` | `textSecondary` (`#B6C2BB` dark, `#4A5750` light) |
| `MainActivity.kt:101` | `COLOR_BORDER` `#35433D` / `#DCE4DC` | `borderSubtle` (`#CED8D0` light) |
| `MainActivity.kt:102` | `COLOR_SELECTED` `#293A33` / `#E3F0E9` | `surfaceSelected` (`#243A32` dark, `#E0EFE7` light) |
| `MainActivity.kt:103` | `COLOR_DISABLED` `#77857D` / `#DCE4DC` | `textMuted` (`#93A29A` dark, `#5B685F` light) |
| `MainActivity.kt:104–105` | `COLOR_GAME_PURPLE` `#C7A6FF`/`#6941C6`, `COLOR_GAME_GOLD` `#FFD27D`/`#B56B00` | **Remove purple.** Use `accent`, `accentWarm`, `brandSand` |
| `MainActivity.kt:700, 714, 3288` | Inline `0xFF142521` | `surfaceCard` |
| `MainActivity.kt:370, 383` | Inline Undo `0xFF243C35`, `0xFF38574D` | `surfaceElevated` + `primary` (high-contrast snackbar) |
| `styles.xml:8,10` & `values-v31/styles.xml:8,10` | `statusBarColor=@color/app_background`, `windowLightStatusBar=false` | `windowLightStatusBar=true` on Light; `statusBarColor=bgCanvas` |
| `PrayerDayDialView.kt:15–36` | Hardcoded `#D9E0DA`, `#2A6B5A`, `#7D8B82`, `#F0B84B`, `#17231F` | Inject `borderSubtle`, `accent`, `textMuted`, `brandSand`, `textPrimary` |
| `QiblaCompassView.kt:30–43` | Hardcoded `#DCE4DC`, `#5B685F`, `#1D493D`, `#202923` | Inject `borderSubtle`, `textMuted`, `accent`, `textPrimary` |
| `widget_verse*.xml` & `widget_prayer_next.xml` | Inline `#1D493D`, `#527466`, `#C8D9D0`, `#E8F0EA` | `res/values/colors.xml` semantic widget tokens (dark/light) |
| `AppearanceColors.kt` | Wallpaper preset colors (`Black`, `White`, `Forest`, `Navy`, `Plum`, `Sand`, `Slate`) | Keep intact; add `Editorial Parchment (#1B4338 / #F7F1E3)` & `Midnight (#0A1714)` preset options if desired |

---

### 5.9 Information Architecture Refinement (4 Bottom Tabs)

Reconciles README (`4 tabs`), prior audit (cutting from 6), and Phase 1 product target: **exactly 4 primary destinations** keep the bottom bar spacious, scannable, and clip-free on 360dp and 1.3× font scale:

```
[  Home  ]    [  Qur’an  ]    [  Library  ]    [  More  ]
```

| Primary Tab | Contents & Direct Actions | Notes / Changes |
|---|---|---|
| **Home** | Compact header (`Home` + resolved city chip `≥ 48dp`) → Unified Search → Two-line or `12dp`-spaced Arabic greeting + Hijri date → Hero Next Prayer card (single countdown, clickable → Prayer Times) → Continue Reading card (Arabic preview + translation + resume button) → **2×2 / 2×3 Explore Shortcuts** (`Prayer Times`, `Qibla`, `Duas & Dhikr`, `Hijri Calendar`, `Topics`, `Dictionary`) | Remove redundant `Quick access` prayer strip. Unify naming to `Duas & Dhikr`. |
| **Qur’an** | Unified Search + `Browse filters` disclosure → Pinned `Continue reading` row → Compact 56dp Surah directory (`001`, Latin name, Arabic name, verse count, sticky Juz/Surah jump) → Reader view with fixed `‹ Back` button, bundled Arabic + Malayalam fonts, expandable Source/Tafsir panel, `48dp` action strip, Focus mode | Clean footnotes (`[2]`) as subtle superscripts or toggleable refs. |
| **Library** | Filter chips/chevron dropdown (`All · Recent · Notes/Tags · Collections`) + Unified Search → Collections row (`Collections · N` + chevron, inline `+ New collection`) → Saved Ayah cards (Arabic + translation + expandable Source/Note/Actions) → Footer overflow action: `Clear Library` (destructive, demoted to bottom) | Move `Rotate favorites only` → **More → Wallpaper**. |
| **More** *(grouped cards)* | **Worship & Daily:** `Prayer times` *(links to Qibla)* · `Qibla compass` · `Hijri calendar` · `Duas & Dhikr`<br>**Read & Reflect:** `Reading progress (Journey)` · `Topics` · `Dictionary`<br>**Personalize:** `Appearance & theme` *(4 palettes + System/Light/Dark!)* · `Language` *(Interface EN/ML + Translation EN/ML)* · `Wallpaper` · `Widgets`<br>**Data & Info:** `Backup & restore` · `About & data sources` *(incl. Mukhtasar CC BY 4.0)* | Restores `More` label, adds missing **Appearance** switcher, restores **Prayer** and **Duas**, uses `17-dark-wallpaper.jpg` grouped-card template. |

---

## 6. Recommended Phase 1 Implementation Sequence

1. **Blockers & Crashes (XS–S):** Fix `PrayerWidgetProvider.kt` (`COMPLEX_UNIT_SP`), `styles.xml`/`values-v31/styles.xml` (`windowLightStatusBar = true`), `MainActivity.kt` dark widget preview contrast (`onPrimary`), `Back ›` → `‹ Back`, and `ellipsize = END` on every `maxLines`.
2. **Navigation & IA (S):** Collapse bottom nav to **4 tabs** (`Home · Qur’an · Library · More`), add `Prayer`, `Qibla`, `Duas & Dhikr`, and `Appearance & theme` under `More`, move `Rotate favorites only` to Wallpaper, demote `Clear Library`.
3. **Theme Engine & Custom Views (M):** Introduce `AppThemePalette` (4 palettes × System/Light/Dark) + `ThemeTokens` replacing `COLOR_*`, remove purple Journey colors, inject theme tokens into `QiblaCompassView` and `PrayerDayDialView`, wire missing theme switcher & backup key.
4. **Script-Safe Typography (M):** Bundle Arabic font (Amiri/Noto Naskh), wire `R.font.noto_sans_malayalam` in `MainActivity.kt`, refactor `applyGeneralFont()` to respect script roles, raise all text floors to `12sp` and line-height ≥ `1.55–1.65×`.
5. **Unified Components & Vector Icons (M–L):** Finish SVG→VectorDrawable migration (fixing `ic_home_topics`, `ic_home_dictionary`, `ic_compass`, all Unicode glyphs), build unified Search Bar, Verse Action Sheet, Empty States, and Source-Transparency Expandable Panel (exposing bundled Mukhtasar tafsir in Reader).
6. **Responsive & Accessibility Polish (M):** Add `NavigationRail` at ≥ 600dp, 2-column `More` / 2-pane Reader on tablets, raise all touch targets to ≥ 48dp, convert `left/right` margins to `start/end`, and run physical-device verification pass (TalkBack, notches, Malayalam shaping, widget resize).
