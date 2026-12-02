# Ayah on Unlock — Native Android UI/UX Test Plan

**Purpose:** Hands-on functional and usability checks for the Android app. This is a test plan, not a claim that every listed control or feature is implemented. Items labeled **[MANUAL — POST-IMPLEMENTATION]** must be run on a build containing the behavior. If a required control or flow is missing, record **Not implemented / blocked** (with build and evidence), not Pass; do not infer behavior from a design or this plan.

**Execution record:** Build/version: ______  Tester: ______  Date: ______  Device(s): ______

## Preconditions and execution rules

- Install the candidate APK on a supported Android device. Record Android version, manufacturer/model, display size/resolution, font/display scaling, navigation mode, and app version. Use a clean install for first-run checks; use a separate install/profile or reset app data before repeatable permission tests.
- Have network disabled for offline content checks. Keep a known location available for prayer checks, but do not grant location until the permission tests call for it. Ensure notification and Do Not Disturb settings are known and record them.
- For persistence, force-stop and relaunch between checks; use a second install/device only if cross-device behavior is explicitly in scope. Do not use real participant data. For Android wallpaper checks, verify the Android system preview and final system selection separately from the app’s own preview.
- For each check, record **Pass / Fail / Blocked / Not implemented**, steps, actual result, build/device, and a screenshot or short recording for failures where practical. A missing feature is not a successful test. Check content/reference accuracy as well as whether controls respond.

## Severity and priority

- **P0 — Release blocker:** crash/data loss, wrong or misleading Qur’an content/reference, unsafe permission behavior, or a core flow unusable for a user relying on accessibility/RTL.
- **P1 — High:** core navigation, reading, saved content, prayer reminder, or wallpaper confirmation fails; state is unexpectedly lost; important text/action is inaccessible.
- **P2 — Medium:** non-critical layout, discoverability, optional control, or device-specific issue with a usable workaround. Reassess severity if it prevents use for an affected user.

## Device and configuration matrix

Run the core P0/P1 flows on at least one representative phone; complete the full matrix before release where hardware/build availability permits. Mark unavailable combinations as not run rather than assumed passed.

| Coverage | Minimum useful selection | Priority |
|---|---|---|
| Android/API | Oldest supported API; current Android release; one intermediate API. Include permission behavior for the candidate target SDK. | P0/P1 |
| Form factor | Compact/narrow phone; typical phone; tablet; foldable, including folded and unfolded if available. | P1; P2 for non-core layout |
| Orientation | Portrait and landscape, including rotation while reader/calendar is open. | P1 |
| Text/accessibility | Default and largest practical system font/display size; TalkBack on; RTL system locale; Malayalam translation selected. | P0/P1 |
| Navigation/system | Gesture navigation and 3-button navigation; Android wallpaper preview; notification permission allowed and denied. | P1 |

## Hands-on checklist

### 1. First run, Home, and navigation

**Precondition:** Clean install; default system settings; no permissions granted.

- [ ] **[MANUAL — POST-IMPLEMENTATION] First-run setup (P1):** Launch for the first time; inspect language/translation choice and any introduction or setup prompt; choose English, then Malayalam if offered. Close and reopen. **Pass:** setup is understandable and skippable where appropriate; chosen preference is visibly retained; no unrelated permission is demanded; no crash or dead end.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Home/current ayah/Continue Reading (P1):** Open Home and verify it focuses on **Continue reading** or **Begin reading**, with recent Surahs only when available; confirm there are no XP, quest, or milestone panels. Note any displayed ayah and reference, open it in the reader, scroll away, return Home, and activate the reading action. Relaunch. **Pass:** reference and text correspond; action opens the expected reading position; current ayah and reading position follow the documented product behavior consistently. If the reading action/control is absent, mark not implemented/blocked.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Navigation discoverability (P1):** From Home locate Qur’an, Library, and More. In More, verify the labeled **Journey**, **Read and reflect**, **Prayer**, **Personalize**, and **About and data** groups; open Journey, Duas, Topics, Dictionary, Hijri calendar, Prayer times, Wallpaper, Widgets, Interface language, Appearance, Backup and restore, and About without trial-and-error. Verify Prayer times opens directly from More, Qibla is reachable from Prayer times, and the Hijri calendar’s Prayer Times action opens that same screen. For each secondary route, press system Back once and verify the expected return; verify there is no separate Prayer hub. Repeat with TalkBack and with swipe gestures unavailable/avoided. **Pass:** destinations and return routes are findable without horizontal scrolling; selected destination and controls are apparent; Back does not unexpectedly discard state. Record any swipe-only route as a discoverability/accessibility issue.

