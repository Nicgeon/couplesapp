#!/usr/bin/env python3
"""Countdowns gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/countdown_e2e.py (legt Wegwerf-Konten an)."""
import base64, datetime, json, os, socket, struct, sys, urllib.error, urllib.request, uuid
from urllib.parse import urlparse

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
F = []

def req(m, p, t=None, b=None, lang=None):
    h = {"Accept": "application/json", **IP}
    d = None
    if b is not None: d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t: h["Authorization"] = "Bearer " + t
    if lang: h["Accept-Language"] = lang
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
    def __init__(self, path, token=None):
        u = urlparse(BASE); self.s = socket.create_connection((u.hostname, u.port or 80), timeout=5)
        key = base64.b64encode(os.urandom(16)).decode()
        auth = f"Authorization: Bearer {token}\r\n" if token else ""
        self.s.sendall((f"GET {path} HTTP/1.1\r\nHost: {u.hostname}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n{auth}X-Forwarded-For: {IP['X-Forwarded-For']}\r\n\r\n").encode())
        buf = b""
        while b"\r\n\r\n" not in buf: buf += self.s.recv(1)
        self.status = int(buf.split(b"\r\n")[0].split()[1]); self.ok = self.status == 101
    def recv(self, timeout=3):
        self.s.settimeout(timeout)
        try:
            h = self.s.recv(2)
            if len(h) < 2: return None
            n = h[1] & 0x7F
            if n == 126: n = struct.unpack(">H", self.s.recv(2))[0]
            data = b""
            while len(data) < n: data += self.s.recv(n - len(data))
            return data.decode() if h[0] & 0x0F == 1 else None
        except (socket.timeout, TimeoutError): return None
    def drain(self):
        out = []
        while (m := self.recv(0.4)) is not None: out.append(m)
        return out
    def close(self): self.s.close()

def reg(tag):
    s, r = req("POST", "/auth/register", b={"email": f"cd-{tag}-{sfx}@test.invalid", "password": "Kaffee-am-Morgen"}); assert s == 201, r
    return r["token"]

def pair(tag):
    a, b = reg(tag + "1"), reg(tag + "2")
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

def iso(d): return d.isoformat()

a, b = pair("a"); c1, c2 = pair("c")
solo = reg("s")
chk("ohne Partner 400", req("GET", "/countdowns", solo)[0] == 400)
chk("ohne Token 401", req("GET", "/countdowns")[0] == 401)
chk("Live-Verbindung ohne Token 401", WS("/ws/countdowns").status == 401)
chk("Live-Verbindung mit falschem Token 401", WS("/ws/countdowns", "kein.gueltiges.token").status == 401)
wb = WS("/ws/countdowns", b); chk("Live-Verbindung des Partners steht", wb.ok, wb.status); wb.drain()

# --- ohne Paar-Datum gibt es keinen Jahrestag ---
s, r = req("GET", "/countdowns", a); chk("leer ohne Datum", s == 200 and r["countdowns"] == [] and r["today"], r)
today = datetime.date.fromisoformat(r["today"])

# --- Jahrestag als Standard-Countdown aus dem Paar-Datum ---
anniv = (today + datetime.timedelta(days=40)).replace(year=today.year - 3) if (today + datetime.timedelta(days=40)).month != 2 or (today + datetime.timedelta(days=40)).day != 29 else None
anniv = anniv or (today + datetime.timedelta(days=41)).replace(year=today.year - 3)
days_to = (datetime.date(today.year, anniv.month, anniv.day) - today).days
s, r = req("PATCH", "/pairing/anniversary", a, {"date": iso(anniv)}); chk("Paar-Datum setzen", s == 200, r)
chk("Partner bekommt eine Live-Meldung zum Paar-Datum", len(wb.drain()) >= 1)
s, r = req("GET", "/countdowns", a); items = r["countdowns"]
chk("Jahrestag ist da", s == 200 and len(items) == 1 and items[0]["kind"] == "anniversary", r)
an = items[0]
chk("Jahrestag: Felder", an["title"] == "" and an["yearly"] and an["icon"] == "ring" and an["by"] is None and an["remind"] == [7, 30] and not an["past"], an)
chk("Jahrestag: Anlegezeitpunkt vorhanden", datetime.datetime.fromisoformat(an["createdAt"].replace("Z", "+00:00")).year >= today.year, an)
chk("Jahrestag: Tage und Jahre", an["daysLeft"] == days_to and an["years"] == today.year - anniv.year + (1 if days_to > 0 and datetime.date(today.year, anniv.month, anniv.day) < today else 0) or an["years"] >= 3, an)
s, rb = req("GET", "/countdowns", b); chk("Partner sieht ihn auch", s == 200 and [i["kind"] for i in rb["countdowns"]] == ["anniversary"], rb)

