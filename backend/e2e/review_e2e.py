#!/usr/bin/env python3
"""Wochenrückblick gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/review_e2e.py (legt Wegwerf-Konten an)."""
import json, os, struct, sys, urllib.error, urllib.request, uuid, zlib, datetime

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
F = []

def req(m, p, t=None, b=None, raw=None, ctype="application/json", lang=None):
    h = {"Accept": "application/json", **IP}
    d = None
    if raw is not None: d = raw; h["Content-Type"] = ctype
    elif b is not None: d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t: h["Authorization"] = "Bearer " + t
    if lang: h["Accept-Language"] = lang
    r = urllib.request.Request(BASE + p, data=d, method=m, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=30) as x: return x.status, json.loads(x.read() or b"null")
    except urllib.error.HTTPError as e:
        try: return e.code, json.loads(e.read() or b"null")
        except Exception: return e.code, None

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)

def reg(tag):
    s, r = req("POST", "/auth/register", b={"email": f"rv-{tag}-{sfx}@test.invalid", "password": "Kaffee-am-Morgen"}); assert s == 201, r
    return r["token"]

def png(w=80, h=60):
    raw = b"".join(b"\x00" + b"".join(bytes([(x * 3) % 256, (y * 4) % 256, 99]) for x in range(w)) for y in range(h))
    ch = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    return b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw)) + ch(b"IEND", b"")

a, b = reg("a"), reg("b")
s, r = req("GET", "/review/week", a); chk("ohne Partner 400", s == 400, r)
_, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
req("POST", "/mood", a, {"mood": "HAPPY"}); req("POST", "/mood", a, {"mood": "IN_LOVE"}); req("POST", "/mood", b, {"mood": "TIRED"})
s, q = req("GET", "/daily", a)
req("PUT", "/daily/answer", a, {"text": "Dein Lachen und deine Ruhe."}); req("PUT", "/daily/answer", b, {"text": "Deine Art, mich zu verstehen, ohne Worte."})
req("POST", "/pet/feed", a)  # danach ist das Tier ein paar Sekunden beschäftigt, weitere Aktionen gehen erst später
bd = "----rv" + uuid.uuid4().hex
body = f'--{bd}\r\nContent-Disposition: form-data; name="file"; filename="a.png"\r\nContent-Type: image/png\r\n\r\n'.encode() + png() + f"\r\n--{bd}--\r\n".encode()
s, _ = req("POST", "/photos", a, raw=body, ctype=f"multipart/form-data; boundary={bd}"); chk("Foto hochgeladen", s in (200, 201), s)

s, r = req("GET", "/review/week", a)
chk("Rückblick lädt", s == 200 and len(r["days"]) == 7, r)
if s == 200:
    today = datetime.date.today().isoformat()
    chk("Woche beginnt am Montag", datetime.date.fromisoformat(r["weekStart"]).weekday() == 0 and r["isCurrent"] and not r["hasNext"], r)
    td = [d for d in r["days"] if d["day"] == today] or [d for d in r["days"] if d["complete"]]
    chk("heute gemeinsam erfüllt", r["daysComplete"] >= 1 and r["streak"] >= 1, r)
    t = [d for d in r["days"] if d["moodMine"]]
    chk("letzte Stimmung des Tages je Person", t and t[0]["moodMine"] == "IN_LOVE" and t[0]["moodPartner"] == "TIRED", t)
    chk("Fragen des Tages: beide haben geantwortet", r["daily"]["answered"] == 1 and r["daily"]["highlight"] and r["daily"]["highlight"]["myAnswer"].startswith("Dein Lachen"), r["daily"])
    chk("Antwort des Partners im Highlight", r["daily"]["highlight"]["partnerAnswer"].startswith("Deine Art"), r["daily"])
    chk("Haustier-Zähler", r["pet"]["fed"] == 1 and r["pet"]["played"] == 0 and r["pet"]["patted"] == 0 and r["pet"]["name"], r["pet"])
    chk("Foto der Woche", r["photos"]["count"] == 1 and r["photos"]["featured"], r["photos"])
    chk("Frage fürs Wochenende", len(r["starter"]) > 10, r["starter"])
    s2, r2 = req("GET", "/review/week", b)
    chk("Partner sieht dieselben Antworten gespiegelt", s2 == 200 and r2["daily"]["highlight"]["myAnswer"].startswith("Deine Art") and r2["daily"]["highlight"]["partnerAnswer"].startswith("Dein Lachen"), r2)
    chk("Foto bleibt stabil", r2["photos"]["featured"]["id"] == r["photos"]["featured"]["id"])
    s3, en = req("GET", "/review/week", a, lang="en"); chk("englische Frage", s3 == 200 and en["starter"] != r["starter"], en["starter"])
    prev = (datetime.date.fromisoformat(r["weekStart"]) - datetime.timedelta(days=7)).isoformat()
    s4, p = req("GET", f"/review/week?week={prev}", a)
    chk("Vorwoche leer, aber gültig", s4 == 200 and p["daysComplete"] == 0 and not p["isCurrent"] and p["hasNext"] and p["photos"]["count"] == 0, p)
chk("Zukunft abgelehnt", req("GET", "/review/week?week=2999-01-01", a)[0] == 400)
chk("zu alt abgelehnt", req("GET", "/review/week?week=2000-01-01", a)[0] == 400)
chk("Müll abgelehnt", req("GET", "/review/week?week=morgen", a)[0] == 400)
chk("ohne Token 401", req("GET", "/review/week")[0] == 401)
print("ALLES BESTANDEN" if not F else f"{len(F)} FEHLER: {F}")
sys.exit(1 if F else 0)
