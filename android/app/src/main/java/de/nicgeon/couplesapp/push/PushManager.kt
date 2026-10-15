package de.nicgeon.couplesapp.push

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import de.nicgeon.couplesapp.core.data.AppDatabase
import de.nicgeon.couplesapp.pairing.toResponse
import de.nicgeon.couplesapp.core.network.ApiClient
import de.nicgeon.couplesapp.core.session.DEFAULT_SERVER_URL
import de.nicgeon.couplesapp.core.session.SessionStore
import de.nicgeon.couplesapp.notify.NotifStore
import de.nicgeon.couplesapp.voucher.VoucherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import org.unifiedpush.android.connector.UnifiedPush
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** App-weiter Einstiegspunkt für den Zustellweg: Einstellung ändern, abgleichen, abmelden. */
object PushManager {
    private const val WORK_NAME = "push-sync"

    /** Für kurze Verarbeitung in Diensten (Meldung zeigen, Endpoint speichern), die nicht mit dem Dienst enden soll. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Gleicht den Zustellweg bei BonBon ab (im Hintergrund, mit Netzwerk und Backoff). Billig und idempotent. */
    fun enqueueSync(context: Context) {
        val request = OneTimeWorkRequestBuilder<PushSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /** Google-Weg nur anbieten, wenn Firebase konfiguriert ist (google-services.json) und Play-Dienste da sind. */
    fun isFcmUsable(context: Context): Boolean = try {
        FirebaseApp.initializeApp(context) != null &&
            GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    } catch (_: Throwable) {
        false
    }

    /** Das Registrierungstoken; null, wenn es nicht zu holen war. Nie loggen. */
    suspend fun fetchFcmToken(context: Context): String? {
        return try {
            if (FirebaseApp.initializeApp(context) == null) return null
            suspendCancellableCoroutine { cont ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    cont.resume(if (task.isSuccessful) task.result else null)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** Stellt den gewählten Weg nach App-Start oder Anmeldung wieder her und gleicht ihn bei BonBon ab. */
    suspend fun ensureActive(context: Context) {
        val prefs = NotifStore(context.applicationContext).loadPush()
        when (prefs.provider) {
            PushProvider.OFF -> return
            PushProvider.UNIFIEDPUSH -> runCatching {
                if (UnifiedPush.getSavedDistributor(context) != null) UnifiedPush.register(context)
            }
            PushProvider.FCM -> fetchFcmToken(context)?.let { onFcmToken(context, it) }
        }
        enqueueSync(context)
    }

    /** Verteil-App abmelden und das FCM-Token verwerfen (Aus, Wechsel des Wegs, Abmelden). */
    fun stopTransports(context: Context) {
        runCatching { UnifiedPush.unregister(context) }
        runCatching { if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseMessaging.getInstance().deleteToken() }
    }

    /**
     * Neuer Zustellweg. Räumt den alten ab, leert die Baseline der lokalen Gutschein-Prüfung und stößt den Abgleich an.
     * Das Anmelden bei der Verteil-App bzw. das Token holen macht der Aufrufer danach (braucht eine Activity).
     */
    suspend fun setProvider(context: Context, provider: PushProvider) {
        val store = NotifStore(context.applicationContext)
        val old = store.loadPush()
        if (old.provider != provider) stopTransports(context)
        store.savePush(old.copy(provider = provider, upEndpoint = null, upPubKey = null, upAuth = null, fcmToken = null, notice = null, registered = false, registeredVouchers = false))
        store.clearPartnerBaselines()
        enqueueSync(context)
    }

    suspend fun onFcmToken(context: Context, token: String) {
        val store = NotifStore(context.applicationContext)
        val prefs = store.loadPush()
        if (prefs.provider != PushProvider.FCM) return
        store.savePush(prefs.copy(fcmToken = token, notice = null))
        enqueueSync(context)
    }

    suspend fun onUnifiedPushEndpoint(context: Context, url: String, pubKey: String?, auth: String?) {
        val store = NotifStore(context.applicationContext)
        val prefs = store.loadPush()
        if (prefs.provider != PushProvider.UNIFIEDPUSH) return
        store.savePush(prefs.copy(upEndpoint = url, upPubKey = pubKey, upAuth = auth, notice = null))
        enqueueSync(context)
    }

    suspend fun onUnifiedPushGone(context: Context, notice: String?) {
        val store = NotifStore(context.applicationContext)
        val prefs = store.loadPush()
        if (prefs.provider != PushProvider.UNIFIEDPUSH) return
        store.savePush(prefs.copy(upEndpoint = null, upPubKey = null, upAuth = null, notice = notice))
        enqueueSync(context) // ohne Endpoint: Eintrag bei BonBon löschen
    }
}

/**
 * Gleicht den Zustellweg im Hintergrund ab. Baut dafür dieselbe Gutschein-Sitzung wie die App
 * (gespeichertes BonBon-Token, bei Bedarf Austausch über das Couples-Backend).
 */
class PushSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val session = SessionStore(ctx).load()
        val token = session.token ?: return Result.success()
        val api = ApiClient(session.serverUrl ?: DEFAULT_SERVER_URL, refresher = { failed -> de.nicgeon.couplesapp.core.session.TokenRefresher.refresh(ctx, failed) })
        val db = AppDatabase.getInstance(ctx)
        val partner = db.partnerDao().observe().first()?.toResponse() ?: return Result.success()
        val store = NotifStore(ctx)
        val repo = VoucherRepository(
            assertions = { api.bonbonAssertion(token) },
            storage = SessionStore(ctx),
            dao = db.voucherDao(),
            isOnline = { true } // WorkManager startet erst mit Netzwerk
        )
        return when (PushRegistration(store, listOf(VoucherPushBackend(repo, partner), CouplesPushBackend(api, token))).sync()) {
            PushSyncResult.Done, is PushSyncResult.Gave -> Result.success()
            PushSyncResult.Retry -> Result.retry()
        }
    }
}
