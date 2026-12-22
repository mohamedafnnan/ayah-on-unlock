# Release Checklist — Ayah on Unlock

**Last Updated:** 2026-12-22  
**Branch:** `feature/ayah-on-unlock-redesign`  
**Rollback Baseline (`main`):** `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`  
**Current `applicationId`:** `com.example.verses` *(placeholder — see Section 4 before publishing)*  
**Current Build Status:** Debug APK `10,914,418` B | Unsigned R8 Release APK `4,765,867` B (**56.3% smaller**) | **40/40** JVM unit tests | `lintDebug` **0 errors, 170 warnings** | `lintVitalRelease` **0 errors** | `verify_religious_data.py --check-attributions` **PASS (9/9 SHA-256, 11/11 tokens)**

> [!CAUTION]
> **NOT READY FOR PUBLIC / PLAY STORE RELEASE YET.**  
> Engineering implementation for Waves 1–3 is complete and builds cleanly with R8 shrinking, **but** mandatory P0 human scholarly review, upstream licensing confirmation, physical-device / TalkBack QA, `applicationId` finalization, and user-owned release signing are **still open**. Never claim production readiness or publish automatically without clearing every gate below.

---

## 1. Play Store Listing Draft (REMEMBER / READ / LEARN)

- **App Title (≤30 chars):** `Ayah on Unlock: Qur’an & Prayer` *(30 chars — verify truncation on store preview)*
- **Short Description (≤80 chars):** `Offline Qur’an wallpaper, reader, tafsir, memorization & prayer companion.` *(74 chars)*
- **Full Description Draft:**

> **A calm, offline-first Qur’an companion built around three pillars: REMEMBER, READ, and LEARN.**
>
> **REMEMBER**
> - Bring a verified Qur’anic ayah to your screen with a customizable **Live Wallpaper** (optional clock, text scale, high contrast, reduced motion, and rotation controls).
> - Glanceable **Qur’an Verse** and **Next Prayer** home-screen widgets with light and dark styles.
> - Offline **Prayer Times**, **Qibla Compass**, **Hijri Calendar** (Umm al-Qura estimate with moon-sighting note), gentle reminders, and **Jumu’ah / Prayer auto-DND** that preserves alarms.
>
> **READ**
> - Complete offline Qur’an (114 Surahs, 6,236 ayahs) with English and Malayalam translations (bundled Noto Sans Malayalam font).
> - Choose **Comfortable**, **Mushaf Page** (604-page metadata), or **Focus** reading modes.
> - Expandable per-ayah **Tafsir (Al-Mukhtasar, English, CC BY 4.0)**, **Word-by-Word** glosses, **Malayalam footnotes**, and **Source & Verification** notes.
> - Personal **Library** with bookmarks, pins, collections, tags, and independent personal notes preserved even if you remove a bookmark.
> - Versioned **Backup & Restore (v2)** with SHA-256 verification and Merge vs. Replace options.
>
> **LEARN**
> - **Surah-level Audio Recitation** (Media3) with optional user-initiated offline downloads *(streaming/downloads use internet only when you press play or download; no fabricated ayah timestamps)*.
> - **Memorization (Hifz)** with Surah/range selection, Hide/Reveal Arabic recall, and local SM-2 spaced repetition.
> - **Dictionary & Vocabulary Flashcards** sourced directly from bundled word-by-word data.
> - **Duas & Zikr** with clear Qur’anic vs. Prophetic badges and references, **Topics** with classification disclaimer, and **Journey** progress tracking (with an option to hide XP/gamification).
>
> **Privacy & Transparency**
> - Core reading, wallpaper, widgets, prayer times, Qibla, Hijri calendar, and memorization work **100% offline**.
> - No accounts, no ads, no analytics SDKs. Prayer coordinates stay on your device (`android:allowBackup="false"`).
> - Full offline **Sources & Licenses** attributions are built directly into **More → About**.

*(Note: Before publishing, verify every mention of Saheeh International, reciter streaming, and any updated dataset versions matches final cleared licenses.)*

---

## 2. Privacy & Permissions Audit (`app/src/main/AndroidManifest.xml`)

