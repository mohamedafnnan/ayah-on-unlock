# UI / UX / Layout Audit — Ayah on Unlock

**Build audited:** `app-debug.apk` built from `main` @ `8be16bd` ("Add licensed ayah-level English tafsir")
**Build result:** successful, 5.6 MB, `versionName 1.0` / `versionCode 1`
**Method:** the real APK source was built and every screen rendered from the actual `MainActivity`
(no mock-ups). 15 destinations × 5 device configurations + onboarding = **76 rendered screens**,
plus a programmatic pass over the measured view tree (bounds, text metrics, ellipsis, contrast
sampled from rendered pixels).
**Caveat:** rendered on the JVM with Robolectric native graphics, not on a physical device
(this sandbox has no KVM, so no emulator). Geometry, typography, colour and copy are real;
haptics, animations, system-bar insets on notched devices and TalkBack output need a device pass.

---

## Executive summary

The visual language is coherent and genuinely pleasant: a calm dark reading surface, one accent
colour, generous whitespace, a consistent 18 dp card radius, and a clear four-second read on
Home. The palette and the "quiet reading" direction are working.

The problems are **structural, not cosmetic**:

1. **The information architecture no longer matches the product or its own documentation.**
   The bottom bar has **six** destinations (`Home · Qur'an · Duas · Prayer · Library · Personalize`)
   while the README still documents four, and the last tab is called *Personalize* while it
   actually contains Reading progress, Topics, Dictionary, Calendar, Backup and About.
2. **Navigation breaks on small phones and large fonts** — "Personalize" is clipped at 360 dp
   and wraps to two lines (`Personaliz / e`) at font scale 1.3.
3. **Search is implemented four different ways** with three different button patterns and two
   different interaction models (submit vs. live).
4. **Several real mis-renderings**: a zero-gap collision between the Arabic greeting and the Hijri
   date, hard-clipped dua text with no ellipsis, clipped prayer times at large fonts, one WCAG
   contrast failure in the widget previews, and 10 sp labels below the legibility floor.

Everything below is reproducible from the evidence in `docs/ui-audit/screens/`.

---

## Severity overview

| # | Issue | Severity | Where |
|---|-------|----------|-------|
| 1 | Bottom nav has 6 items; README documents 4; "Personalize" is a settings dump | **P0** | Global |
| 2 | "Personalize" label clipped at 360 dp, wraps at 1.3× font | **P0** | Bottom nav |
| 3 | Arabic greeting and Hijri date collide with 0 dp gap | **P1** | Home |
| 4 | Raw GPS coordinates shown as the primary location affordance | **P1** | Home |
| 5 | Widget preview text fails contrast (2.90:1 dark theme) | **P1** | Widgets |
| 6 | Dua meaning text hard-clipped, no ellipsis | **P1** | Duas, Home quick access |
| 7 | Four different search patterns | **P1** | Home/Qur'an/Duas/Topics/Dictionary |
| 8 | Cheaper/destructive actions outrank primary content | **P1** | Library |
| 9 | Unicode glyphs still used as icons alongside the vector set | **P2** | Global |
| 10 | 10 sp labels below legibility minimum | **P2** | Home, Journey |
| 11 | 114-row Surah list with no index, ~90 dp rows | **P2** | Qur'an |
| 12 | Placeholder states presented as finished UI | **P2** | Prayer, Dictionary, Journey, Qibla |
| 13 | Tablet layout is a stretched phone column | **P2** | Wide, More |
| 14 | Mixed alignment/type for Arabic (serif greeting vs sans ayah) | **P3** | Home, Library |
| 15 | Tap targets below 48 dp | **P3** | Prayer, Home |

---

# P0 — Blocking

## 1. The bottom navigation contradicts the product, the docs, and itself

The shipped bar is six items:

```
Home · Qur'an · Duas · Prayer · Library · Personalize
```

The README ("Four-item bottom navigation keeps Home, Qur'an, Library, and More visible…")
documents **four**. Beyond the doc drift, the six-item bar is an IA problem:

* **Six is above the practical ceiling** (Material guidance is 3–5). Each item is 68.5 dp wide on
  a 411 dp phone; at 360 dp it is 60 dp, which is what causes the clipping in issue #2.
* **`Duas` and `Prayer` were promoted into primary nav** while `More` was renamed to
  `Personalize`. A user looking for Backup, Calendar, Topics, Dictionary or Reading progress will
  not look under "Personalize" — and those are the majority of the app's secondary tools.
