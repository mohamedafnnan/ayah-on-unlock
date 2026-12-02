# Icon system handoff

This pass replaces the Unicode glyphs used in the four bottom-navigation destinations with a consistent outlined vector system:

- `Home`: house and doorway
- `Qur’an`: open book/page grid
- `Library`: indexed shelf/grid
- `More`: three-dot overflow

The source board is [icon-system.svg](icon-system.svg). It is a standards SVG suitable for opening and refining in Adobe Illustrator. Android-ready vector drawables live in `app/src/main/res/drawable/ic_nav_*.xml` and are tinted at runtime for selected/unselected states.

## Illustrator state note

No verified Illustrator Desktop or Illustrator Web session was available in the current environment, so this deliverable does **not** claim an `.ai` document, Illustrator artboards, Illustrator package, or save/reopen verification. The portable SVG is the retained editable vector handoff; Illustrator-specific state remains an explicit next step when a live Adobe session is available.

## Design rules

- 24dp Android viewport, 128-unit source grid.
- 10-unit outline, round caps and joins.
- Single-color geometry; runtime tint supplies light/dark and selected/unselected states.
- No embedded fonts, raster images, or external links.
- Keep the icons visually balanced at 24dp and 32dp, with the same optical stroke weight.