# --- der Jahrestag lässt sich nur in den Erinnerungen ändern ---
aid = an["id"]
for body, name in (({"title": "x"}, "Name"), ({"date": iso(today)}, "Datum"), ({"icon": "heart"}, "Symbol"), ({"yearly": False}, "Wiederholung")):
    s, r = req("PATCH", f"/countdowns/{aid}", a, body); chk(f"Jahrestag: {name} nicht änderbar", s == 400, r)
s, r = req("PATCH", f"/countdowns/{aid}", a, {"remind": [1, 7]}); chk("Jahrestag: Erinnerungen änderbar", s == 200 and r["remind"] == [1, 7], r)
s, r = req("PATCH", f"/countdowns/{aid}", b, {"remind": [5]}); chk("ungültige Erinnerung abgelehnt", s == 400, r)
s, r = req("DELETE", f"/countdowns/{aid}", a); chk("Jahrestag nicht löschbar", s == 400, r)
new_anniv = anniv.replace(year=anniv.year - 1)
req("PATCH", "/pairing/anniversary", b, {"date": iso(new_anniv)})
_, r = req("GET", "/countdowns", a)
chk("Datum der Paar-Seite zieht nach", r["countdowns"][0]["date"] == iso(new_anniv) and r["countdowns"][0]["years"] == an["years"] + 1, r)

# --- eigene Countdowns ---
def create(t, body, lang=None): return req("POST", "/countdowns", t, body, lang)
d5, d20, past = today + datetime.timedelta(days=5), today + datetime.timedelta(days=20), today - datetime.timedelta(days=9)
wb.drain()
s, c5 = create(a, {"title": "Urlaub in Italien", "date": iso(d5), "icon": "plane", "remind": [1, 7, 30]}); chk("anlegen", s == 201 and c5["daysLeft"] == 5 and c5["by"] == "me" and c5["remind"] == [1, 7, 30] and not c5["yearly"], c5)
chk("Anlegen meldet dem Partner live", len(wb.drain()) >= 1)
s, c20 = create(b, {"title": "Konzert", "date": iso(d20), "icon": "ticket"}); chk("Partner legt an, Standard: 1 Woche vorher", s == 201 and c20["by"] == "me" and c20["remind"] == [7], c20)
s, cp = create(a, {"title": "Wochenende am See", "date": iso(past), "icon": "home", "remind": []}); chk("Vergangenes anlegbar, ohne Erinnerungen", s == 201 and cp["past"] and cp["daysLeft"] == -9 and cp["remind"] == [], cp)
yr = (today + datetime.timedelta(days=3)).replace(year=today.year - 2) if not ((today + datetime.timedelta(days=3)).month == 2 and (today + datetime.timedelta(days=3)).day == 29) else (today + datetime.timedelta(days=4)).replace(year=today.year - 2)
s, cy = create(a, {"title": "Geburtstag", "date": iso(yr), "icon": "cake", "yearly": True}); chk("jährlich in der Vergangenheit springt aufs nächste Mal", s == 201 and 0 < cy["daysLeft"] <= 4 and cy["yearly"] and cy["years"] == 2 and not cy["past"], cy)

s, r = req("GET", "/countdowns", a); order = [(i["kind"], i["title"]) for i in r["countdowns"]]
chk("Reihenfolge: bald zuerst, Vergangenes zuletzt", [t for k, t in order] == ["Geburtstag", "Urlaub in Italien", "Konzert", "", "Wochenende am See"], order)
_, rb = req("GET", "/countdowns", b); chk("Partner sieht „von ihr/ihm“", [i["by"] for i in rb["countdowns"] if i["title"] == "Urlaub in Italien"] == ["partner"], rb)

