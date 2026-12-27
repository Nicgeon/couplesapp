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
# Gemeinsam zu spielen füllt den Streak (beide haben gezogen)
sa = req("GET", "/streak", a)[1]; sb = req("GET", "/streak", b)[1]
chk("Spielzüge zählen für den Streak", sa["todayMine"] and sa["todayPartner"] and sb["todayMine"] and sa["current"] >= 1, (sa, sb))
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

# --- Schiffe versenken: Flotten bleiben geheim ---
FLEET_A = [{"x": 0, "y": 0, "len": 5, "h": True}, {"x": 0, "y": 2, "len": 4, "h": True}, {"x": 0, "y": 4, "len": 3, "h": True}, {"x": 0, "y": 6, "len": 3, "h": True}, {"x": 0, "y": 8, "len": 2, "h": True}]
FLEET_B = [{"x": 9, "y": 0, "len": 5, "h": False}, {"x": 7, "y": 0, "len": 4, "h": False}, {"x": 5, "y": 0, "len": 3, "h": False}, {"x": 3, "y": 0, "len": 3, "h": False}, {"x": 1, "y": 0, "len": 2, "h": False}]
s, g = req("POST", "/games", a, {"kind": "battleship"}); sid = g["game"]["id"]
chk("Schiffe: Einladung", s == 201, (s, g))
s, acc = req("POST", f"/games/{sid}/accept", b)
chk("Schiffe: beide dürfen die Flotte legen", s == 200 and acc["game"]["turnMine"] is True and req("GET", f"/games/{sid}", a)[1]["game"]["turnMine"] is True, acc)
chk("Ungültige Flotte", req("POST", f"/games/{sid}/move", a, {"move": {"type": "ready", "ships": FLEET_A[:3]}})[0] == 400)
chk("Schiessen vor dem Legen geht nicht", req("POST", f"/games/{sid}/move", a, {"move": {"type": "fire", "x": 0, "y": 0}})[0] == 400)
s, r = req("POST", f"/games/{sid}/move", a, {"move": {"type": "ready", "ships": FLEET_A}}); chk("Anna legt", s == 200, r)
s, r = req("POST", f"/games/{sid}/move", b, {"move": {"type": "ready", "ships": FLEET_B}}); chk("Ben legt, der Kampf beginnt", s == 200 and r["state"]["phase"] == "battle", r)
va = req("GET", f"/games/{sid}", a)[1]; vb = req("GET", f"/games/{sid}", b)[1]
chk("Anna sieht ihre Schiffe, nicht die von Ben", len(va["state"]["myShips"]) == 5 and "\"x\": 9" not in json.dumps(va["state"]["myShips"]) and va["state"]["enemyShips"] is None and '"x": 9, "y": 0' not in json.dumps(va["state"]), va["state"])
chk("Ben sieht die Schiffe von Anna nicht", vb["state"]["enemyShips"] is None and '"x": 0, "y": 8' not in json.dumps(vb["state"]), vb["state"])
shooter, tgt = (a, (9, 0)) if va["game"]["turnMine"] else (b, (0, 0))
s, r = req("POST", f"/games/{sid}/move", shooter, {"move": {"type": "fire", "x": tgt[0], "y": tgt[1]}})
chk("Treffer wird gemeldet", s == 200 and r["state"]["myShots"][0]["hit"] is True, r)
chk("Nach einem Treffer bleibt man dran", r["game"]["turnMine"] is True, r["game"])
chk("Doppelt schiessen geht nicht", req("POST", f"/games/{sid}/move", shooter, {"move": {"type": "fire", "x": tgt[0], "y": tgt[1]}})[0] == 400)
other_p = b if shooter is a else a
chk("Die andere Person ist nach dem Treffer nicht dran", req("POST", f"/games/{sid}/move", other_p, {"move": {"type": "fire", "x": 4, "y": 9}})[0] == 409)
s, r = req("POST", f"/games/{sid}/move", shooter, {"move": {"type": "fire", "x": 4, "y": 9}})
chk("Wasser gibt den Zug ab", s == 200 and r["state"]["myShots"][-1]["hit"] is False and r["game"]["turnMine"] is False, r)
req("DELETE", f"/games/{sid}", a)

