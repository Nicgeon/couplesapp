#!/usr/bin/env python3
"""Gefühle gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/mood_e2e.py (legt Wegwerf-Konten an).
Prüft alle 48 Gefühle (setzen, lesen, Partner sieht es), dass die 21 bisherigen bleiben und dass Unbekanntes abgelehnt wird."""
import json, os, urllib.error, urllib.request, uuid

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
F = []

ALL = {
    "Zuneigung": ["LONGING", "GRATEFUL", "CUTE", "CUDDLY", "IN_LOVE", "LOVED", "FLIRTY"],
    "Freude": ["HOPEFUL", "SILLY", "HAPPY", "PLAYFUL", "AMAZING", "PROUD", "EXCITED", "MOTIVATED"],
    "Neugier": ["CONFUSED", "FOCUSED", "SURPRISED", "CURIOUS", "INSPIRED", "ADVENTUROUS"],
    "Ruhe": ["COZY", "OKAY", "NEUTRAL", "CONTENT", "RELAXED", "PEACEFUL", "SAFE"],
    "Stille": ["PENSIVE", "EMPTY", "SAD", "LONELY", "BORED", "TIRED", "DISAPPOINTED"],
    "Anspannung": ["ANGRY", "JEALOUS", "ANNOYED", "FRUSTRATED", "STRESSED", "OVERWHELMED", "ANXIOUS", "SICK",
                   "EXHAUSTED", "DRAINED", "RUN_DOWN", "UNWELL", "IN_PAIN"],
}
LEGACY = {"HAPPY", "SAD", "TIRED", "EXCITED", "IN_LOVE", "STRESSED", "ANGRY", "SICK", "NEUTRAL", "RELAXED", "AMAZING",
          "GRATEFUL", "FLIRTY", "CUDDLY", "CUTE", "ANXIOUS", "LONELY", "BORED", "OKAY", "PLAYFUL", "PROUD"}


def req(m, p, t=None, b=None):
    h = {"Accept": "application/json", **IP}
    d = None
    if b is not None:
        d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t:
        h["Authorization"] = "Bearer " + t
    r = urllib.request.Request(BASE + p, data=d, method=m, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=30) as x:
            return x.status, json.loads(x.read() or b"null")
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read() or b"null")
        except Exception:
            return e.code, None


def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c:
        F.append(n)


def reg(tag):
    s, r = req("POST", "/auth/register", b={"email": f"mood-{tag}-{sfx}@test.invalid", "password": "Kaffee-am-Morgen"})
    assert s == 201, r
    return r["token"]


a, b = reg("a"), reg("b")
_, inv = req("POST", "/pairing/invite", a)
req("POST", "/pairing/join", b, {"code": inv["code"]})

ids = [i for v in ALL.values() for i in v]
chk("48 verschiedene Gefühle", len(ids) == 48 and len(set(ids)) == 48)
chk("die 21 bisherigen sind dabei", LEGACY <= set(ids))

bad = []
for mid in ids:
    s, r = req("POST", "/mood", a, {"mood": mid})
    s2, me = req("GET", "/mood/me", a)
    s3, pa = req("GET", "/mood/partner", b)
    if not (s == 200 and r["mood"] == mid and s2 == 200 and me["mood"] == mid and s3 == 200 and pa["mood"] == mid):
        bad.append((mid, s, s2, s3))
chk("alle 48 lassen sich setzen, lesen und der Partner sieht sie", not bad, bad)

# Schreibweise: klein und mit Leerzeichen wird normalisiert
s, r = req("POST", "/mood", a, {"mood": "  cozy "})
chk("klein geschrieben wird normalisiert", s == 200 and r["mood"] == "COZY", r)

for wrong in ("HAPPYISH", "", "IN LOVE", "DROP TABLE", "COZY;"):
    s, r = req("POST", "/mood", a, {"mood": wrong})
    chk(f"unbekannt {wrong!r}: 400", s == 400, (s, r))
s, me = req("GET", "/mood/me", a)
chk("abgelehnte Werte ändern nichts", s == 200 and me["mood"] == "COZY", me)
chk("ohne Token 401", req("POST", "/mood", None, {"mood": "HAPPY"})[0] == 401)

# --- Stimmungsverlauf ---
s, h = req("GET", "/mood/history?days=7", a)
chk("Verlauf: 7 Tage, heute ist der letzte", s == 200 and len(h["days"]) == 7 and h["days"][-1]["date"] == h["to"], h)
today = h["days"][-1]
chk("Verlauf: das letzte Gefühl von heute (COZY), vom Partner noch keins", today["mine"] == "COZY" and today["partner"] is None, today)
req("POST", "/mood", a, {"mood": "TIRED"}); req("POST", "/mood", b, {"mood": "HAPPY"})
s, h = req("GET", "/mood/history", a)
chk("Verlauf: Standard 30 Tage", s == 200 and len(h["days"]) == 30, len(h.get("days", [])))
t = h["days"][-1]
chk("Verlauf: je Tag gilt das letzte Gefühl", t["mine"] == "TIRED" and t["partner"] == "HAPPY", t)
chk("Verlauf: Zusammenfassung", h["mineDays"] == 1 and h["partnerDays"] == 1 and h["bothDays"] == 1 and h["sameDays"] == 0 and h["mineTop"]["mood"] == "TIRED", h)
s, hb = req("GET", "/mood/history?days=7", b)
chk("Verlauf: der Partner sieht dasselbe aus seiner Sicht", hb["days"][-1]["mine"] == "HAPPY" and hb["days"][-1]["partner"] == "TIRED", hb["days"][-1])
chk("Verlauf: Tage sind begrenzt (1 wird 7, 9999 wird 92)", len(req("GET", "/mood/history?days=1", a)[1]["days"]) == 7 and len(req("GET", "/mood/history?days=9999", a)[1]["days"]) == 92)
chk("Verlauf: ohne Token 401", req("GET", "/mood/history")[0] == 401)
solo = req("POST", "/auth/register", None, {"email": f"mood-solo-{sfx}@test.invalid", "password": "Kaffee-am-Morgen"})[1]["token"]
chk("Verlauf: ohne Partner 400", req("GET", "/mood/history", solo)[0] == 400)

print("\n%s" % ("ALLE BESTANDEN" if not F else "FEHLGESCHLAGEN: " + ", ".join(F)))
raise SystemExit(1 if F else 0)
