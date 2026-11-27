#!/usr/bin/env python3
"""Wochengespräch gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/talk_e2e.py (legt Wegwerf-Konten an).
Der Teil „Meldungen“ braucht auf dem Backend PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI).
Offen ist immer das Gespräch einer Woche (ab Sonntag 18 Uhr die laufende, davor die vorige). Damit frisch verbundene Konten es auch unter der Woche
schreiben können, verlegt das Skript ihre Verbindung über das Debug-Werkzeug zwei Wochen zurück (braucht DB_URL wie das Backend und das Fat-JAR);
ohne beides prüft es nur, was ohne diesen Schritt geht."""
import glob, io, json, os, subprocess, sys, threading, time, urllib.error, urllib.request, uuid, zipfile
from http.server import BaseHTTPRequestHandler, HTTPServer

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
PW = "Kaffee-am-Morgen"
F = []
JAR = (sorted(glob.glob("build/libs/*-all.jar")) or [None])[-1]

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

def mail(tag): return f"talk-{tag}-{sfx}@test.invalid"

def reg(tag, name):
    s, r = req("POST", "/auth/register", b={"email": mail(tag), "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

def backdate(tag):
    """Verlegt die Verbindung des Paars zwei Wochen zurück (Debug-Werkzeug, direkt in der Datenbank)."""
    if not (JAR and os.environ.get("DB_URL")): return False
    env = {**os.environ, "DEBUG_TOOLS": "true"}
    p = subprocess.run(["java", "-jar", JAR, "debug", "since", "--couple", mail(tag + "1"), "--weeks", "2"], capture_output=True, text=True, env=env, timeout=120)
    return p.returncode == 0 and "Verbunden seit" in p.stdout

anna, ben = pair("a", "Anna", "Ben")
cara, cem = pair("c", "Cara", "Cem")
solo = reg("s", "Solo")

# Meldungen an Anna und Ben mitschneiden
got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
push_ok = all(req("POST", "/push/subscriptions", t, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": d})[0] in (200, 201)
              for t, d in [(anna, "e2e-talk-a"), (ben, "e2e-talk-b")])
def pushes(n=1):
    for _ in range(40):
        if sum('"week_talk"' in x for x in got) >= n: break
        time.sleep(0.25)
    # Nur Meldungen des Wochengesprächs (Streak und Verbindung melden sich nebenbei)
    out = [y for y in (json.loads(x) for x in got) if y.get("type") == "week_talk"]; got.clear(); return out

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/review/talk")[0] == 401)
chk("ohne Partner 400", req("GET", "/review/talk", solo)[0] == 400 and req("PUT", "/review/talk", solo, {"week": "2026-11-23"})[0] == 400)
chk("ohne Partner: Fehlertext englisch", "weekly talk" in (req("GET", "/review/talk", solo, lang="en")[1] or {}).get("error", ""))
chk("ungültige Woche 400", req("GET", "/review/talk?week=gestern", anna)[0] == 400 and req("GET", "/review/talk?week=2001-01-01", anna)[0] == 400)
s, o = req("GET", "/review/talk", anna)
chk("Gespräch: Woche, Fenster, Grenze, nichts geschrieben", s == 200 and o["textMax"] == 200 and o["mine"] is None and o["partner"] is None and not o["mineSealed"] and o["opensAt"] < o["closesAt"], o)
fresh_open = o.get("open")

if not backdate("a"):
    print("HINWEIS: ohne Debug-Werkzeug (DB_URL, Fat-JAR) nur die Prüfungen ohne Schreiben")
    if not fresh_open:
        chk("noch nicht offen: Schreiben 409", req("PUT", "/review/talk", anna, {"week": o["week"], "thanks": ["x"], "seal": True})[0] == 409)
    srv.shutdown()
    print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)

s, o = req("GET", "/review/talk", anna)
week = o["week"]
chk("nach dem Zurückverlegen: das gerade offene Gespräch ist offen", s == 200 and o["open"] is True, o)
chk("Rückblick der Woche trägt das Gespräch (ohne Date-Ideen)", req("GET", f"/review/week?week={week}", anna)[1].get("talk", {}).get("week") == week)

# Date-Ideen als Vorschläge
s, lst = req("POST", "/lists", anna, {"kind": "dates", "title": "Date-Ideen"})
lid = lst.get("id") if s in (200, 201) else None
for t in ["Picknick im Park", "Kino", "Kochkurs"]:
    req("POST", f"/lists/{lid}/items", anna, {"text": t})
chk("Date-Ideen als Vorschläge (die ältesten zuerst)", req("GET", "/review/talk", anna)[1]["ideas"][:2] == ["Picknick im Park", "Kino"])

# --- Schreiben ---
chk("falsche Woche 409", req("PUT", "/review/talk", anna, {"week": "2026-01-05", "thanks": ["x"]})[0] == 409)
chk("vier Dinge 400", req("PUT", "/review/talk", anna, {"week": week, "thanks": ["a", "b", "c", "d"]})[0] == 400)
s, r = req("PUT", "/review/talk", anna, {"week": week, "thanks": ["x" * 201]})
chk("201 Zeichen 400, Grenze im Text", s == 400 and "200" in (r or {}).get("error", ""), r)
s, r = req("PUT", "/review/talk", anna, {"week": week, "wentWell": "gut", "seal": True})
chk("versiegeln ohne ein Ding 400", s == 400, r)
s, o = req("PUT", "/review/talk", anna, {"week": week, "thanks": ["  dass du mir   Suppe gebracht hast ", "", "wie ruhig du warst"], "wentWell": "dreimal gekocht"})
chk("Entwurf speichern (bereinigt, nicht versiegelt)", s == 200 and o["mine"]["thanks"] == ["dass du mir Suppe gebracht hast", "wie ruhig du warst"] and o["mine"]["wentWell"] == "dreimal gekocht" and o["mineSealed"] is False, o)
if push_ok:
    time.sleep(1); chk("ein Entwurf meldet nichts", pushes(0) == [])
ob = req("GET", "/review/talk", ben)[1]
chk("Ben sieht Annas Entwurf nicht", ob["partner"] is None and ob["partnerSealed"] is False and ob["mine"] is None, ob)

# Ben versiegelt zuerst: Anna bekommt eine Meldung ohne Text
s, o = req("PUT", "/review/talk", ben, {"week": week, "thanks": ["wie du mich beim Umzug aufgefangen hast"], "wentWell": "endlich wieder gelaufen", "wish": "früher ins Bett", "date": "Thermalbad am Samstag", "seal": True})
chk("Ben versiegelt", s == 200 and o["mineSealed"] is True and o["partner"] is None and o["open"] is True, o)
if push_ok:
    p = pushes()
    chk("Meldung an Anna: versiegelt, ohne Text", len(p) == 1 and p[0].get("type") == "week_talk" and p[0].get("action") == "sealed" and "Umzug" not in json.dumps(p) and set(p[0]) <= {"type", "action", "name"}, p)
oa = req("GET", "/review/talk", anna)[1]
chk("Anna sieht: Ben ist fertig, sein Brief bleibt zu", oa["partnerSealed"] is True and oa["partner"] is None, oa)
s, o = req("PUT", "/review/talk", ben, {"week": week, "thanks": ["wie du mich beim Umzug aufgefangen hast", "deine Sprachnachricht"], "wentWell": "endlich wieder gelaufen", "wish": "früher ins Bett", "date": "Thermalbad am Samstag"})
chk("Ben ändert nach dem Versiegeln (bleibt versiegelt)", s == 200 and o["mineSealed"] is True and len(o["mine"]["thanks"]) == 2, o)
chk("ohne ein Ding wird das Versiegelte nicht leer", req("PUT", "/review/talk", ben, {"week": week, "thanks": []})[0] == 400)
if push_ok:
    time.sleep(1); chk("Ändern meldet nichts", pushes(0) == [])

# Anna versiegelt: die Briefe sind offen
s, o = req("PUT", "/review/talk", anna, {"week": week, "thanks": ["dass du mir Suppe gebracht hast", "wie ruhig du warst", "dein Lachen"], "wentWell": "dreimal gekocht", "wish": "ein Abend ohne Handys", "date": "Minigolf und danach Eis", "seal": True})
chk("Anna versiegelt: Bens Brief ist offen", s == 200 and o["mineSealed"] and o["partnerSealed"] and o["partner"]["thanks"] == ["wie du mich beim Umzug aufgefangen hast", "deine Sprachnachricht"] and o["partner"]["date"] == "Thermalbad am Samstag" and o["open"] is False and o["ideas"] == [], o)
if push_ok:
    p = pushes()
    chk("Meldung an Ben: die Briefe sind offen, ohne Text", len(p) == 1 and p[0].get("action") == "open" and "Suppe" not in json.dumps(p), p)
ob = req("GET", "/review/talk", ben)[1]
chk("Ben sieht Annas Brief", ob["partner"]["wish"] == "ein Abend ohne Handys" and len(ob["partner"]["thanks"]) == 3, ob)
chk("nach dem Öffnen nichts mehr ändern (409)", req("PUT", "/review/talk", anna, {"week": week, "thanks": ["x"], "seal": True})[0] == 409)
sa = req("GET", "/streak", anna)[1]; sb = req("GET", "/streak", ben)[1]
chk("zählt für den Streak, für beide", sa["todayMine"] and sa["todayPartner"] and sb["todayMine"], (sa, sb))
rv = req("GET", f"/review/week?week={week}", anna)[1].get("talk", {})
chk("Rückblick: beide Briefe im Gespräch", rv.get("partner", {}).get("wish") == "früher ins Bett" and rv.get("mine", {}).get("date") == "Minigolf und danach Eis", rv)
s, pts = req("GET", "/points", anna)
chk("keine Punkte fürs Danken", s == 200 and all("talk" not in (h.get("reason") or "") for h in pts.get("history", [])), pts.get("history"))

# --- Andere Paare sehen nichts ---
backdate("c")
oc = req("GET", f"/review/talk?week={week}", cara)[1]
chk("anderes Paar: nichts von Anna und Ben", oc["mine"] is None and oc["partner"] is None and not oc["partnerSealed"], oc)

# --- Export ---
s, body = req("POST", "/account/export", ben, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
wt = json.loads(z.read("week-talks.json")) if z and "week-talks.json" in z.namelist() else []
chk("Export: eigener Brief und der der anderen Person", any(x["week"] == week and x["mine"]["wish"] == "früher ins Bett" and x["partner"]["appreciated"][2] == "dein Lachen" for x in wt), wt)
chk("Export: README nennt week-talks.json", z is not None and b"week-talks.json" in z.read("README.txt"))

# --- Konto löschen räumt auf ---
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/review/talk", ben)[0] == 400)
srv.shutdown()
print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
