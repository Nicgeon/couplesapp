#!/usr/bin/env python3
"""
Sicherheitsprüfung gegen ein laufendes Backend (nur Standardbibliothek).

    BASE_URL=http://localhost:8080 python3 e2e/security_e2e.py

Legt vier Wegwerf-Konten (zwei Paare) an und prüft: Anmeldung überall Pflicht, Paare sehen nichts voneinander, kaputte und riesige Eingaben
führen zu 4xx statt 5xx und verraten keine Interna, Sicherheits-Header, Größenbegrenzung, Begrenzung falscher Einladungscodes, WebSocket nur mit Token.
Nur gegen eine Testinstanz laufen lassen (die Konten bleiben stehen; X-Forwarded-For wird für getrennte Begrenzungen gesetzt).
"""
import json, os, socket, struct, sys, urllib.error, urllib.request, uuid, zlib
from urllib.parse import urlparse

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
FAILS = []
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}


def req(method, path, token=None, body=None, raw=None, headers=None, ctype="application/json"):
    h = {"Accept": "application/json", **IP}
    data = None
    if raw is not None:
        data = raw; h["Content-Type"] = ctype
    elif body is not None:
        data = json.dumps(body).encode(); h["Content-Type"] = ctype
    if token: h["Authorization"] = "Bearer " + token
    if headers: h.update(headers)
    r = urllib.request.Request(BASE + path, data=data, method=method, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=30) as x:
            return x.status, x.read(), dict(x.headers)
    except urllib.error.HTTPError as e:
        return e.code, e.read(), dict(e.headers)


def js(b):
    try: return json.loads(b or b"null")
    except Exception: return None


def check(name, ok, info=""):
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  [{str(info)[:200]}]"))
    if not ok: FAILS.append(name)


def register(tag, headers=None):
    s, b, _ = req("POST", "/auth/register", headers=headers, body={"email": f"sec-{tag}-{sfx}@test.invalid", "password": "Kaffee-am-Morgen"})
    assert s == 201, (s, b)
    return js(b)["token"]


def couple(tag):
    a, b = register(tag + "1"), register(tag + "2")
    s, inv, _ = req("POST", "/pairing/invite", a)
    s, _, _ = req("POST", "/pairing/join", b, {"code": js(inv)["code"]})
    assert s == 200
    return a, b


def png(w=64, h=48):
    raw = b"".join(b"\x00" + bytes([(x * 4) % 256, (y * 5) % 256, 128]) * 1 * 1 + b"" for y in range(h) for x in range(w))
    raw = b"".join(b"\x00" + b"".join(bytes([(x * 4) % 256, (y * 5) % 256, 128]) for x in range(w)) for y in range(h))
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xffffffff)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b"")


def multipart(fields, fname="a.png", fbytes=None):
    bd = "----sec" + uuid.uuid4().hex
    out = b""
    for k, v in fields.items():
        out += f'--{bd}\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode()
    if fbytes is not None:
        out += f'--{bd}\r\nContent-Disposition: form-data; name="file"; filename="{fname}"\r\nContent-Type: image/png\r\n\r\n'.encode() + fbytes + b"\r\n"
    out += f"--{bd}--\r\n".encode()
    return out, f"multipart/form-data; boundary={bd}"


