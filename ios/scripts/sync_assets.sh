#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC_ASSETS="$REPO_ROOT/app/src/main/assets"
SRC_FONTS="$REPO_ROOT/app/src/main/res/font"
DEST="$REPO_ROOT/ios/Resources/Synced"

rm -rf "$DEST"
mkdir -p "$DEST"

cp "$SRC_ASSETS/verses.json" "$DEST/verses.json"
cp "$SRC_ASSETS/malayalam_translation.json" "$DEST/malayalam_translation.json"
cp "$SRC_ASSETS/quran_structure.json" "$DEST/quran_structure.json"
cp "$SRC_ASSETS/ayah_tafsir_mukhtasar_en.json" "$DEST/ayah_tafsir_mukhtasar_en.json"
cp "$SRC_ASSETS/ayah_topics.json" "$DEST/ayah_topics.json"
cp "$SRC_ASSETS/dua_catalog.json" "$DEST/dua_catalog.json"
cp "$SRC_FONTS/noto_sans_malayalam.ttf" "$DEST/noto_sans_malayalam.ttf"

echo "Synced 6 JSON datasets + Noto Sans Malayalam font into $DEST"
ls -lh "$DEST"