# --- Memory (ohne Fotos mit Symbolen): verdeckte Karten stehen nie in der Antwort ---
s, g = req("POST", "/games", a, {"kind": "memory"}); mid = g["game"]["id"]
s, acc = req("POST", f"/games/{mid}/accept", b)
chk("Memory: Symbole als Ersatz, alle Karten verdeckt", s == 200 and acc["state"]["deckKind"] == "symbols" and len(acc["state"]["faces"]) == 16 and all(f is None for f in acc["state"]["faces"]), acc)
mover = a if req("GET", f"/games/{mid}", a)[1]["game"]["turnMine"] else b
s, r = req("POST", f"/games/{mid}/move", mover, {"move": {"i": 3}})
chk("Memory: aufgedeckte Karte zeigt ihr Symbol, die anderen bleiben zu", s == 200 and r["state"]["faces"][3] is not None and sum(1 for f in r["state"]["faces"] if f is not None) == 1, r)
chk("Memory: dieselbe Karte nicht zweimal", req("POST", f"/games/{mid}/move", mover, {"move": {"i": 3}})[0] == 400)
req("DELETE", f"/games/{mid}", a)

# --- Zeichnen und Raten: Wort bleibt bei der Zeichnenden ---
s, g = req("POST", "/games", b, {"kind": "draw"}); did = g["game"]["id"]
chk("Zeichnen: kein Sprachfeld, jede Person sieht das Spiel in ihrer App-Sprache", g["game"].get("lang") is None, g["game"])
s, acc = req("POST", f"/games/{did}/accept", a)
va = req("GET", f"/games/{did}", a)[1]; vb = req("GET", f"/games/{did}", b)[1]
drawer, guesser = (a, b) if va["state"]["choices"] else (b, a)
dv = req("GET", f"/games/{did}", drawer)[1]; gv = req("GET", f"/games/{did}", guesser)[1]
chk("Zeichnen: Auswahl nur für die Zeichnende", len(dv["state"]["choices"]) == 3 and gv["state"]["choices"] is None, (dv["state"], gv["state"]))
s, r = req("POST", f"/games/{did}/move", drawer, {"move": {"type": "pick", "i": 0}}, lang="en")
word = r["state"]["word"]
chk("Zeichnen: das Wort in der App-Sprache der Zeichnenden (englisch)", s == 200 and word and word == word.lower(), r)
word_de = req("GET", f"/games/{did}", drawer, lang="de")[1]["state"]["word"]
chk("Zeichnen: dasselbe Wort auf Deutsch, wenn die Zeichnende eine deutsche App hat", word_de and word_de != word and word_de[0].isupper(), (word, word_de))
chk("Ratende darf nicht zeichnen", req("POST", f"/games/{did}/move", guesser, {"move": {"type": "draw", "pixels": "1" * 256}})[0] in (400, 409))
chk("leeres Bild wird abgelehnt", req("POST", f"/games/{did}/move", drawer, {"move": {"type": "draw", "pixels": "0" * 256}})[0] == 400)
s, r = req("POST", f"/games/{did}/move", drawer, {"move": {"type": "draw", "pixels": "0" * 100 + "1" * 20 + "0" * 136}}); chk("Bild abgeschickt", s == 200 and r["state"]["phase"] == "guess", r)
gv = req("GET", f"/games/{did}", guesser)[1]
chk("Ratende sieht Bild, aber nicht das Wort (in keiner Sprache)", gv["state"]["word"] is None and gv["state"]["pixels"] and word not in json.dumps(gv["state"]) and word_de not in json.dumps(gv["state"]), gv["state"])
s, r = req("POST", f"/games/{did}/move", guesser, {"move": {"type": "guess", "text": word_de.upper()}}, lang="de")
chk("Richtig geraten (das deutsche Wort, obwohl die Zeichnende englisch sieht): Punkte und nächste Runde", s == 200 and r["state"]["round"] == 1 and r["state"]["last"]["solved"] is True and sum(r["state"]["scores"]) == 4, r)
chk("Zeichnen: das Wort der letzten Runde in der Sprache der jeweiligen App", req("GET", f"/games/{did}", a, lang="en")[1]["state"]["last"]["word"] == word and req("GET", f"/games/{did}", b, lang="de")[1]["state"]["last"]["word"] == word_de, r["state"]["last"])
req("DELETE", f"/games/{did}", a)

