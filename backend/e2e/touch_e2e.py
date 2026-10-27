#!/usr/bin/env python3
"""Berührungen gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/touch_e2e.py (legt Wegwerf-Konten an)."""
import base64, json, os, socket, struct, sys, time, urllib.error, urllib.request, uuid
from urllib.parse import urlparse

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
F = []

def req(m, p, t=None, b=None):
    h = {"Accept": "application/json", **IP}
    d = None
    if b is not None: d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t: h["Authorization"] = "Bearer " + t
    r = urllib.request.Request(BASE + p, data=d, method=m, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=30) as x: return x.status, json.loads(x.read() or b"null")
    except urllib.error.HTTPError as e:
        try: return e.code, json.loads(e.read() or b"null")
        except Exception: return e.code, None

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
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
    def send(self, text):
        data = text.encode(); mask = os.urandom(4)
        self.s.sendall(bytes([0x81, 0x80 | len(data)]) + mask + bytes(b ^ mask[i % 4] for i, b in enumerate(data)))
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
        while (m := self.recv(0.4)) is not None: out.append(m)
        return out
    def close(self): self.s.close()

def reg(tag):
    s, r = req("POST", "/auth/register", b={"email": f"tc-{tag}-{sfx}@test.invalid", "password": "Kaffee-am-Morgen"}); assert s == 201, r
    return r["token"]

a, b = reg("a"), reg("b")
_, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
solo = reg("s")
chk("ohne Partner 400", req("POST", "/touch/send", solo, {"kind": "kiss"})[0] == 400)
chk("ohne Token 401", req("POST", "/touch/send", None, {"kind": "kiss"})[0] == 401)
chk("unbekannte Art 400", req("POST", "/touch/send", a, {"kind": "slap"})[0] == 400)

wb = WS("/ws/touch", b); chk("WebSocket B verbunden", wb.ok); wb.drain()
wa = WS("/ws/touch", a); chk("WebSocket A verbunden", wa.ok); wa.drain()

s, _ = req("POST", "/touch/send", a, {"kind": "kiss"}); chk("Kuss senden", s == 200)
m = wb.recv(); chk("B bekommt Kuss live", m == {"type": "touch", "kind": "kiss"}, m)
# Eine gesendete Berührung zählt für den Streak der sendenden Person (die andere hat ja nichts getan)
_, sa = req("GET", "/streak", a); _, sb = req("GET", "/streak", b)
chk("Berührung zählt für den Streak des Absenders", sa["todayMine"] and not sa["todayPartner"] and not sb["todayMine"], (sa, sb))
chk("zweite Berührung sofort: 429 (Abstand)", req("POST", "/touch/send", a, {"kind": "nudge"})[0] == 429)
time.sleep(3.2)
s, _ = req("POST", "/touch/send", a, {"kind": "think"}); m = wb.recv(); chk("Ich denk an dich live", s == 200 and m and m["kind"] == "think", m)
time.sleep(3.2)
s, _ = req("POST", "/touch/send", a, {"kind": "nudge"}); m = wb.recv(); chk("Anstupsen live", s == 200 and m and m["kind"] == "nudge", m)

# --- Umarmung ---
time.sleep(3.2)
wa.drain(); wb.drain()
s, r = req("POST", "/touch/send", a, {"kind": "hug"}); chk("Umarmung einladen", s == 200 and r["hug"]["state"] == "sent", r)
ma, mb = wa.recv(), wb.recv()
chk("A sieht sent", ma and ma["state"] == "sent", ma); chk("B sieht invited", mb and mb["state"] == "invited", mb)
_, g = req("GET", "/touch/hug", b); chk("GET /touch/hug für B", g["state"] == "invited", g)
wb.send("hold"); time.sleep(0.2)
ma = [x for x in wa.drain() if x.get("type") == "hug"]; chk("A sieht, dass B hält", ma and ma[-1]["partnerHolding"] and ma[-1]["state"] == "sent", ma)
done = False
for i in range(6):
    wa.send("hold"); wb.send("hold"); time.sleep(1.0)
    msgs = [x for x in wb.drain() if x.get("type") == "hug"]
    if any(x["state"] == "both" for x in msgs): both = True
    if any(x["state"] == "done" for x in msgs): done = True; break
chk("beide halten: Umarmung geschafft", done)
_, sb = req("GET", "/streak", b); _, sa = req("GET", "/streak", a)
chk("geschaffte Umarmung zählt für beide im Streak", sa["todayMine"] and sa["todayPartner"] and sb["todayMine"] and sb["todayPartner"] and sa["current"] >= 1, (sa, sb))
_, g = req("GET", "/touch/hug", a); chk("danach keine Sitzung", g["state"] == "none", g)
# Loslassen setzt zurück
time.sleep(3.2); req("POST", "/touch/send", b, {"kind": "hug"}); wa.drain(); wb.drain()
wa.send("hold"); time.sleep(0.2); wa.send("release"); time.sleep(0.2)
_, g = req("GET", "/touch/hug", b); chk("Loslassen: wieder invited/sent", g["state"] == "sent", g)
wa.close(); time.sleep(0.5)
wb.send("hold"); time.sleep(0.2)
chk("A getrennt: B hält allein", req("GET", "/touch/hug", b)[1]["state"] == "holding")
wb.close()
print("\nFehlgeschlagen:", F if F else "keine"); sys.exit(1 if F else 0)
