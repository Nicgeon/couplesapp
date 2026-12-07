#!/usr/bin/env python3
"""Gemeinsames Sparschwein, Wunschzettel und Shop gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/points_e2e.py (im Ordner backend,
legt Wegwerf-Konten an). Der Teil „Look und Überraschungen“ füllt das Sparschwein mit dem Debug-Werkzeug (`java -jar build/libs/*-all.jar debug points`)
und braucht dafür das Fat-JAR und DB_URL/DB_USER/DB_PASSWORD wie das Backend; fehlt das, wird er übersprungen.
Der Teil „Meldungen“ braucht auf dem Backend PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 (nur für Tests, siehe CI)."""
import glob, io, json, os, subprocess, sys, threading, time, urllib.error, urllib.request, uuid, zipfile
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

def mail(tag): return f"pts-{tag}-{sfx}@test.invalid"

def reg(tag, name):
    s, r = req("POST", "/auth/register", b={"email": mail(tag), "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

def ov(t): return req("GET", "/points", t)[1]
def bal(t): return ov(t)["balance"]

def ttt(inviter, guest):
    """Eine Partie Tic-Tac-Toe bis zum Ende (der erste Platz gewinnt die obere Reihe)."""
    _, g = req("POST", "/games", inviter, {"kind": "tictactoe"}); gid = g["game"]["id"]
    _, acc = req("POST", f"/games/{gid}/accept", guest)
    first = 0 if acc["game"]["turnMine"] is False else 1
    tok = {0: inviter, 1: guest}
    last = None
    for seat, cell in [(first, 0), (1 - first, 6), (first, 1), (1 - first, 7), (first, 2)]:
        last = req("POST", f"/games/{gid}/move", tok[seat], {"move": {"cell": cell}})
    return last[0] == 200 and last[1]["game"]["status"] == "finished"

JAR = (sorted(glob.glob("build/libs/*-all.jar")) or [None])[-1]
DEBUG_OK = JAR is not None and all(os.environ.get(k) for k in ("DB_URL", "DB_USER", "DB_PASSWORD"))

def fill(tag, n):
    """Bucht n Punkte ins Sparschwein des Paars (Debug-Werkzeug, direkt in der Datenbank)."""
    env = {**os.environ, "DEBUG_TOOLS": "true"}
    p = subprocess.run(["java", "-jar", JAR, "debug", "points", "--couple", mail(tag), "--add", str(n)], capture_output=True, text=True, env=env, timeout=120)
    return p.returncode == 0 and "Gebucht" in p.stdout

anna, ben = pair("a", "Anna", "Ben")
cc1, cc2 = pair("c", "Cara", "Cem")
solo = reg("s", "Solo")

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/points")[0] == 401)
chk("ohne Partner 400", req("GET", "/points", solo)[0] == 400)
chk("Shop und Wunschzettel ohne Partner 400", req("GET", "/points/shop", solo)[0] == 400 and req("GET", "/points/wishes", solo)[0] == 400)
chk("ohne Partner: Fehlertext englisch", "partner" in (req("GET", "/points", solo, lang="en")[1] or {}).get("error", "").lower())
s, o = req("GET", "/points", anna)
r = o["rules"]
chk("Start: Sparschwein leer, Verlauf leer, Woche leer", s == 200 and o["balance"] == 0 and o["history"] == [] and o["amends"] == [] and o["resetPreview"] is None and o["week"] == {"points": 0, "days": 0, "daily": 0, "quiz": 0, "games": 0, "adventures": 0}, o)
chk("Regeln: gemeinsame Aktivitäten, nichts für Zuneigung, kein Schenken", r["streak"] == 5 and r["daily"] == 3 and r["quiz"] == 5 and r["game"] == 3 and r["activityCap"] == 20 and r["pet"] == 0 and r["hug"] == 0 and r["giftMax"] == 0 and r["wishesMax"] == 20, r)

# --- Wege früherer Fassungen: ältere Apps bekommen 410 mit Hinweis ---
gone = [("POST", "/points/give", {"kind": "gift", "amount": 5}), ("POST", "/points/reset", None), ("GET", "/points/reset-preview", None),
        ("POST", f"/points/amends/{uuid.uuid4()}/report", None), ("POST", "/points/shop/offers", {"title": "x", "price": 10}),
        ("PUT", f"/points/shop/offers/{uuid.uuid4()}", {"title": "x", "price": 10}), ("DELETE", f"/points/shop/offers/{uuid.uuid4()}", None),
        ("POST", "/points/shop/buy", {"offerId": str(uuid.uuid4())}), ("POST", f"/points/shop/purchases/{uuid.uuid4()}/fulfill", None)]
codes = [req(m, p, anna, b)[0] for m, p, b in gone]
chk("Schenken, Abziehen, Zurücksetzen, Wiedergutmachung, Angebote: 410", codes == [410] * len(gone), codes)
chk("410: Hinweis auf ein Update, auch englisch", "update" in (req("POST", "/points/give", anna, {"kind": "gift", "amount": 5}, lang="en")[1] or {}).get("error", "").lower())
chk("nichts gebucht", bal(anna) == 0 and bal(ben) == 0)

# --- Aktivitäten füllen das gemeinsame Sparschwein ---
req("GET", "/daily", anna); req("PUT", "/daily/answer", anna, {"text": "meine Antwort"})
chk("Frage des Tages: +3, beide sehen denselben Stand", bal(anna) == 3 and bal(ben) == 3, (bal(anna), bal(ben)))
req("PUT", "/daily/answer", anna, {"text": "geändert"})
chk("zweites Antworten gibt nichts", bal(anna) == 3)
req("POST", "/pet/feed", anna)
chk("Haustier füttern bringt nichts (Zuneigung hat keinen Preis)", bal(anna) == 3, bal(anna))
req("POST", "/mood", ben, {"mood": "HAPPY"})
chk("Ben ist heute auch da: gemeinsamer Tag +10 (je Person 5)", bal(anna) == 13 and bal(ben) == 13, bal(anna))
h = [e for e in ov(anna)["history"] if (e["ref"] or "").startswith("streak:")]
hb = [e for e in ov(ben)["history"] if (e["ref"] or "").startswith("streak:")]
chk("Verlauf: der gemeinsame Tag ist eine Zeile mit 10, bei beiden, nie „vom Partner“", len(h) == 1 and h[0]["amount"] == 10 and h[0]["byPartner"] is False and len(hb) == 1 and hb[0]["amount"] == 10 and hb[0]["byPartner"] is False, (h, hb))
req("GET", "/daily", ben); req("PUT", "/daily/answer", ben, {"text": "seine Antwort"})
chk("Bens Antwort: +3", bal(anna) == 16, bal(anna))
req("POST", "/pet/pat", ben); req("POST", "/touch/send", ben, {"kind": "kiss"})
chk("Streicheln und Berührung bringen nichts", bal(anna) == 16, bal(anna))
req("POST", "/mood", anna, {"mood": "COZY"}); req("POST", "/mood", ben, {"mood": "COZY"})
chk("derselbe Tag zählt nur einmal", bal(anna) == 16 and len([e for e in ov(anna)["history"] if (e["ref"] or "").startswith("streak:")]) == 1)
chk("Partie zu Ende", ttt(anna, ben))
chk("Spiel zu Ende: +6 für beide, egal wer gewonnen hat", bal(anna) == 22 and bal(ben) == 22, bal(anna))
g = [e for e in ov(ben)["history"] if (e["ref"] or "").startswith("game:")]
chk("Verlauf: die Partie als eine Zeile mit 6 und der Art des Spiels", len(g) == 1 and g[0]["amount"] == 6 and g[0]["kind"] == "activity" and g[0]["reason"] == "tictactoe", g)
w = ov(anna)["week"]
chk("Woche: Punkte, gemeinsame Tage, Antworten, Partien", w == {"points": 22, "days": 1, "daily": 2, "quiz": 0, "games": 1, "adventures": 0}, w)
# Tageslimit: je Person höchstens 20 aus Aktivitäten. Anna steht bei 3 + 5 + 3 = 11, Ben bei 5 + 3 + 3 = 11; drei Partien füllen beide bis 20.
for _ in range(3): ttt(ben, anna)
chk("Tageslimit: je Person 20, zusammen 40", bal(anna) == 40, bal(anna))
ttt(anna, ben)
chk("über dem Limit gibt es nichts mehr", bal(anna) == 40 and ov(anna)["week"]["points"] == 40, bal(anna))

# --- Shop: aus dem gemeinsamen Sparschwein ---
chk("unbekanntes Zubehör 404", req("POST", "/points/shop/items/ufo/buy", ben)[0] == 404)
chk("zu wenig im Sparschwein: 409", req("POST", "/points/shop/items/monstera/buy", ben)[0] == 409)
s, r = req("POST", "/points/shop/items/monstera/buy", ben, lang="en"); chk("Fehlertext englisch", "Not enough points" in (r or {}).get("error", ""), r)
s, o = req("POST", "/points/shop/items/cactus/buy", ben)
chk("Ben kauft den Kaktus: beide sehen 20 weniger", s == 200 and o["balance"] == 20 and bal(anna) == 20 and any(i["key"] == "cactus" and i["owned"] and i["boughtByMe"] for i in o["items"]), (s, o.get("balance") if isinstance(o, dict) else o))
chk("Anna sieht ihn als gekauft, nicht von sich", any(i["key"] == "cactus" and i["owned"] and not i["boughtByMe"] for i in req("GET", "/points/shop", anna)[1]["items"]))
chk("Shop: keine Angebote und Käufe mehr", (lambda x: x["partnerOffers"] == [] and x["myOffers"] == [] and x["purchases"] == [])(req("GET", "/points/shop", anna)[1]))
chk("zweimal kaufen 409", req("POST", "/points/shop/items/cactus/buy", anna)[0] == 409)
p = [e for e in ov(anna)["history"] if e["kind"] == "purchase"]
chk("Kauf im Verlauf, von Ben", len(p) == 1 and p[0]["amount"] == -20 and p[0]["ref"] == "item:cactus" and p[0]["byPartner"] is True, p)
chk("Woche zählt nur, was dazukam", ov(anna)["week"]["points"] == 40)
sm = req("GET", "/points/summary", anna)[1]
chk("Kurzfassung: Stand des Sparschweins und Zubehör", sm["balance"] == 20 and "cactus" in sm["items"], sm)

# --- Wunschzettel ---
s, wl = req("GET", "/points/wishes", anna)
chk("Wunschzettel leer, Grenzen", s == 200 and wl == {"mine": [], "partner": [], "fulfilled": [], "max": 20, "titleMax": 40}, wl)
chk("leerer Wunsch 400", req("POST", "/points/wishes", anna, {"title": "   "})[0] == 400)
s, r = req("POST", "/points/wishes", anna, {"title": "x" * 41})
chk("Wunsch mit 41 Zeichen 400, Grenze im Text", s == 400 and "40" in (r or {}).get("error", ""), r)
chk("Grenze englisch", "40" in (req("POST", "/points/wishes", anna, {"title": "x" * 41}, lang="en")[1] or {}).get("error", "") and "wish" in (req("POST", "/points/wishes", anna, {"title": "x" * 41}, lang="en")[1] or {}).get("error", "").lower())
s, wl = req("POST", "/points/wishes", anna, {"title": "  Zusammen  ins Kino "})
chk("Wunsch anlegen (bereinigt)", s == 200 and [x["title"] for x in wl["mine"]] == ["Zusammen ins Kino"] and wl["mine"][0]["mine"] is True and wl["mine"][0]["status"] == "open", wl)
wid = wl["mine"][0]["id"]
wb = req("GET", "/points/wishes", ben)[1]
chk("Ben sieht ihn beim Partner, nicht bei sich", [x["title"] for x in wb["partner"]] == ["Zusammen ins Kino"] and wb["mine"] == [] and wb["partner"][0]["mine"] is False, wb)
chk("Ben kann Annas Wunsch nicht ändern oder löschen", req("PUT", f"/points/wishes/{wid}", ben, {"title": "x"})[0] == 404 and req("DELETE", f"/points/wishes/{wid}", ben)[0] == 404)
s, wl = req("PUT", f"/points/wishes/{wid}", anna, {"title": "Kino mit Popcorn"})
chk("Anna ändert ihren Wunsch", s == 200 and wl["mine"][0]["title"] == "Kino mit Popcorn", wl)
chk("den eigenen Wunsch erfüllt die andere Person: 400", req("POST", f"/points/wishes/{wid}/fulfill", anna)[0] == 400)
chk("kaputte ID 404, fremde ID 404", req("POST", "/points/wishes/kaputt/fulfill", ben)[0] == 404 and req("POST", f"/points/wishes/{uuid.uuid4()}/fulfill", ben)[0] == 404)
chk("anderes Paar sieht und erfüllt ihn nicht", req("GET", "/points/wishes", cc1)[1]["partner"] == [] and req("POST", f"/points/wishes/{wid}/fulfill", cc1)[0] == 404)
b0 = bal(anna)
s, wl = req("POST", f"/points/wishes/{wid}/fulfill", ben, {"voucher": True})
f0 = (wl or {}).get("fulfilled", [{}])[0] if s == 200 else {}
chk("Ben erfüllt ihn als Gutschein", s == 200 and wl["partner"] == [] and f0.get("id") == wid and f0.get("status") == "fulfilled" and f0.get("voucher") is True and f0.get("fulfilledByMe") is True and f0.get("fulfilledAt"), wl)
fa = req("GET", "/points/wishes", anna)[1]
chk("Anna sieht ihn erfüllt, von Ben", fa["mine"] == [] and fa["fulfilled"][0]["id"] == wid and fa["fulfilled"][0]["mine"] is True and fa["fulfilled"][0]["fulfilledByMe"] is False, fa)
chk("Wünsche kosten und bringen nichts", bal(anna) == b0)
chk("zweites Erfüllen 409", req("POST", f"/points/wishes/{wid}/fulfill", ben)[0] == 409)
chk("Erfüllt: nicht mehr änderbar oder löschbar", req("PUT", f"/points/wishes/{wid}", anna, {"title": "x"})[0] == 404 and req("DELETE", f"/points/wishes/{wid}", anna)[0] == 404)
s, wl = req("POST", "/points/wishes", ben, {"title": "Frühstück am Bett"})
bw = wl["mine"][0]["id"]
s, wl = req("POST", f"/points/wishes/{bw}/fulfill", anna)
chk("ohne Angabe: erfüllt, kein Gutschein", s == 200 and wl["fulfilled"][0]["id"] == bw and wl["fulfilled"][0]["voucher"] is False, wl)
s, wl = req("POST", "/points/wishes", ben, {"title": "Spaziergang"})
s, wl = req("DELETE", f"/points/wishes/{wl['mine'][0]['id']}", ben)
chk("Ben löscht seinen offenen Wunsch", s == 200 and wl["mine"] == [], wl)
for i in range(20): req("POST", "/points/wishes", cc1, {"title": f"Wunsch {i}"})
s, r = req("POST", "/points/wishes", cc1, {"title": "einer zu viel"})
chk("höchstens 20 offene Wünsche: 409", s == 409 and "20" in (r or {}).get("error", ""), (s, r))
chk("die andere Person darf trotzdem", req("POST", "/points/wishes", cc2, {"title": "meiner"})[0] == 200)

# --- Look und Überraschungen (Sparschwein per Debug-Werkzeug gefüllt) ---
dd1, dd2 = pair("d", "Dora", "Dirk")
if not DEBUG_OK:
    print("HINWEIS Look und Überraschungen übersprungen: Fat-JAR (gradle shadowJar) und DB_URL/DB_USER/DB_PASSWORD fehlen")
else:
    chk("Debug-Werkzeug füllt das Sparschwein", fill("d1", 600) and bal(dd1) == 600 and bal(dd2) == 600, bal(dd1))
    chk("Debug-Buchung im Verlauf", any(e["kind"] == "debug" and e["amount"] == 600 for e in ov(dd2)["history"]))
    sh = req("GET", "/points/shop", dd2)[1]
    keys = {i["key"] for i in sh["items"]}
    chk("Shop: Zubehör und Einträge der Rubriken, der alte Teppich heißt rug:rosy", "monstera" in keys and "wall:sage" in keys and "coat:lavender" in keys and "rug:rosy" in keys and "rug" not in keys, sorted(keys))
    chk("Shop: Look leer, keine Pakete", sh.get("look", {}) == {} and sh.get("gifts", []) == [], sh)
    chk("unbekannte Rubrik 404", req("PUT", "/points/look", dd2, {"slot": "shoes", "item": "x"})[0] == 404)
    chk("Ungekauftes wählen 409", req("PUT", "/points/look", dd2, {"slot": "wall", "item": "sage"})[0] == 409)
    chk("der Standard ist immer wählbar", req("PUT", "/points/look", dd2, {"slot": "wall", "item": ""})[0] == 200)
    chk("der Standard ist nicht kaufbar 404", req("POST", "/points/shop/items/wall:lilac/buy", dd2)[0] == 404)
    chk("unbekannter Eintrag 404", req("POST", "/points/shop/items/wall:neon/buy", dd2)[0] == 404)
    s, o = req("POST", "/points/shop/items/wall:sage/buy", dd2)
    chk("Eintrag kaufen: gehört dem Paar, gekauft von Dirk", s == 200 and any(i["key"] == "wall:sage" and i["owned"] and i["boughtByMe"] for i in o["items"]), o)
    chk("zweimal kaufen 409", req("POST", "/points/shop/items/wall:sage/buy", dd1)[0] == 409)
    s, lk = req("PUT", "/points/look", dd1, {"slot": "wall", "item": "sage"})
    chk("beide dürfen wählen, es gilt für das Paar", s == 200 and lk == {"wall": "sage"} and req("GET", "/points/summary", dd2)[1].get("look") == {"wall": "sage"}, (s, lk))
    chk("ein Fell lässt sich nicht als Wand wählen 409", req("PUT", "/points/look", dd1, {"slot": "wall", "item": "silver"})[0] == 409)
    chk("anderes Paar sieht den Look nicht", req("GET", "/points/summary", cc2)[1].get("look", {}) == {})
    chk("GET /points trägt Look und Pakete mit", ov(dd2).get("look") == {"wall": "sage"} and isinstance(ov(dd2).get("gifts"), list))
    chk("Fehlertext englisch", "own" in (req("PUT", "/points/look", dd1, {"slot": "chair", "item": "wing"}, lang="en")[1] or {}).get("error", ""))

    b0 = bal(dd2)
    chk("Gruß mit 61 Zeichen 400", req("POST", "/points/shop/items/chair:wing/buy", dd2, {"gift": True, "message": "x" * 61})[0] == 400)
    s, o = req("POST", "/points/shop/items/chair:wing/buy", dd2, {"gift": True, "message": "Für dich"})
    chk("Überraschung: aus dem Sparschwein bezahlt, das Stück gehört dem Paar noch nicht", s == 200 and bal(dd1) == b0 - 90 and not any(i["key"] == "chair:wing" and i["owned"] for i in o["items"]) and len(o["gifts"]) == 1 and o["gifts"][0]["fromMe"] is True, o)
    gid = o["gifts"][0]["id"]
    g1 = req("GET", "/points/summary", dd1)[1]["gifts"]
    chk("Dora sieht ein Paket mit dem Gruß, nicht von sich", len(g1) == 1 and g1[0]["fromMe"] is False and g1[0]["message"] == "Für dich", g1)
    chk("dasselbe zweimal verpacken 409", req("POST", "/points/shop/items/chair:wing/buy", dd1, {"gift": True})[0] == 409)
    chk("auch kaufen geht nicht, solange das Paket liegt 409", req("POST", "/points/shop/items/chair:wing/buy", dd1)[0] == 409)
    chk("nur wer es bekommt, packt aus", req("POST", f"/points/shop/gifts/{gid}/open", dd2)[0] == 409)
    chk("nur wer es gekauft hat, nimmt zurück", req("POST", f"/points/shop/gifts/{gid}/cancel", dd1)[0] == 409)
    chk("kaputte Paket-ID 404", req("POST", f"/points/shop/gifts/{uuid.uuid4()}/open", dd1)[0] == 404)
    chk("anderes Paar kann nicht auspacken 404", req("POST", f"/points/shop/gifts/{gid}/open", cc1)[0] == 404)
    s, o = req("POST", f"/points/shop/gifts/{gid}/open", dd1)
    chk("Auspacken: das Stück gehört jetzt dem Paar, gekauft von Dirk, das Paket ist weg", s == 200 and any(i["key"] == "chair:wing" and i["owned"] and not i["boughtByMe"] for i in o["items"]) and o["gifts"] == [], o)
    chk("zweites Auspacken 409", req("POST", f"/points/shop/gifts/{gid}/open", dd1)[0] == 409)
    chk("danach wählbar", req("PUT", "/points/look", dd1, {"slot": "chair", "item": "wing"})[0] == 200)

    req("POST", "/points/shop/items/coat:night/buy", dd2, {"gift": True, "message": ""})
    b1 = bal(dd2)
    night = req("GET", "/points/summary", dd2)[1]["gifts"][0]["id"]
    s, o = req("POST", f"/points/shop/gifts/{night}/cancel", dd2)
    chk("Zurücknehmen: die Punkte kommen zurück ins Sparschwein, das Paket ist weg", s == 200 and bal(dd1) == b1 + 60 and o["gifts"] == [], (s, o))
    chk("zweites Zurücknehmen 409", req("POST", f"/points/shop/gifts/{night}/cancel", dd2)[0] == 409)
    for k in ("window:winter", "window:sea", "lamp:globe"): req("POST", f"/points/shop/items/{k}/buy", dd2, {"gift": True})
    chk("höchstens drei Pakete im Zimmer", req("POST", "/points/shop/items/lamp:bell/buy", dd2, {"gift": True})[0] == 409 and len(req("GET", "/points/summary", dd2)[1]["gifts"]) == 3)
    s, body = req("POST", "/account/export", dd1, {"password": PW, "photos": False}, raw=True)
    z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
    pj2 = json.loads(z.read("points.json")) if z and "points.json" in z.namelist() else {}
    open_for_me = [g for g in pj2.get("gifts", []) if g["status"] == "open"]
    chk("Export: Look und Überraschungen, ungeöffnete ohne das Stück", pj2.get("look", {}).get("chair") == "wing" and len(open_for_me) == 3 and all("item" not in g for g in open_for_me) and any(g.get("item") == "chair:wing" for g in pj2.get("gifts", [])), pj2.get("gifts"))
    chk("Debug-Werkzeug zieht auch ab", fill("d2", -10) and bal(dd1) == pj2.get("balance", 0) - 10, (bal(dd1), pj2.get("balance")))

# --- andere Paare sehen nichts ---
chk("anderes Paar: eigener Stand, eigener Verlauf", bal(cc1) == 0 and ov(cc2)["history"] == [], ov(cc2))
chk("anderes Paar sieht keine Wünsche von Anna und Ben", all(x["title"].startswith("Wunsch") for x in req("GET", "/points/wishes", cc2)[1]["partner"]))

# --- Export ---
s, body = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
pj = json.loads(z.read("points.json")) if z and "points.json" in z.namelist() else {}
chk("Export: Stand des Sparschweins, Verlauf beider, Zubehör", z is not None and pj.get("balance") == bal(anna) and "partnerBalance" not in pj and len(pj.get("history", [])) >= 3 and any(i["item"] == "cactus" for i in pj.get("items", [])), (s, list(pj)))
chk("Export: Verlauf nennt, wer gebucht hat", {e.get("person") for e in pj.get("history", [])} >= {"me", "partner"}, pj.get("history"))
ws = pj.get("wishes", [])
chk("Export: Wünsche beider mit Stand", any(x["title"] == "Kino mit Popcorn" and x["status"] == "fulfilled" and x["voucher"] is True and x["by"] == "me" for x in ws) and any(x["title"] == "Frühstück am Bett" and x["by"] == "partner" for x in ws), ws)
chk("Export: README nennt points.json", z is not None and b"points.json" in z.read("README.txt"))

# --- Meldungen: nie der Wunsch, nur Typ und Aktion ---
got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
s, r = req("POST", "/push/subscriptions", ben, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": "e2e-pts"})
def wait(n):
    for _ in range(40):
        if len(got) >= n: break
        time.sleep(0.25)
if s not in (200, 201):
    print(f"HINWEIS Push-Registrierung nicht möglich ({s}); PUSH_ALLOW_HTTP und PUSH_ALLOW_PRIVATE setzen, um die Meldungen zu prüfen")
else:
    s, wl = req("POST", "/points/wishes", anna, {"title": "GEHEIMER WUNSCH"})
    wait(1)
    p = json.loads(got[0]) if got else {}
    chk("neuer Wunsch: stille Meldung zum Nachladen, ohne Text", p.get("type") == "points" and p.get("action") == "wishes" and "GEHEIMER" not in "".join(got), got)
    got.clear()
    s, wl = req("POST", "/points/wishes", ben, {"title": "GEHEIMER WUNSCH ZWEI"})
    req("POST", f"/points/wishes/{wl['mine'][0]['id']}/fulfill", anna)
    wait(1)
    p = json.loads(got[0]) if got else {}
    chk("Wunsch erfüllt: Meldung ohne Wunsch und ohne Namen", p.get("type") == "points" and p.get("action") == "wish_fulfilled" and "name" not in p and "GEHEIMER" not in "".join(got), got)
srv.shutdown()

# --- Konto löschen ---
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/points", ben)[0] == 400 and req("GET", "/points/wishes", ben)[0] == 400)

print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