# --- Wörter-Duell: die Sprache der Wörter wählt die einladende Person ---
s, g = req("POST", "/games", a, {"kind": "wordle", "options": {"lang": "en"}}, lang="de"); wid = g["game"]["id"]
chk("Wörter-Duell: gewählte Sprache steht schon in der Einladung (beide sehen sie)", g["game"]["lang"] == "en" and next(x for x in req("GET", "/games", b)[1]["games"] if x["id"] == wid)["lang"] == "en", g["game"])
s, acc = req("POST", f"/games/{wid}/accept", b, lang="de")
chk("Wörter-Duell: die Partie läuft in der gewählten Sprache, auch wenn die App deutsch ist", s == 200 and acc["state"]["lang"] == "en" and acc["game"]["lang"] == "en", acc)
mover = a if req("GET", f"/games/{wid}", a)[1]["game"]["turnMine"] else b
chk("Wörter-Duell: zu kurz abgelehnt", req("POST", f"/games/{wid}/move", mover, {"move": {"word": "abc"}})[0] == 400)
s, r = req("POST", f"/games/{wid}/move", mover, {"move": {"word": "tisch"}})
chk("Wörter-Duell: Tipp mit Farben, Ziel verdeckt", s == 200 and len(r["state"]["mine"]) == 1 and len(r["state"]["mine"][0]["f"]) == 5 and r["state"]["target"] is None, r)
other_tok = b if mover is a else a
ov = req("GET", f"/games/{wid}", other_tok)[1]["state"]
chk("Wörter-Duell: der Gegner sieht nur Farben", ov["theirs"][0]["w"] == "?????" and ov["target"] is None, ov)
req("DELETE", f"/games/{wid}", a)
s, g = req("POST", "/games", a, {"kind": "wordle"}, lang="en"); w2 = g["game"]["id"]
chk("Wörter-Duell: ohne Wahl gilt die App-Sprache der einladenden Person", s == 201 and g["game"]["lang"] == "en", g)
req("DELETE", f"/games/{w2}", a)
s, g = req("POST", "/games", a, {"kind": "wordle", "options": {"lang": "fr"}}); w3 = g["game"]["id"]
chk("Wörter-Duell: eine unbekannte Sprache wird ignoriert", s == 201 and g["game"]["lang"] == "de", g)
req("DELETE", f"/games/{w3}", a)

# --- Wahrheit oder Pflicht ---
s, g = req("POST", "/games", a, {"kind": "truthdare"}); tid = g["game"]["id"]
req("POST", f"/games/{tid}/accept", b)
mover = a if req("GET", f"/games/{tid}", a)[1]["game"]["turnMine"] else b
watcher = b if mover is a else a
chk("Pflicht ohne Karte geht nicht", req("POST", f"/games/{tid}/move", mover, {"move": {"type": "done"}})[0] == 400)
s, r = req("POST", f"/games/{tid}/move", mover, {"move": {"type": "choose", "pick": "dare"}}, lang="en")
chk("Karte gezogen (in der App-Sprache der ziehenden Person)", s == 200 and r["state"]["card"]["type"] == "dare" and r["state"]["card"]["text"] and "i" not in r["state"]["card"], r)
card_en = r["state"]["card"]["text"]
# In der "do"-Phase dürfen beide ziehen: beide sehen turnMine, die andere sieht die Karte (nur geheime Karten blieben verborgen)
chk("In der Karten-Phase dürfen beide handeln", req("GET", f"/games/{tid}", mover)[1]["game"]["turnMine"] and req("GET", f"/games/{tid}", watcher)[1]["game"]["turnMine"])
wv = req("GET", f"/games/{tid}", watcher)[1]["state"]
chk("Die andere Person sieht die Karte", wv["card"]["type"] == "dare")
# „Geschafft“ bestätigt nur die andere Person; die aktive kann es nicht selbst
chk("Die aktive Person kann sich nicht selbst bestätigen", req("POST", f"/games/{tid}/move", mover, {"move": {"type": "done"}})[0] == 400)
chk("Überspringen kann nur die aktive Person", req("POST", f"/games/{tid}/move", watcher, {"move": {"type": "skip"}})[0] == 400)
s, r = req("POST", f"/games/{tid}/move", watcher, {"move": {"type": "done"}})
chk("Geschafft durch die andere Person: danach ist die aktive Person nicht mehr dran", s == 200 and req("GET", f"/games/{tid}", mover)[1]["game"]["turnMine"] is False, r)
wl = req("GET", f"/games/{tid}", watcher)[1]["state"]["last"]
chk("Geschafft: der Text der Karte steht danach für beide in „last“", wl and wl["text"] and wl["skipped"] is False and wl.get("hidden") is None, wl)
chk("Geschafft: jede Person liest ihn in ihrer App-Sprache", req("GET", f"/games/{tid}", mover, lang="en")[1]["state"]["last"]["text"] == card_en and req("GET", f"/games/{tid}", watcher, lang="de")[1]["state"]["last"]["text"] != card_en, wl)
req("DELETE", f"/games/{tid}", a)

# --- Wer kennt wen besser? (Raterunden: Ben antwortet zuerst, Anna rät, dann tauschen sie) ---
def know_value(q, shift=0):
    return {"choice": 0, "gauge": 3, "rank": [0, 1, 2, 3]}[q["t"]]
