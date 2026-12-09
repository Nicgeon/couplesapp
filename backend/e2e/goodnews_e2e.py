#!/usr/bin/env python3
"""Gute Nachrichten gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/goodnews_e2e.py (legt Wegwerf-Konten an).
Der Teil „Meldungen“ braucht auf dem Backend PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI)."""
import datetime, io, json, os, struct, sys, threading, time, urllib.error, urllib.request, uuid, zipfile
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
    s, r = req("POST", "/auth/register", b={"email": f"gn-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b


def raw_post(p, t, data, ctype="video/mp4"):
    h = {"Accept": "application/json", "Content-Type": ctype, "Authorization": "Bearer " + t, **IP}
    r = urllib.request.Request(BASE + p, data=data, method="POST", headers=h)
    try:
        with urllib.request.urlopen(r, timeout=60) as x: return x.status, json.loads(x.read() or b"null")
    except urllib.error.HTTPError as e:
        b = e.read()
        try: return e.code, json.loads(b or b"null")
        except Exception: return e.code, None

def box(kind, body): return struct.pack(">I", 8 + len(body)) + kind.encode() + body
def mp4(ms, payload=4000):
    mvhd = box("mvhd", struct.pack(">IIIII", 0, 0, 0, 1000, ms) + bytes(80))
    return box("ftyp", b"isom\x00\x00\x02\x00isomiso2mp41") + box("moov", mvhd) + box("mdat", os.urandom(payload))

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
              for t, d in [(anna, "e2e-gn-a"), (ben, "e2e-gn-b")])
def pushes():
    out = [y for y in (json.loads(x) for x in got) if y.get("type") == "good_news"]; got.clear(); return out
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
chk("ohne Token 401", req("GET", "/goodnews")[0] == 401)
chk("ohne Partner 400", req("GET", "/goodnews", solo)[0] == 400 and req("POST", "/goodnews", solo, {"text": "x"})[0] == 400)
chk("ohne Partner: Fehlertext englisch", "good news" in (req("GET", "/goodnews", solo, lang="en")[1] or {}).get("error", ""))
s, o = req("GET", "/goodnews", anna)
chk("Start: leer, Grenzen", s == 200 and o["items"] == [] and o["unread"] == 0 and o["textMax"] == 200 and o["replyMax"] == 300 and o["perDay"] == 10 and o["videoMaxSeconds"] == 20, o)

# --- Teilen ---
chk("leere Nachricht 400", req("POST", "/goodnews", anna, {"text": "  "})[0] == 400)
s, r = req("POST", "/goodnews", anna, {"text": "x" * 201})
chk("201 Zeichen 400, Grenze im Text", s == 400 and "200" in (r or {}).get("error", ""), r)
chk("unbekannte Stimmung 400", req("POST", "/goodnews", anna, {"text": "Juhu", "mood": "NEON"})[0] == 400)
if push_ok: drain()
s, o = req("POST", "/goodnews", anna, {"text": "  Ich hab die  Prüfung bestanden! ", "mood": "PROUD"})
n1 = o["items"][0] if s == 200 and o["items"] else {}
chk("Nachricht geteilt (bereinigt, von mir, Stimmung)", s == 200 and n1.get("text") == "Ich hab die Prüfung bestanden!" and n1.get("mine") is True and n1.get("mood") == "PROUD" and n1.get("video") is None and o["sentToday"] == 1, o)
if push_ok:
    p = wait_for("new")
    chk("Meldung an Ben ohne Text", any(x.get("action") == "new" for x in p) and "Prüfung" not in json.dumps(p, ensure_ascii=False), p)
ob = req("GET", "/goodnews", ben)[1]
chk("Ben sieht sie, ungelesen und unbeantwortet", ob["unread"] == 1 and ob["unanswered"] == 1 and ob["items"][0]["mine"] is False and ob["items"][0]["text"] == "Ich hab die Prüfung bestanden!", ob)
chk("teilen zählt für den Streak", req("GET", "/streak", anna)[1]["todayMine"] is True)

# --- Öffnen und Antworten ---
if push_ok: drain()
s, o = req("POST", f"/goodnews/{n1['id']}/read", ben)
chk("Ben öffnet: gelesen", s == 200 and o["unread"] == 0 and o["unanswered"] == 1, o)
if push_ok:
    time.sleep(1); p = pushes()
    chk("Öffnen meldet nur still", all(x.get("action") == "changed" for x in p), p)
chk("Anna antwortet nicht auf die eigene (409)", req("POST", f"/goodnews/{n1['id']}/reply", anna, {"text": "Ich"})[0] == 409)
s, r = req("POST", f"/goodnews/{n1['id']}/reply", ben, {"text": "x" * 301})
chk("Antwort über 300 Zeichen 400", s == 400 and "300" in (r or {}).get("error", ""), r)
s, o = req("POST", f"/goodnews/{n1['id']}/reply", ben, {"text": "Wie feiern wir das?"})
chk("Ben antwortet", s == 200 and o["items"][0]["reply"] == "Wie feiern wir das?" and o["unanswered"] == 0, o)
if push_ok:
    p = wait_for("reply")
    chk("Meldung an Anna: geantwortet, ohne Text", any(x.get("action") == "reply" for x in p) and "feiern" not in json.dumps(p, ensure_ascii=False), p)
chk("nur eine Antwort (409)", req("POST", f"/goodnews/{n1['id']}/reply", ben, {"text": "Noch was"})[0] == 409)
chk("Anna sieht die Antwort", req("GET", "/goodnews", anna)[1]["items"][0]["reply"] == "Wie feiern wir das?")
chk("antworten zählt für den Streak", req("GET", "/streak", ben)[1]["todayMine"] is True)

# --- Video als Story ---
s, r = raw_post("/goodnews/video", anna, b"kein video")
chk("kein MP4: 400", s == 400, r)
s, r = raw_post("/goodnews/video", anna, mp4(21000))
chk("21 Sekunden: 400 mit Grenze", s == 400 and "20" in (r or {}).get("error", ""), r)
clip = mp4(12000, 20000)
s, r = raw_post("/goodnews/video", anna, clip)
vid = (r or {}).get("videoId")
chk("Video hochgeladen", s == 200 and vid, r)
chk("fremdes Video nicht nutzbar (404)", req("POST", "/goodnews", ben, {"text": "Meins!", "videoId": vid})[0] == 404)
s, o = req("POST", "/goodnews", anna, {"text": "Schau mal, der erste Schnee!", "mood": "EXCITED", "videoId": vid})
n2 = o["items"][0] if s == 200 else {}
chk("Nachricht mit Video", s == 200 and n2.get("id") == vid and (n2.get("video") or {}).get("bytes") == len(clip) and n2["video"].get("expiresAt"), o)
chk("Video nur einmal anhängen (404)", req("POST", "/goodnews", anna, {"text": "Nochmal", "videoId": vid})[0] == 404)
s, data = req("GET", f"/goodnews/{vid}/video", ben, raw=True)
chk("Ben lädt das Video (gleiche Bytes)", s == 200 and data == clip, s)
s, data = req("GET", f"/goodnews/{vid}/video", anna, raw=True)
chk("Anna lädt ihr Video", s == 200 and data == clip, s)
chk("fremdes Paar: 404", req("GET", f"/goodnews/{vid}/video", cem, raw=True)[0] == 404)
chk("ohne Video: 410", req("GET", f"/goodnews/{n1['id']}/video", ben, raw=True)[0] == 410)

# --- Zeitleiste ---
mo = req("GET", "/moments", ben)[1]
gn = [m for m in mo["items"] if m["kind"] == "good_news"]
first = next((m for m in gn if m.get("text") == "Ich hab die Prüfung bestanden!"), {})
chk("Momente: gute Nachrichten mit Antwort", len(gn) == 2 and first.get("askedBy") == "partner" and first.get("myAnswer") == "Wie feiern wir das?" and first.get("code") == "PROUD", gn)

# --- Grenze am Tag ---
for i in range(9):
    req("POST", "/goodnews", cara, {"text": f"Juhu {i}"})
s, o = req("POST", "/goodnews", cara, {"text": "Juhu 9"})
s2, r2 = req("POST", "/goodnews", cara, {"text": "Juhu 10"})
chk("zehn am Tag, die elfte 429 mit Grenze im Text", s == 200 and o["sentToday"] == 10 and s2 == 429 and "10" in (r2 or {}).get("error", ""), (s, s2, r2))

# --- Fremde Paare ---
chk("fremde Nachricht 404", req("POST", f"/goodnews/{n1['id']}/reply", cem, {"text": "Hallo"})[0] == 404 and req("POST", f"/goodnews/{n1['id']}/read", cara)[0] == 404)

# --- Export ---
s, body = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
gj = json.loads(z.read("good-news.json")) if z and "good-news.json" in z.namelist() else []
chk("Export: Nachrichten mit Antwort und Hinweis aufs Video", any(g["by"] == "me" and g["reply"] == "Wie feiern wir das?" for g in gj) and any(g["videoUntil"] for g in gj), gj)
chk("Export: README nennt good-news.json", z is not None and b"good-news.json" in z.read("README.txt"))

# --- Konto löschen räumt auf ---
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/goodnews", ben)[0] == 400)
srv.shutdown()
print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
