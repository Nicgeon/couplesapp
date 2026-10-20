#!/usr/bin/env python3
"""Quiz gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/quiz_e2e.py (legt Wegwerf-Konten an).
Prüft vor allem Paare mit verschiedenen App-Sprachen: Sie sehen nur Pakete ihrer Sprache und spielen trotzdem dasselbe Quiz."""
import json, os, urllib.error, urllib.request, uuid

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
    s, r = req("POST", "/auth/register", b={"email": f"quiz-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

de, en = reg("de", "Dora"), reg("en", "Eric")
_, inv = req("POST", "/pairing/invite", de); assert req("POST", "/pairing/join", en, {"code": inv["code"]})[0] == 200

# --- jede Person sieht nur Pakete ihrer Sprache ---
_, pd = req("GET", "/quiz/packs", de, lang="de")
_, pe = req("GET", "/quiz/packs", en, lang="en")
chk("deutsche Pakete", "Spaß & Humor" in [p["title"] for p in pd] and "Fun & Humor" not in [p["title"] for p in pd], [p["title"] for p in pd])
chk("englische Pakete", "Fun & Humor" in [p["title"] for p in pe] and "Spaß & Humor" not in [p["title"] for p in pe], [p["title"] for p in pe])
fun_de = next(p for p in pd if p["title"] == "Spaß & Humor")
fun_en = next(p for p in pe if p["title"] == "Fun & Humor")
chk("verschiedene Pakete", fun_de["id"] != fun_en["id"])

# --- die deutsche Person antwortet, die englische sieht den Fortschritt ---
_, qd = req("GET", f"/quiz/packs/{fun_de['id']}/questions", de, lang="de")
for i, q in enumerate(qd["questions"][:3]):
    s, _ = req("POST", f"/quiz/questions/{q['id']}/answer", de, {"selectedOptionIndex": i % 2}); assert s == 200
_, pe = req("GET", "/quiz/packs", en, lang="en")
fun_en = next(p for p in pe if p["title"] == "Fun & Humor")
chk("Fortschritt des Partners in der anderen Sprache", fun_en["answeredByPartnerCount"] == 3 and fun_en["answeredByMeCount"] == 0, fun_en)

# --- die englische Person antwortet: sieht die Antworten der deutschen erst danach ---
_, qe = req("GET", f"/quiz/packs/{fun_en['id']}/questions", en, lang="en")
chk("Antworten des Partners verdeckt, solange man selbst nicht geantwortet hat", all(q["partnerAnswer"] is None for q in qe["questions"]))
chk("Fortschritt in den Fragen", qe["partnerAnsweredCount"] == 3, qe["partnerAnsweredCount"])
s, _ = req("POST", f"/quiz/questions/{qe['questions'][0]['id']}/answer", en, {"selectedOptionIndex": 1}); chk("Antwort in englischer Fassung", s == 200)
_, qe = req("GET", f"/quiz/packs/{fun_en['id']}/questions", en, lang="en")
q0, q1 = qe["questions"][0], qe["questions"][1]
chk("Antwort des Partners der gleichen Frage", q0["partnerAnswer"] is not None and q0["partnerAnswer"]["selectedOptionIndex"] == 0, q0)
chk("Eigene Antwort", q0["myAnswer"] is not None and q0["myAnswer"]["selectedOptionIndex"] == 1, q0)
chk("Frage ohne eigene Antwort bleibt verdeckt", q1["partnerAnswer"] is None, q1)
_, qd = req("GET", f"/quiz/packs/{fun_de['id']}/questions", de, lang="de")
chk("die deutsche Person sieht die Antwort der englischen", qd["questions"][0]["partnerAnswer"] is not None and qd["questions"][0]["partnerAnswer"]["selectedOptionIndex"] == 1, qd["questions"][0])

# --- ein Sprachwechsel verliert nichts, und es gibt keine doppelten Antworten ---
_, pe_de = req("GET", "/quiz/packs", en, lang="de")
fun_en_as_de = next(p for p in pe_de if p["title"] == "Spaß & Humor")
chk("Sprachwechsel: eigene Antwort zählt weiter", fun_en_as_de["answeredByMeCount"] == 1, fun_en_as_de)
s, _ = req("POST", f"/quiz/questions/{qd['questions'][0]['id']}/answer", en, {"selectedOptionIndex": 2}); chk("neu antworten in der anderen Fassung", s == 200)
_, pe = req("GET", "/quiz/packs", en, lang="en")
fun_en = next(p for p in pe if p["title"] == "Fun & Humor")
chk("keine doppelte Zählung", fun_en["answeredByMeCount"] == 1, fun_en)
_, qe = req("GET", f"/quiz/packs/{fun_en['id']}/questions", en, lang="en")
chk("neue Antwort gilt in beiden Fassungen", qe["questions"][0]["myAnswer"]["selectedOptionIndex"] == 2, qe["questions"][0])

# --- ungültige Antworten werden abgelehnt ---
chk("Antwort außerhalb der Auswahl", req("POST", f"/quiz/questions/{qe['questions'][0]['id']}/answer", en, {"selectedOptionIndex": 9})[0] == 400)

# --- Zurücksetzen räumt beide Sprachfassungen ---
chk("Zurücksetzen", req("POST", f"/quiz/packs/{fun_de['id']}/reset", de)[0] == 200)
_, pe = req("GET", "/quiz/packs", en, lang="en")
fun_en = next(p for p in pe if p["title"] == "Fun & Humor")
chk("nach dem Zurücksetzen leer", fun_en["answeredByMeCount"] == 0 and fun_en["answeredByPartnerCount"] == 0, fun_en)
_, pd = req("GET", "/quiz/packs", de, lang="de")
chk("auch in der deutschen Fassung", next(p for p in pd if p["title"] == "Spaß & Humor")["answeredByMeCount"] == 0)

# --- Fremde Paare sehen nichts ---
o1, o2 = reg("o1", "Olli"), reg("o2", "Olga")
_, inv2 = req("POST", "/pairing/invite", o1); req("POST", "/pairing/join", o2, {"code": inv2["code"]})
_, po = req("GET", "/quiz/packs", o1, lang="en")
chk("anderes Paar: keine fremden Antworten", all(p["answeredByMeCount"] == 0 and p["answeredByPartnerCount"] == 0 for p in po))

print("\n%d fehlgeschlagen" % len(F) if F else "\nalles bestanden")
raise SystemExit(1 if F else 0)
