#!/usr/bin/env python3
"""Gemeinsame Listen gegen ein laufendes Backend: BASE_URL=http://localhost:8080 python3 e2e/lists_e2e.py (legt Wegwerf-Konten an)."""
import json, os, sys, threading, time, urllib.error, urllib.request, uuid
from http.server import BaseHTTPRequestHandler, HTTPServer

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
    s, r = req("POST", "/auth/register", b={"email": f"ls-{tag}-{sfx}@test.invalid", "password": "Kaffee-am-Morgen"}); assert s == 201, r
    return r["token"]

def pair(tag):
    a, b = reg(tag + "1"), reg(tag + "2")
    _, inv = req("POST", "/pairing/invite", a); req("POST", "/pairing/join", b, {"code": inv["code"]})
    return a, b

a, b = pair("a"); c1, c2 = pair("c")
solo = reg("s")
chk("ohne Partner 400", req("GET", "/lists", solo)[0] == 400)
chk("ohne Token 401", req("GET", "/lists")[0] == 401)

# --- Wunschliste mit Geheimnis ---
s, wl = req("POST", "/lists", a, {"kind": "wish", "title": "Wünsche"}); chk("Wunschliste anlegen", s == 201, wl)
lid = wl["id"]
s, wa = req("POST", f"/lists/{lid}/items", a, {"text": "Neue Laufschuhe"}); chk("A wünscht", s == 201 and wa["mine"] and wa["by"] == "me", wa)
s, wb = req("POST", f"/lists/{lid}/items", b, {"text": "Kleine Kamera", "note": "gerne gebraucht"}); chk("B wünscht", s == 201 and wb["mine"], wb)
_, da = req("GET", f"/lists/{lid}", a); _, db = req("GET", f"/lists/{lid}", b)
chk("A sieht Wunsch von B als fremd", any(i["text"] == "Kleine Kamera" and not i["mine"] for i in da["items"]), da)
s, r = req("PUT", f"/lists/{lid}/items/{wa['id']}/reserve", a, {"reserved": True}); chk("eigenen Wunsch nicht reservierbar", s == 403, r)
s, r = req("PUT", f"/lists/{lid}/items/{wa['id']}/reserve", b, {"reserved": True}); chk("B reserviert Wunsch von A", s == 200 and r["reserved"] == "me", r)
_, da = req("GET", f"/lists/{lid}", a)
mine = [i for i in da["items"] if i["id"] == wa["id"]][0]
chk("A sieht die Reservierung nicht", mine["reserved"] is None and "reserved" not in json.dumps({k: v for k, v in mine.items() if v is not None and k == "reserved"}), mine)
_, db = req("GET", f"/lists/{lid}", b)
chk("B sieht seine Reservierung", [i for i in db["items"] if i["id"] == wa["id"]][0]["reserved"] == "me")
chk("zweite Person kann nicht überschreiben (anderes Paar 404)", req("PUT", f"/lists/{lid}/items/{wa['id']}/reserve", c1, {"reserved": True})[0] == 404)
s, r = req("PATCH", f"/lists/{lid}/items/{wb['id']}", a, {"text": "gehackt"}); chk("fremden Wunsch nicht änderbar", s == 403, r)
s, r = req("DELETE", f"/lists/{lid}/items/{wb['id']}", a); chk("fremden Wunsch nicht löschbar", s == 403, r)
s, r = req("PATCH", f"/lists/{lid}/items/{wa['id']}", a, {"done": True}); chk("A hakt eigenen Wunsch ab", s == 200 and r["done"], r)
_, ls = req("GET", "/lists", a); chk("Übersicht zählt offene Wünsche je Person", [l for l in ls["lists"] if l["id"] == lid][0]["partner"] == 1, ls)
s, r = req("PUT", f"/lists/{lid}/items/{wa['id']}/reserve", b, {"reserved": False}); chk("B nimmt Reservierung zurück", s == 200 and r["reserved"] is None, r)

# --- Date-Ideen ---
s, sug = req("GET", "/lists/suggestions?kind=dates", a, lang="en"); chk("Vorschläge englisch", s == 200 and len(sug["items"]) >= 10 and "Picnic" in sug["items"][0], sug)
s, sd = req("GET", "/lists/suggestions?kind=dates", a); chk("Vorschläge deutsch", s == 200 and "Picknick im Park" in sd["items"], sd)
chk("keine Vorschläge für Wunschliste", req("GET", "/lists/suggestions?kind=wish", a)[1]["items"] == [])
s, dl = req("POST", "/lists", b, {"kind": "dates", "title": "Date-Ideen", "withSuggestions": True}); chk("Date-Liste mit Vorschlägen", s == 201 and dl["open"] >= 10, dl)
did = dl["id"]
s, rnd = req("GET", f"/lists/{did}/random", a); chk("Zufallsidee", s == 200 and rnd["text"], rnd)
s, item = req("PATCH", f"/lists/{did}/items/{rnd['id']}", a, {"done": True, "note": "war schön"}); chk("Idee erledigt mit Notiz", s == 200 and item["done"] and item["note"] == "war schön" and item["doneBy"] == "me", item)
s, item = req("PATCH", f"/lists/{did}/items/{rnd['id']}", b, {"photoId": str(uuid.uuid4())}); chk("Foto-ID anhängen (Partner darf)", s == 200 and item["photoId"], item)
chk("ungültige Foto-ID abgelehnt", req("PATCH", f"/lists/{did}/items/{rnd['id']}", a, {"photoId": "../../etc/passwd"})[0] == 400)
s, item = req("PATCH", f"/lists/{did}/items/{rnd['id']}", a, {"clearPhoto": True, "done": False}); chk("Foto entfernen, wieder offen", s == 200 and item["photoId"] is None and not item["done"], item)
chk("Zufall bei Wunschliste abgelehnt", req("GET", f"/lists/{lid}/random", a)[0] == 400)

