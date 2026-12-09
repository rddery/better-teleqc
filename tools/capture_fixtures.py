#!/usr/bin/env python3
"""Capture real responses of the Télé-Québec "applicaster/v1" API as test fixtures.

Calls each known route once (1 request/second), with the headers the official
app sends, and writes the pretty-printed JSON plus an index of status codes to
the output directory. The fixtures become the contract that core/network's
parsing tests run against, and diffing two captures shows API drift.

    python3 -I tools/capture_fixtures.py --out <dir>                 # tv flavour, platform amazon
    python3 -I tools/capture_fixtures.py --flavour mobile --platform android --out <dir>
    python3 -I tools/capture_fixtures.py --out <dir> --follow       # + every page block and linked feed

Pages (home, parcourir, showcase) are lists of blocks ({feed_url, preset_name});
the content is in each block's feed. --follow fetches those into blocks/, plus
the first play_next_feed_url / trailer_feed_url found in any entry.

Live calls need the user's go-ahead (the session's permission rules blocked
API probing before). TQ_ACCESS_TOKEN, if set, is sent as x-authentication-token
but never written to disk.
"""
from __future__ import annotations

import argparse
import json
import os
import pathlib
import time
import urllib.error
import urllib.parse
import urllib.request

# Not "_index.json": the Android Gradle plugin drops files starting with "_" from test resources.
MANIFEST = "capture-manifest.json"


BASE = "https://api.pc-cms.tele.quebec/api/applicaster/v1"
# (fixture name, path relative to BASE). Placeholders: {f} = mobile|tv flavour,
# {series} / {section} / {collection} = sample slugs (see --series etc.).
ROUTES = [
    ("home", "{f}/pages/home"),
    ("home-promotional-banner", "{f}/pages/home/promotional-banner"),
    ("parcourir", "{f}/pages/parcourir"),
    ("search", "{f}/search?q=passe"),
    ("showcase", "{f}/pages/showcase?slug={section}"),
    ("showcase-banner", "{f}/pages/showcase/banner?slug={section}"),
    ("showcase-product-sets", "{f}/pages/showcase/product-sets?slug={section}"),
    ("product-set-grid", "{f}/pages/product-set/grid?slug={collection}"),
    ("product-banner", "{f}/pages/product/banner?rootProductSlug={series}"),
    ("product-informations", "{f}/pages/product/informations?rootProductSlug={series}"),
    ("product-recommendations", "{f}/pages/product/recommendations?rootProductSlug={series}"),
    ("product-season-1-episodes", "{f}/pages/product/seasons/1/episodes?rootProductSlug={series}"),
    ("product-seasons", "product/seasons?rootProductSlug={series}"),
    ("schedule-telequebec", "schedule/telequebec"),
    ("schedule-jeunesse", "schedule/jeunesse"),
]


