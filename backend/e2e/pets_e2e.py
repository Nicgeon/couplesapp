#!/usr/bin/env python3
"""Mehrere Haustiere gegen ein laufendes Backend und dieselbe Datenbank: BASE_URL=… DB_URL=… DB_USER=… DB_PASSWORD=… python3 e2e/pets_e2e.py
(im Ordner backend, nach `gradle shadowJar`; legt Wegwerf-Konten an, füllt das Sparschwein und stellt Zustände mit dem Debug-Werkzeug ein)."""
import base64, glob, io, json, os, socket, struct, subprocess, sys, threading, urllib.error, urllib.request, uuid, zipfile
from urllib.parse import urlparse

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
PW = "Kaffee-am-Morgen"
JAR = sorted(glob.glob("build/libs/*-all.jar"))[-1]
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
        try: return e.code, json.loads(body or b"null")
        except Exception: return e.code, None

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:400]}]"))
    if not c: F.append(n)

class WS:
    """Minimaler WebSocket-Client (nur Textframes), damit der Test ohne Zusatzpakete läuft."""
    def __init__(self, path, token):
        u = urlparse(BASE); self.s = socket.create_connection((u.hostname, u.port or 80), timeout=5)
        key = base64.b64encode(os.urandom(16)).decode()
        self.s.sendall((f"GET {path} HTTP/1.1\r\nHost: {u.hostname}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\nAuthorization: Bearer {token}\r\nX-Forwarded-For: {IP['X-Forwarded-For']}\r\n\r\n").encode())
        buf = b""
        while b"\r\n\r\n" not in buf: buf += self.s.recv(1)
        self.ok = b" 101 " in buf.split(b"\r\n")[0]
    def recv(self, timeout=3):
        self.s.settimeout(timeout)
        try:
            h = self.s.recv(2)
            if len(h) < 2: return None
            n = h[1] & 0x7F
            if n == 126: n = struct.unpack(">H", self.s.recv(2))[0]
            data = b""
            while len(data) < n: data += self.s.recv(n - len(data))
            return json.loads(data) if h[0] & 0x0F == 1 else None
        except (socket.timeout, TimeoutError): return None
    def drain(self):
        out = []
        while (m := self.recv(0.5)) is not None: out.append(m)
        return out

def mail(tag): return f"pets-{tag}-{sfx}@test.invalid"
def reg(tag):
    s, r = req("POST", "/auth/register", b={"email": mail(tag), "password": PW, "displayName": tag}); assert s == 201, r
    return r["token"]
def pair(x, y):
    _, inv = req("POST", "/pairing/invite", x); req("POST", "/pairing/join", y, {"code": inv["code"]})
def dbg(*args):
    e = dict(os.environ); e["DEBUG_TOOLS"] = "true"
    p = subprocess.run(["java", "-jar", JAR, "debug", *args], capture_output=True, text=True, env=e)
    return p.returncode, p.stdout
def bal(t): return req("GET", "/points", t)[1]["balance"]

a, b, c, d, solo = reg("a"), reg("b"), reg("c"), reg("d"), reg("solo")
pair(a, b); pair(c, d)

# --- Zwei Handys öffnen die App zum ersten Mal gleichzeitig: trotzdem nur ein Tier ---
res = []
ts = [threading.Thread(target=lambda t=t: res.append(req("GET", "/pets", t))) for t in (a, b) * 6]
[t.start() for t in ts]; [t.join() for t in ts]
chk("gleichzeitiges erstes Öffnen: immer dasselbe eine Tier", all(s == 200 and len(r["pets"]) == 1 for s, r in res) and len({r["pets"][0]["id"] for _, r in res}) == 1, res[:2])

s, ps = req("GET", "/pets", a)
first = ps["pets"][0]
chk("Liste: erstes Tier, Preis 150", first["first"] is True and ps["price"] == 150 and ps["canAdopt"] is True and first["coat"] == "honey" and first["outfit"] == "none", ps)
chk("GET /pet liefert dasselbe Tier", req("GET", "/pet", a)[1]["id"] == first["id"])
chk("ohne Partner 400, ohne Token 401", req("GET", "/pets", solo)[0] == 400 and req("GET", "/pets")[0] == 401 and req("POST", "/pets", None, {"species": "dog", "name": "X"})[0] == 401)