# --- Paar-Trennung und Eingaben ---
for m, p in (("GET", f"/lists/{did}"), ("DELETE", f"/lists/{did}"), ("GET", f"/lists/{did}/random"), ("PATCH", f"/lists/{did}/items/{rnd['id']}"), ("DELETE", f"/lists/{did}/items/{rnd['id']}"), ("POST", f"/lists/{did}/items")):
    s, _ = req(m, p, c1, {"text": "x", "done": True, "title": "x"} if m != "GET" else None)
    chk(f"anderes Paar: {m} {p.split('/')[1]}… gesperrt", s in (403, 404), s)
_, ls = req("GET", "/lists", c1); chk("anderes Paar sieht keine Listen", ls["lists"] == [], ls)
chk("zu langer Text abgelehnt", req("POST", f"/lists/{did}/items", a, {"text": "x" * 201})[0] == 400)
chk("leerer Text abgelehnt", req("POST", f"/lists/{did}/items", a, {"text": "   "})[0] == 400)
chk("zu lange Notiz abgelehnt", req("POST", f"/lists/{did}/items", a, {"text": "ok", "note": "x" * 501})[0] == 400)
chk("ungültige Art abgelehnt", req("POST", "/lists", a, {"kind": "evil", "title": "x"})[0] == 400)
chk("leerer Titel abgelehnt", req("POST", "/lists", a, {"kind": "free", "title": " "})[0] == 400)
s, r = req("PATCH", f"/lists/{did}", a, {"title": "Neue Ideen"}); chk("Liste umbenennen", s == 200)
s, r = req("DELETE", f"/lists/{lid}", b); chk("Liste löschen", s == 200)
chk("gelöschte Liste weg", req("GET", f"/lists/{lid}", a)[0] == 404)
for i in range(20): req("POST", "/lists", c1, {"kind": "free", "title": f"L{i}"})
chk("Listen-Grenze (20)", req("POST", "/lists", c1, {"kind": "free", "title": "zu viel"})[0] == 400)
# --- Meldung bei neuem Listenpunkt: gedrosselt, ohne Inhalt (braucht PUSH_ALLOW_HTTP=1 und PUSH_ALLOW_PRIVATE=1 auf dem Backend) ---
d1, d2 = pair("d")
got = []
class H(BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0); got.append(self.rfile.read(n).decode("utf-8", "replace")); self.send_response(201); self.end_headers()
    def log_message(self, *a): pass
srv = HTTPServer(("127.0.0.1", 0), H); threading.Thread(target=srv.serve_forever, daemon=True).start()
s, r = req("POST", "/push/subscriptions", d2, {"type": "unifiedpush", "target": f"http://127.0.0.1:{srv.server_port}/up", "deviceId": "e2e-lists"})
if s not in (200, 201):
    print(f"HINWEIS Push-Registrierung nicht möglich ({s}); PUSH_ALLOW_HTTP und PUSH_ALLOW_PRIVATE setzen, um die Meldungen zu prüfen")
else:
    s, fl = req("POST", "/lists", d1, {"kind": "free", "title": "GEHEIME LISTE"}); fid = fl["id"]
    req("POST", f"/lists/{fid}/items", d1, {"text": "GEHEIMER PUNKT 1"})
    for _ in range(40):
        if got: break
        time.sleep(0.25)
    p = json.loads(got[0]) if got else {}
    chk("Meldung bei neuem Listenpunkt: nur der Typ, nie Text oder Liste", p.get("type") == "partner_list" and "GEHEIM" not in got[0] and "name" not in p, got)
    req("POST", f"/lists/{fid}/items", d1, {"text": "GEHEIMER PUNKT 2"}); req("POST", f"/lists/{fid}/items", d1, {"text": "GEHEIMER PUNKT 3"})
    time.sleep(1.5)
    chk("weitere Punkte in 30 Minuten melden nichts mehr (gedrosselt)", len(got) == 1, got)
    s, f2 = req("POST", "/lists", d1, {"kind": "free", "title": "Andere Liste"})
    req("POST", f"/lists/{f2['id']}/items", d1, {"text": "x"})
    for _ in range(40):
        if len(got) > 1: break
        time.sleep(0.25)
    chk("eine andere Liste meldet wieder", len(got) == 2, got)
srv.shutdown()
print("ALLES BESTANDEN" if not F else f"{len(F)} FEHLER: {F}")
sys.exit(1 if F else 0)