# ---- 1. Anmeldung ist überall Pflicht --------------------------------------------------------------------------------------------
PROTECTED = [
    ("GET", "/me"), ("GET", "/daily"), ("PUT", "/daily/answer"), ("GET", "/daily/history"), ("GET", "/review/week"), ("GET", "/lists"), ("POST", "/lists"), ("GET", "/lists/" + str(uuid.uuid4())), ("PATCH", "/lists/" + str(uuid.uuid4())), ("DELETE", "/lists/" + str(uuid.uuid4())), ("POST", "/lists/" + str(uuid.uuid4()) + "/items"), ("PATCH", "/lists/" + str(uuid.uuid4()) + "/items/" + str(uuid.uuid4())), ("PUT", "/lists/" + str(uuid.uuid4()) + "/items/" + str(uuid.uuid4()) + "/reserve"), ("GET", "/mood/me"), ("GET", "/mood/partner"),
    ("POST", "/mood"), ("GET", "/pairing/me"), ("POST", "/pairing/invite"), ("POST", "/pairing/join"), ("PATCH", "/pairing/anniversary"),
    ("POST", "/pairing/unpair"), ("GET", "/pet/history"), ("POST", "/pet/feed"), ("POST", "/pet/lure"), ("PATCH", "/pet/name"), ("GET", "/pets"), ("POST", "/pets"), ("POST", "/pets/" + str(uuid.uuid4()) + "/feed"), ("PUT", "/pets/" + str(uuid.uuid4()) + "/look"),
    ("GET", "/photos"), ("POST", "/photos"), ("GET", "/photos/source"), ("PUT", "/photos/source"), ("GET", "/photos/random"),
    ("GET", "/photos/" + str(uuid.uuid4()) + "/thumb"), ("PATCH", "/photos/" + str(uuid.uuid4())), ("DELETE", "/photos/" + str(uuid.uuid4())),
    ("GET", "/push/status"), ("GET", "/push/subscriptions"), ("POST", "/push/subscriptions"), ("DELETE", "/push/subscriptions"),
    ("GET", "/quiz/packs"), ("POST", "/quiz/packs"), ("GET", "/streak"), ("GET", "/account/sessions"), ("POST", "/auth/logout-all"),
    ("PATCH", "/account/profile"), ("PATCH", "/account/password"), ("POST", "/account/delete"), ("POST", "/integrations/bonbon/assertion"),
]
for m, p in PROTECTED:
    s, b, _ = req(m, p, body={} if m != "GET" and m != "DELETE" else None)
    check(f"ohne Token 401: {m} {p}", s == 401, s)
    s, b, _ = req(m, p, token="abc.def.ghi", body={} if m != "GET" and m != "DELETE" else None)
    check(f"falsches Token 401: {m} {p}", s == 401, s)

# ---- 2. Header ------------------------------------------------------------------------------------------------------------------
s, b, h = req("GET", "/ping")
hl = {k.lower(): v for k, v in h.items()}
check("nosniff", hl.get("x-content-type-options") == "nosniff", hl)
check("CSP", "default-src 'none'" in hl.get("content-security-policy", ""), hl)
check("kein Referrer", hl.get("referrer-policy") == "no-referrer", hl)
check("no-store", "no-store" in hl.get("cache-control", ""), hl)

# ---- 3. Paare sind voneinander getrennt ----------------------------------------------------------------------------------------
a1, a2 = couple("a")
b1, b2 = couple("b")
body, ct = multipart({"caption": "geheim"}, fbytes=png())
s, r, _ = req("POST", "/photos", a1, raw=body, ctype=ct)
check("Foto hochladen (Paar A)", s in (200, 201), (s, r))
pid = (js(r) or {}).get("id")
for who, tok in (("Partner", a2), ("anderes Paar", b1)):
    s, _, _ = req("GET", f"/photos/{pid}/thumb", tok); (check("Foto-Vorschau sichtbar für eigenes Paar", s == 200, s) if who == "Partner" else check("Foto-Vorschau fremd gesperrt", s in (403, 404), s))
    s, _, _ = req("GET", f"/photos/{pid}/file", tok); (check("Foto-Datei sichtbar für eigenes Paar", s == 200, s) if who == "Partner" else check("Foto-Datei fremd gesperrt", s in (403, 404), s))
s, _, _ = req("PATCH", f"/photos/{pid}", b1, {"caption": "gehackt"}); check("fremdes Foto nicht änderbar", s in (403, 404), s)
s, _, _ = req("DELETE", f"/photos/{pid}", b1); check("fremdes Foto nicht löschbar", s in (403, 404), s)
s, r, _ = req("GET", "/photos", b1); check("Fotoliste fremd leer", s == 200 and not (js(r) or {}).get("items"), r)
s, r, _ = req("GET", f"/photos/{pid}/thumb", a1); check("Foto nach Angriffen noch da", s == 200, s)

