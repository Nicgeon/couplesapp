#!/usr/bin/env python3
"""Lebendige Möbel (GET /home/scene) gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/scene_e2e.py (legt Wegwerf-Konten an).
Prüft, dass der Abruf nur Arten, Stände und gedeckelte Mengen liefert und dass Pinnwand, Rucksack, Glas und Ideenglas dem folgen, was das Paar tut."""
import datetime, json, os, sys, urllib.error, urllib.request, uuid, zoneinfo

# Der Tag des Servers (STREAK_ZONE), nicht der des Rechners: kurz vor Mitternacht UTC ist es dort schon der nächste
server_today = lambda: datetime.datetime.now(zoneinfo.ZoneInfo(os.environ.get("STREAK_ZONE", "Europe/Berlin"))).date()
BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
PW = "Kaffee-am-Morgen"
F = []

def req(m, p, t=None, b=None, lang=None):
    h = {"Accept": "application/json", **IP}
    d = None
    if b is not None: d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t: h["Authorization"] = "Bearer " + t
    if lang: h["Accept-Language"] = lang
    r = urllib.request.Request(BASE + p, data=d, method=m, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=30) as x: return x.status, json.loads(x.read() or b"null")
    except urllib.error.HTTPError as e:
        body = e.read()
        try: return e.code, json.loads(body or b"null")
        except Exception: return e.code, None

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)

def reg(tag, name):
    s, r = req("POST", "/auth/register", b={"email": f"sc-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

def scene(t):
    s, r = req("GET", "/home/scene", t); assert s == 200, (s, r)
    return r

anna, ben = pair("a", "Anna", "Ben")
cara, cem = pair("c", "Cara", "Cem")
solo = reg("s", "Solo")
in10 = (server_today() + datetime.timedelta(days=10)).isoformat()
ago = (server_today() - datetime.timedelta(days=2)).isoformat()

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/home/scene")[0] == 401)
s, r = req("GET", "/home/scene", solo, lang="en")
chk("ohne Partner 400, englisch", s == 400 and "partner" in (r or {}).get("error", "").lower(), r)

# --- Leeres Zuhause ---
e = scene(anna)
chk("leer: Felder", set(e) == {"board", "pack", "thanks", "ideas"} and e["ideas"] == 0, e)
chk("leer: Pinnwand", e["board"]["dreams"] == [] and e["board"]["planned"] == -1 and e["board"]["lived"] == 0 and not e["board"]["goal"], e["board"])
chk("leer: Rucksack", not e["pack"]["waiting"] and not e["pack"]["accepted"] and e["pack"]["days"] is None and e["pack"]["patches"] == [], e["pack"])
chk("leer: Glas", e["thanks"] == {"notes": 0, "unread": 0}, e["thanks"])

# --- Pinnwand ---
for title, cat in [("Nordlichter sehen", "travel"), ("Zusammen töpfern", "learn"), ("Ein Garten", "home")]:
    req("POST", "/dreams", anna, {"title": title, "category": cat, "horizon": "year"})
_, d = req("GET", "/dreams", anna)
ids = {x["title"]: x["id"] for x in d["dreams"]}
chk("Traum geplant", req("POST", f"/dreams/{ids['Zusammen töpfern']}/plan", ben, {"date": in10})[0] == 200)
chk("Traum erlebt", req("POST", f"/dreams/{ids['Ein Garten']}/lived", ben, {"date": ago})[0] == 200)
b = scene(ben)["board"]
chk("Pinnwand: Arten ohne Titel", b["dreams"] == ["travel", "learn"] and "Nordlichter" not in json.dumps(b), b)
chk("Pinnwand: Termin und Polaroid", b["planned"] == 1 and b["lived"] == 1, b)
s, g = req("POST", "/goals", ben, {"title": "Jeden Tag lesen", "step": "Zehn Seiten"})
gid = (g.get("mine") or [{}])[0].get("id") if isinstance(g, dict) else None
if gid is None:
    _, gg = req("GET", "/goals", ben); gid = gg["mine"][0]["id"]
b = scene(anna)["board"]
chk("Pinnwand: Ziel ohne Stern", b["goal"] and not b["cheered"], b)
chk("Anfeuern", req("POST", f"/goals/{gid}/cheer", anna, {"kind": "proud"})[0] == 200)
chk("Pinnwand: Stern nach dem Anfeuern", scene(ben)["board"]["cheered"] and scene(anna)["board"]["cheered"])

# --- Rucksack ---
_, ov = req("GET", "/adventures", anna)
cards = [c["key"] for c in ov["hand"]]
req("POST", "/adventures", anna, {"card": cards[0], "propose": True})
chk("Rucksack: wartet bei Ben", scene(ben)["pack"]["waiting"])
chk("Rucksack: nicht bei Anna (eigener Vorschlag)", not scene(anna)["pack"]["waiting"])
_, ov = req("GET", "/adventures", ben)
aid = next(x["id"] for x in ov["active"] if x["status"] == "proposed")
chk("Annehmen", req("POST", f"/adventures/{aid}/accept", ben)[0] == 200)
chk("Termin", req("POST", f"/adventures/{aid}/plan", ben, {"date": in10})[0] == 200)
p = scene(anna)["pack"]
chk("Rucksack: gepackt, 10 Tage", p["accepted"] and not p["waiting"] and p["days"] == 10, p)
chk("Erlebt", req("POST", f"/adventures/{aid}/lived", anna, {"date": ago})[0] == 200)
p = scene(ben)["pack"]
cat = next(c["category"] for c in ov["hand"] if c["key"] == cards[0])
chk("Rucksack: Aufnäher der Art", p["patches"] == [cat] and not p["accepted"] and p["days"] is None, p)

# --- Dankbarkeitsglas ---
for i in range(3): req("POST", "/thanks", anna, {"text": f"Danke für den Kaffee {i}", "color": "honey"})
t = scene(ben)["thanks"]
chk("Glas: drei Zettel, drei gefaltet an Ben", t == {"notes": 3, "unread": 3}, t)
chk("Glas: Anna hat nichts Gefaltetes", scene(anna)["thanks"] == {"notes": 3, "unread": 0})
_, th = req("GET", "/thanks", ben)
req("POST", f"/thanks/{th['notes'][0]['id']}/read", ben)
chk("Glas: nach dem Auffalten", scene(ben)["thanks"]["unread"] == 2)

# --- Ideenglas ---
s, lst = req("POST", "/lists", anna, {"kind": "dates", "title": "Date-Ideen"})
chk("Liste angelegt", s == 201, lst)
for i in range(12): req("POST", f"/lists/{lst['id']}/items", ben, {"text": f"Idee {i}"})
chk("Ideenglas: gedeckelt bei zehn", scene(anna)["ideas"] == 10)

# --- Fremdes Paar sieht nichts davon ---
o = scene(cara)
chk("anderes Paar: leer", o["board"]["dreams"] == [] and o["thanks"]["notes"] == 0 and o["ideas"] == 0 and o["pack"]["patches"] == [], o)

print(("FAILED: " + ", ".join(F)) if F else "ALL PASSED")
sys.exit(1 if F else 0)
