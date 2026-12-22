# Environment Setup Audit — Ayah on Unlock

**Audit date:** 2026-12-22 (Updated post-Phase 1 Stage C)  
**Repository:** `C:\Users\afnna\.gemini\antigravity\scratch\ayah-on-unlock`  
**Active branch:** `feature/ayah-on-unlock-redesign`  
**Rollback baseline (`main` HEAD):** `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`  
**OS / Shell:** Windows (PowerShell 5.1)  
**Scope:** Originally a read-only Phase 0 environment audit; updated in Phase 1 Stage C after installing portable JDK 17, Android SDK 34, and committing the Gradle 8.7 wrapper.

---

## 1. Summary

**Local Android compilation (`assembleDebug`), JVM unit testing (`testDebugUnitTest`), Android Lint (`lintDebug`), and Python religious data integrity checks are now OPERATIONAL AND PASSING** on this workstation (passing `JAVA_HOME` and `ANDROID_HOME` in the shell session; `local.properties` is gitignored).

Still pending for later phases: `adb` emulator/device AVD testing (`platform-tools` is installed, no emulator image/device verified yet), `gh` CLI (optional), and adding `JAVA_HOME` / `ANDROID_HOME` / `android.exe` to permanent user `PATH`.

---

## 2. Discovered Tools & Versions

| Tool | Status | Path / Version | Notes |
|---|---|---|---|
| `git` | Installed | `C:\Program Files\Git\cmd\git.exe` (`git version 2.55.0.windows.3`) | HTTPS remote reachable (`origin` -> `main` @ `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`) |
| `python` / `python3` | Installed | `C:\Users\afnna\AppData\Local\Python\bin\python.exe` (`Python 3.15.2`) | Available for data/asset validation scripts |
| `node` | Installed | `C:\Program Files\nodejs\node.exe` (`v24.18.0`) | Available |
| `npm` | Installed | `C:\Program Files\nodejs\npm.ps1` (`12.0.2`) | Available |
| `android` CLI | Installed (not in `PATH`) | `C:\Users\afnna\AppData\AndroidCLI\android.exe` (`1.1.17205650`, launcher `1.1.17205650`, 5,008,024 bytes, `2026-12-22 01:46:09`) | Must be invoked by full path until added to `PATH` |
| `java` / `javac` | **Installed (Phase 1)** | `C:\Users\afnna\AppData\Local\Programs\jdk-17` (Eclipse Temurin `17.0.21.1+2`) | Pass `$env:JAVA_HOME` per session (not yet in global `PATH`) |
| `gradle` / `gradlew` | **Installed (Phase 1)** | Repo wrapper `gradlew` / `gradlew.bat` pinned to Gradle `8.7` | Committed in `b6cbbc0` |
| Android SDK | **Installed (Phase 1)** | `C:\Users\afnna\AppData\Local\Android\Sdk` (`platform-tools` 37.0.3, `platforms/android-34` ext7 r03, `build-tools/34.0.0`) | Referenced via gitignored `local.properties` and `$env:ANDROID_HOME` |
| `sdkmanager` | Installed via `android.exe sdk` | `C:\Users\afnna\AppData\AndroidCLI\android.exe` | Used for SDK package setup |
| `kotlinc` | **Missing** | Not found | Not required if Gradle + AGP compiles Kotlin |
| `gh` (GitHub CLI) | **Missing** | Not found | Cannot trigger/inspect Actions runs or PRs via `gh` |
| `py` | Missing | Not found | `python`/`python3` work directly |
| `curl` | Alias present | PowerShell built-in alias | Not checked beyond presence |

### Non-JDK Bundled JREs Found on Disk

Neither of these contains `javac.exe` and neither should be treated as a JDK:

- `C:\Program Files\ANSYS Inc\ANSYS Student\v261\tp\openjre\21\bin\java.exe` (`javac.exe`: `False`)
- `C:\Program Files\MATLAB\R2025b\sys\java\jre\win64\jre\bin\java.exe` (`javac.exe`: `False`)

### Environment Variables & SDK/JDK Paths Checked

| Variable / Directory | Status | Value / Contents |
|---|---|---|
| `JAVA_HOME` | Unset | Empty |
| `JDK_HOME` | Unset | Empty |
| `ANDROID_HOME` | Unset | Empty |
| `ANDROID_SDK_ROOT` | Unset | Empty |
| `C:\Users\afnna\AppData\Local\Android\Sdk` | **Missing** | Configured in `android.exe info`, not yet created/populated |
| `C:\Users\afnna\.android` | Exists | `bin`, `cli` (`analytics`, `bundles`, `skills`, `last_update_check`, `tos_displayed`), `analytics.settings` |
| `C:\Users\afnna\.gradle` | **Missing** | No Gradle cache/wrapper cache |
| `C:\Users\afnna\.jdks` | **Missing** | No user JDKs |
| `C:\Program Files\Android` | **Missing** | Android Studio not installed |
| `C:\Program Files\Java` / `Eclipse Adoptium` / `Microsoft` / `Zulu` / `Amazon Corretto` | **Missing** | No standard JDK installed |
| `C:\Program Files (x86)\Java` / `Android` | **Missing** | — |
| `C:\Android`, `C:\Gradle`, `C:\tools` | **Missing** | — |

