# Ayah on Unlock

A free Android app with a live wallpaper and resizable home-screen Quran verse widget. The ayah translation can be shown in English or Malayalam, and word-by-word English meanings help you learn Arabic naturally over time.

## Brand direction

The logo is a simple open book beneath a crescent and a single star: the book represents the ayah, the crescent preserves the Islamic visual cue, and the star suggests a small moment of guidance at unlock. The mark is intentionally geometric and text-free so it remains recognizable as an adaptive launcher icon, widget accent, and monochrome system icon.

The interface uses a quiet reading palette: **Forest** `#123D35` for primary actions and navigation, **Leaf** `#2A6B5A` for supportive emphasis, **Sand** `#F6CD72` for the crescent/star and warm highlights, **Mist** `#F4F6F1` for the reading surface, **Ink** `#17231F` for primary text, and **Clay** `#8A5A2B` for restrained secondary accents. The palette favors high contrast, generous whitespace, and minimal decoration so the ayah remains the visual focus.

Built by [Mohamed Afnnan](https://github.com/mohamedafnnan).

## Download the APK

**[Download the APK from the latest successful build](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build.yml)**

On that page, scroll to **Artifacts**, download **ayah-on-unlock-apk**, and extract the ZIP file to get `app-debug.apk`.

## Install the APK

1. Open the [Build APK workflow](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build.yml) and choose its latest successful run.
2. Scroll to **Artifacts** and download **ayah-on-unlock-apk**.
3. Extract the downloaded ZIP file.
4. Open `app-debug.apk` on your Android phone and install it.
5. If Android asks, allow your browser or file manager to **install unknown apps**. This is only needed because the APK is downloaded directly rather than through Google Play.

The APK is a debug build for personal testing. Quran content, translations, prayer calculations, Qibla bearing, and the Hijri calendar work offline. Location, notification, and notification-policy permissions are optional and are requested only for the related features; the app does not require an account, overlay permission, or an always-running background service.

## Set it as your wallpaper

1. Open **Ayah on Unlock** and choose **English** or **Malayalam** under **Translation language**. The choice is saved immediately.
2. Tap **Open wallpaper preview** and confirm the wallpaper in Android’s system UI.
3. If the system preview offers a **Lock screen** target, choose it there. Independent lock-screen live wallpaper support varies by Android version and device manufacturer. If the option is absent, the app cannot force a lock-only wallpaper; the system may apply it to the home and lock screens together.

The app does not claim to set a requested screen directly. Android’s wallpaper preview makes the final target selection.

## What is included

- All 6,236 Quran ayahs and translations bundled for offline display.
- Arabic verse text and Saheeh International English ayah translation.
- The complete QuranEnc Malayalam edition, **Malayalam Translation - Abdul Hamid Haidar and Kunhi Muhammad**, version **1.0.3**, used as the offline ayah-level translation choice. See [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) for source links and republication notes.
- A bundled Noto Sans Malayalam font with its SIL Open Font License notice.
- Clearly labeled Surah and ayah references, English ayah-level tafsir from Tafsir Center for Quranic Studies (CC BY 4.0), and English word-by-word Arabic gloss cards.
- Word-level Arabic, transliteration, and English glosses are bundled for reader search and the searchable Dictionary. The wallpaper also includes offline ayah-level English Mukhtasar tafsir, attributed to Tafsir Center for Quranic Studies under CC BY 4.0; see [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) for the exact source, license, extraction, and attribution details.
- Optional ayah-topic filters for hope and confidence in Allah, patience, love and compassion, reminders, and guidance, plus All Surahs or any chosen set of Surahs. The topic tags are suggestions, not tafsir; source and limitations are documented in [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md).
- A complete, searchable offline Qur’an reader with a compact Surah-name directory first; selecting a Surah opens Arabic, transliteration, the selected English or Malayalam translation, and browsing by Mushaf page, juz, hizb, or ruku on demand. Search stays visible while **Browse filters** keeps division, topic, translation, display, and quick-link controls collapsed until opened, with the active scope summarized. The reader provides a clear **All Surahs** return action. Quick links include Al-Fatiha, Ayat al-Kursi, Al-Kahf, Ya-Sin, Ar-Rahman, and Al-Mulk.
- **Topics**, **Dictionary**, **Duas**, and **Hijri calendar** are organized under **More → Read and reflect**; **Journey** has one entry under **More** for goals and reading progress.
- Bookmark an ayah to save and queue it for the next wallpaper refresh. The **Library** also supports pins, personal notes and tags, and named collections.
- **Journey** for marked ayahs, daily reading, time spent in the reader, reading streaks, badges, XP, and an optional private prayed-today check-in.
- Eighteen occasion-based Duas use compact accessible category rows with names and counts. Choose a category, then expand one entry at a time to see its Arabic, meaning, source link, and any concise context note.
- Adjustable refresh intervals from each screen wake to once a day. The timer runs only while Android reports the wallpaper as visible; elapsed time is checked when the wallpaper becomes visible again.
- Optional eight-second translation pages for long ayahs. When the selected translation takes more than four lines, it advances in pages while the complete Arabic ayah remains on screen.
- Optional minimal layout that hides word cards and Surah context without changing their individual saved display settings.
- Topic-tag feedback can be flagged and stays on the phone until the user explicitly shares it through Android’s share menu.
- A resizable 2×2 or wider home-screen verse widget with the selected translation and a **New ayah** action.
- A separate next-prayer widget showing the next calculated prayer, its scheduled time, and an approximate time remaining.
- Schema-version-1 backup and restore for bookmarks, pins, notes, tags, collections, and selected settings. Backups are not encrypted; saved coordinates are excluded.
- A full offline Hijri calendar with today’s date, navigable months, a **Today** shortcut, numbered days 1–31 with Gregorian equivalents, weekdays, all twelve Hijri months, and upcoming observances.
- A responsive shared safe area that centers and adapts the Arabic verse and selected translation across phone sizes and orientations.
- Wallpaper appearance controls use named offline presets (Black, White, Forest, Navy, Plum, Sand, and Slate). Older custom colors remain active as a compatibility preview until a named preset is selected; no custom color editor is presented. Wallpaper text, accents, context panels, and word cards automatically choose readable contrast for the selected color.
- A custom Ayah on Unlock launcher icon and an in-app link to the source repository.
- A reading-first Home with an app-wide search at the top, graphic shortcut cascades for **Duas**, **Topics**, **Dictionary**, **Prayer times**, and the **Hijri calendar**, plus **Continue reading** or **Begin reading** with remembered Arabic and selected translation when available. Progress, daily goals, and milestones live only in Journey; Home does not carry XP, quest, or badge panels.
- The app opens in **dark mode by default** on a fresh install; a saved **light/dark app appearance** choice in **More → Personalize → Appearance** is retained across launches. Interface language, wallpaper, and widgets are grouped in the same Personalize section; wallpaper and widget colors remain controlled by their own appearance settings.
- Reader state is remembered across tabs, including search, division, selected translation, Display preferences, focus mode, and per-tab scroll. Arabic, the selected translation, and the reference remain visible; More actions holds copy/share, collections, and feedback.
- Library presents one Saved ayahs concept as the union of legacy bookmarks, pins, and collection membership. Legacy bookmark and pin status remains available as metadata; filters cover all saved ayahs, recent items, notes/tags, and collections. Removal has a short undo window and preserves notes/tags.
- Verse cards can be previewed using the selected wallpaper color and automatic contrast, then shared as a generated PNG through Android’s share sheet. The card uses the current ayah translation and reference; the share URI exposes only the generated read-only cache image.
- Four-item bottom navigation keeps Home, Qur’an, Library, and More visible without horizontal scrolling. More is organized into Journey; Read and reflect; Prayer; Personalize; and About and data. Direct routes include Duas, Topics, Dictionary, Hijri calendar, Prayer times, Wallpaper, Widgets, Backup and restore, and About; Qibla is reached from Prayer times. Wide screens use a centered content column, and navigation height expands at larger system font scales.
- Journey is the only home for reading level, XP, daily quest progress, streaks, stats, and badges; More contains a single Journey entry, while Home stays focused on resuming or beginning reading. XP is explainable and local: each distinct ayah explicitly marked as read contributes 10 XP. No prayer, wallpaper, widget, or Library action grants reading XP.
- The four primary destinations use a proper vector icon system rather than Unicode glyphs. The portable Illustrator handoff is [design/icon-system.svg](design/icon-system.svg), with Android-ready vector drawables and limitations documented in [design/ICON_HANDOFF.md](design/ICON_HANDOFF.md).

## UI and UX design system

The app uses reusable native Android views, a clear page-title hierarchy, generous whitespace, high-contrast light and dark palettes, and accessible touch targets. Qur’an search remains visible while secondary reading controls stay behind a collapsed **Browse filters** disclosure; Wallpaper topic and Surah filters use the same tap-to-open pattern and retain a visible summary. More is grouped by user intent: **Journey**, **Read and reflect**, **Prayer**, **Personalize**, and **About and data**. The header has no repeated app-name banner or sidebar; four equal bottom destinations keep **Home, Qur’an, Library,** and **More** visible. Prayer Times opens directly from More, Qibla opens from Prayer Times, and secondary routes select More.

Routine sections use quieter, mostly borderless surfaces with spacing and typography doing more of the organizing; filled emphasis is reserved for primary actions and meaningful state. Secondary routes combine title and description into one accessible row rather than stacking a button and repeated caption. Home is the default destination except for direct prayer-times entry; advanced prayer calculations and settings remain available behind a compact settings disclosure.

Sections keep routine copy short and avoid stacking decorative cards. More uses grouped cards with concise route descriptions; the Surah directory is a plain scannable list; Dua categories are compact accessible rows; their entry list is compact, with one expanded detail at a time. Detailed notes and citations remain available with each entry; less-common prayer controls remain in the advanced settings section.

Prayer rows use prayer-specific symbols, including Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha, and Jumu’ah. The current prayer uses a filled state, the next prayer uses an outlined state, and the dashboard shows the next-prayer countdown. The saved profile name is shown before coordinate detail, and **Change location** opens and scrolls to the location editor. Prayer offsets use sliders rather than text fields. Android notification permission, settings, and channels remain authoritative; on Android 8 and later, each selected tone uses its own notification channel because channel sound cannot be changed after creation.

The word-by-word glosses remain English in either translation mode. The wallpaper's ayah tafsir is English Mukhtasar commentary from Tafsir Center for Quranic Studies under CC BY 4.0. The unused `context` field remains broad English chapter-level context and is not presented as ayah-specific tafsir, translation explanation, historical occasion of revelation, or Malayalam translation.

The app interface offers an **English/Malayalam** choice, separate from the Qur’an translation choice. Malayalam interface translation is currently partial and uses exact-match string entries; unmatched interface wording may remain in English. This limitation is disclosed in the language setup. The supplied [UI/UX manual test plan](UI_UX_TEST_PLAN.md) is a checklist only: it is not evidence of completed TalkBack, accessibility, device-matrix, or participant usability testing. Those checks must be run on real candidate builds and devices before treating them as passed.

## Arabic and translation layout

The wallpaper uses Android bidirectional text shaping: Arabic is laid out right-to-left, while English and Malayalam translations are laid out left-to-right. Both blocks are measured inside the same responsive safe area and centered independently, so mixed-script text does not inherit the wrong alignment. The bundled Noto Sans Malayalam font is used for Malayalam output.

Arabic and the selected translation are the primary content. Optional ayah tafsir and word-by-word cards are removed first when vertical space is tight. Long translations can be paged in readable sections while the complete Arabic ayah remains visible. The wallpaper also supports minimal layout, reduced motion, text scaling, Arabic-Indic clock numerals, and automatic contrast-aware text and panels for every selected standard preset or preserved legacy custom background.

The same language choice is available in the home-screen verse widget. Malayalam widget layouts use dedicated static resources so the script remains readable on compact and wide widget sizes.

## Customizing the wallpaper

Open the app before setting it as wallpaper. In **More → Wallpaper**, choose English or Malayalam and set the refresh interval. Topic and Surah selectors start collapsed under **Filter options**; the current selection remains summarized, and opening the panel lets you combine filters and see matching counts. In **Qur’an**, start with the Surah-name directory, then open **Browse filters** for division, topic, translation, display, focus, comfort, and quick links, or use the always-visible search field. Bookmarking saves the ayah and queues it for the next wallpaper refresh. Favorites-only rotation uses only saved ayahs that also match the active topic and Surah filters; if that intersection becomes empty, the app turns favorites-only rotation off rather than leaving the wallpaper without an eligible verse.

The reader keeps Arabic, the selected translation, and an unambiguous reference visible. Display groups translation, transliteration, focus, and reading-size preferences; More actions contains secondary verse tasks. Long selected translations can be split into pages of up to four layout lines, advancing every eight seconds. The complete Arabic ayah remains visible throughout; short translations do not carousel. Topic-tag flags are saved locally and are shared only if the user chooses **Share feedback** from the Qur’an or Library section.

Refresh timing applies while the wallpaper is visible. The timer pauses when hidden and checks the persisted elapsed time when it becomes visible again. Android’s system preview—not this app—controls whether the wallpaper is applied to the lock screen, home screen, or both.

All visible text is measured and centered within the same safe area. Arabic uses right-to-left shaping; both English and Malayalam translations use left-to-right shaping. Malayalam text uses the bundled Noto Sans Malayalam font and wraps within the safe width. Long primary text adapts to fit rather than being intentionally truncated. When vertical space is tight, optional sections are removed in priority order: context first, then word cards, then the reference. The Arabic verse and selected translation retain priority.

The wallpaper itself does **not** display the app title. The visible Arabic word tokens come from the verified full ayah text rather than private-use font glyphs. English word glosses remain attributed to the word-by-word source package documented below.

## Prayer times, Qibla, and reminders

The Prayer Times route calculates Fajr, Sunrise, Dhuhr, Asr, Maghrib, and Isha on-device using the bundled Adhan Java library. Rows use prayer-specific icons. You can use a one-time device location, enter coordinates manually, save named location profiles, select a calculation method and high-latitude rule, choose Shafi or Hanafi Asr, and adjust prayer times with per-prayer sliders. Coordinates stay on the device; comparison with a local mosque timetable is not included.

A separate next-prayer widget supports compact or expanded presentation, dark or light styling, and an approximate countdown; Android controls its refresh timing.

Prayer reminders use inexact Android alarms and are therefore best-effort. You can choose which prayers to remind about, choose a lead time and notification tone, and optionally request a temporary alarm-volume override. Android notification settings, Do Not Disturb, battery restrictions, and device scheduling remain authoritative.

The Qibla compass uses the selected coordinates to calculate the true-north bearing to the Kaaba and combines that bearing with the phone’s orientation sensors. Hold the phone flat and calibrate it away from magnets or metal. Sensor accuracy and location accuracy vary by device, so the compass is an estimate rather than a 100% guarantee.

The app also includes an offline Hijri-date view. Observance dates are informational estimates and can differ from local moon-sighting decisions.

## Qur’an, Library, Journey, and Duas

The **Qur’an** reader searches Arabic, transliteration, English, Malayalam, and ayah references. Its initial view is a Surah-name directory; choosing a Surah opens the reader on demand and provides an **All Surahs** return action. **Browse filters** is collapsed by default and exposes division, topic, translation, display, transliteration, focus, comfort, and quick-link controls when opened. Its division index identifies Mushaf pages, juz, hizb, and ruku using the bundled **quran-meta 7.0.0 Hafs** metadata. The index follows that source’s 556-ruku grouping; division conventions can differ between datasets. The metadata license is bundled at `app/src/main/assets/QURAN_META_LICENSE.txt`.

**Topics** provides suggested thematic browsing, not tafsir. **Dictionary** searches word-level Arabic, transliteration, and English glosses. **Library** stores bookmarks, pins, notes, tags, and collections on the device. Backups include those Library items and selected settings, but are unencrypted and exclude saved coordinates. **Journey** is the sole home for the daily quest, reading stats, streaks, badges, and optional self-reported prayer check-in; an ayah counts when the user marks it as read, and reading time measures time while the Qur’an reader is open.

The Duas section groups eighteen sourced entries by occasion in compact rows with counts. Entries remain collapsed until selected, and only one entry’s full detail is expanded at a time. It distinguishes Qur’an text from reported supplications and retains relevant context notes—for example, Qur’an 24:61 instructs entrants to exchange greetings but does not prescribe an exact spoken formula, and Bukhari 5376 instructs mentioning Allah before eating without prescribing a standalone formula. See [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) for links and attribution.

## Use the home-screen widget

Open the **Widgets** page to preview the verse and next-prayer cards, choose light or dark preview styling, and add a widget. Widgets are added and configured from Widgets, not Wallpaper. If the launcher does not support the pin shortcut, long-press the home screen, open **Widgets**, and choose **Ayah on Unlock** or **Next prayer**. Resize the verse widget to a compact or wider shape. It uses the app’s active topic and Surah filters, favorites-only setting, and translation language. Each widget keeps its own current ayah; **New ayah** refreshes that widget without consuming the wallpaper’s queued-ayah action.

Android controls periodic widget updates and may defer them. The widget is not guaranteed to change on every screen unlock; tap **New ayah** when you want an immediate change. This does not change the separate live-wallpaper visibility and refresh behavior.

## Creator

Ayah on Unlock was built by **[Mohamed Afnnan](https://github.com/mohamedafnnan)**. The source code is available in this [GitHub repository](https://github.com/mohamedafnnan/ayah-on-unlock).

## Updating

To install a newer version, download the newest successful APK from the [Build APK workflow](https://github.com/mohamedafnnan/ayah-on-unlock/actions/workflows/build.yml) and install it over the existing version. Your current wallpaper selection and translation-language preference should remain available; if the wallpaper is not active, open the app and confirm it again in Android’s wallpaper preview.

## Troubleshooting

**The APK will not install:** enable **Install unknown apps** for the browser or file manager you used to open it, then try again.

**The wallpaper does not change:** open the phone’s wallpaper settings, select Ayah on Unlock, and confirm it in the system preview. Some Android launchers only refresh a live wallpaper when the screen wakes or when the home screen becomes visible.

**I cannot choose lock screen only:** independent lock-screen live wallpapers are device-dependent. If Android’s wallpaper preview does not offer that target, the app cannot add or force it; the system may apply the wallpaper to both screens.

**The text looks too small:** primary Arabic and translation text have priority over optional sections and adapt to screen size. Optional content can disappear on compact displays.

**I want to remove it:** open Android wallpaper settings and select another wallpaper.

## Build from source

The project is a standard Android Gradle project. GitHub Actions builds the debug APK automatically with Java 17, Gradle 8.7, Android Gradle Plugin 8.5.2, and Adhan Java 1.2.1. The Adhan dependency uses the Maven Central coordinates `com.batoulapps.adhan:adhan:1.2.1`. To build locally with Gradle installed:

```bash
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

The build also validates widget metadata and bundled string resources before packaging. If Android reports a missing resource while linking, run a clean build and confirm that all files under `app/src/main/res/values/` are present:

```bash
gradle clean assembleDebug --no-daemon
```

## Quran data attribution

See [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) for source URLs, edition details, and license information for the Arabic text, English and Malayalam translations, word-by-word data, topic annotations, Qur’an division metadata, Duas, and bundled Malayalam font.
