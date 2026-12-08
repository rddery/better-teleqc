#!/usr/bin/env python3
"""Download and summarize the Applicaster (Zapp) remote configuration of the
Télé-Québec Android app.

The official app (`tv.telequebec`) is a generic Applicaster "Quick Brick"
React Native shell: screens, data feeds, player and login settings are not in
the APK but in JSON files on Applicaster's CDN, keyed by account / store /
app version. The URLs below were found in the app's Hermes bundle
(assets/main.hbc).

Usage:
    python3 tools/zapp_config.py [--version 4.0.9] [--out DIR]
"""
from __future__ import annotations

import argparse
import json
import pathlib
import re
import urllib.request

ACCOUNT = "687e5d5ee1a8aa488017f628"
APP_FAMILY = "6359"
BUNDLE = "tv.telequebec"
STORE = "google_play"
BASE = f"https://assets-secure.applicaster.com/zapp/accounts/{ACCOUNT}"

FILES = {
    "layout": "apps/{bundle}/{store}/{version}/layouts/layout.json",
    "plugin_configurations": "apps/{bundle}/{store}/{version}/plugin_configurations/plugin_configurations.json",
    "remote_configurations": "apps/{bundle}/{store}/{version}/remote_configurations/remote_configurations.json",
    "endpoints": f"app_families/{APP_FAMILY}/data_source_providers/endpoints.json",
}

# Plugin config keys worth surfacing (everything else is styling).
INTERESTING_KEY = re.compile(
    r"(url|endpoint|key|token|account|policy|client|issuer|redirect|domain|pkce|nonce|app_id)",
    re.I,
)


def fetch_json(url: str):
    with urllib.request.urlopen(url, timeout=30) as resp:
        return json.load(resp)


def screen_sources(layout: dict):
    """Yield (screen name, screen type, component type, feed URL)."""
    for screen in layout.get("screens", []):
        feed = (screen.get("data") or {}).get("source")
        if feed:
            yield screen.get("name"), screen.get("type"), "<screen>", feed
        for comp in screen.get("ui_components") or []:
            src = (comp.get("data") or {}).get("source")
            if src:
                yield screen.get("name"), screen.get("type"), comp.get("component_type"), src


def plugin_settings(plugins: list):
    for p in plugins:
        ident = p.get("plugin", {}).get("identifier")
        conf = p.get("configuration_json") or {}
        picked = {
            k: v
            for k, v in conf.items()
            if isinstance(v, (str, int, bool))
            and v != ""
            and INTERESTING_KEY.search(k)
            and not str(v).startswith(("data:", "rgba", "#"))
        }
        if picked:
            yield ident, picked


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--version", default="4.0.9", help="app version as published on the store")
    ap.add_argument("--out", type=pathlib.Path, help="directory to save the raw JSON files")
    args = ap.parse_args()

    docs = {}
    for name, tmpl in FILES.items():
        url = f"{BASE}/" + tmpl.format(bundle=BUNDLE, store=STORE, version=args.version)
        docs[name] = fetch_json(url)
        if args.out:
            args.out.mkdir(parents=True, exist_ok=True)
            (args.out / f"{name}.json").write_text(json.dumps(docs[name], ensure_ascii=False, indent=2))

    print(f"# Télé-Québec Zapp config — {STORE} {args.version}\n")
    print("## Screen data sources")
    for name, stype, ctype, src in screen_sources(docs["layout"]):
        print(f"- [{stype}] {name} / {ctype}: {src}")

    print("\n## content_types → screen")
    for ctype, target in docs["layout"].get("content_types", {}).items():
        print(f"- {ctype}: {target.get('screen_id')}")

    print("\n## Data source providers (header/context mapping)")
    for url, spec in docs["endpoints"].get("endpoints", {}).items():
        if "pc-cms.tele.quebec" not in url and "telequebec" not in url:
            continue
        ctx = ", ".join(f"{c['key']}→{c['type']}:{c.get('mapper') or c['key']}" for c in spec.get("context_obj", []))
        print(f"- {spec.get('method', 'get').upper()} {url.strip()}  [{ctx}]")

    print("\n## Plugin settings")
    for ident, settings in plugin_settings(docs["plugin_configurations"]):
        print(f"- {ident}: {json.dumps(settings, ensure_ascii=False)}")


if __name__ == "__main__":
    main()