* **`Personalize` is the only tab whose contents are 80% not personalization.** Reading progress,
  Topics, Dictionary, Calendar, Backup and About all live there. The page is really **More**, and
  the label is actively misleading.
* The selected-state treatment is a low-contrast pill (`#202B27` on `#18211E`) plus a green tint —
  at a glance the active tab is hard to find (see `01-dark-home` vs `02-dark-quran`).

**Recommendation:** return to five primary destinations maximum, restore the `More` label, and move
Duas under More (it is a reference tool, not a daily destination):

```
Home · Qur'an · Prayer · Library · More
```

…with Duas reachable from Home's Explore grid (already there) and from More.

**Evidence:** `01-dark-home.jpg`, `06-dark-more.jpg`, `10-360dp-duas-nav-clip.jpg`

## 2. Navigation label clipping at small widths and large fonts

Measured from the view tree:

| Config | Item width | "Personalize" |
|---|---|---|
| 411 dp, 1.0× | 68.5 dp | 1 line, reaches x = 822/822 (flush to edge) |
| 360 dp, 1.0× | 60.0 dp | **clipped at the right edge** |
| 411 dp, 1.3× | 68.5 dp | **2 lines: "Personaliz" + "e"** |

`screens/10-360dp-duas-nav-clip.jpg` shows the word running off the right edge;
`screens/11-font130-home.jpg` shows the broken two-line wrap. Because `maxLines = 2` and no
`ellipsize`, the large-font case splits the word rather than degrading gracefully.

The nav height does grow at large fonts (`navigationHeight()` returns 80 dp at ≥1.3×), but the
**width** does not — so the fix must reduce the label length or the item count, not the height.

**Recommendation:** five items (`More` instead of `Personalize`) removes this entirely. As defence
in depth, set `ellipsize = END` and drop label size to 10 sp in the nav only at ≥1.3×.

---

# P1 — High

## 3. Home: Arabic greeting collides with the Hijri date

```
السلام عليكم24 Jumada al-Thani, 1448
                ↑ no gap at all
```

Measured on the 411 dp render: the greeting `TextView` occupies `x = 16 → 233.5 dp` and the date
starts at exactly `x = 233.5 dp`. **Gap = 0 dp.** At 360 dp and at 1.3× it is still 0 dp, so the
two strings read as one word. The greeting is also 27 sp `serif` while the date is 14 sp `sans`,
which makes the collision look like a typo rather than a layout accident.

**Recommendation:** make this two lines, or give the date a `leftMargin` of 12 dp and
`gravity = END`, and drop the Arabic greeting to 22 sp so it stops competing with the prayer
countdown for attention.

## 4. Home: raw GPS coordinates as the location affordance

The most prominent control on Home reads:

```
⌾ 11.2588, 75.7804 · pinned
```

Four decimal places of latitude/longitude are developer data, not user information. A person wants
"Kozhikode" or "Calicut, India". The status word `pinned` is also internal jargon (it reflects
`prayer_location_source`). The button is 44 dp tall — under the 48 dp minimum — and is the only
sub-48 dp control on Home.

Note the Prayer screen has the same problem in a worse form: it shows
`Locating city…` indefinitely when Geocoder is absent, with `Change` sitting at **32 dp** tall.

**Recommendation:** show a resolved place name; fall back to `12.34° N, 75.78° E` only when
geocoding fails; never show a source enum. Raise both targets to ≥48 dp.

## 5. Widget previews fail contrast in dark theme

The previews paint the translation in `COLOR_BACKGROUND` (`#101715`) on `COLOR_PRIMARY`
(`#286C50`). Sampled from the rendered pixels:

| Text | Dark theme | Light theme |
|---|---|---|
| verse translation | **2.90 : 1** ❌ | 11.06 : 1 ✅ |
| prayer line (`6:48 AM · About 3h 26m`) | **2.90 : 1** ❌ | 11.06 : 1 ✅ |
| `QURAN AYAH` / `NEXT PRAYER` eyebrow | 4.26 : 1 ⚠️ | 8.19 : 1 ✅ |

WCAG AA for body text is 4.5:1; the verse line needs **3.0:1 minimum** and only just fails at 2.90
even under the relaxed large-text rule. The cause: the code reuses `COLOR_BACKGROUND` as a
"readable on accent" colour, which inverts wrongly when the accent is light (dark theme uses
`#286C50` with dark text instead of light text). `AppearanceColors.primaryText()` already exists
and picks contrast correctly — the widget preview does not use it.

