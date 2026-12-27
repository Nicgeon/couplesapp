#!/usr/bin/env python3
"""Eigene Fragen der Paare (Frage des Tages) gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/daily_e2e.py (legt Wegwerf-Konten an)."""
import json, os, sys, urllib.error, urllib.request, uuid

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

def reg(tag):
    s, r = req("POST", "/auth/register", b={"email": f"dq-{tag}-{sfx}@test.invalid", "password": "Kaffee-am-Morgen"}); assert s == 201, r
    return r["token"]

def pair(tag):
    a, b = reg(tag + "1"), reg(tag + "2")
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

a, b = pair("a")
solo = reg("s")
chk("ohne Partner 400", req("GET", "/daily/questions", solo)[0] == 400)
chk("ohne Token 401", req("GET", "/daily/questions")[0] == 401)
s, r = req("GET", "/daily/questions", a)
chk("zunächst leer, Grenzen kommen mit", s == 200 and r["mine"] == [] and r["partnerOpen"] == 0 and r["maxOpen"] == 5 and r["maxText"] == 200, r)

# --- Eingaben ---
chk("leere Frage 400", req("POST", "/daily/questions", a, {"text": "   "})[0] == 400)
chk("zu lange Frage 400", req("POST", "/daily/questions", a, {"text": "x" * 201})[0] == 400)
s, r = req("POST", "/daily/questions", a, {"text": "x" * 201}, lang="en"); chk("Fehlertext englisch", "between 1 and 200" in (r or {}).get("error", ""), r)
s, r = req("POST", "/daily/questions", a, {"text": "  Was\n\nwar  dein\tschönster Moment?  "})
chk("Frage anlegen (201), Leerraum zusammengezogen", s == 201 and len(r["mine"]) == 1 and r["mine"][0]["text"] == "Was war dein schönster Moment?", (s, r))
first = r["mine"][0]
_, rb = req("GET", "/daily/questions", b)
chk("Ben sieht nur die Anzahl, nie den Text", rb["mine"] == [] and rb["partnerOpen"] == 1 and "schönster" not in json.dumps(rb), rb)
for i in range(4): req("POST", "/daily/questions", a, {"text": f"Frage {i}?"})
s, r = req("POST", "/daily/questions", a, {"text": "zu viel?"})
chk("höchstens fünf wartende Fragen je Person", s == 400, (s, r))
s, r = req("POST", "/daily/questions", a, {"text": "zu viel?"}, lang="en"); chk("Grenze: Fehlertext englisch", "already have 5" in (r or {}).get("error", ""), r)
chk("Ben darf trotzdem eigene anlegen (eigene Grenze)", req("POST", "/daily/questions", b, {"text": "Von Ben?"})[0] == 201)

# --- Löschen ---
chk("Ben kann Annas Frage nicht zurückziehen (404)", req("DELETE", f"/daily/questions/{first['id']}", b)[0] == 404)
chk("kaputte Kennung 404", req("DELETE", "/daily/questions/kaputt", a)[0] == 404)
s, r = req("DELETE", f"/daily/questions/{first['id']}", a)
chk("Anna zieht ihre Frage zurück", s == 200 and all(q["id"] != first["id"] for q in r["mine"]) and len(r["mine"]) == 4, (s, r))
chk("doppeltes Zurückziehen 404", req("DELETE", f"/daily/questions/{first['id']}", a)[0] == 404)

# --- Die Frage des Tages: die am längsten wartende eigene kommt zuerst, nie zwei Tage hintereinander (das prüft der Unit-Test) ---
s, q = req("GET", "/daily", a)
chk("heute eine eigene Frage: die am längsten wartende", s == 200 and q["own"] is True and q["text"] == "Frage 0?" and q["askedBy"] == "me" and q["category"] == "own", q)
s, qb = req("GET", "/daily", b)
chk("Ben sieht sie als Frage von seinem Partner", qb["own"] is True and qb["askedBy"] == "partner" and qb["text"] == "Frage 0?", qb)
chk("dieselbe Frage bei jedem Abruf", req("GET", "/daily", a)[1]["text"] == "Frage 0?")
_, r = req("GET", "/daily/questions", a)
chk("die gestellte Frage wartet nicht mehr", [x["text"] for x in r["mine"]] == ["Frage 1?", "Frage 2?", "Frage 3?"], r)
chk("Ben hat noch seine eine Frage offen, Anna drei", req("GET", "/daily/questions", b)[1]["partnerOpen"] == 3)
s, ans = req("PUT", "/daily/answer", a, {"text": "Unser Urlaub"}); chk("antworten wie bei jeder Frage", s == 200 and ans["own"] is True and ans["myAnswer"] == "Unser Urlaub", ans)
s, ans = req("PUT", "/daily/answer", b, {"text": "Der Sonnenaufgang"}); chk("Ben antwortet, Anna sieht die Antwort", s == 200 and req("GET", "/daily", a)[1]["partnerAnswer"] == "Der Sonnenaufgang")

