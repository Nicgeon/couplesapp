#!/usr/bin/env python3
"""Pinnwand (Träume, Ziele, Anfeuern, Jahresgespräch) gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/dreams_e2e.py (legt Wegwerf-Konten an).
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
    s, r = req("POST", "/auth/register", b={"email": f"drm-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

anna, ben = pair("a", "Anna", "Ben")
cara, cem = pair("c", "Cara", "Cem")
solo = reg("s", "Solo")
today = server_today()

# Meldungen an Ben mitschneiden
got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
push_ok = req("POST", "/push/subscriptions", ben, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": "e2e-drm"})[0] in (200, 201)
def pushes(n=1, action=None):
    """Wartet auf n Meldungen; mit [action] nur auf diese: Eine verspätete stille Meldung davor (changed) darf das Warten nicht beenden."""
    hit = lambda: [x for x in map(json.loads, list(got)) if action is None or x.get("action") == action]
    for _ in range(40):
        if len(hit()) >= n: break
        time.sleep(0.25)
    out = hit(); got.clear(); return out

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/dreams")[0] == 401 and req("GET", "/goals")[0] == 401)
chk("ohne Partner 400", req("GET", "/dreams", solo)[0] == 400 and req("GET", "/goals", solo)[0] == 400)
chk("ohne Partner: Fehlertext englisch", "pinboard" in (req("GET", "/dreams", solo, lang="en")[1] or {}).get("error", ""))
s, o = req("GET", "/dreams", anna)
chk("Start: leer, Grenzen, kein Jahresgespräch im ersten Jahr", s == 200 and o["dreams"] == [] and o["max"] == 60 and o["titleMax"] == 80 and o["yearTalk"]["due"] is False, o)

# --- Träume ---
chk("leerer Traum 400", req("POST", "/dreams", anna, {"title": "  ", "category": "travel", "horizon": "year"})[0] == 400)
s, r = req("POST", "/dreams", anna, {"title": "x" * 81, "category": "travel", "horizon": "year"})
chk("81 Zeichen 400, Grenze im Text", s == 400 and "80" in (r or {}).get("error", ""), r)
chk("unbekannte Art oder Horizont 400", req("POST", "/dreams", anna, {"title": "x", "category": "ufo", "horizon": "year"})[0] == 400 and req("POST", "/dreams", anna, {"title": "x", "category": "travel", "horizon": "morgen"})[0] == 400)
s, o = req("POST", "/dreams", anna, {"title": "  Nordlichter  sehen ", "category": "travel", "horizon": "year"})
d = o["dreams"][0] if s == 200 else {}
chk("Traum anpinnen (bereinigt, geträumt, von mir)", s == 200 and d.get("title") == "Nordlichter sehen" and d.get("status") == "dream" and d.get("mine") is True and d.get("horizon") == "year", o)
did = d.get("id")
if push_ok:
    p = pushes()
    chk("Ben bekommt eine Meldung ohne den Traum", len(p) == 1 and p[0].get("type") == "dreams" and p[0].get("action") == "added" and "Nordlichter" not in json.dumps(p), p)
ob = req("GET", "/dreams", ben)[1]
chk("Ben sieht ihn sofort, nicht als seinen", [x["title"] for x in ob["dreams"]] == ["Nordlichter sehen"] and ob["dreams"][0]["mine"] is False, ob)
s, o = req("PUT", f"/dreams/{did}", ben, {"horizon": "five", "title": "Nordlichter in Norwegen"})
chk("Ben darf ihn ändern (gemeinsam)", s == 200 and o["dreams"][0]["horizon"] == "five" and o["dreams"][0]["title"] == "Nordlichter in Norwegen", o)
chk("fremdes Paar: 404", req("PUT", f"/dreams/{did}", cara, {"horizon": "year"})[0] == 404 and req("POST", f"/dreams/{did}/lived", cara, {"date": str(today)})[0] == 404)
chk("kaputte ID 404", req("PUT", "/dreams/kaputt", anna, {"horizon": "year"})[0] == 404)

# --- Planen: der Termin wird ein Countdown ---
plan = (today + datetime.timedelta(days=80)).isoformat()
chk("Termin in der Vergangenheit 400", req("POST", f"/dreams/{did}/plan", anna, {"date": str(today - datetime.timedelta(days=1))})[0] == 400)
s, o = req("POST", f"/dreams/{did}/plan", anna, {"date": plan})
d = o["dreams"][0] if s == 200 else {}
chk("geplant mit Termin", s == 200 and d.get("status") == "plan" and d.get("planDate") == plan and d.get("countdownId"), o)
cds = req("GET", "/countdowns", ben)[1]["countdowns"]
cd = [c for c in cds if c.get("id") == d.get("countdownId")]
chk("der Countdown steht für beide da, mit dem Titel und dem Flugzeug", len(cd) == 1 and cd[0]["title"] == "Nordlichter in Norwegen" and cd[0]["date"] == plan and cd[0]["icon"] == "plane", cds)
plan2 = (today + datetime.timedelta(days=90)).isoformat()
s, o = req("POST", f"/dreams/{did}/plan", ben, {"date": plan2})
cds2 = req("GET", "/countdowns", anna)[1]["countdowns"]
chk("Termin ändern verschiebt denselben Countdown", s == 200 and o["dreams"][0]["planDate"] == plan2 and len([c for c in cds2 if c.get("id") == d.get("countdownId")]) == 1 and len(cds2) == len(cds), (o, cds2))
req("DELETE", f"/countdowns/{d.get('countdownId')}", anna)
chk("Countdown gelöscht: der Traum gilt wieder als geträumt", req("GET", "/dreams", anna)[1]["dreams"][0]["status"] == "dream")

# --- Erlebt ---
chk("Erlebt in der Zukunft 400", req("POST", f"/dreams/{did}/lived", anna, {"date": str(today + datetime.timedelta(days=1))})[0] == 400)
chk("kaputtes Foto 400", req("POST", f"/dreams/{did}/lived", anna, {"date": str(today), "photoId": "x"})[0] == 400)
photo = str(uuid.uuid4())
if push_ok: pushes(0)
s, o = req("POST", f"/dreams/{did}/lived", anna, {"date": str(today), "photoId": photo})
d = [x for x in o["dreams"] if x["id"] == did][0] if s == 200 else {}
chk("erlebt mit Tag und Foto", s == 200 and d.get("status") == "lived" and d.get("livedOn") == str(today) and d.get("photoId") == photo, o)
if push_ok:
    p = pushes(action="lived")
    chk("Ben bekommt „erlebt“ ohne den Traum", len(p) == 1 and "Nordlichter" not in json.dumps(p), p)
chk("erlebt: nicht mehr planbar 409", req("POST", f"/dreams/{did}/plan", anna, {"date": plan})[0] == 409)
mo = req("GET", "/moments", ben)[1]
m = [x for x in mo["items"] if x["kind"] == "dream"]
chk("Moment in der Zeitleiste (Text, Art, Foto, Tag)", len(m) == 1 and m[0]["text"] == "Nordlichter in Norwegen" and m[0]["code"] == "travel" and m[0]["photoId"] == photo and m[0]["day"] == str(today), mo)
s, o = req("POST", f"/dreams/{did}/reopen", ben)
chk("wieder auf die Pinnwand", s == 200 and [x for x in o["dreams"] if x["id"] == did][0]["status"] == "dream" and not any(x["kind"] == "dream" for x in req("GET", "/moments", ben)[1]["items"]), o)
req("POST", f"/dreams/{did}/lived", anna, {"date": str(today)})
for i in range(59): req("POST", "/dreams", cara, {"title": f"Traum {i}", "category": "exp", "horizon": "someday"})
req("POST", "/dreams", cara, {"title": "Nummer 60", "category": "exp", "horizon": "someday"})
s, r = req("POST", "/dreams", cem, {"title": "einer zu viel", "category": "exp", "horizon": "someday"})
chk("höchstens 60 offene Träume je Paar: 409", s == 409 and "60" in (r or {}).get("error", ""), (s, r))
s, o = req("DELETE", f"/dreams/{req('GET', '/dreams', cem)[1]['dreams'][0]['id']}", cem)
chk("löschen geht für beide", s == 200 and len(o["dreams"]) == 59, len((o or {}).get("dreams", [])))

# --- Ziele und Anfeuern ---
s, g = req("GET", "/goals", anna)
chk("Ziele leer, Grenzen", s == 200 and g["mine"] == [] and g["partner"] == [] and g["max"] == 10 and g["stepMax"] == 120, g)
chk("Ziel ohne Text 400, Schritt zu lang 400", req("POST", "/goals", anna, {"title": " "})[0] == 400 and req("POST", "/goals", anna, {"title": "x", "step": "y" * 121})[0] == 400)
s, g = req("POST", "/goals", anna, {"title": "Halbmarathon laufen", "step": "3x die Woche laufen"})
gid = g["mine"][0]["id"] if s == 200 else ""
chk("eigenes Ziel mit nächstem Schritt", s == 200 and g["mine"][0]["title"] == "Halbmarathon laufen" and g["mine"][0]["step"] == "3x die Woche laufen", g)
gb = req("GET", "/goals", ben)[1]
chk("Ben sieht es bei Annas Zielen", [x["title"] for x in gb["partner"]] == ["Halbmarathon laufen"] and gb["mine"] == [], gb)
chk("Ben kann Annas Ziel nicht ändern, löschen oder abhaken", req("PUT", f"/goals/{gid}", ben, {"title": "x"})[0] == 404 and req("DELETE", f"/goals/{gid}", ben)[0] == 404 and req("POST", f"/goals/{gid}/done", ben)[0] == 404)
chk("eigenes Ziel anfeuern 400, unbekannte Reaktion 400", req("POST", f"/goals/{gid}/cheer", anna, {"kind": "can"})[0] == 400 and req("POST", f"/goals/{gid}/cheer", ben, {"kind": "yay"})[0] == 400)
got.clear()
s, gb = req("POST", f"/goals/{gid}/cheer", ben, {"kind": "can"})
chk("Ben feuert an: heute schon gesendet", s == 200 and gb["partner"][0]["cheeredToday"] == ["can"], gb)
s, gb = req("POST", f"/goals/{gid}/cheer", ben, {"kind": "can"})
chk("dieselbe Reaktion zählt am Tag nur einmal", s == 200 and len(req("GET", "/goals", anna)[1]["mine"][0]["cheers"]) == 1)
ga = req("GET", "/goals", anna)[1]["mine"][0]
chk("Anna sieht die Anfeuerung von Ben", ga["cheers"][0]["kind"] == "can" and ga["cheers"][0]["fromMe"] is False, ga)
chk("anderes Paar: 404", req("POST", f"/goals/{gid}/cheer", cara, {"kind": "can"})[0] == 404)
s, g = req("POST", f"/goals/{gid}/done", anna)
chk("Anna hakt ihr Ziel ab", s == 200 and g["mine"] == [] and g["done"][0]["id"] == gid and g["done"][0]["doneAt"], g)
s, g = req("POST", f"/goals/{gid}/reopen", anna)
chk("und wieder auf", s == 200 and g["mine"][0]["id"] == gid, g)
for i in range(9): req("POST", "/goals", anna, {"title": f"Ziel {i}"})
s, r = req("POST", "/goals", anna, {"title": "eins zu viel"})
chk("höchstens 10 offene Ziele je Person: 409", s == 409 and "10" in (r or {}).get("error", ""), (s, r))

# Meldung an Anna: Bens Anfeuern (nur die feste Art), über Annas Push
got.clear()
s2, _ = req("POST", "/push/subscriptions", anna, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": "e2e-drm-a"})
if push_ok and s2 in (200, 201):
    req("POST", f"/goals/{gid}/cheer", ben, {"kind": "proud"})
    p = pushes(action="cheer")
    chk("Anfeuern: Meldung mit der festen Art, ohne das Ziel", len(p) == 1 and p[0].get("cheer") == "proud" and "Halbmarathon" not in json.dumps(p), p)
    req("POST", f"/goals/{gid}/done", anna)
    p = pushes(action="goal_done")
    chk("Ziel geschafft: Meldung ohne Text", len(p) == 1 and "Halbmarathon" not in json.dumps(p), p)

# --- Jahresgespräch: außerhalb des Fensters 409 ---
chk("Jahresgespräch außerhalb des Fensters 409", req("POST", "/dreams/year/done", anna)[0] == 409)
ann = (today - datetime.timedelta(days=365 * 2 - 3)).isoformat()   # Jahrestag in drei Tagen, zweites Jahr
req("PATCH", "/pairing/anniversary", anna, {"date": ann})
yt = req("GET", "/dreams", ben)[1]["yearTalk"]
if yt.get("due"):
    chk("Jahresgespräch offen, mit Zahlen", yt["years"] == 2 and yt["done"] is False and yt["lived"] >= 1 and yt["goalsDone"] >= 1, yt)
    s, o = req("POST", "/dreams/year/done", ben)
    chk("geführt: done und ein Moment", s == 200 and o["yearTalk"]["done"] is True and any(x["kind"] == "talk" and x["n"] == 2 for x in req("GET", "/moments", anna)[1]["items"]), o.get("yearTalk") if isinstance(o, dict) else o)
    chk("zweites Mal ändert nichts", req("POST", "/dreams/year/done", anna)[0] == 200 and len([x for x in req("GET", "/moments", anna)[1]["items"] if x["kind"] == "talk"]) == 1)
else:
    print("HINWEIS Jahrestag ließ sich nicht setzen, Jahresgespräch nicht geprüft", yt)

# --- Export ---
s, body = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
dj = json.loads(z.read("dreams.json")) if z and "dreams.json" in z.namelist() else {}
chk("Export: Träume, Ziele mit Anfeuerungen, Jahresgespräche", any(x["title"] == "Nordlichter in Norwegen" and x["status"] == "lived" and x["pinnedBy"] == "me" for x in dj.get("dreams", [])) and any(g["title"] == "Halbmarathon laufen" and len(g["cheers"]) >= 1 and g["cheers"][0]["by"] == "partner" for g in dj.get("goals", [])), list(dj))
chk("Export: README nennt dreams.json", z is not None and b"dreams.json" in z.read("README.txt"))

# --- Konto löschen räumt auf ---
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/dreams", ben)[0] == 400)
srv.shutdown()
print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
