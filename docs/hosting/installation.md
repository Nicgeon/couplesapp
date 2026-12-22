# Server aufsetzen

[Doku-Übersicht](../README.md) · weiter mit [Konfiguration](konfiguration.md), [Betrieb](betrieb.md), [Hilfe](hilfe.md)

Für alle, die den Server selbst betreiben, damit eure Daten bei euch bleiben. Du brauchst Grundkenntnisse der Kommandozeile; der Betrieb ist ein einzelner Docker-Compose-Stack (Backend + Postgres). Die ausführliche Referenz (Endpunkte, Sicherheit, alle Funktionen) steht in [`backend/README.md`](../../backend/README.md).

## Was du brauchst

- Einen Linux-Rechner oder eine VM, die dauernd läuft (ein kleiner Server mit 1 GB Arbeitsspeicher genügt), mit **Docker** und dem Compose-Plugin und **Git**.
- Eine **Domain** (oder Subdomain) mit einem **gültigen HTTPS-Zertifikat**. Die Release-App verbindet sich **nur über `https://`** (Klartext-Adressen lehnt sie ab).
- Einen **Reverse-Proxy** für HTTPS (Caddy, Nginx, Traefik …). Das Backend selbst spricht nur HTTP.
- Optional: einen SMTP-Zugang (Passwort-Reset per E-Mail), ein Firebase-Projekt (Google-Weg für Meldungen), BonBon (Gutscheine).

## 1. Vorlagen holen

```bash
git clone https://github.com/Nicgeon/couplesapp.git
cd couplesapp/backend
cp docker-compose.example.yml docker-compose.yml
cp .env.example .env
```

`docker-compose.yml` und `.env` stehen in `.gitignore`: Ein späteres `git pull` überschreibt deine Dateien nie, und deine Geheimnisse landen nicht im Git.

## 2. Pflichtwerte eintragen

Öffne `.env` (Rechte am besten `chmod 600 .env`) und setze mindestens `JWT_SECRET` und `DB_PASSWORD`. Was sie bedeuten und was es sonst noch gibt, steht unter [Konfiguration](konfiguration.md#pflicht).

## 3. Starten und prüfen

```bash
docker compose pull && docker compose up -d   # fertiges Image holen und starten
docker compose logs -f backend                # Start prüfen
curl http://localhost:8080/ping               # {"status":"ok", …,"service":"couplesapp"}
```

Im Log steht „Application started“. Fehlt `JWT_SECRET` oder steht dort noch ein Beispielwert, startet das Backend absichtlich nicht. Welches Image kommt, wählt `BACKEND_TAG` ([Versionen](../versionen.md)). Lieber selbst bauen? `docker compose up -d --build` statt der ersten Zeile (beim ersten Mal einige Minuten).

## 4. HTTPS mit einem Reverse-Proxy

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

## 5. Konten anlegen, Registrierung schließen

1. In der App (Release-Version von GitHub) beim ersten Start deine Adresse eintragen (die App prüft sie über `/ping`), beide Konten anlegen und [verknüpfen](../nutzung/installation.md#euch-verknüpfen).
2. Danach in `.env` `REGISTRATION_OPEN=false` setzen und `docker compose up -d` ausführen. Nun kann sich niemand Fremdes mehr registrieren, und keine Antwort verrät mehr, ob eine Adresse ein Konto hat. Für neue Konten öffnest du die Registrierung kurz wieder.

## Danach

- [Sicherung einrichten](betrieb.md#sichern): am besten gleich, bevor die ersten Erinnerungen darin liegen
- [Live-Meldungen](konfiguration.md#live-meldungen) und [E-Mail](konfiguration.md#e-mail-für-das-zurücksetzen-des-passworts), wenn ihr sie wollt
- [Sicherheits-Checkliste](betrieb.md#sicherheits-checkliste) durchgehen