# --- Adoptieren ---
s, r = req("POST", "/pets", a, {"species": "dog", "name": "Bruno"}, lang="en")
chk("ohne Punkte 409, englisch", s == 409 and r["code"] == "POINTS_LOW" and "Not enough points" in r["error"], (s, r))
code, out = dbg("points", "--couple", mail("a"), "--add", "500"); chk("Sparschwein gefüllt", code == 0, out)
b0 = bal(a)
chk("falsche Art 400", req("POST", "/pets", a, {"species": "dragon", "name": "Bruno"})[0] == 400)
chk("leerer oder zu langer Name 400", req("POST", "/pets", a, {"species": "dog", "name": "  "})[0] == 400 and req("POST", "/pets", a, {"species": "dog", "name": "x" * 51})[0] == 400)
chk("Fehlversuche kosten nichts", bal(a) == b0)
wb = WS("/ws/pet", b); chk("Live-Verbindung B", wb.ok); wb.drain()
s, ps = req("POST", "/pets", a, {"species": "dog", "name": " Bruno "})
chk("Bruno zieht ein: Baby, eigene Kennung, nicht das erste", s == 200 and [p["name"] for p in ps["pets"]][1:] == ["Bruno"] and ps["pets"][1]["phase"] == 0 and ps["pets"][1]["ageDays"] == 0 and ps["pets"][1]["first"] is False and ps["pets"][1]["species"] == "dog", ps)
bruno = ps["pets"][1]["id"]
chk("kostet 150 aus dem gemeinsamen Sparschwein", bal(a) == b0 - 150 and bal(b) == b0 - 150, (b0, bal(a), bal(b)))
h = [e for e in req("GET", "/points", b)[1]["history"] if e["kind"] == "purchase"]
chk("im Verlauf der Punkte", len(h) == 1 and h[0]["amount"] == -150 and h[0]["ref"] == f"adopt:{bruno}", h)
ev = wb.drain()
chk("B erfährt live, dass sich die Liste geändert hat (ohne pet-Feld, für alte Apps unlesbar)", any(e["action"] == "PETS" and "pet" not in e for e in ev), ev)
chk("dieselbe Art darf noch einmal", req("POST", "/pets", b, {"species": "cat", "name": "Lotte"})[0] == 200)
lotte = req("GET", "/pets", a)[1]["pets"][2]["id"]

# Zwei Käufe zugleich, Punkte nur für einen
code, out = dbg("points", "--couple", mail("c"), "--add", str(160 - bal(c)))
res = []
ts = [threading.Thread(target=lambda t=t: res.append(req("POST", "/pets", t, {"species": "cat", "name": "Zwei"})[0])) for t in (c, d, c, d)]
[t.start() for t in ts]; [t.join() for t in ts]
chk("gleichzeitiges Adoptieren überzieht nicht", sorted(res) == [200, 409, 409, 409] and bal(c) == 10, (res, bal(c)))

# --- Jedes Tier für sich ---
wb.drain()
s, p = req("POST", f"/pets/{bruno}/feed", a)
chk("Bruno füttern", s == 200 and p["id"] == bruno and p["activity"] == "FEED" and p["activityBy"] == "me", p)
chk("Mimi ist dabei nicht beschäftigt", req("GET", "/pet", a)[1]["activity"] is None and req("POST", "/pet/pat", a)[0] == 200)
s, p = req("POST", f"/pets/{bruno}/play", b); chk("Bruno ist noch beschäftigt: 409", s == 409 and p["code"] == "PET_BUSY", p)
ev = wb.drain()
chk("live: Bruno als other, das erste Tier als pet", any(e["action"] == "FEED" and e.get("other", {}).get("id") == bruno and "pet" not in e and e["other"]["activityBy"] == "partner" for e in ev) and any(e["action"] == "PAT" and e.get("pet", {}).get("id") == first["id"] for e in ev), ev)
h1 = [i["kind"] for i in req("GET", "/pet/history", a)[1]["items"]]; h2 = [i["kind"] for i in req("GET", f"/pets/{bruno}/history", b)[1]["items"]]
chk("Verlauf je Tier", h1 == ["pet_pat"] and h2 == ["pet_feed", "pet_adopted"], (h1, h2))
chk("fremdes Tier 404", all(req(m, f"/pets/{bruno}{p}", c, body)[0] == 404 for m, p, body in (("POST", "/feed", None), ("POST", "/lure", None), ("GET", "/history", None), ("PATCH", "/name", {"name": "X"}), ("PATCH", "/species", {"species": "cat"}), ("PUT", "/look", {"slot": "coat"}))))
s, r = req("POST", "/pets/kaputt/feed", a, lang="en"); chk("kaputte Kennung 404, englisch", s == 404 and "pet" in r["error"], r)
s, p = req("PATCH", f"/pets/{bruno}/name", b, {"name": "Bruno Bär"}); chk("Name je Tier", p["name"] == "Bruno Bär" and req("GET", "/pet", a)[1]["name"] == first["name"], p)
s, p = req("PATCH", f"/pets/{lotte}/species", b, {"species": "dog"}); chk("Art je Tier", p["species"] == "dog" and req("GET", "/pet", a)[1]["species"] == "cat", p)
req("PATCH", f"/pets/{lotte}/species", b, {"species": "cat"})

