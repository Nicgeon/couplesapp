#!/usr/bin/env python3
"""Spitznamen gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/nickname_e2e.py (legt Wegwerf-Konten an).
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
            body = x.read()
            return x.status, (body if raw else json.loads(body or b"null"))
    except urllib.error.HTTPError as e:
        body = e.read()
        if raw: return e.code, body
        try: return e.code, json.loads(body or b"null")
        except Exception: return e.code, None

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)

def reg(tag, name):
    s, r = req("POST", "/auth/register", b={"email": f"nick-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

a, b = pair("a", "Anna", "Ben")
solo = reg("s", "Solo")

# --- Zugriff ---
chk("ohne Token 401", req("PUT", "/pairing/nickname", b={"nickname": "X"})[0] == 401)
chk("ohne Partner 404", req("PUT", "/pairing/nickname", solo, {"nickname": "X"})[0] == 404)

# --- setzen, nur die vergebende Person sieht ihn ---
s, r = req("GET", "/pairing/me", a); chk("anfangs kein Spitzname", s == 200 and r.get("nickname") is None, r)
s, r = req("PUT", "/pairing/nickname", a, {"nickname": "  Bärchen  "})
chk("setzen: 200 und getrimmt", s == 200 and r["nickname"] == "Bärchen" and r["displayName"] == "Ben", (s, r))
chk("Anna sieht ihn in /pairing/me", req("GET", "/pairing/me", a)[1].get("nickname") == "Bärchen")
chk("Ben sieht ihn nie", req("GET", "/pairing/me", b)[1].get("nickname") is None)
chk("Bens Antwort verrät ihn nicht", "Bärchen" not in json.dumps(req("GET", "/pairing/me", b)[1]))
s, r = req("PUT", "/pairing/nickname", b, {"nickname": "Schatz"})
chk("Ben vergibt seinen eigenen, unabhängig", s == 200 and r["nickname"] == "Schatz" and req("GET", "/pairing/me", a)[1]["nickname"] == "Bärchen")

# --- Eingaben ---
s, r = req("PUT", "/pairing/nickname", a, {"nickname": "x" * 25}); chk("25 Zeichen: 400", s == 400, (s, r))
s, r = req("PUT", "/pairing/nickname", a, {"nickname": "x" * 25}, lang="en"); chk("Fehlertext englisch", s == 400 and "nickname" in (r or {}).get("error", "").lower(), r)
s, r = req("PUT", "/pairing/nickname", a, {"nickname": "💜" * 24}); chk("24 Emojis sind erlaubt", s == 200 and r["nickname"] == "💜" * 24, (s, r))
s, r = req("PUT", "/pairing/nickname", a, {"nickname": "Kleine\n\tMaus\u0000"}); chk("Zeilenumbruch wird Leerzeichen, Steuerzeichen fallen weg", s == 200 and r["nickname"] == "Kleine Maus", r)
s, r = req("PUT", "/pairing/nickname", a, {"nickname": "Bärchen"}); chk("wieder auf Bärchen", s == 200 and r["nickname"] == "Bärchen")
s, r = req("PUT", "/pairing/nickname", a, {"nickname": "   "}); chk("nur Leerraum entfernt ihn", s == 200 and r["nickname"] is None, r)
req("PUT", "/pairing/nickname", a, {"nickname": "Bärchen"})
s, r = req("PUT", "/pairing/nickname", a, {}); chk("ohne Feld entfernt ihn", s == 200 and r["nickname"] is None, r)
req("PUT", "/pairing/nickname", a, {"nickname": "Bärchen"})

# --- Export: nur der selbst vergebene Name ---
s, body = req("POST", "/account/export", a, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
cp = json.loads(z.read("couple.json")) if z else {}
chk("Export A enthält Bärchen", z is not None and cp.get("partner", {}).get("nickname") == "Bärchen", (s, cp))
s, body = req("POST", "/account/export", b, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
chk("Export B enthält Annas Spitznamen für ihn nicht", z is not None and all(b"B\xc3\xa4rchen" not in z.read(n) for n in z.namelist()), s)
chk("Export B enthält seinen eigenen (Schatz)", z is not None and json.loads(z.read("couple.json"))["partner"]["nickname"] == "Schatz")

# --- Meldungen: ohne Schlüsselsatz (Klartext) steht nie ein Name in der Nutzlast ---
got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
s, r = req("POST", "/push/subscriptions", b, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": "e2e-plain"})
if s != 200 and s != 201:
    print(f"HINWEIS Push-Registrierung nicht möglich ({s}); PUSH_ALLOW_HTTP und PUSH_ALLOW_PRIVATE setzen, um die Meldungen zu prüfen")
else:
    req("POST", "/mood", a, {"mood": "SAFE"})
    for _ in range(40):
        if got: break
        time.sleep(0.25)
    chk("Meldung an Ben kam an", len(got) >= 1, got)
    p = json.loads(got[0]) if got else {}
    chk("Klartext-Zustellweg: Typ ja, Name und Gefühl nein", p.get("type") == "partner_mood" and "name" not in p and "mood" not in p and "Anna" not in got[0] and "SAFE" not in got[0], got)
srv.shutdown()

# --- Trennen räumt auf: nach neuem Paar kein alter Spitzname ---
req("POST", "/pairing/unpair", a)
c = reg("c", "Carla")
_, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", c, {"code": inv["code"]})
chk("neues Paar: kein alter Spitzname", req("GET", "/pairing/me", a)[1].get("nickname") is None)
req("POST", "/pairing/unpair", a)
_, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
chk("wieder mit Ben: der alte Spitzname ist nach dem Trennen weg", req("GET", "/pairing/me", a)[1].get("nickname") is None and req("GET", "/pairing/me", b)[1].get("nickname") is None)

# --- Kontolöschung ---
req("PUT", "/pairing/nickname", b, {"nickname": "Löschmich"})
s, _ = req("POST", "/account/delete", b, {"password": PW}); chk("Konto löschen", s == 200)
chk("Anna ohne Partner: 404", req("GET", "/pairing/me", a)[0] == 404)

print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
