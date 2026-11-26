#!/usr/bin/env python3
"""Aktualisierung in der App gegen ein laufendes Backend: BASE_URL=http://localhost:8080 APP_DIST_DIR=<ordner des Backends> python3 e2e/update_e2e.py
(legt Wegwerf-Konten an). Mit APP_DIST_DIR legt das Skript eine Probe-APK in denselben Ordner, den das Backend liest; ohne wird nur der leere Fall geprüft."""
import hashlib, json, os, sys, urllib.error, urllib.request, uuid

BASE = os.environ.get("BASE_URL", "http://localhost:8080").rstrip("/")
DIST = os.environ.get("APP_DIST_DIR", "")
sfx = uuid.uuid4().hex[:8]
IP = {"X-Forwarded-For": f"10.{int(sfx[:2],16)}.{int(sfx[2:4],16)}.{int(sfx[4:6],16)%250+1}"}
F = []

def req(m, p, t=None, raw=False, lang=None):
    h = {"Accept": "application/json", **IP}
    if t: h["Authorization"] = "Bearer " + t
    if lang: h["Accept-Language"] = lang
    r = urllib.request.Request(BASE + p, method=m, headers=h)
    try:
        with urllib.request.urlopen(r, timeout=30) as x:
            body = x.read()
            return x.status, (body if raw else json.loads(body or b"null")), dict(x.headers)
    except urllib.error.HTTPError as e:
        body = e.read()
        try: return e.code, (body if raw else json.loads(body or b"null")), dict(e.headers)
        except Exception: return e.code, None, dict(e.headers)

def chk(n, c, i=""):
    print(("PASS " if c else "FAIL ") + n + ("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)

def reg(tag):
    d = json.dumps({"email": f"upd-{tag}-{sfx}@test.invalid", "password": "Kaffee-am-Morgen", "displayName": tag}).encode()
    r = urllib.request.Request(BASE + "/auth/register", data=d, method="POST", headers={"Content-Type": "application/json", "Accept": "application/json", **IP})
    with urllib.request.urlopen(r, timeout=30) as x: return json.loads(x.read())["token"]

chk("ohne Anmeldung 401", req("GET", "/app/update")[0] == 401 and req("GET", "/app/update/apk")[0] == 401)
anna = reg("anna")

if not DIST:
    s, o, _ = req("GET", "/app/update", anna)
    chk("ohne Ordner: keine Version (oder die des Images)", s == 200 and "version" in o, o)
    print("HINWEIS APP_DIST_DIR nicht gesetzt: Herunterladen wird nicht geprüft")
else:
    os.makedirs(DIST, exist_ok=True)
    data = os.urandom(200_000)
    name = "CouplesApp-9.9.%d.apk" % (int(sfx[:4], 16) % 1000)
    path = os.path.join(DIST, name)
    with open(path, "wb") as f: f.write(data)
    with open(os.path.join(DIST, "CouplesApp-0.0.1.apk"), "wb") as f: f.write(b"alt")
    try:
        s, o, _ = req("GET", "/app/update", anna)
        chk("Version, Größe und Prüfsumme der neuesten APK", s == 200 and o["version"] == name[11:-4] and o["size"] == len(data) and o["sha256"] == hashlib.sha256(data).hexdigest(), o)
        s, body, h = req("GET", "/app/update/apk", anna, raw=True)
        chk("Herunterladen liefert genau die Datei", s == 200 and body == data, (s, len(body or b"")))
        chk("Name und Prüfsumme im Kopf", name in h.get("Content-Disposition", "") and h.get("X-Content-SHA256") == hashlib.sha256(data).hexdigest(), h)
        chk("nicht im Zwischenspeicher", "no-store" in h.get("Cache-Control", ""), h.get("Cache-Control"))
        codes = [req("GET", "/app/update/apk", anna, raw=True)[0] for _ in range(6)]
        chk("höchstens sechs Downloads je Stunde, dann 429", codes[:5] == [200] * 5 and codes[5] == 429, codes)
        chk("die Abfrage selbst bleibt frei", req("GET", "/app/update", anna)[0] == 200)
    finally:
        for n in (name, "CouplesApp-0.0.1.apk"):
            try: os.remove(os.path.join(DIST, n))
            except OSError: pass

print("\n%d Fehler" % len(F)); sys.exit(1 if F else 0)