# --- Eingaben ---
chk("leerer Name abgelehnt", create(a, {"title": "  ", "date": iso(d5)})[0] == 400)
chk("zu langer Name abgelehnt", create(a, {"title": "x" * 61, "date": iso(d5)})[0] == 400)
chk("kaputtes Datum abgelehnt", create(a, {"title": "x", "date": "2026-13-40"})[0] == 400)
chk("Datum außerhalb des Bereichs abgelehnt", create(a, {"title": "x", "date": "1800-01-01"})[0] == 400 and create(a, {"title": "x", "date": "2200-01-01"})[0] == 400)
chk("unbekanntes Symbol abgelehnt", create(a, {"title": "x", "date": iso(d5), "icon": "bomb"})[0] == 400)
chk("ungültige Erinnerung abgelehnt", create(a, {"title": "x", "date": iso(d5), "remind": [3]})[0] == 400 and create(a, {"title": "x", "date": iso(d5), "remind": [7, 7]})[0] == 400)
s, r = create(a, {"title": "x", "date": "kaputt"}, lang="en"); chk("Fehlertext englisch", s == 400 and r["error"] == "Invalid date", r)
s, r = create(a, {"title": "x", "date": "kaputt"}); chk("Fehlertext deutsch", s == 400 and r["error"] == "Ungültiges Datum", r)

# --- beide dürfen ändern und löschen ---
s, r = req("PATCH", f"/countdowns/{c5['id']}", b, {"title": "Urlaub am Meer", "icon": "heart", "date": iso(d5 + datetime.timedelta(days=1)), "yearly": True, "remind": [30]})
chk("Partner ändert alles", s == 200 and r["title"] == "Urlaub am Meer" and r["icon"] == "heart" and r["daysLeft"] == 6 and r["yearly"] and r["remind"] == [30] and r["by"] == "partner", r)
chk("ungültige Änderung abgelehnt", req("PATCH", f"/countdowns/{c5['id']}", a, {"icon": "bomb"})[0] == 400 and req("PATCH", f"/countdowns/{c5['id']}", a, {"title": ""})[0] == 400 and req("PATCH", f"/countdowns/{c5['id']}", a, {"date": "x"})[0] == 400)
s, r = req("DELETE", f"/countdowns/{cp['id']}", b); chk("Partner löscht", s == 200, r)
_, r = req("GET", "/countdowns", a); chk("gelöscht ist weg", cp["id"] not in [i["id"] for i in r["countdowns"]], r)

# --- anderes Paar ---
_, r = req("GET", "/countdowns", c1); chk("anderes Paar sieht nichts", r["countdowns"] == [], r)
for m, body in (("PATCH", {"title": "x"}), ("DELETE", None)):
    s, _ = req(m, f"/countdowns/{c5['id']}", c1, body); chk(f"anderes Paar: {m} fremder Countdown gesperrt", s == 404, s)
chk("unbekannte ID 404", req("DELETE", f"/countdowns/{uuid.uuid4()}", a)[0] == 404 and req("PATCH", "/countdowns/keine-id", a, {"title": "x"})[0] == 404)

# --- Grenze: 30 eigene je Paar ---
n = len([i for i in req("GET", "/countdowns", c1)[1]["countdowns"] if i["kind"] == "custom"])
for i in range(30 - n):
    s, r = create(c1, {"title": f"Nr {i}", "date": iso(d20)}); assert s == 201, r
s, r = create(c2, {"title": "zu viel", "date": iso(d20)}); chk("31. Countdown abgelehnt", s == 400 and "30" in r["error"], r)
s, r = create(c2, {"title": "zu viel", "date": iso(d20)}, lang="en"); chk("Grenze englisch", s == 400 and "30 countdowns" in r["error"], r)

print()
print("ALLE BESTANDEN" if not F else f"{len(F)} FEHLER: " + "; ".join(F))
sys.exit(1 if F else 0)
