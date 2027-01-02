package de.nicgeon.couplesapp.notify

import android.content.Context
import de.nicgeon.couplesapp.core.session.AppViewModel

/**
 * Übernimmt die Wahl der Mitteilungen (Konto > Mitteilungen und Einrichtung beim ersten Start): speichern, die Erinnerungen im Hintergrund
 * ein- oder ausplanen und das Profil-Flag am Server gleich zum Schalter halten (für die Push-Meldungen).
 */
suspend fun applyNotifPrefs(context: Context, viewModel: AppViewModel, token: String, store: NotifStore, next: NotifPrefs) {
    store.savePrefs(next)
    if (next.enabled) ReminderWorker.schedule(context.applicationContext) else ReminderWorker.cancel(context.applicationContext)
    // Läuft gerade eine Offline-Zeit, folgt ihre Mitteilung in der Leiste dem Schalter gleich
    de.nicgeon.couplesapp.offline.OfflineQuiet.showRunning(context)
    viewModel.updateProfile(null, next.enabled)
    viewModel.apiClient.updateProfile(token, notificationsEnabled = next.enabled)
}