# --- Vergangene Fragen nachträglich beantworten ---
today = req("GET", "/daily", a)[1]["day"]
chk("Nachhol-Endpunkt lehnt den heutigen Tag ab (400)", req("PUT", f"/daily/answer/{today}", a, {"text": "x"})[0] == 400)
chk("Nachhol-Endpunkt: unbekannter Tag 404", req("PUT", "/daily/answer/2020-01-01", a, {"text": "x"})[0] == 404)
chk("Nachhol-Endpunkt: kaputtes Datum 404", req("PUT", "/daily/answer/kaputt", a, {"text": "x"})[0] == 404)
chk("Nachhol-Endpunkt ohne Token 401", req("PUT", "/daily/answer/2020-01-01", None, {"text": "x"})[0] == 401)

# --- Erinnerungen: die Zeitleiste bekommt beantwortete Fragen und Meilensteine ---
chk("Momente ohne Partner 400", req("GET", "/moments", solo)[0] == 400)
chk("Momente ohne Token 401", req("GET", "/moments")[0] == 401)
s, mo = req("GET", "/moments", a)
chk("Momente: Frage des Tages mit beiden Antworten und Absender", s == 200 and any(i["kind"] == "daily" and i["myAnswer"] == "Unser Urlaub" and i["partnerAnswer"] == "Der Sonnenaufgang" and i["askedBy"] == "me" and i["text"] == "Frage 0?" for i in mo["items"]), mo)
chk("Momente: der Tag der Verknüpfung", any(i["kind"] == "milestone" and i["code"] == "joined" for i in mo["items"]), mo)
_, mb = req("GET", "/moments", b)
chk("Momente: Ben sieht dieselbe Frage mit vertauschten Antworten und Absender Anna", any(i["kind"] == "daily" and i["myAnswer"] == "Der Sonnenaufgang" and i["partnerAnswer"] == "Unser Urlaub" and i["askedBy"] == "partner" for i in mb["items"]), mb)
chk("Momente: limit wird begrenzt", req("GET", "/moments?limit=0", a)[0] == 200 and req("GET", "/moments?limit=9999", a)[0] == 200)
chk("Momente: kaputtes Datum wird ignoriert", req("GET", "/moments?before=morgen", a)[0] == 200)
d1, d2 = pair("d")
req("GET", "/daily", d1); req("PUT", "/daily/answer", d2, {"text": "GEHEIME ANTWORT VON D2"})
_, md = req("GET", "/moments", d1)
chk("Momente: eine Frage, die man selbst nicht beantwortet hat, steht nicht drin (Antwort des Partners bleibt verborgen)", not any(i["kind"] == "daily" for i in md["items"]) and "GEHEIME" not in json.dumps(md), md)
_, md2 = req("GET", "/moments", d2)
chk("Momente: wer geantwortet hat, sieht die Frage", any(i["kind"] == "daily" and i["myAnswer"] == "GEHEIME ANTWORT VON D2" and i["partnerAnswer"] is None for i in md2["items"]), md2)

# --- Anderes Paar sieht nichts davon ---
c1, c2 = pair("c")
_, rc = req("GET", "/daily/questions", c1)
chk("anderes Paar: nichts", rc["mine"] == [] and rc["partnerOpen"] == 0, rc)
chk("anderes Paar kann fremde Frage nicht löschen", req("DELETE", f"/daily/questions/{r['mine'][0]['id']}", c1)[0] == 404)
s, qc = req("GET", "/daily", c1); chk("anderes Paar bekommt eine Frage aus dem Pool", s == 200 and qc["own"] is False and qc["askedBy"] is None, qc)

# --- Konto löschen räumt auf ---
s, _ = req("POST", "/account/delete", a, {"password": "Kaffee-am-Morgen"}); chk("Konto löschen", s == 200)
chk("Ben ohne Partner: 400", req("GET", "/daily/questions", b)[0] == 400)
print("ALLES BESTANDEN" if not F else f"{len(F)} FEHLER: {F}")
sys.exit(1 if F else 0)
