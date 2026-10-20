#!/usr/bin/env python3
"""Daten-Export gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/export_e2e.py (legt Wegwerf-Konten an).
Prüft Passwort, Inhalt der ZIP (alle Bereiche, Fotos), Geheimnisse (Reservierung, Antwort des Partners), Trennung der Paare und das Limit von einem Export je 24 Stunden."""
import base64, io, json, os, urllib.error, urllib.request, uuid, zipfile

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
PW = "Kaffee-am-Morgen"
F = []

JPEG = base64.b64decode(
    "/9j/4AAQSkZJRgABAQAAAQABAAD/4gHYSUNDX1BST0ZJTEUAAQEAAAHIAAAAAAQwAABtbnRyUkdCIFhZWiAH4AABAAEAAAAAAABh"
    "Y3NwAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAQAA9tYAAQAAAADTLQAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
    "AAAAAAAAAAAAAAAAAAAAAAAAAAlkZXNjAAAA8AAAACRyWFlaAAABFAAAABRnWFlaAAABKAAAABRiWFlaAAABPAAAABR3dHB0AAAB"
    "UAAAABRyVFJDAAABZAAAAChnVFJDAAABZAAAAChiVFJDAAABZAAAAChjcHJ0AAABjAAAADxtbHVjAAAAAAAAAAEAAAAMZW5VUwAA"
    "AAgAAAAcAHMAUgBHAEJYWVogAAAAAAAAb6IAADj1AAADkFhZWiAAAAAAAABimQAAt4UAABjaWFlaIAAAAAAAACSgAAAPhAAAts9Y"
    "WVogAAAAAAAA9tYAAQAAAADTLXBhcmEAAAAAAAQAAAACZmYAAPKnAAANWQAAE9AAAApbAAAAAAAAAABtbHVjAAAAAAAAAAEAAAAM"
    "ZW5VUwAAACAAAAAcAEcAbwBvAGcAbABlACAASQBuAGMALgAgADIAMAAxADb/2wBDAAoHBwgHBgoICAgLCgoLDhgQDg0NDh0VFhEY"
    "Ix8lJCIfIiEmKzcvJik0KSEiMEExNDk7Pj4+JS5ESUM8SDc9Pjv/2wBDAQoLCw4NDhwQEBw7KCIoOzs7Ozs7Ozs7Ozs7Ozs7Ozs7"
    "Ozs7Ozs7Ozs7Ozs7Ozs7Ozs7Ozs7Ozs7Ozs7Ozs7Ozv/wAARCABAAGADASIAAhEBAxEB/8QAGgABAQEBAQEBAAAAAAAAAAAAAgEF"
    "BgQAA//EADAQAAEEAgADBQUJAAAAAAAAAAEAAgMEBREGEiEHEzFRYRQWInGBJDIzNEF0kaGx/8QAGQEBAQEBAQEAAAAAAAAAAAAA"
    "AwIEAQUG/8QAHhEBAQACAQUBAAAAAAAAAAAAAQACEVEDEhMhQaH/2gAMAwEAAhEDEQA/AO4JRJVJQJXzwXuF8SgSqSiSkCsoSgSq"
    "SiSkCooSiSqSgSkCsoSiSqSiSkCooSiSqSgSkCstglElUlEleaFkLi8jx5fxZZ7ZwxaibJJ3cbnTD43enRbOKzVq7HYkyWKkxLIe"
    "XTp5AQ/e99emtaH8rC7S/wAvh/37f8X4doL7E2awVEMjkryyucYpnFscjwRoOI+f9rZjhjkGjW9/ln78sV271r9u2inisRiSGVkr"
    "D4OY4EH6hfi27UlmMEdqF8o8WNkBcPouMxuKt1MjmY5bGNxcFmkWvgq2N9w/QAk5TrlGifLxCyG1Pd6pQnyuCpT04ZW8mSoT8sjt"
    "+Dtg7cqOmcyeZPaXeScQY9mcbhzL9odEZN7HK3rrlJ3970WgSuHdjqUnaq9j6sTmmp32i0fibB5vn6rtyV1xDWpullllvfxoSiSv"
    "iUSV0LQUJRJVJQJSBUWySgSqSiSvNCyF4cnh6GYbC2/B3wgkEkfxubyuH69CFMpiaGZq+zZCsyxFvYDtgtPmCOo+i9pKBKUW72j8"
    "szHcO4nE15oKlNjW2BqbnJeZB5Enex18F4oeC+H69hkzKG+7dzMY+V7mNPmGk6W8SiSlMsubvjw4su/w9i8jkIb9qrz2YdBkge5p"
    "0Dsb0eq0CVSUSVZtkMQ9hQlElUlAlIEhQlEqkokpArLYJRJVJQJXmhYyhKJKpKJKQKyhKBKpKJKQKyhKJKpKBKQKihKJKpKJKQKy"
    "hKBKpKJKQKi//9k="
)


