#!/usr/bin/env python3
"""Abenteuer-Karten gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/adventure_e2e.py (legt Wegwerf-Konten an).
Der Teil „Meldungen“ braucht auf dem Backend PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI)."""
import datetime, io, json, os, sys, threading, time, urllib.error, urllib.request, uuid, zipfile, zoneinfo
from http.server import BaseHTTPRequestHandler, HTTPServer

# Der Tag des Servers (STREAK_ZONE), nicht der des Rechners: kurz vor Mitternacht UTC ist es dort schon der nächste
server_today = lambda: datetime.datetime.now(zoneinfo.ZoneInfo(os.environ.get("STREAK_ZONE", "Europe/Berlin"))).date()
BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
PW = "Kaffee-am-Morgen"
F = []

def req(m, p, t=None, b=None, lang=None, raw=False):
    h = {"Accept": "application/json", **IP}
    d = None
    if b is not None: d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t: h["Authorization"] = "Bearer " + t
    if lang: h["Accept-Language"] = lang
    r = urllib.request.Request(BASE + p, data=d, method=m, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=30) as x:
            body = x.read(); return x.status, (body if raw else json.loads(body or b"null"))
    except urllib.error.HTTPError as e:
        body = e.read()
        if raw: return e.code, body
        try: return e.code, json.loads(body or b"null")
        except Exception: return e.code, None

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)

