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

1. Open **Ayah on Unlock** and choose **English — Saheeh International** or **Malayalam — Abdul Hamid Haidar & Kunhi Muhammad** under **Translation language**. The choice is saved immediately.
2. Tap **Open wallpaper preview** and confirm the wallpaper in Android’s system UI.
3. If the system preview offers a **Lock screen** target, choose it there. Independent lock-screen live wallpaper support varies by Android version and device manufacturer. If the option is absent, the app cannot force a lock-only wallpaper; the system may apply it to the home and lock screens together.

The app does not claim to set a requested screen directly. Android’s wallpaper preview makes the final target selection.

## What is included

- All 6,236 Quran ayahs and translations bundled for offline display.
- Arabic verse text and Saheeh International English ayah translation.
- The complete QuranEnc Malayalam edition, **Malayalam Translation - Abdul Hamid Haidar and Kunhi Muhammad**, version **1.0.3**, used as the offline ayah-level translation choice. See [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) for source links and republication notes.
- A bundled Noto Sans Malayalam font with its SIL Open Font License notice.
- Clearly labeled Surah and ayah references, a separate English Surah-wide theme, and English word-by-word Arabic gloss cards.
- Transliteration data bundled for future learning features. Ayah-specific explanations are not bundled in this build.
- Optional ayah-topic filters for hope and confidence in Allah, patience, love and compassion, reminders, and guidance, plus All Surahs or any chosen set of Surahs. The topic tags are suggestions, not tafsir; source and limitations are documented in [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md).
- Browse and search by Surah/ayah reference, preview verses matching the active topic and Surah filters, and see match counts in the selectors.
- Save favorite ayahs, optionally rotate only matching favorites, and queue any searched or browsed ayah to appear next.
- Adjustable refresh intervals from each screen wake to once a day. The timer runs only while Android reports the wallpaper as visible; elapsed time is checked when the wallpaper becomes visible again.
- Optional eight-second translation pages for long ayahs. When the selected translation takes more than four lines, it advances in pages while the complete Arabic ayah remains on screen.
- Optional minimal layout that hides word cards and Surah context without changing their individual saved display settings.
- Topic-tag feedback can be flagged and stays on the phone until the user explicitly shares it through Android’s share menu.
- A resizable 2×2 or wider home-screen verse widget with the selected translation and a **New ayah** action.
- A responsive shared safe area that centers and adapts the Arabic verse and selected translation across phone sizes and orientations.
- Two selectable solid background colors: Black and White, with automatically contrasting text. These are the only wallpaper background choices currently supported; both work offline.
- A custom Ayah on Unlock launcher icon and an in-app link to the source repository.

## UI and UX design system

The app UI follows the Android-oriented `muapi-ui-design` approach: reusable view components, an 8-point spacing rhythm, high-contrast color tokens, and touch targets sized for comfortable one-handed use. The shared native view helpers keep the Home, Wallpaper, Browse, Saved, Widgets, Prayer Times, Qibla, and Calendar screens visually consistent without introducing a separate UI framework.

The implementation uses a compact Forest-green app bar, grouped destinations, clear page titles, and flat sections separated by subtle rules. Common actions stay visible with concise labels; controls retain at least 48dp touch targets, accessible state labels, restrained Android ripples, and brief state feedback. Home remains the default destination except for direct prayer-times entry. The existing sans-serif default and language-aware Arabic, Malayalam, and English layouts remain unchanged.

Cards show short notes inline. Longer explanations open on demand from a screen-reader-labeled ⓘ control; privacy, permission, safety, destructive-action, attribution, and accuracy caveats remain visible in concise form. Less-common options remain available through **More settings**, expanded sections, focused dialogs, and long-press actions.

Prayer Times leads with the schedule and reminder controls. Tap a speaker to toggle a reminder; long-press for lead-time and tone settings. Location, calculation, offset, mosque-comparison, volume, DND, and Jummah options remain available without crowding the common view. Android notification permission, settings, and channels remain authoritative; on Android 8 and later, each selected tone uses its own notification channel because channel sound cannot be changed after creation.

The word-by-word glosses remain English in either translation mode. The Surah-wide theme is broad English chapter-level context, not an ayah-specific explanation, tafsir, translation explanation, historical occasion of revelation, or Malayalam translation.

## Arabic and translation layout