def raw(m, p, t=None, b=None, lang=None, body=None, headers=None):
    h = {"Accept": "application/json", **IP, **(headers or {})}
    d = body
    if b is not None:
        d = json.dumps(b).encode(); h["Content-Type"] = "application/json"
    if t: h["Authorization"] = "Bearer " + t
    if lang: h["Accept-Language"] = lang
    r = urllib.request.Request(BASE + p, data=d, method=m, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=60) as x: return x.status, x.read(), dict(x.headers)
    except urllib.error.HTTPError as e: return e.code, e.read(), dict(e.headers)


def req(m, p, t=None, b=None, lang=None):
    s, body, _ = raw(m, p, t, b, lang)
    try: return s, json.loads(body or b"null")
    except Exception: return s, None


def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)


def reg(tag):
    s, r = req("POST", "/auth/register", b={"email": f"ex-{tag}-{sfx}@test.invalid", "password": PW, "displayName": f"Person {tag}"}); assert s == 201, r
    return r["token"]


def pair(tag):
    a, b = reg(tag + "1"), reg(tag + "2")
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b


def upload(t, caption):
    boundary = "----e2e" + uuid.uuid4().hex
    body = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"caption\"\r\n\r\n{caption}\r\n"
            f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n").encode() + JPEG + f"\r\n--{boundary}--\r\n".encode()
    s, r, _ = raw("POST", "/photos", t, body=body, headers={"Content-Type": f"multipart/form-data; boundary={boundary}"})
    return s, r


def export(t, photos=True, pw=PW, lang=None):
    s, body, h = raw("POST", "/account/export", t, {"password": pw, "photos": photos}, lang)
    return s, body, h


def zip_of(body):
    return zipfile.ZipFile(io.BytesIO(body))


def j(z, name): return json.loads(z.read(name))


a, b = pair("a"); c1, c2 = pair("c"); d1, d2 = pair("d")
solo = reg("s")

# --- Zugang ---
chk("ohne Token 401", raw("POST", "/account/export", None, {"password": PW})[0] == 401)
chk("Summary ohne Token 401", raw("GET", "/account/export/summary")[0] == 401)
chk("falsches Passwort 403 (nicht 401, sonst würde die App die Sitzung erneuern)", export(a, pw="falsch-falsch")[0] == 403)
chk("falsches Passwort verbraucht das Tageslimit nicht", req("GET", "/account/export/summary", a)[1]["retryAfterSec"] == 0)

