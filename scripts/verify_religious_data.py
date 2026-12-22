#!/usr/bin/env python3
"""Offline integrity verification for bundled religious datasets, fonts, and licenses.

Preserves exact Unicode codepoints (no diacritic stripping or Unicode normalization).
Exit code 0 indicates all enabled checks passed; non-zero indicates regression(s).
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from collections import Counter
from pathlib import Path
from urllib.parse import urlparse

REPO_ROOT = Path(__file__).resolve().parent.parent
ASSETS_DIR = REPO_ROOT / "app" / "src" / "main" / "assets"
MANIFEST_PATH = REPO_ROOT / "scripts" / "assets_manifest.sha256"
MAIN_ACTIVITY_PATH = REPO_ROOT / "app" / "src" / "main" / "java" / "com" / "example" / "verses" / "MainActivity.kt"

# Canonical Kufan / Hafs ayah counts per Surah (1..114, sum = 6,236).
HAFS_SURAH_COUNTS = [
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109,
    123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
    112, 78, 118, 64, 77, 227, 93, 88, 69, 60,
    34, 30, 73, 54, 45, 83, 182, 88, 75, 85,
    54, 53, 89, 59, 37, 35, 38, 29, 18, 45,
    60, 49, 62, 55, 78, 96, 29, 22, 24, 13,
    14, 11, 11, 18, 12, 12, 30, 52, 52, 44,
    28, 28, 20, 56, 40, 31, 50, 40, 46, 42,
    29, 19, 36, 25, 22, 17, 19, 26, 30, 20,
    15, 21, 11, 8, 8, 19, 5, 8, 8, 11,
    11, 8, 3, 9, 5, 4, 7, 3, 6, 3,
    5, 4, 5, 6,
]

REQUIRED_ATTRIBUTIONS = [
    "Tanzil",
    "CC BY 3.0",
    "tafsir.net",
    "Tafsir Center",
    "CC BY 4.0",
    "QSAC",
    "kmaslesa",
    "quran-meta",
    "quranenc.com",
    "Noto Sans Malayalam",
    "Adhan",
]

HTML_TAG_RE = re.compile(r"</?[A-Za-z][^>]*>")
HTML_ENTITY_RE = re.compile(r"&(?:#\d+|#x[0-9A-Fa-f]+|amp|lt|gt|quot|apos|nbsp);")
MOJIBAKE_MARKERS = ("\ufffd", "â€™", "â€œ", "â€\x9d", "â€”", "â€“", "ðŸ", "Ã©", "Ã¨", "Ã¢", "Â\xa0")
MOJIBAKE_PAIR_RE = re.compile(r"Ã[\x80-\xbf]|Â[\x80-\xbf]|â€[\x80-\xbf]")


def has_pua(text: str) -> bool:
    for ch in text:
        cp = ord(ch)
        if 0xE000 <= cp <= 0xF8FF or 0xF0000 <= cp <= 0xFFFFD or 0x100000 <= cp <= 0x10FFFD:
            return True
    return False


def has_html(text: str) -> bool:
    return bool(HTML_TAG_RE.search(text) or HTML_ENTITY_RE.search(text))


def has_mojibake(text: str) -> bool:
    if any(m in text for m in MOJIBAKE_MARKERS):
        return True
    return bool(MOJIBAKE_PAIR_RE.search(text))


def is_valid_https_url(url: str) -> bool:
    if not isinstance(url, str) or not url.strip():
        return False
    parsed = urlparse(url.strip())
    return parsed.scheme == "https" and bool(parsed.netloc) and "." in parsed.netloc


def parse_verse_key(ref: str) -> str:
    token = ref.strip().split()[-1]
    s, a = token.split(":")
    return f"{int(s)}:{int(a)}"


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def load_json(path: Path):
    with path.open("r", encoding="utf-8") as fh:
        return json.load(fh)


def check_manifest(errors: list[str]) -> int:
    if not MANIFEST_PATH.is_file():
        errors.append(f"Missing manifest file: {MANIFEST_PATH}")
        return 0
    checked = 0
    for line_no, raw in enumerate(MANIFEST_PATH.read_text(encoding="utf-8").splitlines(), start=1):
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split(None, 1)
        if len(parts) != 2:
            errors.append(f"Manifest line {line_no} malformed: {raw!r}")
            continue
        expected_hash, rel_path = parts[0].lower(), parts[1].strip()
        target = REPO_ROOT / rel_path
        if not target.is_file():
            errors.append(f"Manifest file missing: {rel_path}")
            continue
        actual_hash = sha256_file(target)
        if actual_hash != expected_hash:
            errors.append(f"SHA-256 mismatch for {rel_path}: expected {expected_hash}, got {actual_hash}")
        checked += 1
    if checked != 9:
        errors.append(f"Expected 9 entries in assets_manifest.sha256, found {checked}")
    return checked


def check_verses(errors: list[str]) -> tuple[set[str], list[str]]:
    verses = load_json(ASSETS_DIR / "verses.json")
    if not isinstance(verses, list) or len(verses) != 6236:
        errors.append(f"verses.json: expected 6236 entries, got {len(verses) if isinstance(verses, list) else type(verses).__name__}")
        return set(), []

    seen: set[str] = set()
    ordered_keys: list[str] = []
    surah_counts: Counter[int] = Counter()
    dups = 0
    pua_hits = 0
    html_hits = 0
    mojibake_hits = 0
    empty_hits = 0

    for idx, row in enumerate(verses):
        if not isinstance(row, dict):
            errors.append(f"verses.json[{idx}] is not an object")
            continue
        ref = row.get("ref", "")
        if not isinstance(ref, str) or ":" not in ref:
            errors.append(f"verses.json[{idx}] invalid ref: {ref!r}")
            continue
        key = parse_verse_key(ref)
        s_num = int(key.split(":")[0])
        if key in seen:
            dups += 1
        else:
            seen.add(key)
        ordered_keys.append(key)
        surah_counts[s_num] += 1

        for field in ("ar", "en", "ref", "surah"):
            val = row.get(field)
            if not isinstance(val, str) or not val.strip():
                empty_hits += 1
                continue
            if field == "ar" and has_pua(val):
                pua_hits += 1
            if has_html(val):
                html_hits += 1
            if has_mojibake(val):
                mojibake_hits += 1

        words = row.get("words")
        if not isinstance(words, list) or not words:
            empty_hits += 1
        else:
            for w in words:
                war = w.get("ar", "") if isinstance(w, dict) else ""
                if not isinstance(war, str) or not war.strip():
                    empty_hits += 1
                else:
                    if has_pua(war):
                        pua_hits += 1
                    if has_html(war):
                        html_hits += 1
                    if has_mojibake(war):
                        mojibake_hits += 1

    count_diffs = [
        f"{s}: expected {HAFS_SURAH_COUNTS[s - 1]}, got {surah_counts.get(s, 0)}"
        for s in range(1, 115)
        if surah_counts.get(s, 0) != HAFS_SURAH_COUNTS[s - 1]
    ]
    if count_diffs:
        errors.append(f"verses.json Surah Hafs count mismatches ({len(count_diffs)}): {count_diffs[:5]}")
    if dups:
        errors.append(f"verses.json duplicate keys: {dups}")
    if pua_hits:
        errors.append(f"verses.json PUA glyph occurrences: {pua_hits}")
    if html_hits:
        errors.append(f"verses.json HTML tag/entity occurrences: {html_hits}")
    if mojibake_hits:
        errors.append(f"verses.json mojibake occurrences: {mojibake_hits}")
    if empty_hits:
        errors.append(f"verses.json empty required fields: {empty_hits}")

    return seen, ordered_keys


def check_malayalam(errors: list[str], valid_keys: set[str]) -> None:
    data = load_json(ASSETS_DIR / "malayalam_translation.json")
    if not isinstance(data, list) or len(data) != 114:
        errors.append(f"malayalam_translation.json: expected 114 chapters, got {len(data) if isinstance(data, list) else type(data).__name__}")
        return

    total_ayahs = 0
    seen_keys: set[str] = set()
    empty_hits = 0
    html_hits = 0
    mojibake_hits = 0

    for idx, ch in enumerate(data, start=1):
        cid = ch.get("id")
        if cid != idx:
            errors.append(f"malayalam_translation.json: expected chapter id {idx}, got {cid}")
        verses = ch.get("verses", [])
        if len(verses) != HAFS_SURAH_COUNTS[idx - 1]:
            errors.append(f"malayalam_translation.json chapter {idx}: expected {HAFS_SURAH_COUNTS[idx - 1]} ayahs, got {len(verses)}")
        for v_idx, v in enumerate(verses, start=1):
            vid = v.get("id")
            if vid != v_idx:
                errors.append(f"malayalam_translation.json {idx}:{v_idx}: unexpected id {vid}")
            key = f"{cid}:{vid}"
            seen_keys.add(key)
            total_ayahs += 1
            tr = v.get("translation", "")
            if not isinstance(tr, str) or not tr.strip():
                empty_hits += 1
                continue
            if has_html(tr):
                html_hits += 1
            if has_mojibake(tr):
                mojibake_hits += 1

    if total_ayahs != 6236:
        errors.append(f"malayalam_translation.json: expected 6236 ayahs, got {total_ayahs}")
    if valid_keys and seen_keys != valid_keys:
        errors.append("malayalam_translation.json keys do not exactly match verses.json")
    if empty_hits:
        errors.append(f"malayalam_translation.json empty translations: {empty_hits}")
    if html_hits:
        errors.append(f"malayalam_translation.json HTML occurrences: {html_hits}")
    if mojibake_hits:
        errors.append(f"malayalam_translation.json mojibake occurrences: {mojibake_hits}")


def check_structure(errors: list[str], valid_keys: set[str], ordered_keys: list[str]) -> None:
    data = load_json(ASSETS_DIR / "quran_structure.json")
    if not isinstance(data, dict) or len(data) != 6236:
        errors.append(f"quran_structure.json: expected 6236 keys, got {len(data) if isinstance(data, dict) else type(data).__name__}")
        return
    if valid_keys and set(data.keys()) != valid_keys:
        errors.append("quran_structure.json keys do not match verses.json")

    expected_ranges = {"page": 604, "juz": 30, "hizb": 60, "ruku": 556}
    seen_vals: dict[str, set[int]] = {k: set() for k in expected_ranges}
    prev: dict[str, int] = {k: 0 for k in expected_ranges}
    non_monotonic = 0

    for key in ordered_keys:
        entry = data.get(key)
        if not isinstance(entry, dict):
            errors.append(f"quran_structure.json[{key}] missing or invalid")
            continue
        for field, max_val in expected_ranges.items():
            val = entry.get(field)
            if not isinstance(val, int) or not (1 <= val <= max_val):
                errors.append(f"quran_structure.json[{key}].{field} out of range: {val!r}")
                continue
            if val < prev[field]:
                non_monotonic += 1
            prev[field] = val
            seen_vals[field].add(val)

    for field, max_val in expected_ranges.items():
        if seen_vals[field] != set(range(1, max_val + 1)):
            errors.append(f"quran_structure.json.{field}: expected continuous 1..{max_val}, got {len(seen_vals[field])} distinct values")
    if non_monotonic:
        errors.append(f"quran_structure.json non-monotonic transitions: {non_monotonic}")


def check_tafsir(errors: list[str], valid_keys: set[str]) -> None:
    data = load_json(ASSETS_DIR / "ayah_tafsir_mukhtasar_en.json")
    if not isinstance(data, dict) or len(data) != 6236:
        errors.append(f"ayah_tafsir_mukhtasar_en.json: expected 6236 keys, got {len(data) if isinstance(data, dict) else type(data).__name__}")
        return
    if valid_keys and set(data.keys()) != valid_keys:
        errors.append("ayah_tafsir_mukhtasar_en.json keys do not match verses.json")

    empty_hits = 0
    html_hits = 0
    mojibake_hits = 0
    for key, text in data.items():
        if not isinstance(text, str) or not text.strip():
            empty_hits += 1
            continue
        if has_html(text):
            html_hits += 1
        if has_mojibake(text):
            mojibake_hits += 1

    if empty_hits:
        errors.append(f"ayah_tafsir_mukhtasar_en.json empty entries: {empty_hits}")
    if html_hits:
        errors.append(f"ayah_tafsir_mukhtasar_en.json HTML occurrences: {html_hits}")
    if mojibake_hits:
        errors.append(f"ayah_tafsir_mukhtasar_en.json mojibake occurrences: {mojibake_hits}")


def check_topics(errors: list[str], valid_keys: set[str]) -> int:
    data = load_json(ASSETS_DIR / "ayah_topics.json")
    if not isinstance(data, dict) or not data:
        errors.append("ayah_topics.json: expected non-empty object")
        return 0
    invalid_keys = [k for k in data if k not in valid_keys]
    empty_lists = [k for k, v in data.items() if not isinstance(v, list) or not v or any(not isinstance(t, str) or not t.strip() for t in v)]
    if invalid_keys:
        errors.append(f"ayah_topics.json invalid ayah keys ({len(invalid_keys)}): {invalid_keys[:5]}")
    if empty_lists:
        errors.append(f"ayah_topics.json empty/invalid tag arrays ({len(empty_lists)}): {empty_lists[:5]}")
    return len(data)


def check_duas(errors: list[str]) -> int:
    data = load_json(ASSETS_DIR / "dua_catalog.json")
    if not isinstance(data, list) or len(data) != 18:
        errors.append(f"dua_catalog.json: expected 18 entries, got {len(data) if isinstance(data, list) else type(data).__name__}")
        return 0
    seen_ids: set[str] = set()
    for idx, entry in enumerate(data):
        if not isinstance(entry, dict):
            errors.append(f"dua_catalog.json[{idx}] is not an object")
            continue
        did = entry.get("id", "")
        if not did or did in seen_ids:
            errors.append(f"dua_catalog.json[{idx}] missing or duplicate id: {did!r}")
        seen_ids.add(did)
        url = entry.get("source_url", "")
        if not is_valid_https_url(url):
            errors.append(f"dua_catalog.json[{did}] invalid HTTPS source_url: {url!r}")
        sec = entry.get("secondary_source_url")
        if sec is not None and not is_valid_https_url(sec):
            errors.append(f"dua_catalog.json[{did}] invalid HTTPS secondary_source_url: {sec!r}")
        for field in ("category", "occasion", "arabic", "meaning", "source_ref"):
            val = entry.get(field)
            if not isinstance(val, str) or not val.strip():
                errors.append(f"dua_catalog.json[{did}] empty required field: {field}")
                continue
            if has_pua(val):
                errors.append(f"dua_catalog.json[{did}].{field} contains PUA glyph")
            if has_mojibake(val):
                errors.append(f"dua_catalog.json[{did}].{field} contains mojibake")
    return len(data)


def check_attributions(errors: list[str]) -> list[str]:
    if not MAIN_ACTIVITY_PATH.is_file():
        errors.append(f"Missing MainActivity.kt: {MAIN_ACTIVITY_PATH}")
        return REQUIRED_ATTRIBUTIONS[:]
    src = MAIN_ACTIVITY_PATH.read_text(encoding="utf-8")
    missing = [tok for tok in REQUIRED_ATTRIBUTIONS if tok not in src]
    if missing:
        errors.append(f"MainActivity.kt missing offline attribution strings: {missing}")
    return missing


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify bundled religious data integrity and checksums.")
    parser.add_argument(
        "--check-attributions",
        action="store_true",
        help="Assert required offline license attribution tokens exist in MainActivity.kt",
    )
    args = parser.parse_args()

    errors: list[str] = []
    manifest_count = check_manifest(errors)
    valid_keys, ordered_keys = check_verses(errors)
    check_malayalam(errors, valid_keys)
    check_structure(errors, valid_keys, ordered_keys)
    check_tafsir(errors, valid_keys)
    topic_count = check_topics(errors, valid_keys)
    dua_count = check_duas(errors)

    attrib_status = "skipped"
    if args.check_attributions:
        missing = check_attributions(errors)
        attrib_status = "PASS (11/11 tokens)" if not missing else f"FAIL (missing {len(missing)})"

    print(f"Manifest SHA-256 checked: {manifest_count}/9")
    print(f"verses.json ayahs checked: {len(valid_keys)}/6236")
    print(f"malayalam_translation.json: 114 chapters / 6236 ayahs verified")
    print(f"quran_structure.json: 6236 keys (604p / 30j / 60h / 556r) verified")
    print(f"ayah_tafsir_mukhtasar_en.json: 6236 keys verified")
    print(f"ayah_topics.json: {topic_count} ayah keys verified")
    print(f"dua_catalog.json: {dua_count} entries verified")
    print(f"Offline attributions check: {attrib_status}")

    if errors:
        print("\nINTEGRITY CHECK FAILED:", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    print("\nALL CHECKS PASSED")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
