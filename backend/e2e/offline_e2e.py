#!/usr/bin/env python3
"""Zusammen offline (Roadmap Punkt 29) gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/offline_e2e.py (legt Wegwerf-Konten an).
Der Teil „Meldungen“ braucht auf dem Backend PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI). Um das Ende ohne Warten zu prüfen,
verlegt das Skript laufende Zeiten über das Debug-Werkzeug zurück (braucht DB_URL wie das Backend und das Fat-JAR); ohne das nur die übrigen Prüfungen."""
import glob, io, json, os, subprocess, sys, threading, time, urllib.error, urllib.request, uuid, zipfile
from http.server import BaseHTTPRequestHandler, HTTPServer

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
PW = "Kaffee-am-Morgen"
JAR = (sorted(glob.glob("build/libs/*-all.jar")) or [None])[-1]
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

def mail(tag): return f"of-{tag}-{sfx}@test.invalid"

def reg(tag, name):
    s, r = req("POST", "/auth/register", b={"email": mail(tag), "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

def back(tag, minutes):
    """Verlegt die laufende Zeit des Paars um [minutes] zurück (Debug-Werkzeug, direkt in der Datenbank)."""
    if not (JAR and os.environ.get("DB_URL")): return False
    env = {**os.environ, "DEBUG_TOOLS": "true"}
    p = subprocess.run(["java", "-jar", JAR, "debug", "offline", "--couple", mail(tag + "1"), "--back", str(minutes)], capture_output=True, text=True, env=env, timeout=120)
    return p.returncode == 0 and "Offline seit" in p.stdout

anna, ben = pair("a", "Anna", "Ben")
cara, cem = pair("c", "Cara", "Cem")
solo = reg("s", "Solo")

got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
push_ok = all(req("POST", "/push/subscriptions", t, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": d})[0] in (200, 201)
              for t, d in [(anna, "e2e-of-a"), (ben, "e2e-of-b")])
def pushes():
    out = [json.loads(x) for x in got]; got.clear(); return out
def wait_for(typ, action):
    seen = []
    for _ in range(40):
        seen += pushes()
        if any(x.get("type") == typ and x.get("action") == action for x in seen): break
        time.sleep(0.25)
    return seen
def drain():
    time.sleep(1); pushes()
PLAIN = {"type", "action", "name", "from", "ts", "v"}

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/offline")[0] == 401 and req("POST", "/offline", b={"minutes": 30})[0] == 401)
chk("ohne Partner 400", req("GET", "/offline", solo)[0] == 400 and req("POST", "/offline", solo, {"minutes": 30})[0] == 400)
chk("ohne Partner: Fehlertext englisch", "Offline together" in (req("GET", "/offline", solo, lang="en")[1] or {}).get("error", ""))
s, o = req("GET", "/offline", anna)
chk("Start: nichts offen", s == 200 and o["invite"] is None and o["running"] is None and o["last"] is None and o["minutes"] == [30, 60, 90] and o["countsFrom"] == 15, o)

# --- Fragen ---
chk("falsche Dauer 400", req("POST", "/offline", anna, {"minutes": 45})[0] == 400 and req("POST", "/offline", anna, {})[0] == 400)
s, r = req("POST", "/offline", anna, {"minutes": 120}, lang="en")
chk("Fehlertext Dauer englisch", s == 400 and "30, 60 or 90" in (r or {}).get("error", ""), r)
if push_ok: drain()
s, o = req("POST", "/offline", anna, {"minutes": 30})
inv = (o or {}).get("invite") or {}
chk("Anna fragt für 30 Minuten", s == 200 and inv.get("mine") is True and inv.get("minutes") == 30 and o["running"] is None, o)
if push_ok:
    p = wait_for("offline", "invite")
    hit = next((x for x in p if x.get("type") == "offline" and x.get("action") == "invite"), {})
    chk("Meldung an Ben: nur Minuten", hit.get("minutes") == "30" and set(hit) <= PLAIN | {"minutes"}, p)
s, o = req("POST", "/offline", anna, {"minutes": 60})
inv2 = (o or {}).get("invite") or {}
chk("Anna fragt neu: ersetzt die eigene Frage", s == 200 and inv2.get("minutes") == 60 and inv2.get("id") != inv.get("id"), o)
s, o = req("GET", "/offline", ben)
chk("Ben sieht die Frage", s == 200 and (o["invite"] or {}).get("id") == inv2.get("id") and o["invite"]["mine"] is False, o)
chk("Ben kann nicht zurückfragen: 409", req("POST", "/offline", ben, {"minutes": 30})[0] == 409)
chk("alte Frage ist zu: 409", req("POST", f"/offline/{inv['id']}/accept", ben)[0] == 409)
chk("eigene Frage annehmen: 409", req("POST", f"/offline/{inv2['id']}/accept", anna)[0] == 409)
chk("fremdes Paar: 404", req("POST", f"/offline/{inv2['id']}/accept", cem)[0] == 404
    and req("POST", f"/offline/{uuid.uuid4()}/accept", ben)[0] == 404 and req("POST", "/offline/keine/accept", ben)[0] == 404)
chk("fremde Frage zurücknehmen: 409", req("DELETE", f"/offline/{inv2['id']}", ben)[0] == 409)

# --- Nicht jetzt ---
if push_ok: drain()
s, o = req("POST", f"/offline/{inv2['id']}/decline", ben)
chk("Ben sagt „Nicht jetzt“", s == 200 and o["invite"] is None, o)
s, o = req("GET", "/offline", anna)
chk("Anna sieht es ruhig", s == 200 and o["declined"] is True and o["invite"] is None, o)
if push_ok:
    p = wait_for("offline", "changed")
    chk("nur eine stille Meldung", any(x.get("action") == "changed" for x in p) and not any(x.get("action") in ("invite", "start") for x in p), p)
chk("abgelehnte Frage annehmen: 409", req("POST", f"/offline/{inv2['id']}/accept", ben)[0] == 409)

# --- Zurücknehmen ---
s, o = req("POST", "/offline", ben, {"minutes": 30})
binv = (o or {}).get("invite") or {}
s, o = req("DELETE", f"/offline/{binv['id']}", ben)
chk("Ben nimmt seine Frage zurück", s == 200 and o["invite"] is None and req("GET", "/offline", anna)[1]["invite"] is None, o)

# --- Bin dabei: die Zeit läuft, Meldungen ruhen ---
s, o = req("POST", "/offline", anna, {"minutes": 30})
inv3 = o["invite"]
if push_ok: drain()
s, o = req("POST", f"/offline/{inv3['id']}/accept", ben)
run = (o or {}).get("running") or {}
chk("Ben ist dabei: die Zeit läuft", s == 200 and run.get("minutes") == 30 and run.get("mine") is False and o["invite"] is None, o)
s, oa = req("GET", "/offline", anna)
chk("Anna sieht dieselbe Zeit", s == 200 and (oa["running"] or {}).get("id") == run.get("id") and oa["running"]["mine"] is True and oa["running"]["endsAt"] == run.get("endsAt"), oa)
if push_ok:
    p = wait_for("offline", "start")
    hit = next((x for x in p if x.get("action") == "start"), {})
    chk("Meldung an Anna: Ben ist dabei (mit Ende und Minuten)", hit.get("type") == "offline" and hit.get("ends", "").isdigit() and hit.get("minutes") == "30" and set(hit) <= PLAIN | {"ends", "minutes"}, p)
chk("noch einmal annehmen: 409", req("POST", f"/offline/{inv3['id']}/accept", ben)[0] == 409)
chk("neue Frage während der Zeit: 409", req("POST", "/offline", anna, {"minutes": 30})[0] == 409)
if push_ok:
    drain()
    req("POST", "/mood", ben, {"mood": "HAPPY"}); req("POST", "/touch/send", ben, {"kind": "kiss"}); req("POST", "/mood", anna, {"mood": "CALM"})
    time.sleep(1.5)
    chk("während der Zeit ruhen alle Meldungen", pushes() == [])

# --- Früher beendet unter 15 Minuten: keine Folgen, zählt nicht ---
s, o = req("DELETE", f"/offline/{run['id']}", ben)
last = (o or {}).get("last") or {}
chk("Ben hört früher auf", s == 200 and o["running"] is None and last.get("early") is True and last.get("endedByMe") is True and last.get("counts") is False and last.get("minutes") == 0, o)
if push_ok:
    p = wait_for("offline", "ended")
    hit = next((x for x in p if x.get("action") == "ended"), {})
    chk("Meldung an Anna: früher beendet, mit Minuten", hit.get("minutes") == "0" and set(hit) <= PLAIN | {"minutes"}, p)
    drain()
    req("POST", "/mood", ben, {"mood": "TIRED"})
    seen = []
    for _ in range(40):
        seen += pushes()
        if any(x.get("type") == "partner_mood" for x in seen): break
        time.sleep(0.25)
    chk("danach kommen Meldungen wieder", any(x.get("type") == "partner_mood" for x in seen), seen)
s, oa = req("GET", "/offline", anna)
chk("Anna sieht: früher beendet, nicht von ihr", (oa["last"] or {}).get("early") is True and oa["last"]["endedByMe"] is False, oa)
chk("zu kurz: kein Moment", not any(m.get("kind") == "offline" for m in (req("GET", "/moments", anna)[1] or {}).get("items", [])))
chk("Ende einer beendeten Zeit: 409", req("DELETE", f"/offline/{run['id']}", anna)[0] == 409)

# --- Cara und Cem: früher beendet ab 15 Minuten zählt, planmäßiges Ende ---
chk("Cara: Streak heute noch leer", (req("GET", "/streak", cara)[1] or {}).get("todayMine") is False)
s, o = req("POST", "/offline", cara, {"minutes": 30})
s, o = req("POST", f"/offline/{o['invite']['id']}/accept", cem)
crun = o["running"]
if back("c", 20):
    s, o = req("DELETE", f"/offline/{crun['id']}", cara)
    last = (o or {}).get("last") or {}
    chk("nach 20 Minuten früher beendet: zählt", s == 200 and last.get("minutes") == 20 and last.get("counts") is True and last.get("early") is True, o)
    chk("zählt für beide im Streak", (req("GET", "/streak", cara)[1] or {}).get("todayMine") is True and (req("GET", "/streak", cem)[1] or {}).get("todayMine") is True)
    items = (req("GET", "/moments", cem)[1] or {}).get("items", [])
    chk("Moment in der Zeitleiste mit Minuten", any(m.get("kind") == "offline" and m.get("n") == 20 for m in items), [m for m in items if m.get("kind") == "offline"])
    # Planmäßiges Ende: die Zeit liegt hinter uns, der nächste Abruf schließt sie ab
    s, o = req("POST", "/offline", cem, {"minutes": 60})
    s, o = req("POST", f"/offline/{o['invite']['id']}/accept", cara)
    chk("zweite Zeit läuft", s == 200 and (o["running"] or {}).get("minutes") == 60, o)
    back("c", 61)
    s, o = req("GET", "/offline", cara)
    last = (o or {}).get("last") or {}
    chk("planmäßig vorbei: volle Minuten, nicht früher beendet", s == 200 and o["running"] is None and last.get("minutes") == 60 and last.get("early") is False and last.get("counts") is True, o)
    items = (req("GET", "/moments", cara)[1] or {}).get("items", [])
    chk("zwei Momente", len([m for m in items if m.get("kind") == "offline"]) == 2, items[:3])
else:
    print("HINWEIS: ohne Debug-Werkzeug (DB_URL, Fat-JAR) keine Prüfung des Endes ab 15 Minuten")
    req("DELETE", f"/offline/{crun['id']}", cara)
chk("keine Punkte", all(e.get("source") != "offline" for e in ((req("GET", "/points", cara)[1] or {}).get("entries") or [])))

# --- Export ---
s, body = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
oj = json.loads(z.read("offline.json")) if z and "offline.json" in z.namelist() else []
chk("Export: Offline-Zeiten", any(x["askedBy"] == "me" and x["plannedMinutes"] == 30 and x["state"] == "Vorbei" and x["endedEarlyBy"] == "partner" and x["minutesTogether"] == 0 for x in oj)
    and any(x["askedBy"] == "partner" and x["state"] == "Zurückgenommen" for x in oj)
    and any(x["state"] == "Nicht jetzt" for x in oj), oj)
chk("Export: README nennt offline.json", z is not None and b"offline.json" in z.read("README.txt"))
s, body = req("POST", "/account/export", cem, {"password": PW, "photos": False}, raw=True, lang="en")
z2 = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
oj2 = json.loads(z2.read("offline.json")) if z2 else []
chk("Export englisch", any(x["state"] == "Over" for x in oj2), oj2)

# --- Konto löschen räumt auf ---
s, o = req("POST", "/offline", ben, {"minutes": 90})
req("POST", f"/offline/{o['invite']['id']}/accept", anna)
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/offline", ben)[0] == 400)
srv.shutdown()
print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