### Other Installed Developer Apps (`%LOCALAPPDATA%\Programs`)

`antigravity`, `Arduino IDE`, `Common`, `DockerDesktop`, `FreeCAD 1.1`, `Joplin`, `Microsoft VS Code`, `ModbusLab`, `spotube`, `teraterm5` (no Android Studio).

---

## 3. Android CLI Status

Invoked directly via `C:\Users\afnna\AppData\AndroidCLI\android.exe` (no credentials exposed):

- **`--version`:** `1.1.17205650`
- **`info`:**
  ```text
  sdk: C:\Users\afnna\AppData\Local\Android\Sdk
  version: 1.1.17205650
  launcher_version: 1.1.17205650
  ```
- **Top-level commands available:** `analyze`, `auth`, `build`, `completion`, `create`, `describe`, `device`, `docs`, `emulator`, `help`, `info`, `init`, `input`, `install`, `layout`, `preview`, `profiler`, `run`, `screen`, `sdk`, `signals`, `skills`, `studio`, `update`.
- **`skills list`:** Downloaded skills index (`1.6 MB`) and reported **44 available catalog skills**:
  `adaptive`, `agp-9-upgrade`, `android-cli`, `android-for-cars-parked-apps`, `android-intent-security`, `android-jni-security`, `android-permissions-security`, `android-profiler`, `anr-audit-and-fix`, `appfunctions`, `camerax`, `credential-holder`, `credential-issuer`, `credential-verifier`, `display-glasses-with-jetpack-compose-glimmer`, `edge-to-edge`, `engage-sdk-integration`, `glance-appwidget-updates-and-memory`, `glance-canonical-layouts`, `ink-app-builder`, `ink-custom-brush-builder`, `ios-to-android`, `jetpack-compose-performance`, `leanback-to-compose-tv-migration`, `litert-lm`, `litert-runtime`, `media3-cast-integration`, `migrate-xml-views-to-jetpack-compose`, `ml-kit-genai-decision`, `ml-kit-genai-embedding`, `ml-kit-genai-prompt-api`, `mlkit-agent-api`, `navigation-3`, `navigation-event`, `phone-number-verification`, `play-billing-library-version-upgrade`, `play-policy-insights`, `projected-hardware`, `r8-analyzer`, `restore-credentials`, `testing-setup`, `verified-email`, `wear-compose-m3`, `wear-widgets`.
- **Coordinator note on `android skills list`:** The coordinator observed a minor update warning during initial installation (`Failed to update skills: C:\Users\afnna\.android\cli\skills -> C:\Users\afnna\.android\cli\skills_backup`). On live re-check, `C:\Users\afnna\.android\cli\skills` contains 23 skill directories.

---

## 4. Installed Skills & Plugins Status

### Verified Antigravity Android Skills (12)

Both `C:\Users\afnna\.gemini\antigravity\skills\` and `C:\Users\afnna\.gemini\config\skills\` contain the exact same **12** installed official Android CLI skills:

1. `adaptive`
2. `android-intent-security`
3. `android-permissions-security`
4. `android-profiler`
5. `anr-audit-and-fix`
6. `edge-to-edge`
7. `glance-appwidget-updates-and-memory`
8. `glance-canonical-layouts`
9. `jetpack-compose-performance`
10. `play-policy-insights`
11. `r8-analyzer`
12. `testing-setup`

### Plugins

- **Android CLI plugin:** Installed (per coordinator; binary at `C:\Users\afnna\AppData\AndroidCLI\android.exe`). Note `C:\Users\afnna\.gemini\antigravity\plugins` does not exist as a directory.
- **Stitch plugin (`stitch`):** Connected via API key provider (`CLIs: stitch`; domain `stitch.googleapis.com`). No key values recorded or inspected.

---

## 5. GitHub & Network Access

- **Remote:** `origin https://github.com/mohamedafnnan/ayah-on-unlock.git`
- **HTTPS reachability verified:** `git ls-remote --heads origin` returned:
  ```text
  f30ece3ce67c8695c2960f69dc9fe2782042a3ce	refs/heads/main
  ```
- **GitHub CLI (`gh`):** Not installed. Workflow dispatch, downloading CI artifacts (`ayah-on-unlock-apk`), checking Actions logs, and creating PRs must be done via GitHub web UI or after installing/authenticating `gh`.
- **Android CLI skills CDN:** Reachable (downloaded 1.6 MB skills bundle cleanly).

---

## 6. Verified Build, Test & Lint Outputs

### Phase 0 Baseline (Historical, pre-Phase 1)
Before Phase 1 toolchain installation, `gradlew.bat`, `gradle`, `java`, `javac`, and `adb` were missing locally (recorded in commit `70d8612`).

### Phase 1 Stage C Verified Run (2026-12-22)

```powershell
$env:JAVA_HOME = "C:\Users\afnna\AppData\Local\Programs\jdk-17"
$env:ANDROID_HOME = "C:\Users\afnna\AppData\Local\Android\Sdk"
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug --no-daemon
```

