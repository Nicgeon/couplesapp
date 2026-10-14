#!/usr/bin/env python3
"""Testpartner-Simulator: meldet sich als das Testpartner-Konto an und tut, was ein Partner täte (Stimmung setzen, Frage beantworten,
Berührungen senden, Haustier versorgen, Countdowns anlegen), damit sich App und Widgets mit einem echten Gegenüber ausprobieren lassen.
Nur Standardbibliothek.

Zugangsdaten nur über die Umgebung (nie als Argument, nie ins Git):
    BASE_URL=https://…  PARTNER_EMAIL=…  PARTNER_PASSWORD=…  python3 e2e/partner_sim.py <Befehl>

Befehle:
    status                          was der Testpartner sieht (Stimmungen, Frage, Haustier, Streak, Countdowns)
    mood [ID|random]                Stimmung setzen (z. B. IN_LOVE), ohne Angabe zufällig
    daily [Text]                    die Frage des Tages beantworten (ohne Text: eine Standardantwort)
    touch kiss|nudge|think          Berührung senden
    hug                             Umarmung: einladen oder mithalten, bis sie fertig ist (hält bis zu 60 Sekunden)
    pet feed|play|pat               Haustier versorgen
    countdown list                  Countdowns anzeigen
    countdown add TITEL JJJJ-MM-TT [Symbol] [--yearly]
    countdown rm ID
    auto [--minutes 30] [--every 90]   spielt einen Partner: in Abständen zufällige, glaubwürdige Aktionen
Der Testpartner ist ein eigenes Konto; das Konto der Person, die testet, bleibt unberührt (alles geschieht über das Konto des Partners).
"""
import base64, json, os, random, socket, ssl, struct, sys, time, urllib.error, urllib.request
from urllib.parse import urlparse

BASE = os.environ.get("BASE_URL", "").rstrip("/")
EMAIL = os.environ.get("PARTNER_EMAIL", "")
PASSWORD = os.environ.get("PARTNER_PASSWORD", "")
MOODS = ["HAPPY", "SAD", "TIRED", "EXCITED", "IN_LOVE", "STRESSED", "ANGRY", "SICK", "NEUTRAL", "RELAXED", "AMAZING", "GRATEFUL", "FLIRTY",
         "CUDDLY", "CUTE", "ANXIOUS", "LONELY", "BORED", "OKAY", "PLAYFUL", "PROUD"]
# In der Mehrzahl freundliche Stimmungen, wie ein glaubwürdiger Tag
AUTO_MOODS = ["HAPPY", "RELAXED", "IN_LOVE", "CUDDLY", "PLAYFUL", "GRATEFUL", "TIRED", "OKAY", "EXCITED", "NEUTRAL"]
ANSWERS = ["Ein Spaziergang in der Sonne, mehr brauchte es nicht.", "Dass du mir morgens einen Kaffee gemacht hast.", "Ein schlechter Witz von dir, über den ich lange gelacht habe.",
           "Der Feierabend, endlich.", "Mein Lieblingslied im Radio.", "Ein langes Telefonat ohne Grund."]
ICONS = ["heart", "ring", "plane", "gift", "cake", "home", "ticket", "star"]


class Fail(Exception):
    pass


class Api:
    def __init__(self):
        if not (BASE and EMAIL and PASSWORD):
            raise Fail("BASE_URL, PARTNER_EMAIL und PARTNER_PASSWORD müssen in der Umgebung stehen (nicht als Argument, nicht im Chat).")
        if not BASE.startswith("https://") and "localhost" not in BASE and "127.0.0.1" not in BASE:
            raise Fail("Nur https (oder localhost).")
        self.token = None
        self.login()

    def raw(self, method, path, body=None, token=True):
        headers = {"Accept": "application/json", "Accept-Language": "de"}
        data = None
        if body is not None:
            data = json.dumps(body).encode(); headers["Content-Type"] = "application/json"
        if token and self.token:
            headers["Authorization"] = "Bearer " + self.token
        req = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
        try:
            with urllib.request.urlopen(req, timeout=30) as r:
                return r.status, json.loads(r.read() or b"null"), r.headers
        except urllib.error.HTTPError as e:
            try:
                payload = json.loads(e.read() or b"null")
            except Exception:
                payload = None
            return e.code, payload, e.headers

    def login(self):
        status, body, _ = self.raw("POST", "/auth/login", {"email": EMAIL, "password": PASSWORD, "deviceName": "Testpartner-Simulator"}, token=False)
        if status != 200 or not body:
            raise Fail(f"Anmeldung fehlgeschlagen (HTTP {status}); Zugangsdaten prüfen.")
        self.token = body["token"]

    def call(self, method, path, body=None):
        """Wie raw, meldet sich bei abgelaufenem Token einmal neu an und sagt bei Raten-Begrenzung, wann es wieder geht."""
        status, payload, headers = self.raw(method, path, body)
        if status == 401:
            self.login()
            status, payload, headers = self.raw(method, path, body)
        if status == 429:
            wait = headers.get("Retry-After", "?")
            # Kurze Pausen (zwischen zwei Berührungen) wartet das Skript selbst ab, längere meldet es
            if wait.isdigit() and int(wait) <= 10:
                time.sleep(int(wait) + 0.3)
                status, payload, headers = self.raw(method, path, body)
            if status == 429:
                raise Fail(f"Zu viele Anfragen, bitte in {headers.get('Retry-After', wait)} Sekunden nochmal.")
        if status >= 400:
            msg = payload.get("error") if isinstance(payload, dict) else None
            raise Fail(f"HTTP {status}" + (f": {msg}" if msg else ""))
        return payload


