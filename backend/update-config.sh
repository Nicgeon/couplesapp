#!/usr/bin/env bash
# Nur für Server, die aus einem Klon des Repositorys laufen: bringt .env und docker-compose.yml nach einem `git pull` auf den Stand der Vorlagen,
# ohne deine Werte anzufassen.
#
#   ./update-config.sh            neue Variablen aus .env.example an .env anhängen, Unterschiede der Compose-Datei zeigen
#   ./update-config.sh --compose  zusätzlich docker-compose.yml durch die Vorlage ersetzen (die alte bleibt als Sicherung)
#
# .env:  Fehlende Variablen kommen mit dem Wert aus der Vorlage (und ihrem Kommentar) ans Ende; vorhandene bleiben, wie sie sind.
# Compose: Die Vorlage nimmt alle Einstellungen aus .env, eigene Änderungen gehören in docker-compose.override.yml
#          (liest Compose automatisch mit, steht in .gitignore, überschreibt kein Update).
set -euo pipefail
cd "$(dirname "$0")"

stamp=$(date +%Y%m%d-%H%M%S)
replace_compose=false
[ "${1:-}" = "--compose" ] && replace_compose=true

# ------------------------------------------------------------------ .env
if [ ! -f .env ]; then
  cp .env.example .env
  echo ".env gab es noch nicht: aus .env.example angelegt. Jetzt die Werte eintragen (mindestens JWT_SECRET und DB_PASSWORD)."
else
  added=()
  comment=""
  block=""
  while IFS= read -r line || [ -n "$line" ]; do
    # Kommentare direkt über einer Variable gehören zu ihr
    if [[ "$line" == \#* ]]; then comment+="$line"$'\n'; continue; fi
    if [[ "$line" =~ ^([A-Za-z_][A-Za-z0-9_]*)= ]]; then
      key="${BASH_REMATCH[1]}"
      if ! grep -qE "^[[:space:]]*(export[[:space:]]+)?${key}=" .env; then
        block+="$comment$line"$'\n'
        added+=("$key")
      fi
    fi
    comment=""
  done < .env.example
  if [ ${#added[@]} -gt 0 ]; then
    cp .env ".env.bak-$stamp"
    { printf '\n# --- ergänzt aus .env.example am %s ---\n' "$(date +%Y-%m-%d)"; printf '%s' "$block"; } >> .env
    echo ".env: ${#added[@]} neue Variable(n) angehängt: ${added[*]}"
    echo "      (Sicherung: .env.bak-$stamp). Die Werte sind die der Vorlage; prüfe sie am Ende von .env."
  else
    echo ".env: nichts zu ergänzen."
  fi
  # Nur zur Info: Variablen, die es in der Vorlage nicht mehr gibt
  extra=$(grep -oE '^[[:space:]]*[A-Za-z_][A-Za-z0-9_]*=' .env | tr -d ' =' | while read -r k; do grep -qE "^${k}=" .env.example || echo "$k"; done | tr '\n' ' ')
  [ -n "$extra" ] && echo "      Nicht (mehr) in der Vorlage, wird nicht benutzt oder ist von dir: $extra"
fi

# ------------------------------------------------------------------ docker-compose.yml
if [ ! -f docker-compose.yml ]; then
  cp docker-compose.example.yml docker-compose.yml
  echo "docker-compose.yml gab es noch nicht: aus der Vorlage angelegt."
elif cmp -s docker-compose.yml docker-compose.example.yml; then
  echo "docker-compose.yml: entspricht der Vorlage."
elif $replace_compose; then
  cp docker-compose.yml "docker-compose.yml.bak-$stamp"
  cp docker-compose.example.yml docker-compose.yml
  echo "docker-compose.yml: durch die Vorlage ersetzt (Sicherung: docker-compose.yml.bak-$stamp)."
  echo "      Hattest du darin eigene Änderungen (Ports, Netze, Volumes …), übernimm sie nach docker-compose.override.yml."
else
  echo "docker-compose.yml weicht von der Vorlage ab (- deine, + Vorlage):"
  diff -u docker-compose.yml docker-compose.example.yml | sed -n '3,200p' || true
  echo
  echo "      Übernehmen: ./update-config.sh --compose (sichert deine Datei vorher)."
fi

# ------------------------------------------------------------------ prüfen
if command -v docker >/dev/null 2>&1 && docker compose version >/dev/null 2>&1; then
  if docker compose config -q 2>/tmp/compose-check.$$; then echo "Prüfung: docker compose config ist in Ordnung."
  else echo "Prüfung: docker compose config meldet einen Fehler:"; cat /tmp/compose-check.$$; fi
  rm -f /tmp/compose-check.$$
fi
echo "Danach: docker compose pull && docker compose up -d   (selbst bauen: docker compose -f docker-compose.yml -f docker-compose.build.yml up -d --build)"
