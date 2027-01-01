#!/usr/bin/env python3
"""Welche Kanäle eine Version bewegt und womit ihre Release-Notizen beginnen (aufgerufen von .github/workflows/release.yml).

    release_plan.py channels 1.0.1 < alle-tags     ->  CHANNELS=latest, LATEST=true
    release_plan.py prev 1.0.1 < tags-des-zweigs   ->  v1.0.0

Ein Kanal geht nie zurück: `latest` folgt der höchsten stabilen Version, `beta` der höchsten überhaupt (eine stabile steht über ihren Vorversionen).
Ein Hotfix 1.0.1 bewegt deshalb nur `latest`, solange es schon 1.1.0-beta.N gibt.
"""
import re
import sys

VERSION = re.compile(r"v?(\d+)\.(\d{1,2})\.(\d{1,2})(?:-beta\.([1-9]\d?))?")


def parse(text):
    """(1, 1, 0, 2) für 1.1.0-beta.2, (1, 1, 0, 99) für 1.1.0 (wie der Versionscode der App); None, wenn es keine Version ist."""
    m = VERSION.fullmatch(text.strip())
    return (int(m[1]), int(m[2]), int(m[3]), int(m[4]) if m[4] else 99) if m else None


def is_stable(version):
    return version[3] == 99


def channels(version, tags):
    known = [v for v in map(parse, tags) if v]
    out = []
    if is_stable(version) and all(version >= v for v in known if is_stable(v)):
        out.append("latest")
    if all(version >= v for v in known):
        out.append("beta")
    return out


def previous(version, tags):
    """Der Tag, seit dem die Notizen zählen: bei einer stabilen Version die vorige stabile, bei einer Vorversion die vorige überhaupt."""
    older = [(parse(t), t.strip()) for t in tags if parse(t) and parse(t) < version]
    if is_stable(version):
        older = [o for o in older if is_stable(o[0])]
    return max(older)[1] if older else ""


def main(args):
    version = parse(args[1]) if len(args) == 2 else None
    if version is None or args[0] not in ("channels", "prev"):
        sys.exit("Aufruf: release_plan.py channels|prev <1.2.3 oder 1.2.3-beta.4> < Tags")
    tags = sys.stdin.read().split()
    if args[0] == "prev":
        print(previous(version, tags))
        return
    moved = channels(version, tags)
    print("CHANNELS=" + " ".join(moved))
    print("LATEST=" + ("true" if "latest" in moved else "false"))


if __name__ == "__main__":
    main(sys.argv[1:])
