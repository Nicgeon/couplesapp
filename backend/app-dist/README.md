# App für die Aktualisierung in der App

Hier legt das Release (`.github/workflows/release.yml`, Job `docker`) die signierte APK `CouplesApp-<x.y.z>.apk` samt `.sha256` ab, bevor es das
Server-Image baut. Das Backend bietet sie angemeldeten Nutzern unter `GET /app/update` und `/app/update/apk` an (`routes/AppUpdateRoutes.kt`); die App
fragt beim Start danach. Im Git liegt hier nur diese Datei. Wer das Image selbst baut, kann eine APK hineinlegen oder später nach `APP_DIST_DIR` kopieren.
