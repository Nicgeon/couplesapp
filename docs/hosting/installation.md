# Server aufsetzen

[Doku-Übersicht](../README.md) · weiter mit [Konfiguration](konfiguration.md), [Betrieb](betrieb.md), [Hilfe](hilfe.md)

Für alle, die den Server selbst betreiben, damit eure Daten bei euch bleiben. Du brauchst Grundkenntnisse der Kommandozeile; der Betrieb ist ein einzelner Docker-Compose-Stack (Backend + Postgres). Die ausführliche Referenz (Endpunkte, Sicherheit, alle Funktionen) steht in [`backend/README.md`](../../backend/README.md).

## Was du brauchst

- Einen Linux-Rechner oder eine VM, die dauernd läuft (ein kleiner Server mit 1 GB Arbeitsspeicher genügt), mit **Docker** und dem Compose-Plugin.
- Eine **Domain** (oder Subdomain) mit einem **gültigen HTTPS-Zertifikat**. Die Release-App verbindet sich **nur über `https://`** (Klartext-Adressen lehnt sie ab).
- Einen **Reverse-Proxy** für HTTPS (Caddy, Nginx, Traefik …). Das Backend selbst spricht nur HTTP.
- Optional: einen SMTP-Zugang (Passwort-Reset per E-Mail), ein Firebase-Projekt (Google-Weg für Meldungen), BonBon (Gutscheine).

## 1. Starten

Du brauchst nur zwei Dateien in einem leeren Ordner, das Repository nicht:

```bash
mkdir couplesapp && cd couplesapp
curl -fsSL https://raw.githubusercontent.com/Nicgeon/couplesapp/main/backend/docker-compose.example.yml -o docker-compose.yml
[ -e .env ] || (umask 077; for k in JWT_SECRET SECRETS_KEY DB_PASSWORD; do echo "$k=$(openssl rand -hex 32)"; done > .env)
docker compose up -d
```

- **`docker-compose.yml`** beschreibt den Server und die Datenbank. Das fertige Image lädt Docker selbst.
- **`.env`** enthält deine Geheimnisse. Die dritte Zeile erzeugt drei Zufallswerte (und lässt eine vorhandene `.env` in Ruhe). **Sichere diese Datei**: Ohne `SECRETS_KEY` sind Fotos später nicht mehr lesbar.

Alles andere hat Standardwerte. Was du ändern willst, trägst du als weitere Zeile in die `.env` ein, zum Beispiel `STREAK_ZONE=Europe/Vienna` ([alle Einstellungen](konfiguration.md)). Welche Version läuft, wählt `BACKEND_TAG` ([Versionen](../versionen.md)).

Mit Dockge, Portainer und Ähnlichem geht es genauso: den Inhalt der [Compose-Datei](../../backend/docker-compose.example.yml) als Stack einfügen und die drei Werte als Umgebungsvariablen (`.env`) eintragen.

## 2. Prüfen

```bash
docker compose logs -f backend    # „Application started“, beenden mit Strg+C
curl http://localhost:8080/ping   # {"status":"ok", …}
```

Fehlt `JWT_SECRET` oder steht dort ein Beispielwert, startet das Backend absichtlich nicht.

## 3. HTTPS mit einem Reverse-Proxy

Stelle nur den Proxy (Port 443) ins Internet. Postgres hat keinen Port nach außen.

> **Den Backend-Port nicht öffentlich erreichbar lassen.** Mit `TRUST_PROXY=true` glaubt der Server der Adresse, die der Proxy meldet. Wer Port 8080 am Proxy vorbei erreicht, kann diese Adresse fälschen und die Begrenzungen je Adresse umgehen, und die Verbindung wäre unverschlüsselt. Läuft der Proxy auf demselben Rechner, setze in der `.env` `BACKEND_PORT=127.0.0.1:8080`. Läuft er woanders, lass den Port in der Firewall nur für den Proxy zu (Docker umgeht Regeln von `ufw`; am sichersten ist die Firewall davor).

**Caddy** (holt das Zertifikat selbst), `Caddyfile`:

```
cp.deine-domain.de {
    reverse_proxy 127.0.0.1:8080
}
```

**Nginx** (Zertifikat z. B. mit Certbot), im `server { … }`-Block auf 443:

```nginx
client_max_body_size 20m;                       # Fotos in den Erinnerungen
location / {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_http_version 1.1;                     # WebSockets für die Live-Anzeige
    proxy_set_header Upgrade $http_upgrade;
    proxy_set_header Connection "upgrade";
    proxy_read_timeout 3600s;
}
```

Prüfe von außen: `curl https://cp.deine-domain.de/ping`. Die Live-Anzeige (Stimmung, Spiele, Listen) läuft über WebSockets (`/ws/...`); der Proxy muss `Upgrade` weiterreichen, sonst aktualisiert sich die App nur beim Öffnen.

## 4. Konten anlegen, Registrierung schließen

1. In der App (Release-Version von GitHub) beim ersten Start deine Adresse eintragen (die App prüft sie über `/ping`), beide Konten anlegen und [verknüpfen](../nutzung/installation.md#euch-verknüpfen).
2. Danach in `.env` `REGISTRATION_OPEN=false` setzen und `docker compose up -d` ausführen. Nun kann sich niemand Fremdes mehr registrieren, und keine Antwort verrät mehr, ob eine Adresse ein Konto hat. Für neue Konten öffnest du die Registrierung kurz wieder.

## Danach

- [Sicherung einrichten](betrieb.md#sichern): am besten gleich, bevor die ersten Erinnerungen darin liegen
- [Live-Meldungen](konfiguration.md#live-meldungen) und [E-Mail](konfiguration.md#e-mail-für-das-zurücksetzen-des-passworts), wenn ihr sie wollt
- [Sicherheits-Checkliste](betrieb.md#sicherheits-checkliste) durchgehen

## Selbst bauen statt das fertige Image nehmen

Nur nötig, wenn du den Code ändern willst:

```bash
git clone https://github.com/Nicgeon/couplesapp.git && cd couplesapp/backend
cp docker-compose.example.yml docker-compose.yml     # dazu eine .env wie oben
docker compose -f docker-compose.yml -f docker-compose.build.yml up -d --build
```

Ein selbst gebautes Image enthält keine APK für die Aktualisierung in der App.