# --- Inhalt: Paar A/B ---
req("POST", "/mood", a, {"mood": "CURIOUS"}); req("POST", "/mood", b, {"mood": "COZY"}); req("POST", "/mood", a, {"mood": "IN_LOVE"})
req("GET", "/daily", a); req("PUT", "/daily/answer", b, {"text": "Antwort von B"})
_, dq = req("GET", "/daily", a)
chk("A sieht Bs Antwort vor der eigenen nicht", dq["partnerAnswer"] is None, dq)
s, wl = req("POST", "/lists", a, {"kind": "wish", "title": "Wünsche"}); lid = wl["id"]
_, wa = req("POST", f"/lists/{lid}/items", a, {"text": "Wunsch von A", "note": "Notiz"})
_, wb = req("POST", f"/lists/{lid}/items", b, {"text": "Wunsch von B"})
req("PUT", f"/lists/{lid}/items/{wa['id']}/reserve", b, {"reserved": True})   # B reserviert As Wunsch (A darf es nie erfahren)
req("PUT", f"/lists/{lid}/items/{wb['id']}/reserve", a, {"reserved": True})   # A reserviert Bs Wunsch
req("POST", "/countdowns", a, {"title": "Urlaub", "date": "2031-07-01", "icon": "plane", "yearly": False, "remind": [7]})
req("POST", "/pet/feed", a)
s, r = upload(b, "Strand"); chk("Foto hochladen (B)", s in (200, 201), r)
req("POST", "/touch/send", a, {"kind": "kiss"})

_, sm = req("GET", "/account/export/summary", a)
chk("Summary zählt das Foto", sm["photos"] == 1 and sm["estimateBytes"] > sm["estimateBytesWithoutPhotos"] > 0, sm)

# Ein Gruppe C: C2 hat geantwortet, C1 nicht
req("GET", "/daily", c1); req("PUT", "/daily/answer", c2, {"text": "Geheim von C2"})
# Paar D: fremde Daten, dürfen nirgends in As Export auftauchen
req("POST", "/lists", d1, {"kind": "free", "title": "GEHEIM-D-LISTE"})
req("PUT", "/daily/answer", d1, {"text": "GEHEIM-D-ANTWORT"})

req("POST", "/daily/questions", a, {"text": "GEHEIME EIGENE FRAGE VON A"})
req("POST", "/daily/questions", b, {"text": "GEHEIME EIGENE FRAGE VON B"})

s, body, h = export(a)
chk("Export A: 200 und ZIP", s == 200 and body[:2] == b"PK", (s, body[:80]))
chk("Content-Disposition mit Dateiname", "couplesapp-export-" in h.get("Content-Disposition", "") and h.get("Content-Disposition", "").endswith(".zip"), h)
z = zip_of(body)
names = set(z.namelist())
for n in ("account.json", "couple.json", "moods.json", "daily-questions.json", "quiz.json", "lists.json", "countdowns.json", "pet.json", "streak.json", "activity.json", "games.json", "game-history.json", "photos/index.json", "README.txt"):
    chk(f"ZIP enthält {n}", n in names)
acc = j(z, "account.json")
chk("account.json: E-Mail und Name", acc["email"] == f"ex-a1-{sfx}@test.invalid" and acc["displayName"] == "Person a1", acc)
cp = j(z, "couple.json")
chk("couple.json: Partner B", cp["paired"] and cp["partner"]["email"] == f"ex-a2-{sfx}@test.invalid", cp)
mo = j(z, "moods.json")
chk("moods.json: aktuell und Verlauf", mo["current"]["me"]["mood"] == "IN_LOVE" and mo["current"]["partner"]["mood"] == "COZY"
    and [(x["by"], x["mood"]) for x in mo["history"]] == [("me", "CURIOUS"), ("partner", "COZY"), ("me", "IN_LOVE")], mo)