### 2. Qur’an reader, search, and verse actions

**Precondition:** Offline; Arabic and English/Malayalam data available; reader opened from its directory or a known reference.

- [ ] **[MANUAL — POST-IMPLEMENTATION] Search (P1):** Search a known surah/ayah reference and distinctive terms in Arabic, transliteration, English, and Malayalam. Open a result and return to results. **Pass:** relevant results identify surah/ayah, text remains legible in the selected script, opening a result displays the matching verse, and Back returns predictably. Log unsupported search modes as not implemented rather than failed search coverage.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Reader state, scroll, and translation (P1):** Open a surah; change translation language; scroll through verses; open another screen and return; rotate; force-stop/relaunch. **Pass:** no text/reference mismatch or accidental jump; scroll/selected-language persistence matches the intended behavior; Arabic and translation remain correctly shaped and associated. Check both short and long ayahs.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Comfort/focus modes (P2):** Enable each offered reading comfort/focus mode; compare before/after for text size, spacing, brightness/contrast or reduced distractions as labeled; navigate away and return. **Pass:** each control has an understandable, visible effect, does not hide essential controls/content, and can be reversed. If no such mode exists, record not implemented.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Verse actions (P1):** On a known verse, exercise every offered action (e.g., Save to Library, More actions, note, tag, share/copy if present); reopen Library and verify the exact verse/reference and saved detail. Remove/undo where offered. **Pass:** action applies to the selected verse only, gives confirmation, and saved data is retained as intended. Do not assume actions beyond those visible in the build.

### 3. Library management

**Precondition:** Create at least two distinguishable saved items (different references); include a note/tag/collection only if supported.

- [ ] **[MANUAL — POST-IMPLEMENTATION] Filters (P1):** Apply each available Library filter, combine filters where supported, clear filters, and compare visible items/counts. **Pass:** results match the selected criteria; empty state is clear; clearing restores the full list.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Edit, delete, undo (P1):** Edit an item’s note/tag/details; save, reopen, and verify. Delete one item, use Undo if offered within its available window, then repeat deletion without undo. **Pass:** edit persists on the correct item; Undo restores exactly the deleted item once; final deletion removes only the intended item and is reflected consistently elsewhere. If edit/delete/undo is absent, record not implemented.

### 4. Prayer location, calculations, notifications, and tone

**Precondition:** Reset location/notification permission state where possible; test with device location disabled and enabled; record timezone/date and chosen calculation options.

- [ ] **[MANUAL — POST-IMPLEMENTATION] Location denial and confirmation (P1):** Open Prayer Times; request location and deny, including “don’t ask again” if available; retry through the app’s offered route; then grant one-time/while-in-use access and confirm any shown location/profile before using it. Also try manual coordinates/profile if offered. **Pass:** denial does not crash or block unrelated app areas; no location is used as granted without system consent; the active location is clearly indicated and confirmed; changing it updates prayer results. Coordinates/privacy behavior is explained accurately.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Calculation settings (P1):** Select a calculation method, high-latitude rule, Asr option, and per-prayer offsets if exposed. Compare displayed times before/after changes and reopen settings. **Pass:** selected settings are retained and affect the intended calculation only; labels/units are clear. Compare with a trusted local reference for plausibility, accounting for documented method differences; do not require exact mosque timetable matching.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Notifications and next reminder (P1):** Deny notification permission, inspect resulting state, then grant it and configure a prayer, lead time, and reminder. Verify selected prayer/time and next-reminder/countdown display; trigger a tone preview if offered; test Android notification/channel settings and Do Not Disturb behavior. **Pass:** denial is handled with a useful explanation and no false “enabled” state; granted reminder reflects the chosen configuration; next reminder is the correct next eligible prayer; tone preview plays the selected tone without silently changing settings. Treat actual alarm delivery as best-effort on Android; record device/battery/channel conditions. Never interpret missing delivery under system restrictions as proof of precise scheduling failure without diagnosis.