class Socket:
    """Minimaler WebSocket-Client (Textframes, mit Maske beim Senden) über die Standardbibliothek."""

    def __init__(self, api, path):
        u = urlparse(BASE)
        secure = u.scheme == "https"
        raw = socket.create_connection((u.hostname, u.port or (443 if secure else 80)), timeout=10)
        self.s = ssl.create_default_context().wrap_socket(raw, server_hostname=u.hostname) if secure else raw
        key = base64.b64encode(os.urandom(16)).decode()
        host = u.hostname + (f":{u.port}" if u.port else "")
        self.s.sendall((f"GET {path} HTTP/1.1\r\nHost: {host}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {key}\r\n"
                        f"Sec-WebSocket-Version: 13\r\nAuthorization: Bearer {api.token}\r\n\r\n").encode())
        buf = b""
        while b"\r\n\r\n" not in buf:
            chunk = self.s.recv(1)
            if not chunk:
                break
            buf += chunk
        status = int(buf.split(b"\r\n")[0].split()[1]) if buf else 0
        if status != 101:
            raise Fail(f"Live-Verbindung abgelehnt (HTTP {status}).")

    def send(self, text):
        payload = text.encode(); mask = os.urandom(4)
        self.s.sendall(bytes([0x81, 0x80 | len(payload)]) + mask + bytes(b ^ mask[i % 4] for i, b in enumerate(payload)))

    def recv(self, timeout=1.0):
        self.s.settimeout(timeout)
        try:
            head = self.s.recv(2)
            if len(head) < 2:
                return None
            n = head[1] & 0x7F
            if n == 126:
                n = struct.unpack(">H", self.s.recv(2))[0]
            data = b""
            while len(data) < n:
                data += self.s.recv(n - len(data))
            return data.decode() if head[0] & 0x0F == 1 else None
        except (socket.timeout, TimeoutError, ssl.SSLError):
            return None

    def close(self):
        try:
            self.s.close()
        except Exception:
            pass


# ---------------------------------------------------------------- Befehle
def show(label, value):
    print(f"{label:<16}{value}")


def cmd_status(api, _args):
    mine = partner = None
    try: mine = api.call("GET", "/mood/me")["mood"]
    except Fail: pass
    try: partner = api.call("GET", "/mood/partner")["mood"]
    except Fail: pass
    show("Meine Stimmung", mine or "–")
    show("Stimmung Gegenüber", partner or "–")
    d = api.call("GET", "/daily")
    show("Frage", d["text"])
    show("", f"ich: {'beantwortet' if d.get('myAnswer') else 'offen'}, die andere Person: {'beantwortet' if d.get('partnerAnswered') else 'offen'}")
    p = api.call("GET", "/pet")
    show("Haustier", f"{p['name']} ({p['species']}), Hunger {p['hunger']}, Verspieltheit {p['happiness']}, Status {p['status']}")
    s = api.call("GET", "/streak")
    show("Streak", f"{s['current']} Tage (Bestwert {s['best']}), heute: ich {'ja' if s['todayMine'] else 'nein'}, die andere Person {'ja' if s['todayPartner'] else 'nein'}")
    c = api.call("GET", "/countdowns")
    show("Countdowns", ", ".join(f"{i['title'] or 'Jahrestag'} ({i['daysLeft']} Tage)" for i in c["countdowns"] if not i["past"]) or "–")
    h = api.call("GET", "/touch/hug")
    show("Umarmung", h["state"])


def cmd_mood(api, args):
    wanted = (args[0].upper() if args else "random")
    mood = random.choice(MOODS) if wanted == "RANDOM" else wanted
    if mood not in MOODS:
        raise Fail("Unbekannte Stimmung. Erlaubt: " + ", ".join(MOODS))
    api.call("POST", "/mood", {"mood": mood})
    print("Stimmung:", mood)


def cmd_daily(api, args):
    text = " ".join(args) or random.choice(ANSWERS)
    api.call("PUT", "/daily/answer", {"text": text})
    print("Frage des Tages beantwortet.")


def cmd_touch(api, args):
    kind = args[0] if args else ""
    if kind not in ("kiss", "nudge", "think", "hug"):
        raise Fail("touch kiss|nudge|think (oder hug)")
    api.call("POST", "/touch/send", {"kind": kind})
    print("Gesendet:", kind)


