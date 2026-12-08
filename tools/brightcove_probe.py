#!/usr/bin/env python3
"""Ask the Brightcove Playback API what it would serve for a Télé-Québec video.

Prints, per video id: HTTP status, error code (e.g. CLIENT_GEO / ACCESS_DENIED),
stream sources (type, container, codecs, DRM key systems, host), text tracks,
duration and custom fields. The account id and policy key are the public values
shipped in the official app's `quick-brick-player-brightcove` plugin config.

    python3 -I tools/brightcove_probe.py ref:100771740 6406690553112 --out <dir>
    python3 -I tools/brightcove_probe.py ref:100771740 --ad-config-id ff956be5-...

--out writes the raw response per id (<dir>/<id>.json, signed URLs included,
so keep it out of git) and a redacted summary (<dir>/summary.json) that is safe
to commit: query strings and JWT path segments are stripped from every URL.
"""
from __future__ import annotations

import argparse
import json
import pathlib
import time
import urllib.error
import urllib.parse
import urllib.request

ACCOUNT = "6150020952001"
POLICY_KEY = (
    "BCpkADawqM0w1m1ufE5W6Q3Wo4UPv0K45kK08VQTxOj08O2nLlz5-FayhFfHfoY2GM4pw_draCIuou9k9K14w2tK01Hr0z57S"
    "YcBR3qkHYLoOPXnsogaz0rhKr4jrXkpAXtkjWEa33-tFXUxt9Yv-dfgdhGvY2MaoNfqBQ"
)
BASE = f"https://edge.api.brightcove.com/playback/v1/accounts/{ACCOUNT}/videos/"


def redact(url: str | None) -> str | None:
    """Drops the query string and any JWT path segment (Brightcove live signs the path)."""
    if not url:
        return url
    p = urllib.parse.urlparse(url)
    path = "/".join("<jwt>" if seg.startswith("eyJ") else seg for seg in p.path.split("/"))
    return f"{p.scheme}://{p.netloc}{path}" + ("?…" if p.query else "")


def probe(video_id: str, ad_config_id: str | None) -> tuple[int, object]:
    url = BASE + urllib.parse.quote(video_id, safe=":")
    if ad_config_id:
        url += "?" + urllib.parse.urlencode({"ad_config_id": ad_config_id})
    req = urllib.request.Request(url, headers={
        "Accept": f"application/json;pk={POLICY_KEY}",
        "User-Agent": "better-teleqc-brightcove-probe",
    })
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, json.loads(r.read())
    except urllib.error.HTTPError as e:
        body = e.read()
        try:
            return e.code, json.loads(body)
        except ValueError:
            return e.code, {"raw": body[:500].decode("utf-8", "replace")}


def summarize(video_id: str, status: int, data: object) -> dict:
    out: dict = {"id": video_id, "status": status}
    if status != 200 or not isinstance(data, dict):
        errors = data if isinstance(data, list) else [data]
        out["errors"] = [{k: e.get(k) for k in ("error_code", "error_subcode", "message", "client_geo")
                          if isinstance(e, dict) and k in e} for e in errors]
        return out
    out.update({
        "name": data.get("name"),
        "duration_ms": data.get("duration"),
        "brightcove_id": data.get("id"),
        "reference_id": data.get("reference_id"),
        "custom_fields": data.get("custom_fields"),
        "tags": data.get("tags"),
        "ad_keys": data.get("ad_keys"),
        "cue_points": len(data.get("cue_points") or []),
        "poster": redact(data.get("poster")),
        "sources": [{
            "type": s.get("type"),
            "container": s.get("container"),
            "codecs": s.get("codecs"),
            "profiles": s.get("profiles"),
            "key_systems": {k: redact((v or {}).get("license_url") or (v or {}).get("certificate_url"))
                            for k, v in sorted((s.get("key_systems") or {}).items())},
            "ext_x_version": s.get("ext_x_version"),
            "src": redact(s.get("src")),
        } for s in data.get("sources") or []],
        "text_tracks": [{
            "kind": t.get("kind"), "srclang": t.get("srclang"), "label": t.get("label"),
            "mime_type": t.get("mime_type"), "default": t.get("default"),
            "src": redact(t.get("src")),
        } for t in data.get("text_tracks") or []],
    })
    return out


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("ids", nargs="+", help="Brightcove video id or ref:<reference id>")
    ap.add_argument("--ad-config-id", help="SSAI ad config id (extensions.brightcove.ad_config_id)")
    ap.add_argument("--out", type=pathlib.Path)
    args = ap.parse_args()

    summaries = []
    for vid in args.ids:
        status, data = probe(vid, args.ad_config_id)
        summary = summarize(vid, status, data)
        summaries.append(summary)
        print(json.dumps(summary, ensure_ascii=False, indent=2))
        if args.out:
            args.out.mkdir(parents=True, exist_ok=True)
            safe = vid.replace(":", "_")
            (args.out / f"{safe}.json").write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
        time.sleep(1)
    if args.out:
        (args.out / "summary.json").write_text(json.dumps(summaries, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    main()