def fetch(url: str, headers: dict[str, str]) -> tuple[int, str, bytes]:
    req = urllib.request.Request(url, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, r.headers.get("content-type", ""), r.read()
    except urllib.error.HTTPError as e:
        return e.code, e.headers.get("content-type", ""), e.read()


PAGE_FIXTURES = ["home", "parcourir", "showcase"]
LINKED_KEYS = ["play_next_feed_url", "trailer_feed_url"]


def trim(data: object, max_entries: int | None) -> object:
    """Keeps the first entry of each type.value, then fills up to max_entries in feed order."""
    if not max_entries or not isinstance(data, dict) or not isinstance(data.get("entry"), list):
        return data
    entries = data["entry"]
    keep, types = [], set()
    for i, e in enumerate(entries):
        t = (e.get("type") or {}).get("value") if isinstance(e, dict) else None
        if t not in types:
            types.add(t)
            keep.append(i)
    keep += [i for i in range(len(entries)) if i not in keep][: max(0, max_entries - len(keep))]
    return {**data, "entry": [entries[i] for i in sorted(keep)]}


def capture(name: str, url: str, headers: dict[str, str], out: pathlib.Path, index: dict,
            max_entries: int | None = None, extra: dict | None = None) -> object:
    status, ctype, body = fetch(url, headers)
    entry = {"url": url, "status": status, "content_type": ctype, "bytes": len(body), **(extra or {})}
    data = None
    out.parent.mkdir(parents=True, exist_ok=True)
    try:
        data = json.loads(body)
        written = trim(data, max_entries)
        out.with_suffix(".json").write_text(json.dumps(written, ensure_ascii=False, indent=2) + "\n")
        entry["top_level_keys"] = list(data)[:20] if isinstance(data, dict) else f"list[{len(data)}]"
        if isinstance(data, dict):
            entry["entries"] = len(data.get("entry") or [])
            if written is not data:
                entry["entries_kept"] = len(written["entry"])
    except ValueError:
        entry["note"] = "non-JSON body"
        out.with_suffix(".txt").write_bytes(body[:20000])
    index["routes"][name] = entry
    print(f"{status} {len(body):>8}B {name:40} {url}", flush=True)
    time.sleep(1)
    return data


def block_name(page: str, feed_url: str) -> str:
    parsed = urllib.parse.urlparse(feed_url)
    block = parsed.path.rstrip("/").rsplit("/", 1)[-1]
    kind = dict(urllib.parse.parse_qsl(parsed.query)).get("type")
    if not block.isdigit():  # e.g. user-viewed-products, favorites/list
        block = parsed.path.rstrip("/").split("/v1/", 1)[-1].split("/", 1)[-1].replace("/", "-")
    return f"{page}-{block}" + (f"-{kind}" if kind else "")


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--out", type=pathlib.Path, required=True)
    ap.add_argument("--flavour", choices=["mobile", "tv"], default="tv")
    ap.add_argument("--platform", default="amazon", help="value of the 'platform' header")
    ap.add_argument("--only", nargs="*", help="fixture names to capture")
    ap.add_argument("--series", default="epique", help="root product slug (serie or produitunique)")
    ap.add_argument("--section", default="jeunesse", help="section slug, for the showcase routes")
    ap.add_argument("--collection", default="succes-quebecois", help="collection slug, for the grid route")
    ap.add_argument("--follow", action="store_true", help="also capture page blocks and linked feeds")
    ap.add_argument("--sample-blocks", action="store_true", help="with --follow: one block per preset_name")
    ap.add_argument("--max-entries", type=int, help="trim entry[] of feeds, not pages (keeps one entry per type)")
    args = ap.parse_args()

    headers = {
        "Accept": "application/json",
        "platform": args.platform,
        "languageLocale": "fr-CA",
        "User-Agent": "better-teleqc-fixture-capture",
    }
    if token := os.environ.get("TQ_ACCESS_TOKEN"):
        headers["x-authentication-token"] = token

    args.out.mkdir(parents=True, exist_ok=True)
    index = {"base": BASE, "flavour": args.flavour, "platform": args.platform,
             "captured_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
             "samples": {"series": args.series, "section": args.section, "collection": args.collection},
             "routes": {}}
    captured: dict[str, object] = {}
    for name, path in ROUTES:
        if args.only and name not in args.only:
            continue
        url = f"{BASE}/{path.format(f=args.flavour, series=args.series, section=args.section, collection=args.collection)}"
        # Page files list their blocks; never trim them, the block list is the contract.
        limit = None if name in PAGE_FIXTURES else args.max_entries
        captured[name] = capture(name, url, headers, args.out / name, index, limit)

    if args.follow:
        presets: set[str] = set()
        for page in PAGE_FIXTURES:
            data = captured.get(page)
            for block in (data or {}).get("entry", []) if isinstance(data, dict) else []:
                url, preset = block.get("feed_url"), block.get("preset_name")
                if not url or (args.sample_blocks and preset in presets):
                    continue
                presets.add(preset)
                name = "blocks/" + block_name(page, url)
                captured[name] = capture(name, url, headers, args.out / name, index, args.max_entries,
                                         {"preset_name": preset})
        seen: set[str] = set()
        for data in list(captured.values()):
            for e in (data or {}).get("entry", []) if isinstance(data, dict) else []:
                for key in LINKED_KEYS:
                    url = (e.get("extensions") or {}).get(key)
                    if url and key not in seen:
                        seen.add(key)
                        name = "linked/" + key.removesuffix("_feed_url").replace("_", "-")
                        capture(name, url, headers, args.out / name, index, args.max_entries)
    (args.out / MANIFEST).write_text(json.dumps(index, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    main()