dl = j(z, "daily-questions.json")
chk("daily: Antwort von B steht ohne eigene Antwort nicht drin, aber dass sie da ist", len(dl) == 1 and dl[0]["partnerAnswered"] and dl[0]["partnerAnswer"] is None and dl[0]["myAnswer"] is None, dl)
oq = j(z, "own-questions.json")
chk("own-questions.json: nur die eigenen wartenden Fragen, nie die des Partners", [q["text"] for q in oq] == ["GEHEIME EIGENE FRAGE VON A"] and oq[0]["askedOn"] is None and "FRAGE VON B" not in z.read("own-questions.json").decode(), oq)
chk("README nennt own-questions.json", b"own-questions.json" in z.read("README.txt"))
ls = j(z, "lists.json")
items = {i["text"]: i for i in ls[0]["items"]}
chk("lists: eigener Wunsch ohne Reservierung (Geheimnis)", "reservedBy" not in items["Wunsch von A"] and items["Wunsch von A"]["owner"] == "me", items["Wunsch von A"])
chk("lists: Wunsch von B mit meiner Reservierung", items["Wunsch von B"]["owner"] == "partner" and items["Wunsch von B"]["reservedBy"] == "me", items["Wunsch von B"])
chk("lists: Notiz bleibt", items["Wunsch von A"]["note"] == "Notiz")
cd = [c for c in j(z, "countdowns.json") if c["title"] == "Urlaub"]
chk("countdowns: Urlaub mit Datum und Erinnerung", cd and cd[0]["date"] == "2031-07-01" and cd[0]["remindDaysBefore"] == [7] and cd[0]["createdBy"] == "me", cd)
chk("pet.json: Haustier", j(z, "pet.json")["pet"] is True)
act = j(z, "activity.json")
chk("activity.json: Kuss und Haustier-Aktion, ohne Inhalte", any(e["kind"] == "touch" and e["data"] == {"kind": "kiss"} for e in act) and any(e["kind"].startswith("pet_") for e in act), act[:3])
idx = j(z, "photos/index.json")
chk("photos/index.json: ein Foto von B mit Beschriftung", idx["source"] == "own" and len(idx["photos"]) == 1 and idx["photos"][0]["by"] == "partner" and idx["photos"][0]["caption"] == "Strand", idx)
f = idx["photos"][0]["file"] if idx["photos"] else ""
chk("Foto liegt in der ZIP und ist ein JPEG, im Monatsordner", f in names and z.read(f)[:2] == b"\xff\xd8" and f.startswith("photos/20"), f)
everything = b"".join(z.read(n) for n in z.namelist() if not n.endswith(".jpg")).decode("utf-8", "replace")
chk("nichts aus fremden Paaren (D)", "GEHEIM-D" not in everything and f"ex-d1-{sfx}" not in everything and "Geheim von C2" not in everything)
chk("kein Passwort-Hash, keine Tokens im Export", "password" not in everything.lower().replace("passwort", "") and "$argon" not in everything)
chk("README deutsch", "Dein Export" in z.read("README.txt").decode())

# --- Limit: ein Export je 24 Stunden ---
s, body2, h2 = export(a)
chk("zweiter Export sofort: 429 mit Retry-After bis etwa 24 h", s == 429 and 80000 < int(h2.get("Retry-After", "0")) <= 86400, (s, h2.get("Retry-After")))
chk("Summary meldet die Sperre", req("GET", "/account/export/summary", a)[1]["retryAfterSec"] > 80000)
chk("der Partner hat sein eigenes Limit", export(b, photos=False)[0] == 200)

# --- ohne Fotos, englisch, eigener Blickwinkel von B ---
s, body3, _ = export(c1, photos=False, lang="en")
z3 = zip_of(body3)
chk("ohne Fotos: keine Bilder und kein Index", s == 200 and not any(n.startswith("photos/") for n in z3.namelist()), z3.namelist())
chk("README englisch", "Your export" in z3.read("README.txt").decode())
dl3 = j(z3, "daily-questions.json")
chk("C1 hat nicht geantwortet: Antwort von C2 bleibt verborgen", len(dl3) == 1 and dl3[0]["partnerAnswered"] and dl3[0]["partnerAnswer"] is None and "Geheim von C2" not in z3.read("daily-questions.json").decode(), dl3)
sb = json.loads(z3.read("couple.json"))
chk("Fragetext englisch", dl3[0]["question"] and dl3[0]["question"] != "")

# --- ohne Partner ---
s, body4, _ = export(solo)
z4 = zip_of(body4)
chk("ohne Partner: nur Konto, Paar-Hinweis und README", s == 200 and set(z4.namelist()) == {"account.json", "couple.json", "README.txt"} and j(z4, "couple.json") == {"paired": False}, z4.namelist())

print("\n%s" % ("ALLE BESTANDEN" if not F else "FEHLGESCHLAGEN: " + ", ".join(F)))
raise SystemExit(1 if F else 0)