def cmd_hug(api, _args):
    """Lädt zur Umarmung ein (oder nimmt eine offene an) und hält jede Sekunde, bis sie fertig ist oder die Zeit abläuft."""
    state = api.call("POST", "/touch/send", {"kind": "hug"})["hug"]
    print("Umarmung:", state["state"], "– halte mit, solange die andere Person hält (bis zu 60 Sekunden)")
    sock = Socket(api, "/ws/touch")
    try:
        end = time.time() + 60
        while time.time() < end:
            sock.send("hold")
            for _ in range(10):
                msg = sock.recv(0.1)
                if msg and '"type":"hug"' in msg:
                    data = json.loads(msg)
                    if data["state"] != state["state"] or data.get("partnerHolding") or data["state"] == "done":
                        print("  ", data["state"], "| die andere Person hält:" , data.get("partnerHolding"), "| beide:", data.get("bothMs"), "ms")
                        state = data
                    if data["state"] == "done":
                        print("Umarmung fertig.")
                        return
            time.sleep(0.9)
        print("Zeit abgelaufen.")
    finally:
        try: sock.send("release")
        except Exception: pass
        sock.close()


def cmd_pet(api, args):
    action = args[0] if args else ""
    if action not in ("feed", "play", "pat"):
        raise Fail("pet feed|play|pat")
    p = api.call("POST", "/pet/" + action)
    print(f"{p['name']}: Hunger {p['hunger']}, Verspieltheit {p['happiness']}")


def cmd_countdown(api, args):
    sub = args[0] if args else "list"
    if sub == "list":
        for i in api.call("GET", "/countdowns")["countdowns"]:
            print(f"{i['id']}  {i['date']}  {i['title'] or 'Jahrestag':<24} {i['daysLeft']:>4} Tage{'  (vorbei)' if i['past'] else ''}")
    elif sub == "add":
        rest = [a for a in args[1:] if a != "--yearly"]
        if len(rest) < 2:
            raise Fail("countdown add TITEL JJJJ-MM-TT [Symbol] [--yearly]")
        icon = rest[2] if len(rest) > 2 else "heart"
        if icon not in ICONS:
            raise Fail("Symbol: " + ", ".join(ICONS))
        made = api.call("POST", "/countdowns", {"title": rest[0], "date": rest[1], "icon": icon, "yearly": "--yearly" in args, "remind": [7]})
        print("Angelegt:", made["id"])
    elif sub == "rm" and len(args) > 1:
        api.call("DELETE", "/countdowns/" + args[1])
        print("Gelöscht.")
    else:
        raise Fail("countdown list | add TITEL JJJJ-MM-TT [Symbol] [--yearly] | rm ID")


def cmd_auto(api, args):
    """Ein Partner, der ab und zu etwas tut: zufällige Abstände, nur glaubwürdige und seltene Aktionen (Berührungen mit Pausen)."""
    minutes, every = 30.0, 90.0
    for i, a in enumerate(args):
        if a == "--minutes" and i + 1 < len(args): minutes = float(args[i + 1])
        if a == "--every" and i + 1 < len(args): every = float(args[i + 1])
    end = time.time() + minutes * 60
    print(f"Spiele {minutes:g} Minuten lang einen Partner (etwa alle {every:g} Sekunden etwas). Abbrechen mit Strg+C.")
    last_touch = 0.0
    while time.time() < end:
        wheel = random.random()
        try:
            if wheel < 0.25:
                mood = random.choice(AUTO_MOODS); api.call("POST", "/mood", {"mood": mood}); print(time.strftime("%H:%M:%S"), "Stimmung", mood)
            elif wheel < 0.40:
                d = api.call("GET", "/daily")
                if not d.get("myAnswer"):
                    api.call("PUT", "/daily/answer", {"text": random.choice(ANSWERS)}); print(time.strftime("%H:%M:%S"), "Frage beantwortet")
            elif wheel < 0.70:
                action = random.choice(["feed", "play", "pat"]); p = api.call("POST", "/pet/" + action); print(time.strftime("%H:%M:%S"), "Haustier", action, f"(Hunger {p['hunger']})")
            elif time.time() - last_touch > 300:
                kind = random.choice(["kiss", "nudge", "think"]); api.call("POST", "/touch/send", {"kind": kind}); last_touch = time.time(); print(time.strftime("%H:%M:%S"), "Berührung", kind)
        except Fail as e:
            # Ein Haustier hat Abklingzeiten, ein Limit wartet: kein Grund abzubrechen
            print(time.strftime("%H:%M:%S"), "übersprungen:", e)
        time.sleep(max(5.0, random.uniform(every * 0.5, every * 1.5)))
    print("Fertig.")


COMMANDS = {"status": cmd_status, "mood": cmd_mood, "daily": cmd_daily, "touch": cmd_touch, "hug": cmd_hug, "pet": cmd_pet, "countdown": cmd_countdown, "auto": cmd_auto}


def main(argv):
    if not argv or argv[0] in ("-h", "--help", "help") or argv[0] not in COMMANDS:
        print(__doc__)
        return 0 if argv and argv[0] in ("-h", "--help", "help") else 2
    try:
        COMMANDS[argv[0]](Api(), argv[1:])
    except Fail as e:
        print("Fehler:", e, file=sys.stderr)
        return 1
    except KeyboardInterrupt:
        print("\nAbgebrochen.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