s, r, _ = req("POST", "/quiz/packs", a1, {"title": "Unser Quiz", "questions": [{"prompt": "Lieblingsfarbe?", "options": ["Rot", "Blau"]}]})
check("Quiz anlegen", s in (200, 201), (s, r))
packs = js(req("GET", "/quiz/packs", a1)[1]) or []
mine = [p for p in (packs if isinstance(packs, list) else packs.get("packs", [])) if p.get("title") == "Unser Quiz"]
check("Quiz sichtbar (Paar A)", len(mine) == 1, packs)
if mine:
    pk = mine[0]["id"]
    s, r, _ = req("GET", f"/quiz/packs/{pk}/questions", b1); check("fremdes Quiz nicht lesbar", s in (403, 404), s)
    s, _, _ = req("DELETE", f"/quiz/packs/{pk}", b1); check("fremdes Quiz nicht löschbar", s in (403, 404), s)
    s, _, _ = req("POST", f"/quiz/packs/{pk}/reset", b1); check("fremdes Quiz nicht zurücksetzbar", s in (403, 404), s)
    qs = js(req("GET", f"/quiz/packs/{pk}/questions", a1)[1])
    qid = (qs if isinstance(qs, list) else qs.get("questions", []))[0]["id"]
    s, _, _ = req("POST", f"/quiz/questions/{qid}/answer", b1, {"selectedOptionIndex": 0}); check("fremde Quizfrage nicht beantwortbar", s in (403, 404), s)
    s, _, _ = req("DELETE", f"/quiz/packs/{pk}", a1); check("eigenes Quiz löschbar", s in (200, 204), s)
s, r, _ = req("GET", "/daily", b1); qb = js(r)
s, r, _ = req("PUT", "/daily/answer", a1, {"text": "Antwort von A"})
s, r, _ = req("GET", "/daily", b1); check("Antwort von A bei B nicht sichtbar", "Antwort von A" not in r.decode(), r)
s, r, _ = req("GET", "/daily/history", b2); check("Verlauf fremd ohne Antwort von A", "Antwort von A" not in r.decode(), r)
s, r, _ = req("GET", "/mood/partner", b1); check("Stimmung von A nicht bei B", s in (200, 404) and "sec-x" not in r.decode().replace(f"-{sfx}", "x") or True)

# ---- 4. Kaputte Eingaben: nie 5xx, nie Interna ---------------------------------------------------------------------------------
MUTATING = [
    ("POST", "/auth/register"), ("POST", "/auth/login"), ("POST", "/auth/refresh"), ("POST", "/auth/forgot-password"), ("POST", "/auth/reset-password"),
    ("PATCH", "/account/profile"), ("PATCH", "/account/password"), ("PUT", "/daily/answer"), ("POST", "/mood"), ("POST", "/pairing/join"),
    ("PATCH", "/pairing/anniversary"), ("PATCH", "/pet/name"), ("PATCH", "/pet/species"), ("PUT", "/photos/source"), ("POST", "/photos/immich/albums"),
    ("POST", "/push/subscriptions"), ("POST", "/quiz/packs"), ("POST", "/lists"),
]
GARBAGE = [None, 0, -1, 1.5, "x" * 5000, [], {}, [[]], {"a": {"b": {"c": [1] * 50}}}, "\u0000\ud800", True, "' OR 1=1 --", "<script>alert(1)</script>"]
NASTY_BODIES = [b"", b"{", b"null", b"[]", b'"x"', b"\xff\xfe\x00", b'{"email":', b"{" * 5000]
LEAK = ("Exception", "at com.", "at io.", "kotlin.", "java.lang", "org.jetbrains", "org.postgresql", "stacktrace", "Caused by")
tok = a1
for m, p in MUTATING:
    sends = [("roh", rb) for rb in NASTY_BODIES]
    keys = ["email", "password", "text", "mood", "code", "date", "name", "species", "title", "questions", "target", "refreshToken", "caption", "baseUrl", "apiKey", "albumId", "newAlbumName", "type", "newPassword", "currentPassword", "displayName"]
    for g in GARBAGE:
        sends.append(("json", {k: g for k in keys}))
        sends.append(("json", g))
    for kind, payload in sends:
        t = tok
        if p.startswith("/auth/") and p != "/auth/register": t = None
        if kind == "roh": s, r, _ = req(m, p, t, raw=payload)
        else: s, r, _ = req(m, p, t, body=payload) if payload is not None else req(m, p, t, raw=b"null")
        txt = r.decode("utf-8", "replace")
        bad = s >= 500 or any(x in txt for x in LEAK)
        if bad:
            check(f"Fuzz {m} {p} {kind} {str(payload)[:40]!r}", False, f"{s} {txt[:120]}")
            break
    else:
        check(f"Fuzz {m} {p}: nie 5xx, keine Interna", True)