### 5. Hijri calendar and wallpaper

**Precondition:** Set device date/timezone correctly; for wallpaper, open app before invoking Android’s system preview.

- [ ] **[MANUAL — POST-IMPLEMENTATION] Hijri calendar (P1):** Open current month; identify today; select several days including a day in a neighboring month; use Today and month navigation; inspect listed observances. **Pass:** selected day is distinguishable from current day; date/weekday/Gregorian equivalent stay aligned while navigating; Today returns to device-current date; observances are labeled informational estimates rather than guaranteed local moon-sighting dates.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Wallpaper preview/system status (P1):** Open wallpaper controls/preview; choose language and appearance if available; invoke **Open wallpaper preview**; inspect Android system UI, choose an offered target, confirm application, then inspect Home/lock screen as offered by that device. **Pass:** app preview and OS confirmation are not conflated; no claim is made that a target was applied before system confirmation; actual target matches Android’s available choice. Record when lock-only targeting is not offered by the OS/device. Cancel preview and verify no unintended wallpaper change.

### 6. Accessibility, script, layout, and interaction quality

**Precondition:** Exercise actual controls/content on the matrix above; use TalkBack gestures and system font/display scaling, not only visual inspection.

- [ ] **[MANUAL — POST-IMPLEMENTATION] RTL and Malayalam (P0):** Set RTL system locale where supported and select Malayalam translation; inspect Arabic, Malayalam, mixed references/numbers, buttons, search results, reader, and wallpaper/widget if applicable. **Pass:** Arabic shapes and reads right-to-left; Malayalam renders with correct bundled/system glyphs and left-to-right flow; punctuation, numerals, references, and control order remain understandable; no clipped/overlapping glyphs.
- [ ] **[MANUAL — POST-IMPLEMENTATION] TalkBack and larger text (P0):** Navigate all core flows with TalkBack; check names, roles, state, focus order, selected verse, permission explanations, and dialog actions. Increase system font/display size substantially. **Pass:** essential content/actions are announced and operable; focus is visible, logical, and not trapped; text reflows without clipping/overlap or loss of essential actions. Add labels to unlabeled controls as a defect, not a tester workaround.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Narrow screens, landscape, tablet, foldable (P1):** Repeat Home, reader, Library, prayer, calendar, and wallpaper entry on each available form factor and orientation; resize/fold/unfold where possible. **Pass:** no overlap, clipped primary content, inaccessible actions, or broken state after resizing; content adapts to available width/height. Optional details may yield space to essential Arabic/translation, but must not obscure them.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Reduced swipe dependency (P1):** Complete key navigation and reader actions using taps/visible controls and Android Back without horizontal swipe-only discovery. **Pass:** essential destinations and state changes have discoverable alternatives; swipes are supplemental rather than the sole way to find or operate important functionality.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Touch targets, selection, contrast (P1):** Tap near edges of every key action; try adjacent verse selection and rapid taps; inspect selected/pressed/focused/disabled states. Check text and controls in light/dark or wallpaper color choices if available. **Pass:** controls are comfortably targetable without neighboring actions firing; selected verse/state is unambiguous; text, icons, focus indication, and action states have sufficient contrast and are not conveyed by color alone. Record tiny targets, accidental selection, or ambiguous state as defects.
- [ ] **[MANUAL — POST-IMPLEMENTATION] App dark theme (P2):** On a clean install, verify the app opens in dark mode and the Appearance switch is on. In **More → Personalize → Appearance**, switch to light, force-stop and relaunch, then switch back to dark and relaunch; inspect Home, Qur’an, Library, Journey, Duas, Prayer, calendar, search/input fields, spinners, and native dialogs. **Pass:** dark is the fresh-install default, each saved user choice persists across launches, text and controls remain legible, the current destination/scroll state is retained through the switch, and live-wallpaper/widget appearance remains governed by its separate settings.

