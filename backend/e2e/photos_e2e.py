#!/usr/bin/env python3
"""Fotoquelle gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/photos_e2e.py (legt Wegwerf-Konten an).
Prüft den Ablauf „einer füllt aus, der andere nimmt an“ mit einem kleinen Fake-Immich im Prozess. Das Backend braucht IMMICH_ALLOW_HTTP=1 und
IMMICH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI), für die Meldungen außerdem PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1."""
import json, os, struct, threading, time, urllib.error, urllib.request, uuid, zlib
from http.server import BaseHTTPRequestHandler, HTTPServer

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
PW = "Kaffee-am-Morgen"
F = []
SECRET = "geheimer-immich-schluessel-" + sfx

def req(m, p, t=None, b=None, lang=None):
    h = {"Accept": "application/json", **IP}
    d = None
    if b is not None: d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t: h["Authorization"] = "Bearer " + t
    if lang: h["Accept-Language"] = lang
    r = urllib.request.Request(BASE + p, data=d, method=m, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=30) as x:
            return x.status, json.loads(x.read() or b"null")
    except urllib.error.HTTPError as e:
        try: return e.code, json.loads(e.read() or b"null")
        except Exception: return e.code, None

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)

def reg(tag, name):
    s, r = req("POST", "/auth/register", b={"email": f"photos-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

# --- Fake-Immich: zwei Alben, neue Alben werden angelegt ---
ALBUMS = [{"id": str(uuid.uuid4()), "albumName": "Urlaub", "assetCount": 3}, {"id": str(uuid.uuid4()), "albumName": "Alltag", "assetCount": 0}]
class Immich(BaseHTTPRequestHandler):
    def _send(self, obj, code=200):
        raw = json.dumps(obj).encode(); self.send_response(code); self.send_header("Content-Type", "application/json"); self.send_header("Content-Length", str(len(raw))); self.end_headers(); self.wfile.write(raw)
    def do_GET(self):
        if self.headers.get("x-api-key") != SECRET: return self._send({"message": "Unauthorized"}, 401)
        if self.path.split("?")[0] == "/api/albums": return self._send(ALBUMS)
        if self.path.startswith("/api/albums/"):
            album = next((x for x in ALBUMS if x["id"] == self.path.split("?")[0].rsplit("/", 1)[1]), None)
            return self._send({**album, "assets": []} if album else {"message": "Not found"}, 200 if album else 404)
        self._send([])
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); body = json.loads(self.rfile.read(n) or b"{}")
        a = {"id": str(uuid.uuid4()), "albumName": body.get("albumName", "?"), "assetCount": 0}; ALBUMS.append(a); self._send(a)
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), Immich); threading.Thread(target=srv.serve_forever, daemon=True).start()
URL = f"http://127.0.0.1:{srv.server_port}"

a, b = reg("a", "Anna"), reg("b", "Ben")
solo = reg("s", "Solo")
_, inv = req("POST", "/pairing/invite", a); assert req("POST", "/pairing/join", b, {"code": inv["code"]})[0] == 200

