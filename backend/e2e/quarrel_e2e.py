#!/usr/bin/env python3
"""„Wenn’s knirscht“ gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/quarrel_e2e.py (legt Wegwerf-Konten an).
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
    s, r = req("POST", "/auth/register", b={"email": f"qu-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

def ts(s): return datetime.datetime.fromisoformat(s.replace("Z", "+00:00"))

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
              for t, d in [(anna, "e2e-qu-a"), (ben, "e2e-qu-b")])
def pushes():
    out = [y for y in (json.loads(x) for x in got) if y.get("type") == "quarrel"]; got.clear(); return out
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
chk("ohne Token 401", req("GET", "/quarrel")[0] == 401)
chk("ohne Partner 400", req("GET", "/quarrel", solo)[0] == 400 and req("POST", "/quarrel/pause", solo, {"minutes": 20})[0] == 400
    and req("POST", "/quarrel/reconcile", solo, {"text": "x"})[0] == 400)
chk("ohne Partner: Fehlertext englisch", "quarrel" in (req("GET", "/quarrel", solo, lang="en")[1] or {}).get("error", ""))
s, o = req("GET", "/quarrel", anna)
chk("Start: leer, Grenzen", s == 200 and o["myPause"] is None and o["partnerPause"] is None and o["notes"] == [] and o["waiting"] == 0
    and o["textMax"] == 300 and o["perDay"] == 10 and o["minutes"] == [20, 25, 30] and o["replies"] == ["yes", "later", "thanks"], o)

# --- Auszeit ---
for m in (0, 15, 45, -20):
    chk(f"Auszeit {m} Minuten 400", req("POST", "/quarrel/pause", anna, {"minutes": m})[0] == 400)
s, r = req("POST", "/quarrel/pause", anna, {"minutes": 15}, lang="en")
chk("Fehlertext Auszeit englisch", s == 400 and "20, 25 or 30" in (r or {}).get("error", ""), r)
if push_ok: drain()
s, o = req("POST", "/quarrel/pause", anna, {"minutes": 25})
mp = (o or {}).get("myPause") or {}
chk("Auszeit genommen: meine, 25 Minuten", s == 200 and mp.get("mine") is True and mp.get("minutes") == 25
    and abs((ts(mp["endsAt"]) - ts(mp["startedAt"])).total_seconds() - 25 * 60) < 2, o)
if push_ok:
    p = wait_for("pause")
    hit = next((x for x in p if x.get("action") == "pause"), {})
    chk("Meldung an Ben: Auszeit mit Minuten, kein Text", hit.get("minutes") == "25" and set(hit) <= {"type", "action", "minutes", "name", "from", "ts", "v"}, p)
s, o = req("GET", "/quarrel", ben)
pp = (o or {}).get("partnerPause") or {}
chk("Ben sieht Annas Auszeit", s == 200 and pp.get("mine") is False and pp.get("minutes") == 25 and o["myPause"] is None, o)
chk("fremdes Paar sieht nichts", req("GET", "/quarrel", cara)[1]["partnerPause"] is None)

# früher zurück
s, o = req("DELETE", "/quarrel/pause", anna)
chk("Auszeit früher beendet", s == 200 and o["myPause"] is None, o)
if push_ok:
    p = wait_for("back")
    chk("Meldung an Ben: wieder bereit", any(x.get("action") == "back" for x in p), p)
chk("Ben sieht keine Auszeit mehr", req("GET", "/quarrel", ben)[1]["partnerPause"] is None)
if push_ok: drain()
s, o = req("DELETE", "/quarrel/pause", anna)
time.sleep(1)
chk("ohne laufende Auszeit: keine Meldung", s == 200 and not any(x.get("action") == "back" for x in pushes()))

# --- Versöhnen ---
chk("leerer Satz 400", req("POST", "/quarrel/reconcile", anna, {"text": "   "})[0] == 400)
s, r = req("POST", "/quarrel/reconcile", anna, {"text": "x" * 301})
chk("301 Zeichen 400, Grenze im Text", s == 400 and "300" in (r or {}).get("error", ""), r)
if push_ok: drain()
SATZ = "Es tut mir leid, dass ich laut geworden bin. Können wir nochmal reden?"
s, o = req("POST", "/quarrel/reconcile", anna, {"text": "  " + SATZ + "  "})
n1 = (o or {}).get("notes", [{}])[0] if s == 200 and o.get("notes") else {}
chk("Satz geschickt (bereinigt, von mir, ungelesen)", s == 200 and n1.get("text") == SATZ and n1.get("mine") is True and n1.get("read") is False
    and n1.get("reply") is None and o["sentToday"] == 1 and o["waiting"] == 0, o)
if push_ok:
    p = wait_for("hand")
    chk("Meldung an Ben: Hand, ohne Text", any(x.get("action") == "hand" for x in p) and "laut" not in json.dumps(p, ensure_ascii=False), p)
s, o = req("GET", "/quarrel", ben)
bn = (o or {}).get("notes", [{}])[0] if s == 200 and o.get("notes") else {}
chk("Ben sieht den Satz, wartet auf Antwort", bn.get("text") == SATZ and bn.get("mine") is False and o["waiting"] == 1, o)
nid = n1.get("id", "x")

chk("eigenen Satz lesen 409", req("POST", f"/quarrel/reconcile/{nid}/read", anna)[0] == 409)
chk("auf eigenen Satz antworten 409", req("POST", f"/quarrel/reconcile/{nid}/reply", anna, {"reply": "yes"})[0] == 409)
if push_ok: drain()
s, o = req("POST", f"/quarrel/reconcile/{nid}/read", ben)
chk("Ben hat gelesen", s == 200 and o["notes"][0]["read"] is True, o)
if push_ok:
    p = wait_for("changed")
    chk("stille Meldung an Anna", any(x.get("action") == "changed" for x in p), p)
chk("Anna sieht: gelesen", req("GET", "/quarrel", anna)[1]["notes"][0]["read"] is True)
chk("unbekannte Antwort 400", req("POST", f"/quarrel/reconcile/{nid}/reply", ben, {"reply": "no"})[0] == 400
    and req("POST", f"/quarrel/reconcile/{nid}/reply", ben, {})[0] == 400)
if push_ok: drain()
s, o = req("POST", f"/quarrel/reconcile/{nid}/reply", ben, {"reply": "later"})
chk("Ben antwortet: braucht noch etwas", s == 200 and o["notes"][0]["reply"] == "later" and o["notes"][0]["replyAt"] and o["waiting"] == 0, o)
if push_ok:
    p = wait_for("reply")
    hit = next((x for x in p if x.get("action") == "reply"), {})
    chk("Meldung an Anna: Schlüssel der Antwort", hit.get("reply") == "later", p)
chk("zweite Antwort 409", req("POST", f"/quarrel/reconcile/{nid}/reply", ben, {"reply": "yes"})[0] == 409)
chk("unbekannter Satz 404", req("POST", f"/quarrel/reconcile/{uuid.uuid4()}/reply", ben, {"reply": "yes"})[0] == 404
    and req("POST", "/quarrel/reconcile/kein-satz/read", ben)[0] == 404)
chk("fremdes Paar: 404", req("POST", f"/quarrel/reconcile/{nid}/read", cem)[0] == 404
    and req("POST", f"/quarrel/reconcile/{nid}/reply", cem, {"reply": "yes"})[0] == 404)
chk("fremdes Paar sieht keine Sätze", req("GET", "/quarrel", cara)[1]["notes"] == [])

# Antwort ohne vorheriges Lesen markiert gelesen
s, o = req("POST", "/quarrel/reconcile", ben, {"text": "Mir auch. Danke, dass du den ersten Schritt machst."})
n2 = o["notes"][0]["id"]
s, o = req("POST", f"/quarrel/reconcile/{n2}/reply", anna, {"reply": "thanks"})
chk("Antwort ohne Lesen: gilt als gelesen", s == 200 and o["notes"][0]["read"] is True and o["notes"][0]["reply"] == "thanks", o)

# --- Grenze am Tag ---
for i in range(9):
    req("POST", "/quarrel/reconcile", cara, {"text": f"Satz {i}"})
s, o = req("POST", "/quarrel/reconcile", cara, {"text": "Satz 9"})
s2, r2 = req("POST", "/quarrel/reconcile", cara, {"text": "Satz 10"})
chk("zehn am Tag, der elfte 429 mit Grenze im Text", s == 200 and o["sentToday"] == 10 and s2 == 429 and "10" in (r2 or {}).get("error", ""), (s, s2, r2))
s3, r3 = req("POST", "/quarrel/reconcile", cara, {"text": "Satz 11"}, lang="en")
chk("Grenze englisch", s3 == 429 and "10 messages today" in (r3 or {}).get("error", ""), r3)

# --- nichts im Rückblick, in der Zeitleiste ---
mo = req("GET", "/moments", ben)[1]
chk("keine Momente aus der Streithilfe", not any("quarrel" in m.get("kind", "") or "reconcile" in m.get("kind", "") or SATZ == m.get("text") for m in mo.get("items", [])), mo)
chk("Streithilfe zählt nicht für den Streak", (req("GET", "/streak", cara)[1] or {}).get("todayMine") is False)

# --- Export ---
s, body = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
rj = json.loads(z.read("reconcile.json")) if z and "reconcile.json" in z.namelist() else []
chk("Export: Sätze beider mit Antwort als Satz", any(r["by"] == "me" and r["text"] == SATZ and r["reply"] == "Ich brauche noch ein bisschen" for r in rj)
    and any(r["by"] != "me" and r["reply"] == "Danke, dass du das sagst" for r in rj), rj)
chk("Export: README nennt reconcile.json", z is not None and b"reconcile.json" in z.read("README.txt"))

# --- Konto löschen räumt auf ---
req("POST", "/quarrel/pause", ben, {"minutes": 20})
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/quarrel", ben)[0] == 400)
srv.shutdown()
print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
