# Quran data sources

The bundled `app/src/main/assets/verses.json` contains all 6,236 Hafs ayahs with Arabic text, English ayah translation, references, and word-by-word English glosses.

- Arabic text and the Saheeh International English translation: [quran-json](https://github.com/risan/quran-json), served from [quran-json.risanb.com](https://quran-json.risanb.com/). The project documents its source notices and licensing in its repository. The Arabic text includes the Tanzil attribution and CC BY 3.0 terms supplied by the source.
- Word-by-word English glosses and transliterations: [`@kmaslesa/holy-quran-word-by-word-full-data`](https://www.npmjs.com/package/@kmaslesa/holy-quran-word-by-word-full-data), version 1.0.6, ISC license. The visible Arabic word tokens are taken from the verified full ayah text above, rather than the package’s private-use font glyph field, so they render correctly without requiring a special Quran font.
- The current build does not bundle ayah-specific explanations. The existing `context` field in `verses.json` is a broad Surah-level theme shared by ayahs within that Surah; the wallpaper labels it separately and does not present it as an explanation of a specific ayah or as a claim about revelation history.

The app displays the data offline and does not make network requests for verses.
