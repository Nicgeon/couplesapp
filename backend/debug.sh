#!/bin/sh
# Debug-Werkzeug im Container: docker compose exec backend debug <befehl> … (nur mit DEBUG_TOOLS=true, Hilfe: debug help)
exec java --sun-misc-unsafe-memory-access=allow --enable-native-access=ALL-UNNAMED -Djava.awt.headless=true -jar /app/app.jar debug "$@"