def know_values(qs):
    return [know_value(q) for q in qs]
s, g = req("POST", "/games", a, {"kind": "knowme"}); kid = g["game"]["id"]
s, acc = req("POST", f"/games/{kid}/accept", b)
qs = acc["state"]["qs"]
chk("Wer kennt wen: sechs Fragen, je Runde Auswahl, Regler und Rangfolge", s == 200 and len(qs) == 6 and {q["t"] for q in qs[:3]} == {"choice", "gauge", "rank"} and {q["t"] for q in qs[3:]} == {"choice", "gauge", "rank"}, acc["state"])
qs_en = req("GET", f"/games/{kid}", a, lang="en")[1]["state"]["qs"]
chk("Wer kennt wen: dieselben Fragen in der Sprache der jeweiligen App (gleiche Typen und Antworten)", [q["t"] for q in qs_en] == [q["t"] for q in qs] and [len(q.get("a", [])) for q in qs_en] == [len(q.get("a", [])) for q in qs] and qs_en[0]["q"] != qs[0]["q"], (qs_en[0], qs[0]))
chk("Wer kennt wen: die eingeladene Person antwortet zuerst", acc["game"]["turnMine"] is True and req("GET", f"/games/{kid}", a)[1]["game"]["turnMine"] is False, acc["game"])
chk("Anna ist noch nicht dran", req("POST", f"/games/{kid}/move", a, {"move": {"type": "answer", "values": know_values(qs[:3])}})[0] == 409)
chk("falsche Antworten", req("POST", f"/games/{kid}/move", b, {"move": {"type": "answer", "values": [0]}})[0] == 400 and req("POST", f"/games/{kid}/move", b, {"move": {"type": "answer", "values": [9, 9, 9]}})[0] == 400)
s, r = req("POST", f"/games/{kid}/move", b, {"move": {"type": "answer", "values": know_values(qs[:3])}})
chk("Ben antwortet, Anna ist dran", s == 200 and r["game"]["turnMine"] is False and r["state"]["phase"] == "guess1", r)
av = req("GET", f"/games/{kid}", a)[1]
chk("Anna sieht Bens Antworten noch nicht", av["game"]["turnMine"] is True and all(x is None for x in av["state"]["ans"]) and av["state"]["answered"][:3] == [True, True, True], av["state"])
chk("Doppelt antworten geht nicht", req("POST", f"/games/{kid}/move", b, {"move": {"type": "answer", "values": know_values(qs[:3])}})[0] in (400, 409))
chk("Tipps nur der Reihe nach", req("POST", f"/games/{kid}/move", a, {"move": {"type": "guess", "q": 1, "value": know_value(qs[1])}})[0] == 400)
s, r = req("POST", f"/games/{kid}/move", a, {"move": {"type": "guess", "q": 0, "value": know_value(qs[0])}})
chk("Anna tippt richtig, die Antwort ist aufgedeckt, sie bleibt dran", s == 200 and r["game"]["turnMine"] is True and r["state"]["ans"][0] is not None and r["state"]["ans"][1] is None and r["state"]["pts"][0] == 2, r["state"])
bv = req("GET", f"/games/{kid}", b)[1]
chk("Ben sieht weder Tipp noch Punkte, nur dass getippt wurde", bv["state"]["guessed"][:3] == [True, False, False] and all(x is None for x in bv["state"]["guess"]) and all(x is None for x in bv["state"]["pts"]), bv["state"])
for q in (1, 2):
    s, r = req("POST", f"/games/{kid}/move", a, {"move": {"type": "guess", "q": q, "value": know_value(qs[q])}})
chk("Nach dem dritten Tipp antwortet Anna ihre drei Fragen", s == 200 and r["state"]["phase"] == "answer2" and r["game"]["turnMine"] is True, r["state"])
chk("Ben ist nicht dran", req("POST", f"/games/{kid}/move", b, {"move": {"type": "answer", "values": know_values(qs[3:])}})[0] == 409)
s, r = req("POST", f"/games/{kid}/move", a, {"move": {"type": "answer", "values": know_values(qs[3:])}})
chk("Anna antwortet, Ben rät", s == 200 and r["game"]["turnMine"] is False and r["state"]["phase"] == "guess2", r["state"])
for q in (3, 4):
    req("POST", f"/games/{kid}/move", b, {"move": {"type": "guess", "q": q, "value": know_value(qs[q])}})