**Recommendation:** route the preview through `AppearanceColors.primaryText(accent)`; that single
change fixes both themes and the eybrow row.

## 6. Dua rows hard-clip their meaning with no ellipsis

Dua meaning `TextView`s are `maxLines = 2` **without** `ellipsize`. Measured overflow:

* 1.3× font: **38 px** of the second line cut off
* 360 dp: **29 px** cut off

So sentences end mid-word with no "…" — e.g. *"…and that Muhammad is Allah's servant and"* simply
stops. This looks like a rendering bug to a user, not a truncation.

The same class of bug hits Home's Quick access times: at 1.3× font, `11:47 PM`, `10:05 AM` and
`12:32 PM` overflow their 92 dp column by **18 px** each and clip the meridiem.

**Recommendation:** add `ellipsize = END` everywhere `maxLines` is set, and give the Quick access
row a horizontal scroller or 2-line time layout at large fonts.

## 7. Search is four different implementations

| Screen | Field | Submit affordance | Model |
|---|---|---|---|
| Home | outlined shell, magnifier glyph | small `Search` text button, 74 dp | tap to search |
| Qur'an | outlined box | **`Clear` button** + full-width filled `Search` | tap to search |
| Duas | underline field | `Clear` button, no Search | live filter |
| Topics | underline field | `Clear` button | live filter |
| Dictionary | underline field | `Clear` button + filled `Search` | tap to search |

Five screens, four visual treatments, two interaction models, and in three cases the **most
prominent control next to the field is `Clear`, not the search action.** `Clear` is rendered at
52 dp × 74–88 dp — the same size as a primary button — so on Qur'an the eye lands on `Clear`
before it lands on the input.

Also note: the app-wide Home search and the Qur'an search return different result sets with no
explanation of scope.

**Recommendation:** one search component — leading magnifier, trailing inline `✕`, no separate
Clear button, consistent 48–52 dp height, live filtering with an explicit "Showing results for…"
line. Add scope to the placeholder (`Search all · Qur'an · ayahs`).

## 8. Library: destructive and secondary actions outrank content

On Library, above the first saved ayah, the user sees three stacked full-width blocks:

```
[ Rotate favorites only ]        ← wallpaper setting, living in Library
[    Collections · 0        ][+] ← large tinted button + detached "+"
[         Clear Library        ] ← destructive, styled as a prominent button
```

`Clear Library` is a filled, `52 dp`-high, full-width button sitting **above** the content it
destroys, with the same visual weight as a primary action. `Collections · 0` is a 1:1 clone of a
primary button but is a navigation row, and its `+` is a separate 36 dp target floating outside
it. `Rotate favorites only` controls the **wallpaper**, not the library.

Further down, `All saved ayahs` is drawn as a bordered box identical to a text field but is a
filter dropdown with **no chevron** — it reads as an input the user should type into. The search
hint `Search references, translations, notes, or t` is cut mid-word with no ellipsis.

**Recommendation:** move "Rotate favorites only" to Wallpaper; merge Collections + `+` into one
row with a chevron and count; demote `Clear Library` to an overflow/text action at the bottom with
the existing confirmation; add a chevron to the filter dropdown; ellipsize the hint.

**Evidence:** `03-dark-library.jpg`

---

# P2 — Medium

## 9. Two icon systems running side by side

The README claims the primary destinations "use a proper vector icon system rather than Unicode
glyphs". That is true **only for the bottom bar**. The rest of the app still paints text glyphs:

| Glyph | Used for | Location |
|---|---|---|
| `⌾` | location | Home header button |
| `⌕` | search | Home search field |
| `›` `‹` | chevrons / month arrows | More rows, Calendar, Duas |
| `▾` `▴` | disclosure | Browse filters, `updateDisclosureButton` |
| `○` `●` | state dots | Quick access, Wallpaper status |
| `...` | "Advanced" icon | Wallpaper rows |

These render at different weights and alignments per device font, which is exactly why the
Calendar arrows look detached (`‹` and `›` sit ~40 dp from the `Today` button with no optical
alignment) and why the Wallpaper `Advanced` row uses a text ellipsis where every other row has a
vector icon.

**Recommendation:** finish the icon handoff — add `ic_chevron_right`, `ic_search`, `ic_location`,
`ic_dot`, `ic_advanced` to `res/drawable` and replace the string glyphs.

## 10. 10 sp labels are below the legibility floor