# --- Meldungen der anderen Person mitschneiden ---
got = []
class Push(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
psrv = HTTPServer(("127.0.0.1", 0), Push); threading.Thread(target=psrv.serve_forever, daemon=True).start()
reg_s = req("POST", "/push/subscriptions", b, {"type": "unifiedpush", "target": f"http://127.0.0.1:{psrv.server_port}/up", "deviceId": "e2e-photos"})[0]
push_ok = reg_s in (200, 201)

def pushes():
    time.sleep(1.2); out = [json.loads(x) for x in got]; got.clear(); return out

# --- Zugriff ---
chk("ohne Token 401", req("POST", "/photos/source/accept")[0] == 401)
chk("ohne Partner 400", req("POST", "/photos/source/accept", solo)[0] == 400)
chk("Annehmen ohne Vorschlag 404", req("POST", "/photos/source/accept", a)[0] == 404)
chk("Ablehnen ohne Vorschlag 404", req("POST", "/photos/source/decline", a)[0] == 404)

# --- Ausgangslage: eigener Speicher, kein Vorschlag ---
s, src = req("GET", "/photos/source", a)
chk("Standard: eigener Speicher ohne Vorschlag", s == 200 and src["type"] == "own" and src.get("proposal") is None, src)
s, r = req("PUT", "/photos/source", a, {"type": "own"})
chk("Eigener Speicher ist schon aktiv: nichts vorzuschlagen", s == 200 and r["status"] == "unchanged", r)

# --- Anna füllt aus ---
s, r = req("PUT", "/photos/source", a, {"type": "immich", "url": URL, "apiKey": SECRET, "albumId": ALBUMS[0]["id"]})
chk("Anna schlägt Immich vor", s == 200 and r["status"] == "proposed", (s, r))
s, sa = req("GET", "/photos/source", a)
chk("Bis zur Annahme gilt der eigene Speicher", sa["type"] == "own", sa)
chk("Anna sieht ihren Vorschlag als eigenen", sa["proposal"] and sa["proposal"]["mine"] is True and sa["proposal"]["immichAlbum"] == "Urlaub", sa)
s, sb = req("GET", "/photos/source", b)
chk("Ben sieht den Vorschlag mit Host und Album", sb["proposal"] and sb["proposal"]["mine"] is False and sb["proposal"]["type"] == "immich" and sb["proposal"]["immichAlbum"] == "Urlaub" and sb["proposal"]["immichHost"] == "127.0.0.1", sb)
chk("Der Schlüssel steht nie in der Antwort", SECRET not in json.dumps(sa) and SECRET not in json.dumps(sb))
if push_ok:
    p = pushes()
    chk("Ben bekommt eine Meldung ohne Inhalte", len(p) == 1 and p[0].get("type") == "photo_source" and p[0].get("action") == "proposed" and SECRET not in json.dumps(p) and "Urlaub" not in json.dumps(p), p)
chk("Eigenen Vorschlag annehmen geht nicht", req("POST", "/photos/source/accept", a)[0] == 400)

# --- Ben ändert: sein Vorschlag ersetzt den von Anna, sie wird erneut gefragt ---
s, r = req("PUT", "/photos/source", b, {"type": "immich", "url": URL, "apiKey": SECRET, "newAlbumName": "Unsere Fotos"})
chk("Ben schlägt ein neues Album vor", s == 200 and r["status"] == "proposed", (s, r))
_, sa = req("GET", "/photos/source", a)
chk("Anna wird erneut gefragt (anderes Album, nicht von ihr)", sa["proposal"] and sa["proposal"]["mine"] is False and sa["proposal"]["immichAlbum"] == "Unsere Fotos", sa)
_, sb = req("GET", "/photos/source", b)
chk("Ben wartet jetzt auf Anna", sb["proposal"] and sb["proposal"]["mine"] is True, sb)
chk("Das Album wurde bei Immich angelegt", any(x["albumName"] == "Unsere Fotos" for x in ALBUMS))
if push_ok: pushes()

# --- Anna nimmt an ---
s, r = req("POST", "/photos/source/accept", a)
chk("Anna nimmt an", s == 200, (s, r))
_, sa = req("GET", "/photos/source", a)
_, sb = req("GET", "/photos/source", b)
chk("Die Quelle gilt für beide, der Vorschlag ist weg", sa["type"] == "immich" and sb["type"] == "immich" and sa.get("proposal") is None and sb.get("proposal") is None and sa["immichAlbum"] == "Unsere Fotos", (sa, sb))
if push_ok:
    # Ben hatte den Vorschlag gemacht: Er erfährt von Annas Annahme (der Mitschnitt gehört zu Ben)
    p = pushes(); chk("Ben erfährt von Annas Annahme, ohne Inhalte", len(p) == 1 and p[0].get("type") == "photo_source" and p[0].get("action") == "accepted" and "Unsere Fotos" not in json.dumps(p), p)
chk("Annehmen ohne Vorschlag danach 404", req("POST", "/photos/source/accept", b)[0] == 404)

# --- Zurück zum eigenen Speicher: auch das ist ein Vorschlag, den die andere Person ablehnen kann ---
s, r = req("PUT", "/photos/source", b, {"type": "own"})
chk("Ben schlägt den eigenen Speicher vor", s == 200 and r["status"] == "proposed", (s, r))
_, sa = req("GET", "/photos/source", a)
chk("Anna sieht den Vorschlag", sa["type"] == "immich" and sa["proposal"]["type"] == "own" and sa["proposal"]["mine"] is False, sa)
s, r = req("POST", "/photos/source/decline", a)
chk("Anna lehnt ab", s == 200, (s, r))
_, sb = req("GET", "/photos/source", b)
chk("Die Quelle bleibt Immich, der Vorschlag ist weg", sb["type"] == "immich" and sb.get("proposal") is None, sb)

# --- Zurückziehen ---
req("PUT", "/photos/source", b, {"type": "own"})
s, r = req("POST", "/photos/source/decline", b)
chk("Ben zieht seinen Vorschlag zurück", s == 200)
_, sb = req("GET", "/photos/source", b)
chk("Danach kein Vorschlag mehr", sb.get("proposal") is None, sb)

# --- Zurück zu eigenem Speicher mit Annahme ---
req("PUT", "/photos/source", b, {"type": "own"})
chk("Anna nimmt den eigenen Speicher an", req("POST", "/photos/source/accept", a)[0] == 200)
_, sa = req("GET", "/photos/source", a)
chk("Eigener Speicher gilt wieder", sa["type"] == "own" and sa.get("proposal") is None and sa.get("usedBytes") is not None, sa)

# --- Eingaben ---
chk("Unbekannter Typ", req("PUT", "/photos/source", a, {"type": "nas"})[0] == 400)
chk("Schlüssel fehlt", req("PUT", "/photos/source", a, {"type": "immich", "url": URL, "albumId": ALBUMS[0]["id"]})[0] == 400)
chk("Falscher Schlüssel bei Immich wird gemeldet", req("PUT", "/photos/source", a, {"type": "immich", "url": URL, "apiKey": "falsch", "albumId": ALBUMS[0]["id"]})[0] in (400, 401, 502))
chk("Unbekanntes Album", req("PUT", "/photos/source", a, {"type": "immich", "url": URL, "apiKey": SECRET, "albumId": str(uuid.uuid4())})[0] == 400)
chk("Fehlertext auf Englisch", (req("POST", "/photos/source/accept", a, lang="en")[1] or {}).get("error", "").startswith("There is no open proposal"))

# --- Fremde Paare sehen nichts ---
c, d = reg("c", "Cora"), reg("d", "Dirk")
_, inv2 = req("POST", "/pairing/invite", c); req("POST", "/pairing/join", d, {"code": inv2["code"]})
req("PUT", "/photos/source", a, {"type": "immich", "url": URL, "apiKey": SECRET, "albumId": ALBUMS[1]["id"]})
_, sc = req("GET", "/photos/source", c)
chk("Anderes Paar sieht keinen Vorschlag", sc.get("proposal") is None and sc["type"] == "own", sc)
chk("Anderes Paar kann nichts annehmen", req("POST", "/photos/source/accept", d)[0] == 404)

# --- Blättern: Gesamtzahl auf jeder Seite, und Fotos mit genau derselben Zeit gehen zwischen zwei Seiten nicht verloren ---
def png(seed):
    raw = b"".join(b"\x00" + bytes([(x * seed) % 256 for x in range(3 * 16)]) for _ in range(12))
    ch = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    return b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", 16, 12, 8, 2, 0, 0, 0)) + ch(b"IDAT", zlib.compress(raw)) + ch(b"IEND", b"")
def upload(t, seed, taken):
    bd = "----ph" + uuid.uuid4().hex
    body = (f'--{bd}\r\nContent-Disposition: form-data; name="takenAt"\r\n\r\n{taken}\r\n'
            f'--{bd}\r\nContent-Disposition: form-data; name="file"; filename="a.png"\r\nContent-Type: image/png\r\n\r\n').encode() + png(seed) + f"\r\n--{bd}--\r\n".encode()
    r = urllib.request.Request(BASE + "/photos", data=body, method="POST", headers={"Authorization": "Bearer " + t, "Content-Type": f"multipart/form-data; boundary={bd}"})
    with urllib.request.urlopen(r, timeout=30) as x: return json.loads(x.read())["id"]
TIMES = ["2026-05-05T10:00:00Z", "2026-05-04T10:00:00Z", "2026-05-04T10:00:00Z", "2026-05-04T10:00:00Z", "2026-05-03T10:00:00Z", "2026-05-02T10:00:00Z"]
ids = [upload(c, 7 + 4 * i, t) for i, t in enumerate(TIMES)]
chk("sechs verschiedene Fotos", len(set(ids)) == 6, ids)
seen, before, totals, n = [], None, set(), 0
while n < 10:
    n += 1
    _, page = req("GET", "/photos?limit=2" + (f"&before={before}" if before else ""), d)
    seen += [i["id"] for i in page["items"]]; totals.add(page["total"])
    if not page["hasMore"]: break
    before = page["items"][-1]["takenAt"]
chk("Blättern findet jedes Foto genau einmal", sorted(seen) == sorted(ids), (seen, ids))
chk("Gesamtzahl auf jeder Seite", totals == {6}, totals)

srv.shutdown(); psrv.shutdown()
print("\n%d fehlgeschlagen" % len(F) if F else "\nalles bestanden")
raise SystemExit(1 if F else 0)