The wallpaper uses Android bidirectional text shaping: Arabic is laid out right-to-left, while English and Malayalam translations are laid out left-to-right. Both blocks are measured inside the same responsive safe area and centered independently, so mixed-script text does not inherit the wrong alignment. The bundled Noto Sans Malayalam font is used for Malayalam output.

Arabic and the selected translation are the primary content. Optional Surah context, word-by-word cards, and the reference are removed first when vertical space is tight. Long translations can be paged in readable sections while the complete Arabic ayah remains visible. The wallpaper also supports minimal layout, reduced motion, text scaling, Arabic-Indic clock numerals, and contrast-aware Black or White backgrounds.

The same language choice is available in the home-screen verse widget. Malayalam widget layouts use dedicated static resources so the script remains readable on compact and wide widget sizes.

## Customizing the wallpaper

Open the app before setting it as wallpaper. You can choose the ayah translation language and refresh interval, select a topic and any combination of Surahs, and see matching counts before applying filters. Browse to search a Surah/ayah reference, preview matching ayahs, save favorites, or queue an ayah for the next wallpaper refresh. Favorites-only rotation uses only saved ayahs that also match the active topic and Surah filters; if that intersection becomes empty, the app turns favorites-only rotation off rather than leaving the wallpaper without an eligible verse.

The display controls independently show or hide Arabic, translation, reference, English word-by-word cards, and Surah-wide context. Minimal layout hides the word cards and context but keeps their individual preferences intact. Long selected translations can be split into pages of up to four layout lines, advancing every eight seconds. The complete Arabic ayah remains visible throughout; short translations do not carousel. Topic-tag flags are saved locally and are shared only if the user chooses **Share feedback** from Browse or Saved.

Refresh timing applies while the wallpaper is visible. The timer pauses when hidden and checks the persisted elapsed time when it becomes visible again. Android’s system preview—not this app—controls whether the wallpaper is applied to the lock screen, home screen, or both.

All visible text is measured and centered within the same safe area. Arabic uses right-to-left shaping; both English and Malayalam translations use left-to-right shaping. Malayalam text uses the bundled Noto Sans Malayalam font and wraps within the safe width. Long primary text adapts to fit rather than being intentionally truncated. When vertical space is tight, optional sections are removed in priority order: context first, then word cards, then the reference. The Arabic verse and selected translation retain priority.

The wallpaper itself does **not** display the app title. The visible Arabic word tokens come from the verified full ayah text rather than private-use font glyphs. English word glosses remain attributed to the word-by-word source package documented below.

## Prayer times, Qibla, and reminders

The Prayer Times tab calculates Fajr, Dhuhr, Asr, Maghrib, and Isha on-device using the bundled Adhan Java library. You can use a one-time device location, enter coordinates manually, save named location profiles, select a calculation method and high-latitude rule, choose Shafi or Hanafi Asr, and apply manual offsets. The app does not fetch a mosque timetable or send coordinates to a server.

You can enter a local mosque timetable for comparison and optionally apply the displayed differences as bounded offsets. A separate next-prayer widget supports compact or expanded presentation, dark or light styling, and an approximate countdown; Android controls its refresh timing.

Prayer reminders use inexact Android alarms and are therefore best-effort. You can choose which prayers to remind about, choose a lead time and notification tone, and optionally request a temporary alarm-volume override. Android notification settings, Do Not Disturb, battery restrictions, and device scheduling remain authoritative.

The Qibla compass uses the selected coordinates to calculate the true-north bearing to the Kaaba and combines that bearing with the phone’s orientation sensors. Hold the phone flat and calibrate it away from magnets or metal. Sensor accuracy and location accuracy vary by device, so the compass is an estimate rather than a 100% guarantee.

The app also includes an offline Hijri-date view. Observance dates are informational estimates and can differ from local moon-sighting decisions.

## Use the home-screen widget

Open the **Widgets** page to preview the verse and next-prayer cards, choose light or dark preview styling, and add a widget. The same add actions are also available from Wallpaper. If the launcher does not support the pin shortcut, long-press the home screen, open **Widgets**, and choose **Ayah on Unlock** or **Next prayer**. Resize the verse widget to a compact or wider shape. It uses the app’s active topic and Surah filters, favorites-only setting, and translation language. Each widget keeps its own current ayah; **New ayah** refreshes that widget without consuming the wallpaper’s queued-ayah action.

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

See [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) for source URLs, edition details, and license information for the Arabic text, English and Malayalam translations, word-by-word data, and bundled Malayalam font.
