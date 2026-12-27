"""Eine neue Beziehung beginnt leer: BASE_URL=… DB_URL=… DB_USER=… DB_PASSWORD=… python3 e2e/switch_e2e.py (im Ordner backend, nach `gradle shadowJar`;
legt Wegwerf-Konten an). Zwei Paare mit langem Streak und Quiz-Antworten trennen sich, je eine Person findet neu zusammen: Nichts von vorher zählt oder erscheint."""
import glob, io, json, os, subprocess, sys, uuid, urllib.request, urllib.error, zipfile
BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/"); sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.13.{int(sfx[:2],16)}.{int(sfx[2:4],16)%250+1}"}
PW = "Kaffee-am-Morgen"; F = []

def req(m, p, t=None, b=None, raw=False):
    h = {"Accept": "application/json", **IP}; d = None
    if b is not None: d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t: h["Authorization"] = "Bearer " + t
    try:
        with urllib.request.urlopen(urllib.request.Request(BASE + p, data=d, method=m, headers=h), timeout=60) as x:
            body = x.read(); return x.status, (body if raw else json.loads(body or b"null"))
    except urllib.error.HTTPError as e: return e.code, None

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)

mail = lambda x: f"sw-{x}-{sfx}@test.invalid"
def reg(x):
    s, r = req("POST", "/auth/register", b={"email": mail(x), "password": PW, "displayName": x}); assert s == 201, r
    return r["token"]
def pair(a, b):
    _, inv = req("POST", "/pairing/invite", a); s, r = req("POST", "/pairing/join", b, {"code": inv["code"]}); assert s == 200, r
JAR = sorted(glob.glob("build/libs/*-all.jar"))[-1]
def dbg(*a):
    p = subprocess.run(["java", "-jar", JAR, "debug", *a], capture_output=True, text=True, env={**os.environ, "DEBUG_TOOLS": "true"}); return p.returncode, p.stdout
def streak(t): return req("GET", "/streak", t)[1]
def milestones(t): return [m for m in req("GET", "/moments", t)[1]["items"] if m["kind"] == "milestone" and m.get("code") == "streak"]

anna, ben, cara, dirk = (reg(x) for x in ("anna", "ben", "cara", "dirk"))
pair(anna, ben); pair(cara, dirk)
pack = req("GET", "/quiz/packs", anna)[1][0]["id"]
qs = req("GET", f"/quiz/packs/{pack}/questions", anna)[1]["questions"]
for t in (anna, cara):
    for q in qs[:2]: req("POST", f"/quiz/questions/{q['id']}/answer", t, {"selectedOptionIndex": 1})
req("PATCH", "/pet/name", anna, {"name": "Altes Tier"})
for x in ("anna", "cara"):
    code, out = dbg("streak", "--couple", mail(x), "--days", "40"); chk(f"{x}: 40 Tage im alten Paar", code == 0 and "40 Tage" in out, out)
chk("altes Paar sieht seinen Streak und die Meilensteine", streak(anna)["current"] == 40 and len(milestones(anna)) >= 3, (streak(anna), milestones(anna)))

req("POST", "/pairing/unpair", anna); req("POST", "/pairing/unpair", cara)
pair(anna, cara)
a, c = streak(anna), streak(cara)
chk("neues Paar: der Streak beginnt mit dem Tag der Verbindung", a["current"] <= 1 and a["best"] <= 1 and c["current"] <= 1 and a["lostDays"] == 0, (a, c))
chk("die 14 Tage davor sind leer", sum(1 for d in a["recentDays"][:-1] if d.get("mine") or d.get("partner") or d.get("both")) == 0, a["recentDays"])
chk("keine Meilensteine aus früheren Beziehungen", milestones(anna) == [], milestones(anna))
chk("ein neues Haustier ohne den alten Namen", req("GET", "/pet", anna)[1]["name"] != "Altes Tier")
week = req("GET", "/review/week", anna)[1]
chk("Rückblick ohne alte Tage", week["streak"] <= 1, week.get("streak"))
code, out = dbg("status", "--couple", mail("anna")); chk("debug status zählt genauso", code == 0 and "Streak: 40" not in out, out)

r = req("GET", f"/quiz/packs/{pack}/questions", anna)[1]
chk("Quiz: Caras Antworten aus der alten Beziehung bleiben verborgen", r["partnerAnsweredCount"] == 0 and all(q["partnerAnswer"] is None for q in r["questions"]), r["partnerAnsweredCount"])
p = next(x for x in req("GET", "/quiz/packs", anna)[1] if x["id"] == pack)
chk("Quiz: das Paket ist für beide wieder offen", p["answeredByMeCount"] == 0 and p["answeredByPartnerCount"] == 0, p)
q0 = qs[0]["id"]
req("POST", f"/quiz/questions/{q0}/answer", anna, {"selectedOptionIndex": 0})
r = req("GET", f"/quiz/packs/{pack}/questions", anna)[1]
chk("Quiz: neu beantwortet zählt wieder, die alte Antwort der anderen Person nicht", r["questions"][0]["myAnswer"]["selectedOptionIndex"] == 0 and r["questions"][0]["partnerAnswer"] is None, r["questions"][0])
req("POST", f"/quiz/questions/{q0}/answer", cara, {"selectedOptionIndex": 1})
r = req("GET", f"/quiz/packs/{pack}/questions", anna)[1]
chk("Quiz: haben beide neu geantwortet, sehen sie es", (r["questions"][0]["partnerAnswer"] or {}).get("selectedOptionIndex") == 1 and r["partnerAnsweredCount"] == 1, r["questions"][0])

s, z = req("POST", "/account/export", anna, {"password": PW, "photos": False}, raw=True)
zf = zipfile.ZipFile(io.BytesIO(z)); read = lambda n: json.loads(zf.read(next(x for x in zf.namelist() if x.endswith(n))))
days = read("streak.json")["days"]
chk("Export: keine früheren Tage der anderen Person, die eigenen bleiben", s == 200 and sum(d["partner"] for d in days) <= 1 and sum(d["me"] for d in days) >= 40, len(days))
answers = [q for pk in read("quiz.json") for q in pk["questions"]]
chk("Export: nur die neue Quiz-Antwort der anderen Person", sum(q["partnerAnswer"] is not None for q in answers) == 1, answers[:3])

print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
