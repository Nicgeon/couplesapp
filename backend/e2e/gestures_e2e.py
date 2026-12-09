#!/usr/bin/env python3
"""Auf Gesten antworten (Roadmap Punkt 27) gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/gestures_e2e.py (legt Wegwerf-Konten an).
Der Teil „Meldungen“ braucht auf dem Backend PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI)."""
import io, json, os, sys, threading, time, urllib.error, urllib.request, uuid, zipfile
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
    s, r = req("POST", "/auth/register", b={"email": f"ge-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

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
              for t, d in [(anna, "e2e-ge-a"), (ben, "e2e-ge-b")])
TYPES = {"gesture", "partner_daily", "partner_mood"}
def pushes():
    out = [y for y in (json.loads(x) for x in got) if y.get("type") in TYPES]; got.clear(); return out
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
chk("ohne Token 401", req("GET", "/gestures")[0] == 401 and req("PUT", "/mood/help", b={"help": "rest"})[0] == 401)
chk("ohne Partner 400", req("GET", "/gestures", solo)[0] == 400 and req("POST", "/gestures", solo, {"kind": "tell"})[0] == 400)
chk("ohne Partner: Fehlertext englisch", "gestures" in (req("GET", "/gestures", solo, lang="en")[1] or {}).get("error", ""))
s, o = req("GET", "/gestures", anna)
chk("Start: nichts offen", s == 200 and o["toMe"] is None and o["fromMe"] is None, o)

# --- Was gerade hilft ---
chk("ohne Stimmung: 404", req("PUT", "/mood/help", anna, {"help": "rest"})[0] == 404)
req("POST", "/mood", anna, {"mood": "STRESSED"})
req("POST", "/mood", ben, {"mood": "TIRED"})
s, r = req("PUT", "/mood/help", anna, {"help": "sleep"}, lang="en")
chk("unbekannte Hilfe 400, englisch", s == 400 and "helps" in (r or {}).get("error", ""), r)
if push_ok: drain()
s, m = req("PUT", "/mood/help", anna, {"help": "rest"})
chk("Hilfe gesetzt", s == 200 and m["help"] == "rest" and m["mood"] == "STRESSED", m)
chk("Ben sieht sie an der Lampe", req("GET", "/mood/partner", ben)[1].get("help") == "rest")
if push_ok:
    time.sleep(1)
    chk("Hilfe setzen schickt keine Meldung", pushes() == [])
s, m = req("PUT", "/mood/help", anna, {"help": None})
chk("Hilfe zurücknehmen", s == 200 and m.get("help") is None, m)
req("PUT", "/mood/help", anna, {"help": "listen"})
s, m = req("POST", "/mood", anna, {"mood": "ANXIOUS"})
chk("neue Stimmung setzt die Hilfe zurück", s == 200 and m.get("help") is None and req("GET", "/mood/me", anna)[1].get("help") is None, m)

# --- Gesten ---
chk("unbekannte Geste 400", req("POST", "/gestures", anna, {"kind": "hug"})[0] == 400 and req("POST", "/gestures", anna, {})[0] == 400)
s, r = req("POST", "/gestures", anna, {"kind": "kiss"}, lang="en")
chk("Fehlertext Geste englisch", s == 400 and "Unknown gesture" in (r or {}).get("error", ""), r)
if push_ok: drain()
s, o = req("POST", "/gestures", anna, {"kind": "tell"})
tell = (o or {}).get("fromMe") or {}
chk("Anna fragt: Erzähl mir davon", s == 200 and tell.get("kind") == "tell" and tell.get("answer") is None and o["toMe"] is None, o)
s2, _ = req("POST", "/gestures", anna, {"kind": "need"})
chk("gleich noch eine: 429 (Abstand)", s2 == 429)
if push_ok:
    p = wait_for("gesture", "tell")
    hit = next((x for x in p if x.get("action") == "tell"), {})
    chk("Meldung an Ben: nur Art der Geste", hit and set(hit) <= PLAIN, p)
s, o = req("GET", "/gestures", ben)
chk("Ben sieht die offene Geste", s == 200 and (o["toMe"] or {}).get("id") == tell.get("id") and o["fromMe"] is None, o)
chk("Antwort passt nicht zur Geste: 400", req("POST", f"/gestures/{tell['id']}/answer", ben, {"answer": "rest"})[0] == 400)
chk("eigene Geste beantworten: 409", req("POST", f"/gestures/{tell['id']}/answer", anna, {"answer": "thanks"})[0] == 409)
chk("fremdes Paar: 404", req("POST", f"/gestures/{tell['id']}/answer", cem, {"answer": "thanks"})[0] == 404
    and req("POST", f"/gestures/{uuid.uuid4()}/answer", ben, {"answer": "thanks"})[0] == 404
    and req("POST", "/gestures/keine/answer", ben, {"answer": "thanks"})[0] == 404)
s, o = req("POST", f"/gestures/{tell['id']}/answer", ben, {"answer": "tonight"})
chk("Ben antwortet: Heute Abend", s == 200 and o["toMe"] is None, o)
if push_ok:
    p = wait_for("gesture", "answer")
    hit = next((x for x in p if x.get("action") == "answer"), {})
    chk("Meldung an Anna: Schlüssel der Antwort", hit.get("answer") == "tonight" and set(hit) <= PLAIN | {"answer"}, p)
chk("zweite Antwort 409", req("POST", f"/gestures/{tell['id']}/answer", ben, {"answer": "call"})[0] == 409)
fm = req("GET", "/gestures", anna)[1]["fromMe"] or {}
chk("Anna sieht die Antwort", fm.get("answer") == "tonight" and fm.get("answeredAt"), fm)
chk("fremdes Paar sieht nichts", req("GET", "/gestures", cara)[1] == {"toMe": None, "fromMe": None})

time.sleep(5.2)
s, o = req("POST", "/gestures", anna, {"kind": "need"})
need = o["fromMe"]
s, o = req("POST", f"/gestures/{need['id']}/answer", ben, {"answer": "rest"})
chk("Brauchst du was? Ruhe", s == 200)
chk("Ruhe steht gleich an Bens Lampe", req("GET", "/mood/partner", anna)[1].get("help") == "rest")
time.sleep(5.2)
_, o = req("POST", "/gestures", anna, {"kind": "need"})
req("POST", f"/gestures/{o['fromMe']['id']}/answer", ben, {"answer": "fine"})
chk("Alles gut, danke ändert die Lampe nicht", req("GET", "/mood/me", ben)[1].get("help") == "rest")

# Gesten zählen nicht für den Streak und erscheinen nicht in der Zeitleiste
_, o = req("POST", "/gestures", cara, {"kind": "need"})
req("POST", f"/gestures/{o['fromMe']['id']}/answer", cem, {"answer": "listen"})
chk("Gesten zählen nicht für den Streak", (req("GET", "/streak", cara)[1] or {}).get("todayMine") is False
    and (req("GET", "/streak", cem)[1] or {}).get("todayMine") is False)
mo = req("GET", "/moments", cara)[1]
chk("keine Momente aus Gesten", not any("gesture" in m.get("kind", "") for m in mo.get("items", [])), mo)

# --- Reaktionen auf die Frage des Tages ---
s, q = req("GET", "/daily", anna)
chk("Frage des Tages ohne Reaktionen", s == 200 and q.get("myReaction") is None and q.get("partnerReaction") is None, q)
chk("Reagieren vor den Antworten: 409", req("PUT", "/daily/reaction", anna, {"reaction": "heart"})[0] == 409)
req("PUT", "/daily/answer", anna, {"text": "Ein Stoffhase mit nur einem Ohr."})
s, r = req("PUT", "/daily/reaction", anna, {"reaction": "heart"}, lang="en")
chk("Reagieren, bevor Ben geantwortet hat: 409, englisch", s == 409 and "both answered" in (r or {}).get("error", ""), r)
req("PUT", "/daily/answer", ben, {"text": "Mein roter Feuerwehrwagen."})
chk("unbekannte Reaktion 400", req("PUT", "/daily/reaction", anna, {"reaction": "like"})[0] == 400)
chk("ungültiger Tag 400, fehlender Tag 404", req("PUT", "/daily/reaction", anna, {"reaction": "heart", "day": "gestern"})[0] == 400
    and req("PUT", "/daily/reaction", anna, {"reaction": "heart", "day": "2001-01-01"})[0] == 404)
if push_ok: drain()
s, q = req("PUT", "/daily/reaction", anna, {"reaction": "more"})
chk("Anna reagiert: Erzähl mehr", s == 200 and q["myReaction"] == "more" and q["partnerReaction"] is None, q)
q2 = req("GET", "/daily", ben)[1]
chk("Ben sieht die Reaktion an seiner Antwort", q2["partnerReaction"] == "more" and q2["myReaction"] is None, q2)
if push_ok:
    p = wait_for("partner_daily", "reaction")
    hit = next((x for x in p if x.get("action") == "reaction"), {})
    chk("Meldung an Ben: Schlüssel der Reaktion", hit.get("reaction") == "more" and set(hit) <= PLAIN | {"reaction"}, p)
s, q = req("PUT", "/daily/reaction", anna, {"reaction": "heart"})
chk("Reaktion ersetzen", s == 200 and q["myReaction"] == "heart", q)
if push_ok: drain()
s, q = req("PUT", "/daily/reaction", anna, {"reaction": None})
chk("Reaktion zurücknehmen", s == 200 and q["myReaction"] is None, q)
if push_ok:
    time.sleep(1)
    chk("Zurücknehmen bleibt still", not any(x.get("action") == "reaction" for x in pushes()))
req("PUT", "/daily/reaction", anna, {"reaction": "new"})
req("PUT", "/daily/reaction", ben, {"reaction": "heart"})
q = req("GET", "/daily", anna)[1]
chk("beide Seiten", q["myReaction"] == "new" and q["partnerReaction"] == "heart", q)

# --- Export ---
s, body = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
gj = json.loads(z.read("gestures.json")) if z and "gestures.json" in z.namelist() else []
chk("Export: Gesten als Sätze", any(g["by"] == "me" and g["gesture"] == "Erzähl mir davon" and g["answer"] == "Heute Abend" for g in gj)
    and any(g["gesture"] == "Brauchst du was?" and g["answer"] == "Ruhe" for g in gj), gj)
mj = json.loads(z.read("moods.json")) if z else {}
chk("Export: was bei Ben hilft", (mj.get("current", {}).get("partner") or {}).get("helps") == "Ruhe", mj.get("current"))
dj = json.loads(z.read("daily-questions.json")) if z else []
chk("Export: Reaktionen bei der Frage", any(d.get("myReaction") == "Das wusste ich nicht" and d.get("partnerReaction") == "Herz" for d in dj), dj[:1])
chk("Export: README nennt gestures.json", z is not None and b"gestures.json" in z.read("README.txt"))
s, body = req("POST", "/account/export", cem, {"password": PW, "photos": False}, raw=True, lang="en")
z2 = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
gj2 = json.loads(z2.read("gestures.json")) if z2 else []
chk("Export englisch", any(g["gesture"] == "Do you need anything?" and g["answer"] == "Listening" and g["by"] != "me" for g in gj2), gj2)

# --- Konto löschen räumt auf ---
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/gestures", ben)[0] == 400)
srv.shutdown()
print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