`Fajr/Dhuhr/Asr/Maghrib/Isha` under the Home prayer bars are **10 sp**, as is `First light` in
Journey. Material's floor is 12 sp; 10 sp of a medium-weight sans at 411 dp is ~6.5 px of x-height
and is uncomfortable for anyone over 40. At 1.3× they scale to 13 sp but the surrounding 30 sp
countdown does not scale proportionally, so hierarchy gets worse, not better.

## 11. Qur'an: 114 rows, no index, ~90 dp each

The Surah directory is a plain list with **7,040 dp of scroll** for a 891 dp viewport — roughly
eight screens of scrolling to reach An-Nas. Rows are widely spaced (`001 Al-Fatihah`, gap,
`002 Al-Baqarah`…) with no numeral alignment column, no juz/page grouping, no alphabetical jump
chips, and no "continue from where you were" row at the top.

**Recommendation:** reduce row height to 56 dp, right-align the number in a mono column, add a
sticky A–Z / juz index, and pin the continue-reading row above the list.

## 12. Placeholder states presented as finished UI

* **Qibla** — the dial is drawn with `N` and `QIBLA` in near-invisible dark grey, and the whole
  screen is one sentence plus two text links. No fallback visual, no "use your phone's compass app"
  path beyond a caption.
* **Dictionary** — a search field and one helper line, then ~1,200 dp of empty space.
* **Journey** — one card, one line, one oversized `Details` button, then empty. The primary
  engagement screen looks unfinished.
* **Prayer** — three separate prayer representations on one screen (progress segments, a
  countdown, and a row list) with the countdown repeated in the row header
  (`Dhuhr · 6:48 AM · About 3h 26m`), which reads as three competing primary facts.

**Recommendation:** give each empty state a designed first-run state (illustration + one action),
and on Prayer pick **one** primary fact (next prayer + countdown), demoting the segments to a
quiet progress rail.

## 13. Tablet layout is a stretched phone

At 800 dp the content column is capped at 760 dp (good), but:

* The bottom bar still spans the full 1600 px with six 266 dp items, so icon+label float in
  enormous dead space.
* `More` becomes a left-aligned text stack with no card surfaces, leaving the right 50% empty —
  it reads as a broken two-column layout that failed to load.
* Home's `Explore` tiles keep a phone aspect, so the icon sits bottom-right of a 250 dp-wide tile,
  ~150 dp from its label.

**Recommendation:** at ≥600 dp use `NavigationRail` instead of the bottom bar, and wrap More rows
in card surfaces (or a two-column grid) so the width is used deliberately.

**Evidence:** `12-wide-home.jpg`

---

# P3 — Polish

## 14. Mixed Arabic typography

The Home greeting `السلام عليكم` is set in **serif**; the Library ayah card renders Arabic in the
default sans. Arabic in a serif Latin fallback usually has poor shadda/hamza shaping. The app ships
Noto Sans Malayalam but no Arabic face — bundled `verses.json` Arabic renders in whatever system
Naskh is available.

**Recommendation:** bundle one Arabic face (Amiri/Noto Naskh) for all Arabic text, and never apply
`serif` to Arabic.

## 15. Sub-48 dp tap targets

| Control | Height | Screen |
|---|---|---|
| `Change` (location) | **32 dp** | Prayer |
| Prayer tone cycle `ImageButton` | **36 dp** | Prayer |
| Location chip | **44 dp** | Home |

## 16. Smaller inconsistencies

* Home tile says `Dua & Zikr`; the page title says `Duas & Zikr`. Pick one romanisation (`Dhikr`).
* `Duas` category chips are 52 dp circles showing only the **first letter** (`D E F H M T V`) —
  unlabelled, so they read as alphabet navigation but are actually category filters. There is no
  way to know which category is which without tapping.
* Journey's `0 day streak` is `#B56B00` gold on `#F0EBFF` lavender = **3.56:1**, failing AA in
  light theme only (dark theme passes).
* The onboarding screen is a single page (logo, headline, one line, `Begin`) with roughly 45% of
  the screen empty and no preview of the wallpaper — the product's defining feature is never shown
  before the user is asked to commit.
* `Clear` buttons appear in Duas, Topics, Dictionary, Qur'an and Library — five repetitions of the
  same secondary action at primary-button size.

**Evidence:** `04-dark-duas.jpg`, `08-dark-journey.jpg`, `15-onboarding.jpg`

---

# What is working well (keep it)

1. **Colour system.** Forest/Leaf/Sand/Mist/Ink/Clay holds together; dark theme
   (`#101715` surface, `#EAF0EC` text ≈ 14:1) is genuinely comfortable for reading.