## Compatibility and simplification regression cases
- [ ] **[MANUAL — POST-IMPLEMENTATION] Four destinations and grouped More:** Home, Qur’an, Library, and More are equally visible; no fifth bottom destination or swipe-only route is required. More contains one Journey entry; Read and reflect (Duas, Topics, Dictionary, Hijri calendar); Prayer (direct Prayer times entry, with Qibla reachable from Prayer times); Personalize (Wallpaper, Widgets, Interface language, Appearance); and About and data (Backup and restore, About).
- [ ] **[MANUAL — POST-IMPLEMENTATION] Reader content safety:** Arabic, selected translation, and reference remain visible for every ayah. Display groups translation selection, transliteration, focus mode, Arabic size, translation size, and line spacing; legacy reader display values do not hide core content.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Legacy saved data:** Start with separate bookmarks and pins, notes/tags, collection-only ayahs, a custom wallpaper RGB value, favorites-only rotation, and widget state. Verify Library is the union, notes/tags survive removal, Undo restores bookmark/pin/collection/note/tag state exactly, and only former bookmarks drive favorites-only wallpaper/widget rotation.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Backup compatibility:** Open **More → About and data → Backup and restore**; export schema_version 1, then import legacy schema-1 variants with missing pins, collections, library_items, preset, or custom color. Verify ayah references, collections, notes/tags, settings, coordinate exclusion, and the unencrypted-backup disclosure. Verify named preset persistence and custom-color fallback across relaunch and restore.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Simplified routes:** Widgets is the only add/configure route for widgets; Duas use compact rows; Prayer times opens directly from More and Qibla opens from Prayer times; there is no separate Prayer hub. Prayer times retains location confirmation, permission handling, and Advanced disclosures.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Journey as the sole progress home:** Journey contains the level/XP summary, daily quest, reading stats, streaks, badge cabinet, and optional prayer check-in. Home has no progress or milestone panels; More has one Journey entry and no progress preview. Mark one new ayah as read and verify exactly +10 XP in Journey; repeat the same ayah and verify no duplicate XP is shown.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Gamification isolation:** Save/remove Library items, change wallpaper presets, refresh widgets, configure prayer reminders, and use the optional prayer check-in. **Pass:** none of these actions changes XP, badges, streak definition, bookmarks, pins, notes/tags, widget state, wallpaper state, prayer calculations, or backup schema behavior.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Gamification reset boundary:** Open the single **More → Journey** destination and clear reading history. **Pass:** read dates, XP-derived level, badges, and streak return to their empty state while bookmarks, notes/tags, collections, prayer check-ins, wallpaper settings, widget state, and prayer settings remain intact.
- [ ] **[MANUAL — POST-IMPLEMENTATION] Gamified accessibility/layout:** With TalkBack, large text, narrow screens, landscape, and dark theme, inspect progress bars, quest completion, locked/unlocked badges, and game symbols. **Pass:** status is not conveyed by color alone, all controls remain 48dp-or-larger and labeled, text does not clip, and the Qur’an reader’s Arabic, translation, and reference remain unchanged.

## Completion / release summary

- P0 failures: ____  P1 failures: ____  P2 failures: ____  Blocked/not implemented: ____
- Attach build/device-specific evidence and retest fixed issues on the same configuration plus at least one relevant matrix variant.
- **No actual participant testing was performed in preparing this plan. All checks above remain to be executed manually after the corresponding implementation is available.**
