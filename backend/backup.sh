#!/usr/bin/env bash
# Verschlüsseltes Backup: Datenbank (pg_dump) und Fotos in eine Datei, mit AES-256 verschlüsselt (openssl, Schlüsselableitung PBKDF2).
#
#   ./backup.sh                 # erzeugt backups/couples-JJJJMMTT-HHMMSS.tar.gz.enc und löscht Backups älter als 14 Tage
#   ./backup.sh restore DATEI   # entschlüsselt nach ./restore-tmp/ (db.sql und photos/); das Einspielen steht in der README
#
# Das Passwort steht in secrets/backup.key (eine Zeile, z. B. `openssl rand -base64 32 > secrets/backup.key; chmod 600 secrets/backup.key`).
# Den Schlüssel getrennt vom Backup aufbewahren (Passwortmanager); ohne ihn lässt sich das Backup nicht öffnen.
# Läuft im Verzeichnis mit docker-compose.yml, z. B. täglich per cron: 30 3 * * * cd /pfad/zu/backend && ./backup.sh
set -euo pipefail
cd "$(dirname "$0")"
KEY=secrets/backup.key
KEEP_DAYS=${KEEP_DAYS:-14}
[ -s "$KEY" ] || { echo "Schlüsseldatei $KEY fehlt (siehe Kommentar oben)." >&2; exit 1; }

if [ "${1:-}" = "restore" ]; then
  FILE=${2:?Backup-Datei angeben}
  rm -rf restore-tmp && mkdir -m 700 restore-tmp
  openssl enc -d -aes-256-cbc -pbkdf2 -iter 600000 -pass "file:$KEY" -in "$FILE" | tar -xz -C restore-tmp
  echo "Entschlüsselt nach ./restore-tmp (db.sql, photos/). Danach löschen: rm -rf restore-tmp"
  exit 0
fi

set -a; [ -f .env ] && . ./.env; set +a
umask 077
mkdir -p backups
STAMP=$(date +%Y%m%d-%H%M%S)
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
docker compose exec -T postgres pg_dump -U "${DB_USER:-couples}" -d "${DB_NAME:-couples_app}" --no-owner > "$TMP/db.sql"
[ -d photos ] && cp -a photos "$TMP/photos" || mkdir "$TMP/photos"
tar -C "$TMP" -cz db.sql photos | openssl enc -aes-256-cbc -pbkdf2 -iter 600000 -salt -pass "file:$KEY" -out "backups/couples-$STAMP.tar.gz.enc"
find backups -name 'couples-*.tar.gz.enc' -mtime +"$KEEP_DAYS" -delete
echo "Fertig: backups/couples-$STAMP.tar.gz.enc"
