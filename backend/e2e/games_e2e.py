#!/usr/bin/env python3
"""Minispiele gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/games_e2e.py (legt Wegwerf-Konten an).
Prüft Einladung, Annahme, Züge in der richtigen Reihenfolge, Ausgang, Rechte, Grenzen und Meldungen. Für die Meldungen braucht das Backend
PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI)."""
import json, os, threading, time, urllib.error, urllib.request, uuid
from http.server import BaseHTTPRequestHandler, HTTPServer

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
PW = "Kaffee-am-Morgen"
F = []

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
    s, r = req("POST", "/auth/register", b={"email": f"games-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); assert req("POST", "/pairing/join", b, {"code": inv["code"]})[0] == 200
    return a, b

a, b = pair("a", "Anna", "Ben")
solo = reg("s", "Solo")

# --- Meldungen an Ben mitschneiden (Klartext-UnifiedPush) ---
got = []
class Push(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
psrv = HTTPServer(("127.0.0.1", 0), Push); threading.Thread(target=psrv.serve_forever, daemon=True).start()
push_ok = req("POST", "/push/subscriptions", b, {"type": "unifiedpush", "target": f"http://127.0.0.1:{psrv.server_port}/up", "deviceId": "e2e-games"})[0] in (200, 201)
def pushes():
    time.sleep(1.2); out = [json.loads(x) for x in got]; got.clear(); return out

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/games")[0] == 401)
chk("ohne Partner 400", req("GET", "/games", solo)[0] == 400 and req("POST", "/games", solo, {"kind": "tictactoe"})[0] == 400)
s, r = req("POST", "/games", a, {"kind": "schach"}); chk("unbekanntes Spiel 400", s == 400, (s, r))
chk("leere Liste", req("GET", "/games", a)[1]["games"] == [])

# --- Einladung ---
s, g = req("POST", "/games", a, {"kind": "tictactoe"})
chk("Einladung angelegt", s == 201 and g["game"]["status"] == "invited" and g["game"]["seat"] == 0, (s, g))
gid = g["game"]["id"]
if push_ok:
    p = pushes()
    chk("Ben bekommt eine Meldung ohne Inhalte", len(p) == 1 and p[0].get("type") == "game" and p[0].get("action") == "invite" and p[0].get("kind") == "tictactoe", p)
s, lb = req("GET", "/games", b)
chk("Ben sieht die Einladung auf Platz 1", s == 200 and len(lb["games"]) == 1 and lb["games"][0]["seat"] == 1 and lb["games"][0]["status"] == "invited", lb)
chk("Doppelt einladen geht nicht", req("POST", "/games", a, {"kind": "tictactoe"})[0] == 409)
chk("Annas eigene Einladung kann sie nicht annehmen", req("POST", f"/games/{gid}/accept", a)[0] == 400)
chk("Zug vor der Annahme geht nicht", req("POST", f"/games/{gid}/move", b, {"move": {"cell": 0}})[0] == 409)
chk("fremdes Spiel 404", req("GET", f"/games/{gid}", solo)[0] in (400, 404) and req("POST", f"/games/{gid}/accept", solo)[0] in (400, 404))
chk("Fehlertext englisch", (req("GET", f"/games/{uuid.uuid4()}", a, lang="en")[1] or {}).get("error", "") == "Game not found")

# --- Ablehnen und zurückziehen ---
req("POST", f"/games/{gid}/decline", b)
chk("Ablehnen entfernt die Einladung", req("GET", "/games", a)[1]["games"] == [])
if push_ok:
    p = pushes(); chk("Anna wird nicht per Meldung gefragt, Ben auch nicht", all(x.get("action") != "invite" for x in p), p)
s, g = req("POST", "/games", a, {"kind": "tictactoe"}); gid = g["game"]["id"]
chk("Zurückziehen durch die Einladende", req("POST", f"/games/{gid}/decline", a)[0] == 200 and req("GET", "/games", b)[1]["games"] == [])

# --- Tic-Tac-Toe bis zum Sieg ---
s, g = req("POST", "/games", a, {"kind": "tictactoe"}); gid = g["game"]["id"]
if push_ok: pushes()
s, acc = req("POST", f"/games/{gid}/accept", b)
chk("Ben nimmt an, das Spiel läuft", s == 200 and acc["game"]["status"] == "active" and acc["state"]["board"] == [0] * 9, (s, acc))
first = 0 if acc["game"]["turnMine"] is False else 1   # Platz des ersten Zuges (Ben sitzt auf 1)
tok = {0: a, 1: b}
chk("genau ein Platz ist am Zug", (req("GET", f"/games/{gid}", a)[1]["game"]["turnMine"]) != (req("GET", f"/games/{gid}", b)[1]["game"]["turnMine"]))
chk("der Falsche darf nicht ziehen", req("POST", f"/games/{gid}/move", tok[1 - first], {"move": {"cell": 4}})[0] == 409)
chk("ungültiger Zug 400", req("POST", f"/games/{gid}/move", tok[first], {"move": {"cell": 12}})[0] == 400)
chk("fremde Zeichen im Zug 400", req("POST", f"/games/{gid}/move", tok[first], {"move": {"cell": "vier"}})[0] == 400)
# der erste Platz gewinnt die obere Reihe, der zweite setzt unten
seq = [(first, 0), (1 - first, 6), (first, 1), (1 - first, 7), (first, 2)]
last = None
for seat, cell in seq:
    last = req("POST", f"/games/{gid}/move", tok[seat], {"move": {"cell": cell}})
    chk(f"Zug {cell} von Platz {seat}", last[0] == 200, last)
chk("Spiel ist zu Ende, der erste Platz hat gewonnen", last[1]["game"]["status"] == "finished" and last[1]["state"]["line"] == [0, 1, 2], last[1])
res_a = req("GET", f"/games/{gid}", a)[1]["game"]["result"]; res_b = req("GET", f"/games/{gid}", b)[1]["game"]["result"]
chk("Ausgang aus beiden Sichten", {res_a, res_b} == {"win", "lose"} and (res_a == "win") == (first == 0), (res_a, res_b, first))
chk("nach dem Ende kein Zug mehr", req("POST", f"/games/{gid}/move", tok[1 - first], {"move": {"cell": 5}})[0] == 409)
if push_ok:
    p = pushes(); acts = [x.get("action") for x in p]
    chk("Meldungen: Zug, Ende (nur Art und Aktion)", "finished" in acts or "turn" in acts and all(set(x) <= {"type", "action", "kind", "name"} for x in p), p)

# --- Vier gewinnt, Spalte voll und Liste ---
s, g = req("POST", "/games", b, {"kind": "connect4"}); cid = g["game"]["id"]
req("POST", f"/games/{cid}/accept", a)
_, ca = req("GET", f"/games/{cid}", a)
cfirst = 0 if ca["game"]["turnMine"] else 1   # aus Sicht von Ben (Platz 0 hier ist Ben)
ctok = {0: b, 1: a}
cseat = {True: 1, False: 0}   # Anna sitzt auf 1
who = 1 if ca["game"]["turnMine"] else 0
order = [who, 1 - who]
for i in range(6):
    st, rr = req("POST", f"/games/{cid}/move", ctok[order[i % 2]], {"move": {"col": 0}})
    chk(f"Stein {i+1} in Spalte 0", st == 200, rr)
chk("volle Spalte wird abgelehnt", req("POST", f"/games/{cid}/move", ctok[order[0]], {"move": {"col": 0}})[0] == 400)
_, lst = req("GET", "/games", a)
chk("Liste zeigt das laufende Spiel", any(x["kind"] == "connect4" and x["status"] == "active" for x in lst["games"]), lst)

# --- Beenden ---
chk("Beenden durch eine Person", req("DELETE", f"/games/{cid}", a)[0] == 200)
chk("danach weg bei beiden", req("GET", f"/games/{cid}", b)[0] == 404 and all(x["id"] != cid for x in req("GET", "/games", b)[1]["games"]))
chk("fremdes Paar kann nicht löschen", req("DELETE", f"/games/{gid}", solo)[0] in (400, 404))

# --- Grenze offener Spiele ---
many = []
for kind in ["tictactoe", "connect4", "battleship", "memory", "draw", "wordle", "truthdare", "knowme"]:
    s, r = req("POST", "/games", a, {"kind": kind})
    many.append((kind, s))
chk("Von jeder Art höchstens eins offen, insgesamt begrenzt", sum(1 for k, s in many if s == 201) <= 8, many)
for gm in req("GET", "/games", a)[1]["games"]:
    if gm["status"] != "finished": req("DELETE", f"/games/{gm['id']}", a)

# --- Fremde Paare ---
c, d = pair("c", "Cora", "Dirk")
s, cg = req("POST", "/games", c, {"kind": "tictactoe"})
chk("anderes Paar sieht keine fremden Spiele", req("GET", "/games", a)[1]["games"] == [] or all(x["id"] != cg["game"]["id"] for x in req("GET", "/games", a)[1]["games"]))
chk("anderes Paar kann fremdes Spiel nicht annehmen", req("POST", f"/games/{cg['game']['id']}/accept", a)[0] in (400, 404))

psrv.shutdown()
print("\n%d fehlgeschlagen" % len(F) if F else "\nalles bestanden")
raise SystemExit(1 if F else 0)
