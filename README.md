# Verse on Unlock

A free Android app with a live wallpaper and resizable home-screen Quran verse widget. The ayah translation can be shown in English or Malayalam, and word-by-word English meanings help you learn Arabic naturally over time.

Built by [Mohamed Afnnan](https://github.com/mohamedafnnan).

## Download the APK

**[Download the latest APK from the successful build](https://github.com/mohamedafnnan/verse-on-unlock/actions/runs/46462908142)**

On that page, scroll to **Artifacts**, download **verse-on-unlock-apk**, and extract the ZIP file to get `app-debug.apk`.

## Install the APK

1. Open the [successful Build APK run](https://github.com/mohamedafnnan/verse-on-unlock/actions/runs/46462908142), or use the [Actions page](https://github.com/mohamedafnnan/verse-on-unlock/actions/workflows/build.yml) for newer builds.
2. Scroll to **Artifacts** and download **verse-on-unlock-apk**.
3. Extract the downloaded ZIP file.
4. Open `app-debug.apk` on your Android phone and install it.
5. If Android asks, allow your browser or file manager to **install unknown apps**. This is only needed because the APK is downloaded directly rather than through Google Play.

The APK is a debug build for personal testing. It does not require an account, internet connection, overlay permission, notification permission, or an always-running background service.

## Set it as your wallpaper

1. Open **Verse on Unlock** and choose **English — Saheeh International** or **Malayalam — Abdul Hamid Haidar & Kunhi Muhammad** under **Translation language**. The choice is saved immediately.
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
- Two selectable solid background colors: Black and White, with automatically contrasting text.
- A custom Verse on Unlock launcher icon and an in-app link to the source repository.

The word-by-word glosses remain English in either translation mode. The Surah-wide theme is broad English chapter-level context, not an ayah-specific explanation, tafsir, translation explanation, historical occasion of revelation, or Malayalam translation.

## Customizing the wallpaper

Open the app before setting it as wallpaper. You can choose the ayah translation language and refresh interval, select a topic and any combination of Surahs, and see matching counts before applying filters. Browse to search a Surah/ayah reference, preview matching ayahs, save favorites, or queue an ayah for the next wallpaper refresh. Favorites-only rotation uses only saved ayahs that also match the active topic and Surah filters; if that intersection becomes empty, the app turns favorites-only rotation off rather than leaving the wallpaper without an eligible verse.

The display controls independently show or hide Arabic, translation, reference, English word-by-word cards, and Surah-wide context. Minimal layout hides the word cards and context but keeps their individual preferences intact. Long selected translations can be split into pages of up to four layout lines, advancing every eight seconds. The complete Arabic ayah remains visible throughout; short translations do not carousel. Topic-tag flags are saved locally and are shared only if the user chooses **Share feedback** from Browse or Saved.

Refresh timing applies while the wallpaper is visible. The timer pauses when hidden and checks the persisted elapsed time when it becomes visible again. Android’s system preview—not this app—controls whether the wallpaper is applied to the lock screen, home screen, or both.

All visible text is measured and centered within the same safe area. Arabic uses right-to-left shaping; both English and Malayalam translations use left-to-right shaping. Malayalam text uses the bundled Noto Sans Malayalam font and wraps within the safe width. Long primary text adapts to fit rather than being intentionally truncated. When vertical space is tight, optional sections are removed in priority order: context first, then word cards, then the reference. The Arabic verse and selected translation retain priority.

The wallpaper itself does **not** display the app title. The visible Arabic word tokens come from the verified full ayah text rather than private-use font glyphs. English word glosses remain attributed to the word-by-word source package documented below.

## Use the home-screen widget

On the Wallpaper tab, tap **Add home-screen widget**. If the launcher does not support the pin shortcut, long-press the home screen, open **Widgets**, and choose **Verse on Unlock**. Resize the widget to a compact or wider shape. It uses the app’s active topic and Surah filters, favorites-only setting, and translation language. Each widget keeps its own current ayah; **New ayah** refreshes that widget without consuming the wallpaper’s queued-ayah action.

Android controls periodic widget updates and may defer them. The widget is not guaranteed to change on every screen unlock; tap **New ayah** when you want an immediate change. This does not change the separate live-wallpaper visibility and refresh behavior.

## Creator

Verse on Unlock was built by **[Mohamed Afnnan](https://github.com/mohamedafnnan)**. The source code is available in this [GitHub repository](https://github.com/mohamedafnnan/verse-on-unlock).

## Updating

To install a newer version, download the newest successful APK from the [Build APK workflow](https://github.com/mohamedafnnan/verse-on-unlock/actions/workflows/build.yml) and install it over the existing version. Your current wallpaper selection and translation-language preference should remain available; if the wallpaper is not active, open the app and confirm it again in Android’s wallpaper preview.

## Troubleshooting

**The APK will not install:** enable **Install unknown apps** for the browser or file manager you used to open it, then try again.

**The wallpaper does not change:** open the phone’s wallpaper settings, select Verse on Unlock, and confirm it in the system preview. Some Android launchers only refresh a live wallpaper when the screen wakes or when the home screen becomes visible.

**I cannot choose lock screen only:** independent lock-screen live wallpapers are device-dependent. If Android’s wallpaper preview does not offer that target, the app cannot add or force it; the system may apply the wallpaper to both screens.

**The text looks too small:** primary Arabic and translation text have priority over optional sections and adapt to screen size. Optional content can disappear on compact displays.

**I want to remove it:** open Android wallpaper settings and select another wallpaper.

## Build from source

The project is a standard Android Gradle project. GitHub Actions builds the debug APK automatically with Java 17, Gradle 8.7, and Android Gradle Plugin 8.5.2. To build locally with Gradle installed:

```bash
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Quran data attribution

See [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) for source URLs, edition details, and license information for the Arabic text, English and Malayalam translations, word-by-word data, and bundled Malayalam font.
