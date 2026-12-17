package de.nicgeon.couplesapp.core.session

import android.content.Context
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.network.RefreshResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Erneuert das kurz gültige Zugriffs-Token mit dem Refresh-Token. Läuft für die ganze App durch einen Schloss-Block, weil das
 * Refresh-Token bei jeder Erneuerung ausgetauscht wird: Zwei gleichzeitige Erneuerungen (Oberfläche und Hintergrund-Worker)
 * würden sich sonst gegenseitig ungültig machen.
 */
object TokenRefresher {
    private val mutex = Mutex()

    /** Wer das Token anzeigt oder hält (das ViewModel), erfährt vom neuen Paar bzw. vom Ende der Sitzung. */
    interface Listener {
        fun onTokens(accessToken: String, refreshToken: String?)
        fun onSessionLost()
    }

    @Volatile var listener: Listener? = null

    /**
     * Liefert ein gültiges Zugriffs-Token als Ersatz für [failedToken] oder null (kein Netz, Server nicht erreichbar oder
     * Sitzung beendet; im letzten Fall wird abgemeldet).
     */
    suspend fun refresh(context: Context, failedToken: String?, force: Boolean = false): String? = mutex.withLock {
        val store = SessionStore(context.applicationContext)
        val (access, refresh) = store.loadTokens()
        // Jemand anders (anderer Aufruf oder Worker) war schon schneller
        if (!force && access != null && access != failedToken) return@withLock access
        if (refresh == null) {
            // Altes Token ohne Refresh-Token: auf eine Sitzung umstellen, solange es noch gilt, sonst abmelden
            if (access == null) return@withLock null
            val api = ApiClient(store.loadServerUrl() ?: return@withLock null)
            return@withLock when (val r = api.upgradeSession(access)) {
                is RefreshResult.Ok -> store.saveTokens(r.auth.token, r.auth.refreshToken).also { listener?.onTokens(r.auth.token, r.auth.refreshToken) }.let { r.auth.token }
                is RefreshResult.Rejected -> { listener?.onSessionLost(); null }
                is RefreshResult.Failed -> null
            }
        }
        val api = ApiClient(store.loadServerUrl() ?: return@withLock null)
        when (val r = api.refreshSession(refresh)) {
            is RefreshResult.Ok -> {
                store.saveTokens(r.auth.token, r.auth.refreshToken)
                listener?.onTokens(r.auth.token, r.auth.refreshToken)
                r.auth.token
            }
            is RefreshResult.Rejected -> {
                listener?.onSessionLost()
                null
            }
            is RefreshResult.Failed -> null
        }
    }
}
