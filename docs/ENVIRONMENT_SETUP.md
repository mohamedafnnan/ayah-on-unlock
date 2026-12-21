# Environment Setup Audit — Ayah on Unlock

**Audit date:** 2026-12-22  
**Repository:** `C:\Users\afnna\.gemini\antigravity\scratch\ayah-on-unlock`  
**Active branch:** `feature/ayah-on-unlock-redesign`  
**Rollback baseline (`main` HEAD):** `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`  
**OS / Shell:** Windows (PowerShell 5.1)  
**Scope:** Read-only environment verification. No source files, Gradle configs, or SDK/JDK packages were installed or modified during this audit.

---

## 1. Summary

**Local Android compilation, unit testing, instrumentation testing, and emulator execution are currently BLOCKED** on this workstation because there is no standalone JDK (`javac`), no Gradle installation (and no Gradle Wrapper in the repo), no Android SDK packages on disk, and no `adb`.

`git` (with HTTPS remote access to GitHub), `python`, `node`, `npm`, and the newly installed **Android CLI** (`android.exe v1.1.17205650`) are available. Actual APK builds currently happen only in GitHub Actions (`.github/workflows/build.yml`).

---

## 2. Discovered Tools & Versions

| Tool | Status | Path / Version | Notes |
|---|---|---|---|
| `git` | Installed | `C:\Program Files\Git\cmd\git.exe` (`git version 2.55.0.windows.3`) | HTTPS remote reachable (`origin` -> `main` @ `f30ece3ce67c8695c2960f69dc9fe2782042a3ce`) |
| `python` / `python3` | Installed | `C:\Users\afnna\AppData\Local\Python\bin\python.exe` (`Python 3.15.2`) | Available for data/asset validation scripts |
| `node` | Installed | `C:\Program Files\nodejs\node.exe` (`v24.18.0`) | Available |
| `npm` | Installed | `C:\Program Files\nodejs\npm.ps1` (`12.0.2`) | Available |
| `android` CLI | Installed (not in `PATH`) | `C:\Users\afnna\AppData\AndroidCLI\android.exe` (`1.1.17205650`, launcher `1.1.17205650`, 5,008,024 bytes, `2026-12-22 01:46:09`) | Must be invoked by full path until added to `PATH` |
| `java` | **Missing in `PATH`** | Not found in `PATH` or standard JDK folders | Only app-bundled JREs exist (see below); neither includes `javac` |
| `javac` | **Missing** | Not found | **Hard blocker** for local Android/Gradle builds |
| `gradle` | **Missing** | Not found | **Hard blocker** (repo also lacks `gradlew` / `gradlew.bat`) |
| `adb` | **Missing** | Not found | Android SDK `platform-tools` not installed |
| `sdkmanager` | **Missing** | Not found | Android SDK `cmdline-tools` not installed |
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

## 6. Baseline Build & Test Attempts (Exact Output)

Because JDK 17 (`javac`), Gradle/`gradlew`, and Android SDK 34 are absent, no build or test succeeded. Exact command outputs from `C:\Users\afnna\.gemini\antigravity\scratch\ayah-on-unlock`:

```text
--- .\gradlew.bat assembleDebug ---
ERROR: The term '.\gradlew.bat' is not recognized as the name of a cmdlet, function, script file, or operable program. Check the spelling of the name, or if a path was included, verify that the path is correct and try again.

--- gradle assembleDebug ---
ERROR: The term 'gradle' is not recognized as the name of a cmdlet, function, script file, or operable program. Check the spelling of the name, or if a path was included, verify that the path is correct and try again.

--- java -version ---
ERROR: The term 'java' is not recognized as the name of a cmdlet, function, script file, or operable program. Check the spelling of the name, or if a path was included, verify that the path is correct and try again.

--- javac -version ---
ERROR: The term 'javac' is not recognized as the name of a cmdlet, function, script file, or operable program. Check the spelling of the name, or if a path was included, verify that the path is correct and try again.

--- adb devices ---
ERROR: The term 'adb' is not recognized as the name of a cmdlet, function, script file, or operable program. Check the spelling of the name, or if a path was included, verify that the path is correct and try again.
```

Also missing in the repository root: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`, `local.properties`, `app/proguard-rules.pro`, `app/src/test/`, and `app/src/androidTest/`.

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