2. **Reading surface.** Arabic + translation + reference hierarchy on Library/Reader is the best
   part of the app; line spacing and centring are right.
3. **Card rhythm.** 18 dp radius, 16 dp insets, consistent section labels (`Explore`,
   `Quick access`, `MORE TOOLS`) — the page template is disciplined.
4. **Home's primary card.** Next prayer + countdown + "Current prayer · Fajr" answers the
   three questions a user actually opens the app with.
5. **Wallpaper page.** Preview → single primary CTA → six disclosure rows is the cleanest settings
   page in the app and should be the template for Library and More.
6. **Copy quality.** Sentence case, plain verbs (`Preview and set wallpaper`), honest about
   limitations (`Local observance may differ`, `Exports are not encrypted`).

---

# Suggested fix order

| Order | Work | Effort | Unblocks |
|---|---|---|---|
| 1 | Cut nav to 5, restore `More`, move Duas under More | S | #1, #2 |
| 2 | `ellipsize=END` sweep + Quick access time fix | S | #6 |
| 3 | Widget preview → `primaryText()` | XS | #5 |
| 4 | Home header: place name, 12 dp gap, 22 sp greeting | S | #3, #4 |
| 5 | Library: reorder actions, chevron on dropdown | M | #8 |
| 6 | One search component across 5 screens | M | #7 |
| 7 | Vector icons for glyphs; 12 sp minimum labels | M | #9, #10 |
| 8 | Tablet: NavigationRail + carded More | M | #13 |
| 9 | Surah list density + index | M | #11 |
| 10 | Empty/placeholder states | L | #12 |

Items 1–4 are a single afternoon and remove both P0s and two of the three most visible P1s.

---

# How this was produced (reproducible)

```bash
# 1. build the shipped APK
ANDROID_SDK_ROOT=~/android-sdk gradle assembleDebug        # -> app/build/outputs/apk/debug/app-debug.apk

# 2. render every screen from the real Activity on the JVM
#    (Robolectric + native graphics — no emulator/KVM needed)
#    harness copied the app module and added:
#      android.useAndroidX=true
#      testImplementation org.robolectric:robolectric:4.13, androidx.test:core:1.6.1
#    then drove MainActivity.showTab(...) for all 15 destinations and dumped
#    bounds / textSize / lineCount / ellipsis / textColor per view, plus a PNG.

# 3. measurements
python3 analyze.py        # overflow, clipping, ellipsis, sub-48dp targets, small type
python3 contrast_px.py    # contrast sampled from actual pixels against real card backgrounds
```

Device matrix rendered: `411×891 dp @1x`, `360×740 dp @1x`, `800×1280 dp @1x`,
`411×891 dp @1.3 font scale`, plus light theme at 411 dp and onboarding.

Raw view dumps (`*.json`) and full-resolution PNGs are kept locally in `.audit/` and are not
committed; the curated set is in `docs/ui-audit/screens/`.

---

## Evidence index

| File | Shows |
|---|---|
| `01-dark-home.jpg` | Home baseline: coordinate chip, greeting/date collision, 6-item nav |
| `02-dark-quran.jpg` | Search: Clear + filled Search, wide Surah rows |
| `03-dark-library.jpg` | Clear Library above content, field-like dropdown, clipped hint |
| `04-dark-duas.jpg` | Letter-only category chips, Clear as primary-sized action |
| `05-dark-prayer.jpg` | 32 dp `Change`, three competing prayer representations |
| `06-dark-more.jpg` | "Personalize" containing non-personalize tools |
| `07-dark-widgets.jpg` | 2.90:1 contrast failure in preview |
| `08-dark-journey.jpg` | Very sparse Journey screen |
| `09-dark-dictionary.jpg` | Empty-state placeholder |
| `10-360dp-duas-nav-clip.jpg` | **Nav label clipped at 360 dp** |
| `11-font130-home.jpg` | **"Personaliz/e" wrap + clipped prayer times** |
| `12-wide-home.jpg` | Tablet: stretched phone column |
| `13-light-home.jpg` | Light theme baseline |
| `14-light-widgets.jpg` | Light theme widget preview (passes) |
| `15-onboarding.jpg` | Onboarding with no wallpaper preview |
| `16-dark-calendar.jpg` | Detached `‹` `›` arrows, uneven hierarchy |
| `17-dark-wallpaper.jpg` | Best-in-app settings page (reference template) |
