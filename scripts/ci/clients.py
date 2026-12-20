#!/usr/bin/env python3
"""Builds youtube-clients.json: the YouTube "client profiles" the app's own player uses (see ClientProfile.kt).

YouTube changes the exact values an official app sends (version numbers, user-agent...) every few weeks, and
requests with out-of-date values get answered "This video is not available". Two open-source projects follow those
changes closely, so this reads the current values from both:

  visionos-web  <- yt-dlp           (yt_dlp/extractor/youtube/_base.py, the 'visionos' client)
  visionos-app  <- NewPipeExtractor (extractor/.../youtube/ClientsConstants.java)
  ios-producer  <- yt-dlp           (the 'ios_producer' client, which serves the "made for kids" videos visionOS refuses)

and writes them as JSON that the app downloads from this repository. A profile that cannot be read this time keeps
its previous values, so a refactor upstream can never make the list shrink.

usage: clients.py --ytdlp _base.py --newpipe ClientsConstants.java --out youtube-clients.json
exit:  0 written or unchanged, 2 nothing usable could be read
"""
import argparse
import json
import re
import sys
from pathlib import Path

SCHEMA = 1
# The same rules the app applies when it reads the file (ClientProfiles.decode): anything else would be dropped there.
ID = re.compile(r"^[a-z0-9][a-z0-9_.-]{1,31}$")
NAME = re.compile(r"^[A-Z][A-Z0-9_]{2,31}$")
TOKEN = re.compile(r"^[A-Za-z0-9._-]{1,48}$")


def valid(p):
    return (
        ID.match(p.get("id", ""))
        and NAME.match(p.get("clientName", ""))
        and TOKEN.match(p.get("clientVersion", ""))
        and p.get("clientId", "").isdigit() and 1 <= len(p["clientId"]) <= 4
        and 8 <= len(p.get("userAgent", "")) <= 300 and all(ord(c) >= 32 and ord(c) != 127 for c in p["userAgent"])
        and p.get("host") in ("www", "gapis")
        and all(len(p[k]) <= 48 for k in ("deviceMake", "deviceModel", "osName", "osVersion", "clientScreen", "platform") if k in p)
    )


def block(text, start_pattern):
    """The {...} body that follows start_pattern, found by matching braces (so nesting cannot fool it)."""
    m = re.search(start_pattern, text)
    if not m:
        return None
    i = text.index("{", m.end() - 1)
    depth = 0
    for j in range(i, len(text)):
        depth += text[j] == "{"
        depth -= text[j] == "}"
        if depth == 0:
            return text[i : j + 1]
    return None


def from_ytdlp(path, key="visionos", profile_id="visionos-web"):
    text = Path(path).read_text(encoding="utf-8")
    b = block(text, r"'%s'\s*:\s*\{" % key)
    if not b:
        return None

    def s(key):
        m = re.search(r"'%s'\s*:\s*'([^']*)'" % key, b)
        return m.group(1) if m else None

    cid = re.search(r"'INNERTUBE_CONTEXT_CLIENT_NAME'\s*:\s*(\d+)", b)
    p = {
        "id": profile_id, "clientName": s("clientName"), "clientVersion": s("clientVersion"),
        "clientId": cid.group(1) if cid else None, "userAgent": s("userAgent"), "host": "www",
        "deviceMake": s("deviceMake"), "deviceModel": s("deviceModel"), "osName": s("osName"), "osVersion": s("osVersion"),
    }
    return {k: v for k, v in p.items() if v is not None}


def from_newpipe(path):
    text = Path(path).read_text(encoding="utf-8")

    def c(name):
        m = re.search(r'%s\s*=\s*"([^"]*)"' % name, text)
        return m.group(1) if m else None

    name, ver, cid = c("VISIONOS_CLIENT_NAME"), c("VISIONOS_CLIENT_VERSION"), c("VISIONOS_CLIENT_ID")
    model, os_ver, ua_ver = c("VISIONOS_DEVICE_MODEL"), c("VISIONOS_VERSION"), c("VISIONOS_USER_AGENT_VERSION")
    if not all((name, ver, cid, model, os_ver, ua_ver)):
        return None
    # Same text as YoutubeParsingHelper.getVisionOsUserAgent(), for the default country.
    ua = f"com.google.visionos.youtube/{ver}({model}; U; CPU visionOS {ua_ver} like Mac OS X; US)"
    return {
        "id": "visionos-app", "clientName": name, "clientVersion": ver, "clientId": cid, "userAgent": ua, "host": "gapis",
        "deviceMake": "Apple", "deviceModel": model, "osName": "visionOS", "osVersion": os_ver,
        "clientScreen": "WATCH", "platform": "MOBILE", "appStyle": True,
    }


def build(ytdlp, newpipe, previous):
    old = {p["id"]: p for p in previous.get("profiles", []) if isinstance(p, dict) and "id" in p}
    fresh = []
    readers = (
        (ytdlp, from_ytdlp),
        (newpipe, from_newpipe),
        (ytdlp, lambda path: from_ytdlp(path, "ios_producer", "ios-producer")),
    )
    for source, reader in readers:
        p = reader(source) if source and Path(source).exists() else None
        if p and valid(p):
            fresh.append(p)
        elif p:
            print(f"  ignoring {p.get('id')}: values look wrong: {p}", file=sys.stderr)
    ids = {p["id"] for p in fresh}
    # Anything unreadable this time keeps its old values.
    fresh += [p for i, p in old.items() if i not in ids and valid(p)]
    order = {"visionos-web": 0, "visionos-app": 1, "ios-producer": 2}
    return sorted(fresh, key=lambda p: order.get(p["id"], 9))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--ytdlp")
    ap.add_argument("--newpipe")
    ap.add_argument("--out", default="youtube-clients.json")
    ap.add_argument("--today", default=None, help="date to record when something changed (default: today, UTC)")
    a = ap.parse_args()

    out = Path(a.out)
    previous = {}
    if out.exists():
        try:
            previous = json.loads(out.read_text(encoding="utf-8"))
        except ValueError:
            previous = {}
    profiles = build(a.ytdlp, a.newpipe, previous)
    if not profiles:
        print("nothing usable could be read", file=sys.stderr)
        return 2
    if previous.get("schema") == SCHEMA and previous.get("profiles") == profiles:
        print("unchanged")
        return 0
    import datetime
    today = a.today or datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")
    out.write_text(json.dumps({"schema": SCHEMA, "updated": today, "profiles": profiles}, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("written:", ", ".join(f"{p['id']} {p['clientVersion']}" for p in profiles))
    return 0


if __name__ == "__main__":
    sys.exit(main())