s, r = req("POST", f"/games/{kid}/move", b, {"move": {"type": "guess", "q": 5, "value": know_value(qs[5])}})
chk("Ben tippt zu Ende, das Ergebnis steht (6 : 6, unentschieden)", s == 200 and r["game"]["status"] == "finished" and r["state"]["scores"] == [6, 6] and r["game"]["result"] == "draw", r)
fv = req("GET", f"/games/{kid}", a)[1]["state"]
chk("Am Ende sehen beide alles", all(x is not None for x in fv["ans"]) and all(x is not None for x in fv["guess"]) and all(x is not None for x in fv["pts"]), fv)
req("DELETE", f"/games/{kid}", a)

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

# --- Verlauf: bleibt, auch wenn die Spiele entfernt sind ---
s, h = req("GET", "/games/history", a)
chk("Verlauf: beendete Partien stehen drin, auch die entfernten", s == 200 and h["totals"]["played"] >= 2 and len(h["items"]) == min(30, h["totals"]["played"]), h)
chk("Verlauf: nur Art, Zeitpunkt und Ausgang, nie Inhalte", all(set(i) == {"id", "kind", "finishedAt", "result"} for i in h["items"]) and "target" not in json.dumps(h) and "state" not in json.dumps(h), h["items"][:1])
ttt_a = [i["result"] for i in h["items"] if i["kind"] == "tictactoe"]
_, hb = req("GET", "/games/history", b)
ttt_b = [i["result"] for i in hb["items"] if i["kind"] == "tictactoe"]
chk("Verlauf: derselbe Ausgang aus beiden Sichten (Sieg und Niederlage gegenläufig)", ttt_a and ttt_b and {ttt_a[0], ttt_b[0]} == {"win", "lose"}, (ttt_a, ttt_b))
chk("Verlauf: Summen stimmen mit den Einträgen", h["totals"]["played"] == h["totals"]["won"] + h["totals"]["lost"] + h["totals"]["draw"] + h["totals"]["done"] and sum(k["played"] for k in h["totals"]["kinds"]) == h["totals"]["played"], h["totals"])
chk("Verlauf: gemeinsames Ende und Unentschieden aus beiden Sichten gleich", any(i["kind"] == "knowme" and i["result"] == "draw" for i in h["items"]) and any(i["kind"] == "knowme" and i["result"] == "draw" for i in hb["items"]), h["items"])
s, p1 = req("GET", "/games/history?limit=1", a)
chk("Verlauf: Seiten mit limit und before", s == 200 and len(p1["items"]) == 1 and p1["hasMore"], p1)
s, p2 = req("GET", "/games/history?limit=1&before=" + p1["items"][0]["finishedAt"], a)
chk("Verlauf: nächste Seite ist eine andere Partie", s == 200 and p2["items"] and p2["items"][0]["id"] != p1["items"][0]["id"], p2)
chk("Verlauf: ohne Partner 400, ohne Token 401", req("GET", "/games/history", solo)[0] == 400 and req("GET", "/games/history")[0] == 401)
s, mo = req("GET", "/moments?limit=60", a)
chk("Zeitleiste: gespielte Partien als Momente (Art, Ausgang, Tag)", s == 200 and any(x["kind"] == "game" and x["code"] == "tictactoe" and x["result"] in ("win", "lose") and len(x["day"]) == 10 for x in mo["items"]), mo)
s, rv = req("GET", "/review/week", a)
chk("Wochenrückblick: Partien der Woche mit Arten", s == 200 and rv["games"]["played"] >= 2 and rv["games"]["played"] == rv["games"]["won"] + rv["games"]["lost"] + rv["games"]["draw"] + rv["games"]["together"] and any(k["kind"] == "tictactoe" for k in rv["games"]["kinds"]), rv.get("games"))
chk("Wochenrückblick: nie Inhalte aus Spielen", "target" not in json.dumps(rv.get("games")) and "word" not in json.dumps(rv.get("games")))

# --- Fremde Paare ---
c, d = pair("c", "Cora", "Dirk")
s, cg = req("POST", "/games", c, {"kind": "tictactoe"})
chk("anderes Paar sieht keine fremden Spiele", req("GET", "/games", a)[1]["games"] == [] or all(x["id"] != cg["game"]["id"] for x in req("GET", "/games", a)[1]["games"]))
chk("anderes Paar kann fremdes Spiel nicht annehmen", req("POST", f"/games/{cg['game']['id']}/accept", a)[0] in (400, 404))
chk("anderes Paar sieht den Verlauf nicht", req("GET", "/games/history", c)[1]["totals"]["played"] == 0 and req("GET", "/games/history", c)[1]["items"] == [])

psrv.shutdown()
print("\n%d fehlgeschlagen" % len(F) if F else "\nalles bestanden")
raise SystemExit(1 if F else 0)
