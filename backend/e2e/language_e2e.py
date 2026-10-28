#!/usr/bin/env python3
"""Sprache des Paars für Spiele gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/language_e2e.py (legt Wegwerf-Konten an)."""
import io, json, os, sys, urllib.error, urllib.request, uuid, zipfile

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
    s, r = req("POST", "/auth/register", b={"email": f"lang-{tag}-{sfx}@test.invalid", "password": PW, "displayName": name}); assert s == 201, r
    return r["token"]

def pair(tag, na, nb):
    a, b = reg(tag + "1", na), reg(tag + "2", nb)
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

a, b = pair("a", "Anna", "Ben")
solo = reg("s", "Solo")

# --- Zugriff ---
chk("ohne Token 401", req("PUT", "/pairing/language", b={"language": "de"})[0] == 401)
chk("ohne Partner 404", req("PUT", "/pairing/language", solo, {"language": "de"})[0] == 404)

# --- setzen: beide dürfen, ohne Freigabe ---
s, r = req("GET", "/pairing/me", a); chk("anfangs keine Vorgabe", s == 200 and r.get("gameLanguage") is None, r)
s, r = req("PUT", "/pairing/language", a, {"language": "de"}); chk("Anna setzt Deutsch", s == 200 and r["gameLanguage"] == "de", (s, r))
chk("Ben sieht es sofort", req("GET", "/pairing/me", b)[1].get("gameLanguage") == "de")
s, r = req("PUT", "/pairing/language", b, {"language": "en"}); chk("Ben ändert auf Englisch, ohne dass Anna zustimmt", s == 200 and r["gameLanguage"] == "en", (s, r))
chk("Anna sieht Englisch", req("GET", "/pairing/me", a)[1].get("gameLanguage") == "en")
s, r = req("PUT", "/pairing/language", a, {"language": "  DE "}); chk("Eingabe wird getrimmt und klein geschrieben", s == 200 and r["gameLanguage"] == "de", (s, r))

# --- Eingaben ---
for bad in ("fr", "deutsch", "x" * 50, "de,en"):
    s, r = req("PUT", "/pairing/language", a, {"language": bad}); chk(f"ungültige Sprache {bad[:8]!r}: 400", s == 400, (s, r))
s, r = req("PUT", "/pairing/language", a, {"language": "fr"}, lang="en"); chk("Fehlertext englisch", s == 400 and (r or {}).get("error") == "Invalid language", r)
chk("die Vorgabe blieb bei den Fehlversuchen", req("GET", "/pairing/me", a)[1].get("gameLanguage") == "de")

# --- Vorgabe beim Einladen: Wahl der App vor Vorgabe des Paars vor App-Sprache ---
s, g = req("POST", "/games", a, {"kind": "wordle"}, lang="en"); wid = g["game"]["id"]
chk("ohne Wahl gilt die Vorgabe des Paars (Deutsch), nicht die App-Sprache", s == 201 and g["game"]["lang"] == "de", g)
req("DELETE", f"/games/{wid}", a)
s, g = req("POST", "/games", a, {"kind": "wordle", "options": {"lang": "en"}}, lang="de"); wid = g["game"]["id"]
chk("eine ausdrückliche Wahl geht vor", s == 201 and g["game"]["lang"] == "en", g)
req("DELETE", f"/games/{wid}", a)
s, g = req("POST", "/games", a, {"kind": "wordle", "options": {"lang": "fr"}}); wid = g["game"]["id"]
chk("eine unbekannte Wahl fällt auf die Vorgabe zurück", s == 201 and g["game"]["lang"] == "de", g)
req("DELETE", f"/games/{wid}", a)
s, g = req("POST", "/games", a, {"kind": "draw"}); did = g["game"]["id"]
chk("andere Spiele tragen keine Sprache in der Einladung", s == 201 and g["game"].get("lang") is None, g)
req("DELETE", f"/games/{did}", a)

# --- zurücknehmen ---
s, r = req("PUT", "/pairing/language", a, {"language": None}); chk("null nimmt die Vorgabe zurück", s == 200 and r.get("gameLanguage") is None, (s, r))
req("PUT", "/pairing/language", a, {"language": "en"})
s, r = req("PUT", "/pairing/language", b, {"language": ""}); chk("leer nimmt sie auch zurück", s == 200 and r.get("gameLanguage") is None, (s, r))
s, g = req("POST", "/games", a, {"kind": "wordle"}, lang="en"); wid = g["game"]["id"]
chk("ohne Vorgabe gilt die App-Sprache der einladenden Person", s == 201 and g["game"]["lang"] == "en", g)
req("DELETE", f"/games/{wid}", a)

# --- Export ---
req("PUT", "/pairing/language", a, {"language": "en"})
s, body = req("POST", "/account/export", b, {"password": PW, "photos": False}, raw=True)
z = zipfile.ZipFile(io.BytesIO(body)) if s == 200 else None
chk("Export: couple.json nennt die Sprache des Paars", z is not None and json.loads(z.read("couple.json")).get("gameLanguage") == "en", s)

# --- Begrenzung ---
codes = [req("PUT", "/pairing/language", a, {"language": "de" if i % 2 else "en"})[0] for i in range(40)]
chk("Änderungen sind je Stunde begrenzt (429)", 429 in codes and codes[0] == 200, codes)

# --- Konto löschen räumt auf ---
s, _ = req("POST", "/account/delete", b, {"password": PW}); chk("Konto löschen", s == 200)
chk("Anna ohne Partner: 404", req("GET", "/pairing/me", a)[0] == 404 and req("PUT", "/pairing/language", a, {"language": "de"})[0] == 404)

print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
