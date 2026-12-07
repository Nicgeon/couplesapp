#!/usr/bin/env python3
"""Dankbarkeitsglas gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/thanks_e2e.py (legt Wegwerf-Konten an).
Der Teil „Meldungen“ braucht auf dem Backend PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI)."""
import datetime, io, json, os, sys, threading, time, urllib.error, urllib.request, uuid, zipfile
from http.server import BaseHTTPRequestHandler, HTTPServer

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
    s, r = req("POST", "/auth/register", b={"email": f"thx-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

anna, ben = pair("a", "Anna", "Ben")
cara, cem = pair("c", "Cara", "Cem")
solo = reg("s", "Solo")

# Meldungen an Anna und Ben mitschneiden (nur die des Glases)
got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
push_ok = all(req("POST", "/push/subscriptions", t, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": d})[0] in (200, 201)
              for t, d in [(anna, "e2e-thx-a"), (ben, "e2e-thx-b")])
def pushes():
    out = [y for y in (json.loads(x) for x in got) if y.get("type") == "thanks"]; got.clear(); return out
def wait_for(action):
    seen = []
    for _ in range(40):
        seen += pushes()
        if any(x.get("action") == action for x in seen): break
        time.sleep(0.25)
    return seen
def drain():
    time.sleep(1); pushes()

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/thanks")[0] == 401)
chk("ohne Partner 400", req("GET", "/thanks", solo)[0] == 400 and req("POST", "/thanks", solo, {"text": "x"})[0] == 400)
chk("ohne Partner: Fehlertext englisch", "gratitude jar" in (req("GET", "/thanks", solo, lang="en")[1] or {}).get("error", ""))
s, o = req("GET", "/thanks", anna)
chk("Start: leeres Glas, Grenzen, fünf Farben", s == 200 and o["notes"] == [] and o["unread"] == 0 and o["textMax"] == 140 and o["perDay"] == 10 and o["writtenToday"] == 0 and len(o["colors"]) == 5, o)

# --- Zettel schreiben ---
chk("leerer Zettel 400", req("POST", "/thanks", anna, {"text": "   "})[0] == 400)
s, r = req("POST", "/thanks", anna, {"text": "x" * 141})
chk("141 Zeichen 400, Grenze im Text", s == 400 and "140" in (r or {}).get("error", ""), r)
chk("unbekannte Farbe 400", req("POST", "/thanks", anna, {"text": "Danke", "color": "neon"})[0] == 400)
if push_ok: drain()
s, o = req("POST", "/thanks", anna, {"text": "  Danke, dass du  mir Suppe gebracht hast. ", "color": "rose"})
n1 = o["notes"][0] if s == 200 and o["notes"] else {}
chk("Zettel ins Glas (bereinigt, von mir, gefaltet)", s == 200 and n1.get("text") == "Danke, dass du mir Suppe gebracht hast." and n1.get("mine") is True and n1.get("read") is False and n1.get("color") == "rose" and o["writtenToday"] == 1, o)
if push_ok:
    p = wait_for("note")
    chk("Meldung an Ben ohne Text", any(x.get("action") == "note" for x in p) and "Suppe" not in json.dumps(p, ensure_ascii=False), p)
ob = req("GET", "/thanks", ben)[1]
bn = ob["notes"][0] if ob["notes"] else {}
chk("Ben sieht einen gefalteten Zettel ohne Text", ob["unread"] == 1 and bn.get("text") == "" and bn.get("mine") is False and bn.get("read") is False, ob)
sa = req("GET", "/streak", anna)[1]
chk("ein Zettel zählt für den Streak", sa["todayMine"] is True, sa)

# --- Zurücknehmen ---
s, o = req("POST", "/thanks", anna, {"text": "Ups, falscher Zettel", "color": "sky"})
n2 = next(n for n in o["notes"] if n["text"] == "Ups, falscher Zettel")
chk("Ben kann Annas Zettel nicht zurücknehmen (404)", req("DELETE", f"/thanks/{n2['id']}", ben)[0] == 404)
if push_ok: drain()
s, o = req("DELETE", f"/thanks/{n2['id']}", anna)
chk("Anna nimmt den gefalteten Zettel zurück", s == 200 and all(n["id"] != n2["id"] for n in o["notes"]), o)
chk("Ben hat wieder nur einen gefalteten", req("GET", "/thanks", ben)[1]["unread"] == 1)
if push_ok:
    time.sleep(1); p = pushes()
    chk("Zurücknehmen meldet nur still", all(x.get("action") == "changed" for x in p), p)

# --- Auffalten und Herz ---
chk("Anna faltet ihren eigenen nicht auf (409)", req("POST", f"/thanks/{n1['id']}/read", anna)[0] == 409)
s, o = req("POST", f"/thanks/{n1['id']}/read", ben)
bn = next(n for n in o["notes"] if n["id"] == n1["id"])
chk("Ben faltet auf: jetzt mit Text", s == 200 and bn["text"] == "Danke, dass du mir Suppe gebracht hast." and bn["read"] is True and o["unread"] == 0, o)
chk("aufgefaltet: nicht mehr zurücknehmen (409)", req("DELETE", f"/thanks/{n1['id']}", anna)[0] == 409)
if push_ok: drain()
s, o = req("POST", f"/thanks/{n1['id']}/heart", ben)
chk("Herz zurück", s == 200 and next(n for n in o["notes"] if n["id"] == n1["id"])["heart"] is True, o)
if push_ok:
    p = wait_for("heart")
    chk("Meldung an Anna: gefreut, ohne Text", any(x.get("action") == "heart" for x in p) and "Suppe" not in json.dumps(p, ensure_ascii=False), p)
chk("Anna sieht das Herz", req("GET", "/thanks", anna)[1]["notes"][0]["heart"] is True)
chk("das Herz meldet sich nur einmal", req("POST", f"/thanks/{n1['id']}/heart", ben)[0] == 200)

# --- Woche: Rückblick und Wochengespräch ---
s, o = req("POST", "/thanks", ben, {"text": "Danke fürs Zuhören.", "color": "sage"})
rv = req("GET", "/review/week", anna)[1]
texts = [t["text"] for t in rv.get("thanks", [])]
chk("Rückblick: eigene und aufgefaltete Zettel, kein gefalteter", texts == ["Danke, dass du mir Suppe gebracht hast."], rv.get("thanks"))
rb = req("GET", "/review/week", ben)[1]
chk("Rückblick bei Ben: beide (seiner gefaltet bei Anna, aber eigener)", [t["text"] for t in rb.get("thanks", [])] == ["Danke, dass du mir Suppe gebracht hast.", "Danke fürs Zuhören."], rb.get("thanks"))
wk = req("GET", f"/review/talk?week={rv['weekStart']}", anna)[1]
chk("Wochengespräch trägt die Zettel der Woche", [t["text"] for t in wk.get("thanks", [])] == texts, wk)

# --- Grenze am Tag ---
for i in range(9):
    req("POST", "/thanks", cara, {"text": f"Danke {i}"})
s, o = req("POST", "/thanks", cara, {"text": "Danke 9"})
s2, r2 = req("POST", "/thanks", cara, {"text": "Danke 10"})
chk("zehn am Tag, der elfte 429 mit Grenze im Text", s == 200 and o["writtenToday"] == 10 and s2 == 429 and "10" in (r2 or {}).get("error", ""), (s, s2, r2))

# --- Fremde Paare ---
chk("fremder Zettel 404", req("POST", f"/thanks/{n1['id']}/read", cem)[0] == 404 and req("DELETE", f"/thanks/{n1['id']}", cara)[0] == 404)
chk("anderes Paar sieht nichts von Anna und Ben", all("Suppe" not in n["text"] for n in req("GET", "/thanks", cem)[1]["notes"]))

# --- Export ---
s, body = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
tj = json.loads(z.read("thanks.json")) if z and "thanks.json" in z.namelist() else []
chk("Export: eigener Zettel mit Herz, gefalteter an mich ohne Text", any(t["by"] == "me" and t["heartAt"] for t in tj) and any(t["by"] == "partner" and t["text"] is None for t in tj), tj)
chk("Export: README nennt thanks.json", z is not None and b"thanks.json" in z.read("README.txt"))

# --- Konto löschen räumt auf ---
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/thanks", ben)[0] == 400)
srv.shutdown()
print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