# --- Fell und Outfit je Tier ---
s, r = req("PUT", f"/pets/{bruno}/look", a, {"slot": "coat", "item": "cinnamon"}); chk("nicht gekauft: 409", s == 409, r)
chk("andere Rubrik 404", req("PUT", f"/pets/{bruno}/look", a, {"slot": "wall", "item": "sage"})[0] == 404)
chk("Zimt gekauft", req("POST", "/points/shop/items/coat:cinnamon/buy", a)[0] == 200)
s, p = req("PUT", f"/pets/{bruno}/look", b, {"slot": "coat", "item": "cinnamon"})
chk("Bruno trägt Zimt, das erste Tier bleibt", p["coat"] == "cinnamon" and req("GET", "/pet", a)[1]["coat"] == "honey", p)
s, p = req("PUT", f"/pets/{first['id']}/look", b, {"slot": "coat", "item": "cinnamon"})
chk("erstes Tier: gilt auch im Look des Paars (alte Apps)", p["coat"] == "cinnamon" and req("GET", "/points/summary", a)[1]["look"].get("coat") == "cinnamon", p)
s, p = req("PUT", f"/pets/{bruno}/look", b, {"slot": "coat"}); chk("zurück zum Standard", p["coat"] == "honey", p)
req("PUT", f"/pets/{bruno}/look", b, {"slot": "coat", "item": "cinnamon"})

# --- Weglaufen und Locken ---
code, out = dbg("streak", "--couple", mail("a"), "--days", "20"); chk("20 Streak-Tage", code == 0, out)
for n in ("2", "3"): code, out = dbg("pet", "--couple", mail("a"), "--pet", n, "--status", "away"); chk(f"Tier {n} läuft weg", code == 0, out)
chk("Tier 9 gibt es nicht", dbg("pet", "--couple", mail("a"), "--pet", "9", "--status", "ok")[0] == 1)
ps = req("GET", "/pets", a)[1]["pets"]
chk("zwei sind weg, das erste ist da", [p["status"] for p in ps] == ["OK", "AWAY", "AWAY"], [p["status"] for p in ps])
chk("ein anwesendes Tier lässt sich nicht locken", req("POST", "/pet/lure", a)[0] == 409)
before = req("GET", "/streak", a)[1]["current"]
s, p = req("POST", f"/pets/{lotte}/lure", a); after = req("GET", "/streak", a)[1]["current"]
chk("ein Stück Pflanze holt alle zurück", s == 200 and p["id"] == lotte and [x["status"] for x in req("GET", "/pets", b)[1]["pets"]] == ["OK"] * 3, p)
chk("und kostet genau eine Stufe", 0 < after < before, (before, after))
chk("noch einmal locken: 409, der Streak bleibt", req("POST", f"/pets/{bruno}/lure", a)[0] == 409 and req("GET", "/streak", b)[1]["current"] == after)

# --- Alles, was am Paar hängt, kommt mit mehreren Tieren zurecht ---
for p in ("/pet", "/pet/history", "/streak", "/home/scene", "/review/week", "/points", "/points/shop"):
    s, r = req("GET", p, b); chk(f"GET {p} mit drei Tieren", s == 200, (s, r))
rv = req("GET", "/review/week", a)[1]["pet"]
chk("Rückblick: alle Namen, Zähler zusammen", rv["names"] == [first["name"], "Bruno Bär", "Lotte"] and rv["fed"] == 1 and rv["patted"] == 1 and rv["returned"] == 2, rv)
mo = [m for m in req("GET", "/moments", b)[1]["items"] if m["kind"] == "pet"]
chk("Zeitleiste: Einzug mit dem richtigen Namen", sorted(m["petName"] for m in mo if m["code"] == "adopted") == ["Bruno Bär", "Lotte"] and sorted(m["petName"] for m in mo if m["code"] == "returned") == ["Bruno Bär", "Lotte"], mo)
code, out = dbg("status", "--couple", mail("a")); chk("debug status nennt alle", code == 0 and "Haustier 1" in out and "Haustier 3" in out, out)
code, out = dbg("tick"); chk("alle stündlichen Arbeiten laufen", code == 0 and "fehlgeschlagen" not in out, out)
code, out = dbg("pet", "--couple", mail("a"), "--pet", "2", "--grow-into", "young"); dbg("tick", "--only", "pets")
chk("jedes Tier wächst für sich", [p["phase"] for p in req("GET", "/pets", a)[1]["pets"]] == [0, 1, 0], req("GET", "/pets", a)[1])
s, z = req("POST", "/account/export", a, {"password": PW, "photos": False}, raw=True)
pj = json.loads(zipfile.ZipFile(io.BytesIO(z)).read("pet.json")) if s == 200 else {}
chk("Export: alle Tiere", pj.get("pet") is True and pj.get("name") == first["name"] and [p["name"] for p in pj.get("pets", [])] == [first["name"], "Bruno Bär", "Lotte"] and pj["pets"][1]["coat"] == "cinnamon", (s, pj))
s, r = req("POST", "/account/delete", a, {"password": PW}); chk("Kontolöschung mit mehreren Tieren", s in (200, 204), (s, r))

print("\nFEHLER:" if F else "\nALLES OK", *F, sep="\n - " if F else " ")
sys.exit(1 if F else 0)