| Permission | Type | Purpose & Disclosure | Play Data Safety / Review Note |
|---|---|---|---|
| `ACCESS_COARSE_LOCATION` | Runtime (opt-in) | Optional one-time location for offline prayer times & Qibla calculation | Never sent to app servers; manual coordinates supported without permission. |
| `ACCESS_FINE_LOCATION` | Runtime (opt-in) | Optional precise location for prayer times & Qibla | Same as above; disclose OS `Geocoder` reverse-geocoding may contact platform provider. |
| `POST_NOTIFICATIONS` | Runtime (opt-in, API 33+) | Prayer reminders and Media3 playback notification | Properly checked before posting; app remains usable if denied. |
| `ACCESS_NOTIFICATION_POLICY` | Special access (opt-in) | Optional Prayer / Jumu’ah auto-DND (`INTERRUPTION_FILTER_ALARMS`) | Guarded by `isNotificationPolicyAccessGranted`; preserves alarms. |
| `RECEIVE_BOOT_COMPLETED` | Normal | Reschedule prayer reminders, DND, and widgets after reboot | Handled by non-exported `PrayerScheduleChangeReceiver`. |
| `MODIFY_AUDIO_SETTINGS` | Normal | Optional temporary prayer reminder alarm volume adjustment | Uses `setAndAllowWhileIdle` for 15s restore. |
| `VIBRATE` | Normal | Prayer reminder vibration preview (`MainActivity.kt:4012-4013`) | Added in Phase 1 to prevent `SecurityException` on vibration preview. |
| `INTERNET` | Normal | **Opt-in Media3 audio streaming & user-initiated Surah downloads only** | Core Qur’an, wallpaper, widgets, prayer, Qibla, Hijri, and Duas require **zero** network access. |
| `FOREGROUND_SERVICE` | Normal | Background Media3 recitation playback | Only active while audio is playing. |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Normal (API 34+) | Declared with `AudioPlaybackService` (`foregroundServiceType="mediaPlayback"`) | Justify in Play Console foreground-service declaration as user-initiated Qur’an recitation playback. |

**Backup Privacy Controls (Verified):**
- `android:allowBackup="false"` on `<application>`.
- `app/src/main/res/xml/backup_rules.xml` excludes `sharedpref` `wallpaper_settings.xml`.
- `app/src/main/res/xml/data_extraction_rules.xml` excludes `sharedpref` `wallpaper_settings.xml` from both `<cloud-backup>` and `<device-transfer>`.
- `VerseCardProvider` is `exported="false"`, read-only, regex-validated, with canonical path check.
- **Residual note for privacy policy:** Disclose that reverse-geocoding a city name uses Android's built-in `Geocoder` service, and that `AudioPlaybackService` streams/downloads MP3 files over HTTPS from `cdn.islamic.network` only when explicitly triggered by the user.

---

## 3. Release Signing Setup (User-Owned Keystore)

> **Security rule:** Never commit `.jks` / `.keystore` files, keystore passwords, or `key.properties` to git. Verify they are listed in `.gitignore`.

1. **Generate a private upload keystore** (outside the repo, e.g. `C:\Users\<you>\keys\ayah-upload.jks`):
   ```powershell
   & "C:\Users\afnna\AppData\Local\Programs\jdk-17\bin\keytool.exe" `
     -genkeypair -v -keystore "C:\Users\<you>\keys\ayah-upload.jks" `
     -alias ayah-upload -keyalg RSA -keysize 2048 -validity 10000
   ```
   Back up the keystore and passwords securely (loss of an upload key requires Play Support reset if Play App Signing is enabled).
2. **Add signing credentials locally** via a gitignored `keystore.properties` (or CI secrets in GitHub Actions) and wire `signingConfigs.create("release")` in `app/build.gradle.kts` reading `System.getenv(...)` / `keystore.properties`.
3. **Build & verify signed release APK / AAB:**
   ```powershell
   $env:JAVA_HOME = "C:\Users\afnna\AppData\Local\Programs\jdk-17"
   $env:ANDROID_HOME = "C:\Users\afnna\AppData\Local\Android\Sdk"
   .\gradlew.bat bundleRelease assembleRelease --no-daemon
   ```
4. Smoke-test the **signed R8-minified release build** on real hardware (especially `adhan`, Media3 `AudioPlaybackService`, `VerseWallpaperService`, both widgets, `UserDataStore` migration, and `BackupManager` v2 export/import).

---

## 4. `applicationId` Decision Checklist (`com.example.verses` → Production ID)

Google Play rejects `com.example.*` package names, and changing `applicationId` after release creates a brand-new app listing. Decide **before** first Play Store upload:

- [ ] Choose a reverse-domain ID you control (e.g., `com.mohamedafnnan.ayahonunlock` or your organization domain).
- [ ] Update `applicationId` in `app/build.gradle.kts` (and keep `namespace` separate if you prefer minimal Kotlin refactoring, or refactor package cleanly).
- [ ] Update `VerseCardProvider` `android:authorities` in `AndroidManifest.xml` (use `${applicationId}.versecards` so it never collides across debug/release installs!).
- [ ] Update explicit `PendingIntent` action strings / custom broadcast actions if side-by-side installs are desired.
- [ ] Bump `versionCode` and `versionName` for release (e.g. `versionCode = 2`, `versionName = "2.0.0"`).
- [ ] Plan `targetSdk` upgrade to API 35+ (required for new Google Play submissions — test edge-to-edge and `AudioPlaybackService` foreground-service behavior on Android 15).

---

## 5. Git Push Command (User Credentials Required)

No GitHub Personal Access Token (PAT) was configured in the agent session, so all **13 logical commits** are committed cleanly on local branch `feature/ayah-on-unlock-redesign` (`main` untouched at `f30ece3`). Push manually from your workstation:

```powershell
Set-Location "C:\Users\afnna\.gemini\antigravity\scratch\ayah-on-unlock"
git status
git log --oneline main..HEAD
git push -u origin feature/ayah-on-unlock-redesign
```

Do **not** merge to `main` or force-push until you have reviewed the branch diff and CI run on GitHub Actions.

---

## 6. Mandatory Release Blockers — Human Scholarly Review, Licensing & QA

**DO NOT publish publicly until ALL items below are signed off by qualified humans:**

### P0 Islamic Authenticity & Licensing Blockers (NEVER WAIVE)
- [ ] **P0-1 (`verses.json`):** Fix or resolve the 10 corrupted `words[]` tokens across 5 ayahs (`95:1`, `97:1`, `2:181`, `8:6`, `13:37`) against verified upstream Hafs text — see [QURAN_VERIFICATION_REPORT.md](QURAN_VERIFICATION_REPORT.md).
- [ ] **P0-2 (`verses.json` Bismillah/shadda):** Resolve upstream tajwid shadda `بِّسْمِ` (`U+0651`) in `95:1` & `97:1` and standardize the 110 Bismillah storage/display asymmetry.
- [ ] **P0-4 (Saheeh International licensing):** Obtain/document verified redistribution permission for Saheeh International English translation, OR substitute a clearly open-licensed verified English translation before public distribution.
- [ ] **P0-5 (Human scholarly sign-off):** Complete qualified scholarly review covering Qur’an Arabic text, 16 Hadith entries in `dua_catalog.json` (plus 3 Qur’an-excerpt codepoint diffs), Malayalam `15:68`/`26:15` stray `ز` typos, and 45 flagged Mukhtasar Tafsir items — see [CONTENT_VERIFICATION_STATUS.md](CONTENT_VERIFICATION_STATUS.md).
- [ ] **Audio Reciter Licensing:** Verify written redistribution/streaming terms, attribution requirements, and Hafs 'an 'Asim alignment for `ar.alafasy`, `ar.husary`, and `ar.minshawi` on `cdn.islamic.network` (or switch to a reciter source with explicit written commercial/distribution permission).

### Remaining Technical & Manual QA Gates (Unrun in Agent Session)
- [ ] **Physical device & emulator matrix:** Install and test signed release APK on API 26, mid API, and API 34/35 (narrow `360dp`, normal `411dp`, tablet `≥800dp`, landscape).
- [ ] **TalkBack & accessibility pass:** Full screen-reader traversal, `1.3×` / `1.5×` / `2.0×` font scaling, RTL Arabic (`ar`) mirroring, and WCAG spot checks on all 4 themes × Light/Dark.
- [ ] **Live wallpaper & widget OEM check:** Verify lock-screen clock clearance, preview isolation, both widgets (light/dark/compact/expanded), and Doze/OEM battery behavior for reminders & DND.
- [ ] **Audio offline/online check:** Airplane-mode core functionality, background playback, Bluetooth disconnect/audio focus, notification controls, and user-initiated download cancellation & deletion.
- [ ] **Privacy Policy URL:** Host a public privacy policy matching Section 2 and submit matching Play Console Data Safety & Foreground Service declarations.
- [ ] **Follow-up engineering improvements (optional post-beta):** Migrate `UiMalayalam.kt` → `res/values-ml/strings.xml` (eliminates most of the 170 `SetTextI18n` lint warnings), complete RTL `start/end` sweep, bundle a licensed Arabic Naskh/Uthmani typeface, add CI `lintDebug` + `pull_request` trigger, and complete `targetSdk 35` migration.
