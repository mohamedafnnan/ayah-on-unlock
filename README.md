# Verse on Unlock

A free Android live wallpaper that shows a fresh Quran verse whenever your phone wakes. It also shows the English meaning of each word to help you learn Arabic naturally over time.

Built by [Mohamed Afnnan](https://github.com/mohamedafnnan).

## Download the APK

**[Download the latest APK from the successful build](https://github.com/mohamedafnnan/verse-on-unlock/actions/runs/46255830909)**

On that page, scroll to **Artifacts**, download **verse-on-unlock-apk**, and extract the ZIP file to get `app-debug.apk`.

## Install the APK

1. Open the [successful Build APK run](https://github.com/mohamedafnnan/verse-on-unlock/actions/runs/46255830909), or use the [Actions page](https://github.com/mohamedafnnan/verse-on-unlock/actions/workflows/build.yml) for newer builds.
2. Scroll to **Artifacts** and download **verse-on-unlock-apk**.
3. Extract the downloaded ZIP file.
4. Open `app-debug.apk` on your Android phone and install it.
5. If Android asks, allow your browser or file manager to **install unknown apps**. This is only needed because the APK is downloaded directly rather than through Google Play.

The APK is a debug build for personal testing. It does not require an account, internet connection, overlay permission, notification permission, or an always-running background service.

## Set it as your wallpaper

1. Open **Verse on Unlock** after installation.
2. Choose **Home screen only**, **Lock screen only**, or **Home + lock screen**.
3. On supported Android versions, the selected screen is applied directly. On older versions, confirm the Android wallpaper preview and choose the desired screen there.

That is all. Once it is selected as your wallpaper, Android starts it automatically. The app picks a fresh verse when the wallpaper becomes visible after your phone wakes.

## What is included

- All 6,236 Quran ayahs bundled offline.
- Arabic verse text.
- Saheeh International English translation.
- Clearly labeled Surah and ayah reference and full verse translation, with a separate Surah-wide theme in the context card.
- Ayah-specific plain-language explanations are not bundled in this build.
- Word-by-word Arabic and English glosses for learning.
- Transliteration data bundled for future learning features.
- A responsive shared safe area that centers and scales Arabic and English verse text across phone sizes and orientations.
- Two selectable solid background colors: Black and White, with automatically contrasting text.
- A custom Verse on Unlock launcher icon and an in-app link to the source repository.

## Customizing the wallpaper

Open the app before setting the wallpaper to customize it. You can:

- Choose which sections appear: Arabic verse, English translation, Surah and ayah reference, word-by-word cards, and the Surah-wide theme.
- Choose a solid black or white background; the text automatically switches to a readable contrasting color.
- Keep the composition centered inside a shared safe area with clear side margins. Arabic uses right-to-left shaping; long Arabic and English text is reduced or wrapped rather than truncated. On compact screens, lower-priority optional sections yield before the verse and translation.

The wallpaper itself does **not** display the app title. Visible sections are centered within the same safe area. When space is tight, the complete Arabic verse and translation take priority over the reference, word cards, and context card. The context card currently shows only a clearly labeled Surah-wide theme; it is broad chapter-level context, not an ayah-specific explanation or a claim about a specific ayah’s occasion of revelation. The word-by-word guide uses individual two-line cards, with the Arabic word above its English meaning.

The visible Arabic word tokens come from the verified full ayah text rather than private-use font glyphs, so they render correctly without requiring a special Quran font. English word glosses remain attributed to the word-by-word source package documented below.

## Creator

Verse on Unlock was built by **[Mohamed Afnnan](https://github.com/mohamedafnnan)**. The source code is available in this [GitHub repository](https://github.com/mohamedafnnan/verse-on-unlock).

## Updating

To install a newer version, download the newest successful APK from the [Build APK workflow](https://github.com/mohamedafnnan/verse-on-unlock/actions/workflows/build.yml) and install it over the existing version. Your current wallpaper selection should remain available; if it is not active, open the app and set it again.

## Troubleshooting

**The APK will not install:** enable **Install unknown apps** for the browser or file manager you used to open it, then try again.

**The wallpaper does not change:** open the phone’s wallpaper settings, select **Verse on Unlock**, and apply it to the desired screen. Some Android launchers only refresh a live wallpaper when the screen wakes or when the home screen becomes visible.

**The text looks too small:** this version prioritizes keeping the complete Arabic verse and English translation visible. Text and optional sections adapt to the phone’s screen size.

**I want to remove it:** open Android wallpaper settings and select another wallpaper.

## Build from source

The project is a standard Android Gradle project. GitHub Actions builds the debug APK automatically with Java 17, Gradle 8.7, and Android Gradle Plugin 8.5.2. To build locally with Gradle installed:

```bash
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Quran data attribution

See [QURAN_DATA_SOURCES.md](QURAN_DATA_SOURCES.md) for the Arabic text, English translation, word-by-word data sources, and license information.
