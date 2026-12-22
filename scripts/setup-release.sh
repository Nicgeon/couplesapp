#!/usr/bin/env bash
# Richtet das Signieren der App einmalig ein: erzeugt den Release-Schlüssel und trägt die GitHub-Secrets ein (Anleitung: docs/entwicklung/veroeffentlichen.md).
#
#   ./scripts/setup-release.sh
#
# Braucht `keytool` (liegt in jedem JDK, bei Android Studio im Ordner `jbr/bin`). Mit der GitHub-CLI `gh` (angemeldet: `gh auth login`)
# werden die Secrets automatisch gesetzt, sonst druckt das Skript, was von Hand einzutragen ist.
# Der Schlüssel und die Passwörter landen NUR in $OUT (Standard: ~/couplesapp-release), nie im Repo. Sichere den Ordner (Passwortmanager,
# Offline-Kopie): Ohne den Schlüssel lässt sich die App nicht mehr aktualisieren.
set -euo pipefail

OUT="${OUT:-$HOME/couplesapp-release}"
ALIAS="couplesapp"
JKS="$OUT/couplesapp-release.jks"

command -v keytool >/dev/null || { echo "keytool nicht gefunden. Bei Android Studio: PATH um <Android Studio>/jbr/bin ergänzen (siehe docs/entwicklung/veroeffentlichen.md)."; exit 1; }
[ -e "$JKS" ] && { echo "$JKS gibt es schon. Nichts überschrieben. Zum Neuanlegen den Ordner zuerst verschieben."; exit 1; }

mkdir -p "$OUT"; chmod 700 "$OUT"
rand() { head -c 48 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 28; }
STORE_PASS="$(rand)"; KEY_PASS="$STORE_PASS"   # ein Passwort für beides: einfacher zu sichern

keytool -genkeypair -keystore "$JKS" -alias "$ALIAS" -keyalg RSA -keysize 4096 -validity 10950 \
  -storepass "$STORE_PASS" -keypass "$KEY_PASS" -dname "CN=CouplesApp" >/dev/null
chmod 600 "$JKS"

{
  echo "Schlüsselspeicher: $JKS"
  echo "Alias:             $ALIAS"
  echo "Passwort:          $STORE_PASS"
  echo
  keytool -list -v -keystore "$JKS" -storepass "$STORE_PASS" | grep -E "SHA1|SHA256" | sed 's/^ *//'
} > "$OUT/zugangsdaten.txt"
chmod 600 "$OUT/zugangsdaten.txt"

B64="$(base64 < "$JKS" | tr -d '\n')"
if command -v gh >/dev/null && gh auth status >/dev/null 2>&1; then
  printf '%s' "$B64"        | gh secret set ANDROID_KEYSTORE_BASE64
  printf '%s' "$STORE_PASS" | gh secret set ANDROID_KEYSTORE_PASSWORD
  printf '%s' "$ALIAS"      | gh secret set ANDROID_KEY_ALIAS
  printf '%s' "$KEY_PASS"   | gh secret set ANDROID_KEY_PASSWORD
  echo "GitHub-Secrets gesetzt (ANDROID_KEYSTORE_BASE64, _PASSWORD, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD)."
else
  echo "Die GitHub-CLI fehlt oder ist nicht angemeldet. Trage diese vier Secrets von Hand ein"
  echo "(GitHub > Repository > Settings > Secrets and variables > Actions > New repository secret):"
  echo "  ANDROID_KEYSTORE_PASSWORD = $STORE_PASS"
  echo "  ANDROID_KEY_ALIAS         = $ALIAS"
  echo "  ANDROID_KEY_PASSWORD      = $KEY_PASS"
  echo "  ANDROID_KEYSTORE_BASE64   = Inhalt der Datei $OUT/keystore.base64"
  printf '%s' "$B64" > "$OUT/keystore.base64"; chmod 600 "$OUT/keystore.base64"
fi
echo
echo "Fertig. SICHERE JETZT den Ordner $OUT (Passwortmanager und eine Offline-Kopie)."
echo "Fingerabdrücke (für die Einschränkung des Firebase-Schlüssels) stehen in $OUT/zugangsdaten.txt."