- **Result:** `BUILD SUCCESSFUL in 1m 10s` (`51 actionable tasks: 26 executed, 25 up-to-date`)
- **Debug APK:** `app\build\outputs\apk\debug\app-debug.apk` (`5,944,246` bytes; baseline unmodified Phase 1 Stage A APK was `5,625,983` bytes)
- **JVM Unit Tests (`testDebugUnitTest`):** **16/16 PASSED** (`0` failures, `0` errors, `0` skipped)
  - `DesignTokensTest`: `4/4` (`0.035s`)
  - `PrayerDndLogicTest`: `5/5` (`0.004s`)
  - `PrayerTimesCalculatorTest`: `5/5` (`0.012s`)
  - `QiblaDirectionTest`: `2/2` (`0.007s`)
- **Android Lint (`lintDebug`):** **`0 errors, 77 warnings`** (resolved all 11 initial errors: `styles.xml` `NewApi` x2, `PrayerDayDialView.kt` `WrongConstant` x2, `QiblaCompassView.kt` `WrongConstant` x2, `AndroidManifest.xml` missing `VIBRATE` permission x2, `VerseWallpaperService.kt` `WrongConstant` x1, `VerseService.kt` `ForegroundServiceType` x2)
- **Religious Data & Attribution Integrity (`python scripts/verify_religious_data.py --check-attributions`):** **`ALL CHECKS PASSED`**
  - Manifest SHA-256: `9/9` matched
  - `verses.json`: `6236/6236` ayahs verified
  - `malayalam_translation.json`: `114` chapters / `6236` ayahs verified
  - `quran_structure.json`: `6236` keys (`604p / 30j / 60h / 556r`) verified
  - `ayah_tafsir_mukhtasar_en.json`: `6236` keys verified
  - `ayah_topics.json`: `2341` ayah keys verified
  - `dua_catalog.json`: `18` entries verified
  - Offline attributions in `MainActivity.kt`: `11/11` tokens verified
- **Assets immutability (`git diff --name-only main -- app/src/main/assets/`):** `0` changes

Still absent in the repository: `app/proguard-rules.pro` and `app/src/androidTest/` (deferred to later phases).

---

## 7. Permissions Required, Missing Capabilities & Recommended Setup

### Missing Capabilities

1. Local compilation of Kotlin/Android sources (`assembleDebug`, `compileDebugKotlin`).
2. Local unit test execution (`testDebugUnitTest`) and lint checks (`lintDebug`).
3. Local APK packaging/signing and artifact inspection (`android analyze`).
4. On-device or emulator testing (`adb`, AVD, TalkBack, live wallpaper picker, widget resize, notification channels, Doze/alarm behavior).
5. Automated GitHub Actions monitoring/artifact download via CLI (`gh`).

### Permissions Required for Future Setup / Testing

- **Workstation:** User-level write access to `%LOCALAPPDATA%\Android\Sdk`, `%USERPROFILE%\.gradle`, and user `PATH` (no admin required for portable JDK/SDK/Gradle/Android CLI). Running an Android emulator additionally requires hardware virtualization (Hyper-V / Windows Hypervisor Platform / HAXM).
- **Android runtime (app permissions):** `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS` (API 33+), `ACCESS_NOTIFICATION_POLICY` (DND access), `RECEIVE_BOOT_COMPLETED`, `MODIFY_AUDIO_SETTINGS`, and `BIND_WALLPAPER` (system-bound live wallpaper service).
- **GitHub (optional):** Read/write repo access via `git` or `gh auth login` to push branches, open PRs, and download Actions artifacts.

### Recommended Tooling for Phase 1+ (in priority order)

1. **JDK 17 (Eclipse Temurin 17)** — matches `.github/workflows/build.yml` (`java-version: 17`) and `app/build.gradle.kts` (`JavaVersion.VERSION_17`); set `JAVA_HOME` and add `%JAVA_HOME%\bin` to `PATH`.
2. **Android SDK packages via `android.exe sdk`** — install `platform-tools`, `platforms;android-34` (or `android-35` when upgrading `targetSdk`), and `build-tools;34.0.0` into `C:\Users\afnna\AppData\Local\Android\Sdk`; set `ANDROID_HOME` and add `platform-tools` to `PATH`.
3. **Commit Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`)** pinned to Gradle 8.7 (or newer compatible with AGP upgrade) — eliminates machine-level Gradle drift.
4. **Add `C:\Users\afnna\AppData\AndroidCLI` to user `PATH`** — enables direct `android` invocation for SDK, device, layout, screenshot, and APK analysis.
5. **Optional:** `gh` CLI for CI artifact downloads and PR workflows; Android Emulator image or physical Android device for live wallpaper, widget, TalkBack, and OEM background restriction testing.

### Why No Additional Installations Were Performed

Phase 0 is strictly **read-only** on the repository and exploratory on the workstation. The coordinator initiated the base `android.exe` installation and official Android CLI skills setup; large downloads (JDK 17, Android SDK platforms/build-tools, system images) and repo changes (adding `gradlew`) were intentionally deferred to Phase 1+ so the user can approve disk usage, SDK license acceptance, and toolchain versions.