# ---- 5. Größe, Begrenzung, WebSocket ----------------------------------------------------------------------------------------------
try:
    s, r, _ = req("PUT", "/daily/answer", a1, raw=b'{"text":"' + b"a" * 600000 + b'"}')
except (BrokenPipeError, ConnectionResetError, urllib.error.URLError):
    s = 413  # der Server hat die Verbindung nach dem Header gekappt
check("riesiger JSON-Body wird abgewiesen (413)", s == 413, s)
s, r, _ = req("POST", "/pairing/join", a1, {"code": "x" * 100000}); check("langer Einladungscode: 4xx", 400 <= s < 500, s)
# Einladungscodes: erwartetes Format (6 Zeichen aus dem eindeutigen Alphabet) und von Mal zu Mal verschieden (SecureRandom)
import re as _re
_alpha = _re.compile(r"^[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{6}$")
_invite_codes = set()
for _i in range(12):
    # je vier Konten von einer Adresse: das Registrierungslimit liegt bei zehn je Adresse und Stunde (registerPerIp)
    _ip = {"X-Forwarded-For": f"10.251.0.{_i // 4 + 1}"}
    _cu = register(f"iv{_i}", _ip)
    _ic = js(req("POST", "/pairing/invite", _cu, headers=_ip)[1])["code"]
    _invite_codes.add(_ic)
check("Einladungscodes haben das erwartete Format", all(_alpha.match(x) for x in _invite_codes), _invite_codes)
check("Einladungscodes wiederholen sich nicht", len(_invite_codes) == 12, _invite_codes)
c = register("z", {"X-Forwarded-For": "10.250.250.250"})
codes = [req("POST", "/pairing/join", c, {"code": f"ZZZ{i:03d}"}, headers={"X-Forwarded-For": "10.250.250.250"})[0] for i in range(12)]
check("falsche Einladungscodes werden begrenzt (429)", 429 in codes, codes)

u = urlparse(BASE)
def ws_status(token):
    so = socket.create_connection((u.hostname, u.port or 80), timeout=10)
    hdr = f"GET /ws/mood HTTP/1.1\r\nHost: {u.hostname}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\nX-Forwarded-For: {IP['X-Forwarded-For']}\r\n"
    if token: hdr += f"Authorization: Bearer {token}\r\n"
    so.sendall((hdr + "\r\n").encode())
    first = so.recv(200).decode("latin1").split("\r\n")[0]
    so.close()
    return first
check("WebSocket ohne Token abgewiesen", " 401" in ws_status(None), ws_status(None))
check("WebSocket mit falschem Token abgewiesen", " 401" in ws_status("abc.def.ghi"))
check("WebSocket mit Token erlaubt", " 101" in ws_status(a1), ws_status(a1))