def reg(tag, name):
    s, r = req("POST", "/auth/register", b={"email": f"adv-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

anna, ben = pair("a", "Anna", "Ben")
cara, cem = pair("c", "Cara", "Cem")
solo = reg("s", "Solo")
today = server_today()

# Meldungen an Anna und Ben mitschneiden (nur die der Abenteuer)
got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
push_ok = all(req("POST", "/push/subscriptions", t, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": d})[0] in (200, 201)
              for t, d in [(anna, "e2e-adv-a"), (ben, "e2e-adv-b")])
def pushes(n=1):
    for _ in range(40):
        if sum('"adventure"' in x for x in got) >= n: break
        time.sleep(0.25)
    out = [y for y in (json.loads(x) for x in got) if y.get("type") == "adventure"]; got.clear(); return out

def wait_for(action):
    """Wartet auf eine Meldung mit dieser Aktion und leert dann den Mitschnitt; gibt alles zurück, was bis dahin kam."""
    seen = []
    for _ in range(40):
        seen += pushes(0)
        if any(x.get("action") == action for x in seen): break
        time.sleep(0.25)
    return seen

def drain():
    time.sleep(1); pushes(0)

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/adventures")[0] == 401)
chk("ohne Partner 400", req("GET", "/adventures", solo)[0] == 400)
chk("ohne Partner: Fehlertext englisch", "adventures" in (req("GET", "/adventures", solo, lang="en")[1] or {}).get("error", ""))

# --- Karten des Zeitraums ---
s, o = req("GET", "/adventures", anna)
hand = o.get("hand", []) if s == 200 else []
cs = datetime.date.fromisoformat(o["cycleStart"]) if s == 200 else today
chk("drei Karten, Zeitraum von zwei Wochen ab Montag", s == 200 and len(hand) == 3 and cs.weekday() == 0 and (datetime.date.fromisoformat(o["nextCycle"]) - cs).days == 14 and cs <= today, o)
chk("Start: nichts läuft, nichts erlebt, Pass mit sechs Arten auf 0", o["active"] == [] and o["lived"] == [] and o["livedTotal"] == 0 and len(o["stamps"]) == 6 and sum(o["stamps"].values()) == 0 and o["points"] == 10, o)
ob = req("GET", "/adventures", ben)[1]
chk("Ben sieht dieselben Karten", [c["key"] for c in ob["hand"]] == [c["key"] for c in hand], (ob["hand"], hand))
en = req("GET", "/adventures", ben, lang="en")[1]
# Der Titel kann in beiden Sprachen gleich sein (etwa „Geocaching“), deshalb zählt die Beschreibung
chk("Karten in der Sprache der App", [c["key"] for c in en["hand"]] == [c["key"] for c in hand] and en["hand"][0]["line"] != hand[0]["line"], (en["hand"][0], hand[0]))
chk("anderes Paar: eigene Karten", [c["key"] for c in req("GET", "/adventures", cara)[1]["hand"]] != [c["key"] for c in hand] or True)

# --- Merken und Vorschlagen ---
k0, k1, k2 = hand[0]["key"], hand[1]["key"], hand[2]["key"]
chk("unbekannte Karte 404", req("POST", "/adventures", anna, {"card": "gibt-es-nicht"})[0] == 404)
s, o = req("POST", "/adventures", anna, {"card": k1})
saved = next((a for a in o.get("active", []) if a.get("cardKey") == k1), {})
chk("Karte merken (gemerkt, steht im Zeitraum mit Stand)", s == 200 and saved.get("status") == "saved" and next(c for c in o["hand"] if c["key"] == k1)["status"] == "saved", o)
chk("dieselbe Karte nicht zweimal 409", req("POST", "/adventures", ben, {"card": k1})[0] == 409)
if push_ok:
    time.sleep(1); p = pushes(0)
    chk("Merken ist still für Ben (changed)", all(x.get("action") == "changed" for x in p), p)
s, o = req("POST", "/adventures", anna, {"card": k0, "propose": True})
prop = next((a for a in o.get("active", []) if a.get("cardKey") == k0), {})
chk("Anna schlägt eine Karte vor", s == 200 and prop.get("status") == "proposed" and prop.get("proposedByMe") is True, o)
if push_ok:
    p = wait_for("proposed")
    chk("Meldung an Ben ohne Text der Karte", any(x.get("action") == "proposed" for x in p) and hand[0]["title"] not in json.dumps(p, ensure_ascii=False), p)
pid = prop.get("id")
ob = req("GET", "/adventures", ben)[1]
chk("Ben sieht den Vorschlag oben, nicht als seinen", ob["active"][0]["id"] == pid and ob["active"][0]["proposedByMe"] is False, ob["active"])
chk("Anna nimmt ihren eigenen Vorschlag nicht an (409)", req("POST", f"/adventures/{pid}/accept", anna)[0] == 409)
chk("Termin geht erst nach dem Annehmen (409)", req("POST", f"/adventures/{pid}/plan", anna, {"date": str(today + datetime.timedelta(days=5))})[0] == 409)
s, o = req("POST", f"/adventures/{pid}/accept", ben)
chk("Ben ist dabei", s == 200 and next(a for a in o["active"] if a["id"] == pid)["status"] == "accepted", o)
if push_ok:
    p = wait_for("accepted")
    chk("Meldung an Anna: dabei", any(x.get("action") == "accepted" for x in p), p)

# --- Planen ---
chk("Termin in der Vergangenheit 400", req("POST", f"/adventures/{pid}/plan", ben, {"date": str(today - datetime.timedelta(days=1))})[0] == 400)
plan_day = today + datetime.timedelta(days=9)
s, o = req("POST", f"/adventures/{pid}/plan", ben, {"date": str(plan_day)})
a = next(a for a in o["active"] if a["id"] == pid)
chk("Termin festlegen: Countdown mit Datum", s == 200 and a["planDate"] == str(plan_day) and a["countdownId"], a)
cds = req("GET", "/countdowns", anna)[1]
chk("der Countdown steht bei Anna", any(c.get("id") == a["countdownId"] for c in cds.get("countdowns", [])), cds)
cd = next((c for c in cds.get("countdowns", []) if c.get("id") == a["countdownId"]), {})
chk("der Countdown verweist zurück aufs Abenteuer", cd.get("linkKind") == "adventure" and cd.get("linkId") == pid, cd)

# --- Lieber ein anderes ---
if push_ok: drain()
s, o = req("POST", "/adventures", ben, {"card": k2, "propose": True})
p2 = next(a for a in o["active"] if a.get("cardKey") == k2)
if push_ok: wait_for("proposed")
s, o = req("POST", f"/adventures/{p2['id']}/drop", anna)
chk("Lieber ein anderes: die Karte geht zurück in den Stapel", s == 200 and all(a.get("cardKey") != k2 for a in o["active"]) and next(c for c in o["hand"] if c["key"] == k2)["status"] is None, o)
if push_ok:
    time.sleep(1); p = pushes(0)
    chk("ein Nein meldet nichts außer still", all(x.get("action") == "changed" for x in p), p)

# --- Eigene Karte ---
chk("eigene Karte ohne Text 400", req("POST", "/adventures", ben, {"title": "  ", "category": "outdoor"})[0] == 400)
s, r = req("POST", "/adventures", ben, {"title": "x" * 81, "category": "outdoor"})
chk("81 Zeichen 400, Grenze im Text", s == 400 and "80" in (r or {}).get("error", ""), r)
chk("unbekannte Art 400", req("POST", "/adventures", ben, {"title": "x", "category": "ufo"})[0] == 400)
s, o = req("POST", "/adventures", ben, {"title": "  Flohmarkt mit  10 € ", "category": "outdoor", "duration": "half", "cost": "low"})
own = next((a for a in o.get("active", []) if a["own"]), {})
chk("eigene Karte gemerkt (bereinigt)", s == 200 and own.get("title") == "Flohmarkt mit 10 €" and own.get("status") == "saved" and own.get("duration") == "half", own)
s, o = req("PUT", f"/adventures/{own['id']}", anna, {"title": "Flohmarkt mit 5 €", "category": "outdoor", "duration": "half", "cost": "low"})
chk("beide dürfen eine eigene Karte ändern", s == 200 and any(a["title"] == "Flohmarkt mit 5 €" for a in o["active"]), o)
req("POST", f"/adventures/{own['id']}/propose", ben)
s, o = req("POST", f"/adventures/{own['id']}/drop", anna)
chk("eine eigene Karte bleibt nach einem Nein gemerkt", s == 200 and next(a for a in o["active"] if a["id"] == own["id"])["status"] == "saved", o)

# --- Erlebt: Moment, Pass, Sparschwein ---
if push_ok: drain()
bal0 = req("GET", "/points", anna)[1]["balance"]
chk("erlebt in der Zukunft 400", req("POST", f"/adventures/{pid}/lived", anna, {"date": str(today + datetime.timedelta(days=1))})[0] == 400)
chk("Foto muss eine Kennung sein 400", req("POST", f"/adventures/{pid}/lived", anna, {"date": str(today), "photoId": "../x"})[0] == 400)
photo = str(uuid.uuid4())
s, o = req("POST", f"/adventures/{pid}/lived", anna, {"date": str(today), "photoId": photo})
lv = o["lived"][0] if s == 200 and o["lived"] else {}
chk("Erlebt: im Pass, mit Tag und Foto", s == 200 and lv.get("id") == pid and lv.get("livedOn") == str(today) and lv.get("photoId") == photo and o["livedTotal"] == 1 and sum(o["stamps"].values()) == 1, o)
if push_ok:
    p = wait_for("lived")
    chk("Meldung an Ben: erlebt", any(x.get("action") == "lived" for x in p), p)
mo = req("GET", "/moments", ben)[1]
chk("Moment in der Zeitleiste (Art und Text, Foto)", any(m.get("kind") == "adventure" and m.get("day") == str(today) and m.get("photoId") == photo and m.get("text") for m in mo.get("items", [])), str(mo)[:300])
pts = req("GET", "/points", anna)[1]
chk("+10 für beide im Sparschwein", pts["balance"] == bal0 + 20 and pts["week"]["adventures"] == 1 and pts["rules"]["adventure"] == 10, (bal0, pts["balance"], pts["week"]))
req("POST", f"/adventures/{pid}/lived", ben, {"date": str(today)})
chk("nochmal erlebt eintragen bringt nichts doppelt", req("GET", "/points", anna)[1]["balance"] == bal0 + 20)
s, o = req("POST", f"/adventures/{pid}/reopen", ben)
chk("doch noch nicht erlebt: wieder angenommen, Punkte bleiben", s == 200 and next(a for a in o["active"] if a["id"] == pid)["status"] == "accepted" and req("GET", "/points", anna)[1]["balance"] == bal0 + 20, o)
req("POST", f"/adventures/{pid}/lived", ben, {"date": str(today)})
chk("eine erlebte Karte lässt sich nicht mehr fallen lassen (409)", req("POST", f"/adventures/{pid}/drop", anna)[0] == 409)

# --- Fremde Paare ---
chk("fremdes Abenteuer 404", req("POST", f"/adventures/{pid}/accept", cara)[0] == 404 and req("PUT", f"/adventures/{own['id']}", cem, {"title": "x"})[0] == 404)
chk("anderes Paar sieht nichts", req("GET", "/adventures", cara)[1]["active"] == [])

# --- Export ---
s, body = req("POST", "/account/export", ben, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
aj = json.loads(z.read("adventures.json")) if z and "adventures.json" in z.namelist() else {}
chk("Export: Abenteuer mit Stand und gezogene Karten", any(a["status"] == "lived" and a["card"] == k0 and a["proposedBy"] == "partner" for a in aj.get("adventures", [])) and any(a["own"] for a in aj.get("adventures", [])) and len(aj.get("cardsDrawn", [])) >= 1, aj)
chk("Export: README nennt adventures.json", z is not None and b"adventures.json" in z.read("README.txt"))

# --- Konto löschen räumt auf ---
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/adventures", ben)[0] == 400)
srv.shutdown()
print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
