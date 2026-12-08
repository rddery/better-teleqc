#!/usr/bin/env python3
"""Capture real responses of the Télé-Québec "applicaster/v1" API as test fixtures.

Calls each known route once (1 request/second), with the headers the official
app sends, and writes the pretty-printed JSON plus an index of status codes to
the output directory. The fixtures become the contract that core/network's
parsing tests run against, and diffing two captures shows API drift.

    python3 tools/capture_fixtures.py --out core/network/src/test/resources/fixtures/applicaster
    python3 tools/capture_fixtures.py --flavour tv --platform amazon --out /tmp/tv-probe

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

BASE = "https://api.pc-cms.tele.quebec/api/applicaster/v1"
SAMPLE_SERIES = "epique"  # slug seen in Télé-Québec's own staging config

# (fixture name, path relative to BASE; "{f}" = mobile|tv flavour)
ROUTES = [
    ("home", "{f}/pages/home"),
    ("home-promotional-banner", "{f}/pages/home/promotional-banner"),
    ("parcourir", "{f}/pages/parcourir"),
    ("search", "{f}/search?q=passe"),
    ("showcase-jeunesse", "{f}/pages/showcase?slug=jeunesse"),
    ("showcase-jeunesse-banner", "{f}/pages/showcase/banner?slug=jeunesse"),
    ("showcase-jeunesse-product-sets", "{f}/pages/showcase/product-sets?slug=jeunesse"),
    ("product-set-grid", "{f}/pages/product-set/grid?slug=succes-quebecois"),
    ("product-banner", "{f}/pages/product/banner?rootProductSlug=" + SAMPLE_SERIES),
    ("product-informations", "{f}/pages/product/informations?rootProductSlug=" + SAMPLE_SERIES),
    ("product-recommendations", "{f}/pages/product/recommendations?rootProductSlug=" + SAMPLE_SERIES),
    ("product-season-1-episodes", "{f}/pages/product/seasons/1/episodes?rootProductSlug=" + SAMPLE_SERIES),
    ("product-seasons", "product/seasons?rootProductSlug=" + SAMPLE_SERIES),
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


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--out", type=pathlib.Path, required=True)
    ap.add_argument("--flavour", choices=["mobile", "tv"], default="mobile")
    ap.add_argument("--platform", default="android", help="value of the 'platform' header")
    ap.add_argument("--only", nargs="*", help="fixture names to capture")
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
             "captured_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "routes": {}}
    for name, path in ROUTES:
        if args.only and name not in args.only:
            continue
        url = f"{BASE}/{path.format(f=args.flavour)}"
        status, ctype, body = fetch(url, headers)
        entry = {"url": url, "status": status, "content_type": ctype, "bytes": len(body)}
        try:
            data = json.loads(body)
            (args.out / f"{name}.json").write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
            entry["top_level_keys"] = list(data)[:20] if isinstance(data, dict) else f"list[{len(data)}]"
        except ValueError:
            entry["note"] = "non-JSON body"
            (args.out / f"{name}.txt").write_bytes(body[:20000])
        index["routes"][name] = entry
        print(f"{status} {len(body):>8}B {name:32} {url}")
        time.sleep(1)
    (args.out / "_index.json").write_text(json.dumps(index, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    main()
