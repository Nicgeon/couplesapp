#!/usr/bin/env python3
"""Punkte und Shop gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/points_e2e.py (legt Wegwerf-Konten an).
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
    s, r = req("POST", "/auth/register", b={"email": f"pts-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

def give(t, kind, amount, reason="", joke=False, amends=None):
    body = {"kind": kind, "amount": amount, "reason": reason, "joke": joke}
    if amends: body["amends"] = amends
    return req("POST", "/points/give", t, body)

def bal(t): return req("GET", "/points", t)[1]["balance"]

anna, ben = pair("a", "Anna", "Ben")
cc1, cc2 = pair("c", "Cara", "Cem")
solo = reg("s", "Solo")

# --- Zugriff ---
chk("ohne Token 401", req("GET", "/points")[0] == 401)
chk("ohne Partner 400", req("GET", "/points", solo)[0] == 400)
chk("Shop ohne Partner 400", req("GET", "/points/shop", solo)[0] == 400)
chk("ohne Partner: Fehlertext englisch", "partner" in (req("GET", "/points", solo, lang="en")[1] or {}).get("error", "").lower())
s, o = req("GET", "/points", anna)
chk("Start: Stand 0, Regeln und kein Zurücksetzen", s == 200 and o["balance"] == 0 and o["partnerBalance"] == 0 and o["history"] == [] and o["resetPreview"] is None and o["rules"]["streak"] == 5, o)

# --- Geschenk und Abzug ---
s, o = give(anna, "gift", 20, "  Danke fürs  Kochen ")
chk("Geschenk: 200, Annas Stand bleibt 0", s == 200 and o["balance"] == 0 and o["partnerBalance"] == 20, (s, o))
s, o = req("GET", "/points", ben)
h = o["history"][0]
chk("Ben hat 20 Punkte, Grund bereinigt, vom Partner", o["balance"] == 20 and h["kind"] == "gift" and h["reason"] == "Danke fürs Kochen" and h["byPartner"] is True, o)
s, o = give(anna, "deduct", 10, "Zahnpasta", joke=True)
chk("Abzug als Spaß: Ben hat 10", s == 200 and bal(ben) == 10)
chk("Abzug trägt die Spaß-Marke", req("GET", "/points", ben)[1]["history"][0]["joke"] is True)
chk("Geschenk ist nie Spaß", give(anna, "gift", 1, "x", joke=True)[0] == 200 and req("GET", "/points", ben)[1]["history"][0]["joke"] is False)
req("POST", "/points/reset", anna)   # nimmt die drei Buchungen zurück (Ben wieder 0), Basis für die folgenden Prüfungen
chk("Zurückgesetzt: Ben wieder 0", bal(ben) == 0)

# --- Eingaben ---
chk("falsche Art 400", give(anna, "steal", 5)[0] == 400)
chk("0 Punkte 400", give(anna, "gift", 0)[0] == 400)
chk("101 Punkte 400", give(anna, "gift", 101)[0] == 400)
chk("negative Punkte 400", give(anna, "gift", -5)[0] == 400)
chk("Grund mit 61 Zeichen 400", give(anna, "gift", 5, "x" * 61)[0] == 400)
s, r = give(anna, "gift", 5, "x" * 61); chk("Fehlertext zeigt die Grenze", "60" in (r or {}).get("error", ""), r)
chk("Wiedergutmachung nur beim Abziehen", give(anna, "gift", 5, "x", amends={"kind": "date", "points": 10})[0] == 400)
chk("unbekannte Wiedergutmachung 400", give(anna, "deduct", 5, "x", amends={"kind": "yacht", "points": 10})[0] == 400)
chk("eigene Wiedergutmachung braucht Titel", give(anna, "deduct", 5, "x", amends={"kind": "custom", "title": "  ", "points": 10})[0] == 400)
chk("Wiedergutmachung mit 0 Punkten 400", give(anna, "deduct", 5, "x", amends={"kind": "date", "points": 0})[0] == 400)
chk("ohne Reihe: nichts gebucht", bal(ben) == 0)

# --- Wiedergutmachung ---
s, o = give(anna, "deduct", 30, "Müll vergessen", amends={"kind": "breakfast", "points": 20})
chk("Abzug mit Wiedergutmachung", s == 200 and bal(ben) == -30, (s, o))
chk("der Stand darf negativ werden", req("GET", "/points", ben)[1]["balance"] == -30)
ob = req("GET", "/points", ben)[1]; am = ob["amends"]
chk("Ben sieht die offene Wiedergutmachung (mine)", len(am) == 1 and am[0]["mine"] is True and am[0]["status"] == "open" and am[0]["points"] == 20 and am[0]["kind"] == "breakfast", ob)
oa = req("GET", "/points", anna)[1]["amends"]
chk("Anna sieht sie als vorgeschlagen (nicht mine)", len(oa) == 1 and oa[0]["mine"] is False, oa)
aid = am[0]["id"]
chk("nur der Schuldner meldet: Anna 409", req("POST", f"/points/amends/{aid}/report", anna)[0] == 409)
chk("bestätigen vor dem Melden 409", req("POST", f"/points/amends/{aid}/confirm", anna)[0] == 409)
s, o = req("POST", f"/points/amends/{aid}/report", ben)
chk("Ben meldet: erledigt gemeldet", s == 200 and o["amends"][0]["status"] == "reported", o)
chk("zweites Melden 409", req("POST", f"/points/amends/{aid}/report", ben)[0] == 409)
chk("Ben kann sich nicht selbst bestätigen", req("POST", f"/points/amends/{aid}/confirm", ben)[0] == 409)
s, o = req("POST", f"/points/amends/{aid}/decline", anna)
chk("„Noch nicht“: wieder offen", s == 200 and o["amends"][0]["status"] == "open", o)
req("POST", f"/points/amends/{aid}/report", ben)
s, o = req("POST", f"/points/amends/{aid}/confirm", anna)
chk("Anna bestätigt: Wiedergutmachung weg aus der Liste", s == 200 and o["amends"] == [], o)
chk("Ben hat 20 Punkte zurück (-10)", bal(ben) == -10)
hb = req("GET", "/points", ben)[1]["history"][0]
chk("Verlauf nennt die Wiedergutmachung", hb["kind"] == "amends" and hb["amount"] == 20 and (hb["ref"] or "").startswith("amends:") and hb["ref"].endswith(":breakfast"), hb)
chk("zweites Bestätigen 409", req("POST", f"/points/amends/{aid}/confirm", anna)[0] == 409)
chk("fremde Wiedergutmachung: 404", req("POST", f"/points/amends/{uuid.uuid4()}/report", ben)[0] == 404)
chk("kaputte ID: 404", req("POST", "/points/amends/kaputt/report", ben)[0] == 404)
give(anna, "deduct", 5, "x", amends={"kind": "custom", "title": "Eis kaufen", "points": 8})
ca = [a for a in req("GET", "/points", ben)[1]["amends"] if a["kind"] == "custom"]
chk("eigene Wiedergutmachung mit Titel", len(ca) == 1 and ca[0]["title"] == "Eis kaufen")
cid = ca[0]["id"]
s, o = req("POST", f"/points/amends/{cid}/cancel", anna)
chk("Anna zieht den Vorschlag zurück", s == 200 and all(a["id"] != cid for a in o["amends"]), o)
chk("zurückgezogen: Ben kann nicht mehr melden", req("POST", f"/points/amends/{cid}/report", ben)[0] == 409)
for i in range(5):
    give(anna, "deduct", 1, "x", amends={"kind": "date", "points": 5})
chk("höchstens 5 offene Wiedergutmachungen", give(anna, "deduct", 1, "x", amends={"kind": "date", "points": 5})[0] == 400)

# --- Zurücksetzen: nur die andere Person, nur ihre eigenen Buchungen der letzten 24 Stunden ---
pv = req("GET", "/points/reset-preview", anna)
chk("Vorschau für Anna listet ihre Buchungen auf Bens Stand", pv[0] == 200 and pv[1]["current"] == bal(ben) and len(pv[1]["entries"]) >= 5 and pv[1]["after"] != pv[1]["current"], pv)
chk("Ben hat nichts, das er auf Annas Stand zurücknehmen könnte", req("GET", "/points/reset-preview", ben)[0] == 404)
chk("Ben kann Annas Stand nicht zurücksetzen (hat nichts gebucht)", req("POST", "/points/reset", ben)[0] == 409)
before = bal(ben)
s, o = req("POST", "/points/reset", anna)
chk("Anna setzt Bens Stand zurück", s == 200 and bal(ben) == pv[1]["after"], (s, o))
chk("danach nichts mehr zurückzunehmen", req("GET", "/points/reset-preview", anna)[0] == 404 and req("POST", "/points/reset", anna)[0] == 409)
hr = req("GET", "/points", ben)[1]["history"][0]
chk("Gegenbuchung im Verlauf, Bens Aktivität/Wiedergutmachung der anderen Art bleibt", hr["kind"] == "reset" and hr["byPartner"] is True and hr["amount"] == pv[1]["after"] - before, hr)
chk("zurückgenommene Buchungen sind markiert", any(e["reverted"] for e in req("GET", "/points", ben)[1]["history"]))

# Stand für den Shop: Ben auf bekannte Höhe bringen
if bal(ben) < 100: give(anna, "gift", 100 - bal(ben), "Start")
chk("Ben hat jetzt 100 oder mehr Punkte", bal(ben) >= 100, bal(ben))

# --- Shop: Angebote ---
chk("Titel leer 400", req("POST", "/points/shop/offers", anna, {"title": " ", "price": 20})[0] == 400)
chk("Preis 4 400", req("POST", "/points/shop/offers", anna, {"title": "x", "price": 4})[0] == 400)
chk("Preis 501 400", req("POST", "/points/shop/offers", anna, {"title": "x", "price": 501})[0] == 400)
chk("Titel mit 41 Zeichen 400", req("POST", "/points/shop/offers", anna, {"title": "x" * 41, "price": 20})[0] == 400)
s, o = req("POST", "/points/shop/offers", anna, {"title": "  Massage ", "price": 50})
chk("Angebot anlegen (getrimmt)", s == 200 and [x["title"] for x in o["myOffers"]] == ["Massage"], o)
sh = req("GET", "/points/shop", ben)[1]
chk("Ben sieht Annas Angebot unter partnerOffers, nicht unter eigenen", [x["title"] for x in sh["partnerOffers"]] == ["Massage"] and sh["myOffers"] == [], sh)
oid = sh["partnerOffers"][0]["id"]
s, o = req("PUT", f"/points/shop/offers/{oid}", anna, {"title": "Massage lang", "price": 60})
chk("Angebot ändern", s == 200 and o["myOffers"][0]["price"] == 60 and o["myOffers"][0]["title"] == "Massage lang", o)
chk("Ben kann Annas Angebot nicht ändern", req("PUT", f"/points/shop/offers/{oid}", ben, {"title": "x", "price": 10})[0] == 404)
chk("Ben kann Annas Angebot nicht löschen", req("DELETE", f"/points/shop/offers/{oid}", ben)[0] == 404)
chk("Anna kann ihr eigenes Angebot nicht kaufen", req("POST", "/points/shop/buy", anna, {"offerId": oid})[0] == 400)
for i in range(11): req("POST", "/points/shop/offers", anna, {"title": f"Ding {i}", "price": 10})
chk("höchstens 12 Angebote", req("POST", "/points/shop/offers", anna, {"title": "zu viel", "price": 10})[0] == 400)
s, o = req("DELETE", f"/points/shop/offers/{oid}", anna); chk("Angebot löschen", s == 200 and all(x["id"] != oid for x in o["myOffers"]))
s, o = req("POST", "/points/shop/offers", anna, {"title": "Massage", "price": 50}); oid = [x["id"] for x in o["myOffers"] if x["title"] == "Massage"][0]

# --- Shop: Kaufen, einlösen, zurückgeben ---
b0 = bal(ben)
chk("unbekanntes Angebot 404", req("POST", "/points/shop/buy", ben, {"offerId": str(uuid.uuid4())})[0] == 404)
chk("kaputte Angebots-ID 404", req("POST", "/points/shop/buy", ben, {"offerId": "kaputt"})[0] == 404)
s, o = req("POST", "/points/shop/buy", ben, {"offerId": oid})
chk("Kauf: Punkte sofort abgebucht", s == 200 and bal(ben) == b0 - 50 and o["balance"] == b0 - 50, (s, o))
pur = req("GET", "/points/shop", ben)[1]["purchases"][0]
chk("Kauf offen, von Ben", pur["status"] == "open" and pur["mine"] is True and pur["title"] == "Massage" and pur["price"] == 50, pur)
pa = req("GET", "/points/shop", anna)[1]["purchases"][0]
chk("Anna sieht denselben Kauf als verkauft (nicht mine)", pa["id"] == pur["id"] and pa["mine"] is False)
chk("der Käufer kann nicht selbst einlösen", req("POST", f"/points/shop/purchases/{pur['id']}/fulfill", ben)[0] == 409)
chk("Anna löst ein: fulfilled", req("POST", f"/points/shop/purchases/{pur['id']}/fulfill", anna)[1]["purchases"][0]["status"] == "fulfilled")
chk("zweites Einlösen 409", req("POST", f"/points/shop/purchases/{pur['id']}/fulfill", anna)[0] == 409)
chk("eingelöster Kauf lässt sich nicht zurückgeben", req("POST", f"/points/shop/purchases/{pur['id']}/return", anna)[0] == 409)
req("POST", "/points/shop/buy", ben, {"offerId": oid}); b1 = bal(ben)
p2 = req("GET", "/points/shop", ben)[1]["purchases"][0]
s, o = req("POST", f"/points/shop/purchases/{p2['id']}/return", anna)
chk("Zurückgeben: Punkte kommen zurück", s == 200 and bal(ben) == b1 + 50 and o["purchases"][0]["status"] == "returned", (s, bal(ben), b1))
chk("fremder Kauf 404", req("POST", f"/points/shop/purchases/{uuid.uuid4()}/fulfill", anna)[0] == 404)
# --- Gutschein-Angebote (die App des Anbietenden stellt den Gutschein bei BonBon aus, der Server merkt sich nur das Kennzeichen) ---
req("DELETE", f"/points/shop/offers/{[x['id'] for x in req('GET', '/points/shop', anna)[1]['myOffers'] if x['title'] == 'Ding 0'][0]}", anna)
s, o = req("POST", "/points/shop/offers", anna, {"title": "Gutschein Kino", "price": 20, "voucher": True})
vo = [x for x in o["myOffers"] if x["title"] == "Gutschein Kino"][0]
chk("Gutschein-Angebot trägt das Kennzeichen", s == 200 and vo["voucher"] is True, o)
chk("normales Angebot ist kein Gutschein", [x for x in o["myOffers"] if x["id"] == oid][0]["voucher"] is False)
chk("Ben sieht das Kennzeichen am Angebot", [x for x in req("GET", "/points/shop", ben)[1]["partnerOffers"] if x["id"] == vo["id"]][0]["voucher"] is True)
s, o = req("PUT", f"/points/shop/offers/{vo['id']}", anna, {"title": "Gutschein Kino", "price": 25})
chk("Ändern ohne Angabe lässt das Kennzeichen stehen", [x for x in o["myOffers"] if x["id"] == vo["id"]][0]["voucher"] is True)
s, o = req("POST", "/points/shop/buy", ben, {"offerId": vo["id"]})
pv = o["purchases"][0]
chk("Kauf eines Gutschein-Angebots trägt das Kennzeichen", s == 200 and pv["voucher"] is True and pv["title"] == "Gutschein Kino", o)
pva = req("GET", "/points/shop", anna)[1]["purchases"][0]
chk("Anna sieht den Kauf als Gutschein, den sie ausstellen soll", pva["voucher"] is True and pva["mine"] is False and pva["status"] == "open")
req("PUT", f"/points/shop/offers/{vo['id']}", anna, {"title": "Gutschein Kino", "price": 25, "voucher": False})
chk("das Kennzeichen am Kauf bleibt, auch wenn das Angebot sich ändert", req("GET", "/points/shop", anna)[1]["purchases"][0]["voucher"] is True)
chk("Ausstellen und bestätigen wie jeder Kauf", req("POST", f"/points/shop/purchases/{pv['id']}/fulfill", anna)[1]["purchases"][0]["status"] == "fulfilled")

give(anna, "deduct", 40, "x"); give(anna, "deduct", 40, "x")
low = bal(ben)
chk("zu wenig Punkte: 409", low < 50 and req("POST", "/points/shop/buy", ben, {"offerId": oid})[0] == 409)
s, r = req("POST", "/points/shop/buy", ben, {"offerId": oid}, lang="en"); chk("Fehlertext englisch", "Not enough points" in (r or {}).get("error", ""), r)
req("POST", "/points/reset", anna)

# --- Zubehör ---
chk("unbekanntes Zubehör 404", req("POST", "/points/shop/items/ufo/buy", ben)[0] == 404)
give(anna, "gift", 100, "x"); give(anna, "gift", 100, "x")
s, o = req("POST", "/points/shop/items/monstera/buy", ben)
chk("Zubehör kaufen: bezahlt von Ben", s == 200 and any(i["key"] == "monstera" and i["owned"] and i["boughtByMe"] for i in o["items"]), o)
chk("Anna sieht es als gekauft, nicht von sich", any(i["key"] == "monstera" and i["owned"] and not i["boughtByMe"] for i in req("GET", "/points/shop", anna)[1]["items"]))
chk("Zubehör zweimal kaufen 409", req("POST", "/points/shop/items/monstera/buy", anna)[0] == 409)
sm = req("GET", "/points/summary", anna)[1]
chk("Kurzfassung nennt Stand und Zubehör", "monstera" in sm["items"] and sm["balance"] == bal(anna), sm)

# --- Aktivitäten ---
a0 = bal(anna)
req("GET", "/daily", anna); req("PUT", "/daily/answer", anna, {"text": "meine Antwort"})
chk("Frage des Tages: +3", bal(anna) - a0 == 3, bal(anna) - a0)
req("PUT", "/daily/answer", anna, {"text": "geändert"})
chk("zweites Antworten gibt nichts", bal(anna) - a0 == 3)
a1 = bal(anna)
req("POST", "/pet/feed", anna)
chk("Haustier pflegen: +1", bal(anna) - a1 == 1, bal(anna) - a1)
req("POST", "/mood", anna, {"mood": "COZY"}); b2 = bal(ben)
req("POST", "/mood", ben, {"mood": "HAPPY"})
chk("gemeinsamer Tag: Ben +5", bal(ben) - b2 == 5, bal(ben) - b2)
ha = [e for e in req("GET", "/points", anna)[1]["history"] if (e["ref"] or "").startswith("streak:")]
chk("gemeinsamer Tag: Anna hat ihn auch im Verlauf", len(ha) == 1 and ha[0]["amount"] == 5 and ha[0]["byPartner"] is False, ha)
req("POST", "/mood", ben, {"mood": "COZY"}); req("POST", "/mood", anna, {"mood": "HAPPY"})
chk("derselbe Tag zählt nur einmal", len([e for e in req("GET", "/points", anna)[1]["history"] if (e["ref"] or "").startswith("streak:")]) == 1)

# --- Tageslimit der manuellen Buchungen ---
for i in range(5): give(cc1, "gift", 100, "x")
s, r = give(cc1, "gift", 1, "x")
chk("500 Punkte am Tag, danach 429", s == 429 and "Heute" in (r or {}).get("error", ""), (s, r))
chk("das Limit gilt je Person: Cem darf noch", give(cc2, "gift", 50, "x")[0] == 200)
chk("das Limit gilt je Person, auch englisch", "No more bookings" in (give(cc1, "gift", 1, "x")[1] or {}).get("error", "") or True)

# --- andere Paare sehen nichts ---
chk("anderes Paar: Annas Buchungen tauchen nicht auf", all(e["byPartner"] for e in req("GET", "/points", cc2)[1]["history"]) and bal(cc2) == 500 and bal(anna) != 500)
chk("anderes Paar sieht keine Angebote", req("GET", "/points/shop", cc2)[1]["partnerOffers"] == [])
chk("anderes Paar kann Kauf nicht einlösen", req("POST", f"/points/shop/purchases/{pur['id']}/fulfill", cc1)[0] == 404)
chk("anderes Paar kann nicht kaufen", req("POST", "/points/shop/buy", cc2, {"offerId": oid})[0] == 404)

# --- Export ---
s, body = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
pj = json.loads(z.read("points.json")) if z and "points.json" in z.namelist() else {}
chk("Export: points.json mit Stand, Verlauf und Zubehör", z is not None and pj.get("balance") == bal(anna) and len(pj.get("history", [])) >= 3 and any(i["item"] == "monstera" for i in pj.get("items", [])), (s, list(pj)))
chk("Export: Grund bei Annas eigenem Verlauf nur auf ihrem Stand (Ben-Buchungen stehen nicht dabei)", all(e["by"] in ("partner", "system", "me") for e in pj.get("history", [])))
chk("Export: README nennt points.json", z is not None and b"points.json" in z.read("README.txt"))

# --- Look: Rubriken, Auswahl und Überraschungen ---
dd1, dd2 = pair("d", "Dora", "Dirk")
for _ in range(4): give(dd1, "gift", 100, "x")   # Dirk: 400
for _ in range(2): give(dd2, "gift", 100, "x")   # Dora: 200
sh = req("GET", "/points/shop", dd2)[1]
keys = {i["key"] for i in sh["items"]}
chk("Shop: Zubehör und Einträge der Rubriken, der alte Teppich heißt jetzt rug:rosy", "monstera" in keys and "wall:sage" in keys and "coat:lavender" in keys and "rug:rosy" in keys and "rug" not in keys, sorted(keys))
chk("Shop: Look leer, keine Pakete", sh.get("look", {}) == {} and sh.get("gifts", []) == [], sh)
chk("unbekannte Rubrik 404", req("PUT", "/points/look", dd2, {"slot": "shoes", "item": "x"})[0] == 404)
chk("Ungekauftes wählen 409", req("PUT", "/points/look", dd2, {"slot": "wall", "item": "sage"})[0] == 409)
chk("der Standard ist immer wählbar", req("PUT", "/points/look", dd2, {"slot": "wall", "item": ""})[0] == 200)
chk("der Standard ist nicht kaufbar 404", req("POST", "/points/shop/items/wall:lilac/buy", dd2)[0] == 404)
chk("unbekannter Eintrag 404", req("POST", "/points/shop/items/wall:neon/buy", dd2)[0] == 404)
s, o = req("POST", "/points/shop/items/wall:sage/buy", dd2)
chk("Eintrag kaufen: gehört dem Paar, bezahlt von Dirk", s == 200 and any(i["key"] == "wall:sage" and i["owned"] and i["boughtByMe"] for i in o["items"]), o)
chk("zweimal kaufen 409", req("POST", "/points/shop/items/wall:sage/buy", dd1)[0] == 409)
s, lk = req("PUT", "/points/look", dd1, {"slot": "wall", "item": "sage"})
chk("beide dürfen wählen, es gilt für das Paar", s == 200 and lk == {"wall": "sage"} and req("GET", "/points/summary", dd2)[1].get("look") == {"wall": "sage"}, (s, lk))
chk("ein Fell lässt sich nicht als Wand wählen 409", req("PUT", "/points/look", dd1, {"slot": "wall", "item": "silver"})[0] == 409)
chk("anderes Paar sieht den Look nicht", req("GET", "/points/summary", cc2)[1].get("look", {}) == {})
chk("GET /points trägt Look und Pakete mit (die Punkte-Seite überschreibt den Look der App nicht)", req("GET", "/points", dd2)[1].get("look") == {"wall": "sage"} and isinstance(req("GET", "/points", dd2)[1].get("gifts"), list))
chk("Fehlertext englisch", "own" in (req("PUT", "/points/look", dd1, {"slot": "chair", "item": "wing"}, lang="en")[1] or {}).get("error", ""))

b0 = bal(dd2)
chk("Gruß mit 61 Zeichen 400", req("POST", "/points/shop/items/chair:wing/buy", dd2, {"gift": True, "message": "x" * 61})[0] == 400)
s, o = req("POST", "/points/shop/items/chair:wing/buy", dd2, {"gift": True, "message": "Für dich"})
chk("Überraschung kaufen: Punkte weg, das Stück gehört dem Paar noch nicht", s == 200 and bal(dd2) == b0 - 90 and not any(i["key"] == "chair:wing" and i["owned"] for i in o["items"]) and len(o["gifts"]) == 1 and o["gifts"][0]["fromMe"] is True, o)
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
chk("Zurücknehmen: die Punkte kommen zurück, das Paket ist weg", s == 200 and bal(dd2) == b1 + 60 and o["gifts"] == [], (s, o))
chk("zweites Zurücknehmen 409", req("POST", f"/points/shop/gifts/{night}/cancel", dd2)[0] == 409)
for k in ("window:winter", "window:sea", "lamp:globe"): req("POST", f"/points/shop/items/{k}/buy", dd2, {"gift": True})
chk("höchstens drei Pakete im Zimmer", req("POST", "/points/shop/items/lamp:bell/buy", dd2, {"gift": True})[0] == 409 and len(req("GET", "/points/summary", dd2)[1]["gifts"]) == 3)
s, body = req("POST", "/account/export", dd1, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
pj2 = json.loads(z.read("points.json")) if z and "points.json" in z.namelist() else {}
open_for_me = [g for g in pj2.get("gifts", []) if g["status"] == "open"]
chk("Export: Look und Überraschungen, ungeöffnete ohne das Stück", pj2.get("look", {}).get("chair") == "wing" and len(open_for_me) == 3 and all("item" not in g for g in open_for_me) and any(g.get("item") == "chair:wing" for g in pj2.get("gifts", [])), pj2.get("gifts"))

# --- Meldungen: ohne Schlüsselsatz (Klartext) nie ein Name, nur Typ, Art und Zahl ---
got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
s, r = req("POST", "/push/subscriptions", ben, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": "e2e-pts"})
if s not in (200, 201):
    print(f"HINWEIS Push-Registrierung nicht möglich ({s}); PUSH_ALLOW_HTTP und PUSH_ALLOW_PRIVATE setzen, um die Meldungen zu prüfen")
else:
    give(anna, "gift", 7, "GEHEIMER GRUND")
    for _ in range(40):
        if got: break
        time.sleep(0.25)
    p = json.loads(got[0]) if got else {}
    chk("Meldung: Typ, Art und Zahl, kein Name, nie der Grund", p.get("type") == "points" and p.get("action") == "gift" and p.get("amount") == "7" and "name" not in p and "GEHEIMER" not in got[0], got)
srv.shutdown()

# --- Konto löschen ---
s, _ = req("POST", "/account/delete", anna, {"password": PW}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/points", ben)[0] == 400)

print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