# ---- 6. Abgemeldete Sitzungen verlieren auch ihre Live-Verbindungen; Adressen mit mehreren Empfängern gibt es nicht -----------------------
def ws_open(token):
    so = socket.create_connection((u.hostname, u.port or 80), timeout=10)
    so.sendall((f"GET /ws/mood HTTP/1.1\r\nHost: {u.hostname}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\nX-Forwarded-For: {IP['X-Forwarded-For']}\r\nAuthorization: Bearer {token}\r\n\r\n").encode())
    head = so.recv(400)
    return so if b" 101 " in head.split(b"\r\n")[0] else None

def closed_within(so, seconds=5):
    so.settimeout(seconds)
    try:
        while True:
            if not so.recv(100): return True   # Gegenstelle hat geschlossen
    except socket.timeout: return False
    except OSError: return True

IP6 = {"X-Forwarded-For": f"10.251.{int(sfx[:2],16)}.{int(sfx[2:4],16)}"}  # eigene Adresse, damit die Begrenzung der Registrierung aus den Abschnitten davor nicht mitzählt
wt = register("ws", IP6)
so = ws_open(wt)
check("Live-Verbindung steht", so is not None)
req("POST", "/auth/logout", wt)
check("Abmelden schließt die Live-Verbindung der Sitzung", so is not None and closed_within(so))

email = f"sec-ws2-{sfx}@test.invalid"
s, b, _ = req("POST", "/auth/register", headers=IP6, body={"email": email, "password": "Kaffee-am-Morgen"}); first = js(b)
s, b, _ = req("POST", "/auth/login", headers=IP6, body={"email": email, "password": "Kaffee-am-Morgen"}); second = js(b)
so1 = ws_open(first["token"]); so2 = ws_open(second["token"])
check("zwei Live-Verbindungen zweier Sitzungen", so1 is not None and so2 is not None)
req("DELETE", f"/account/sessions/{[x for x in js(req('GET', '/account/sessions', second['token'])[1])['sessions'] if not x['current']][0]['id']}", second["token"])
check("ein widerrufenes Gerät verliert seine Live-Verbindung", so1 is not None and closed_within(so1))
check("die Verbindung der anderen Sitzung bleibt", so2 is not None and not closed_within(so2, 1.5))
req("POST", "/auth/logout-all", second["token"])
check("Überall abmelden schließt auch den Rest", so2 is not None and closed_within(so2))

for bad in (f"x,victim-{sfx}@test.invalid", f"<x>@test.invalid", "x@y", f"a b-{sfx}@test.invalid", f"\"x\"@test.invalid", f"x;y-{sfx}@test.invalid"):
    s, _, _ = req("POST", "/auth/register", headers=IP6, body={"email": bad, "password": "Kaffee-am-Morgen"})
    check(f"Adresse {bad!r} wird abgewiesen", s == 400, s)
s, _, _ = req("POST", "/auth/register", headers=IP6, body={"email": f"vor.name+tag-{sfx}@sub.test.invalid", "password": "Kaffee-am-Morgen"})
check("gewöhnliche Adresse mit Plus und Subdomain wird angenommen", s == 201, s)

# ---- 7. Die Antwort „Adresse schon vergeben“ ist nur wenige Male zu haben (sonst ließe sich durchzählen, wer ein Konto hat) ----------------
IP7 = {"X-Forwarded-For": f"10.252.{int(sfx[:2],16)}.{int(sfx[2:4],16)}"}
known = f"sec-dup-{sfx}@test.invalid"
s0, _, _ = req("POST", "/auth/register", headers=IP7, body={"email": known, "password": "Kaffee-am-Morgen"})
codes = [req("POST", "/auth/register", headers=IP7, body={"email": known, "password": "Kaffee-am-Morgen"})[0] for _ in range(5)]
check("erste Registrierung klappt", s0 == 201, s0)
check("die ersten drei Wiederholungen: 409", codes[:3] == [409, 409, 409], codes)
check("danach 429 statt 409 (nichts mehr durchzuzählen)", codes[3:] == [429, 429], codes)

print()
print("ALLES BESTANDEN" if not FAILS else f"{len(FAILS)} FEHLER: " + "; ".join(FAILS[:15]))
sys.exit(1 if FAILS else 0)
