package de.nicgeon.couplesapp.widget

import de.nicgeon.couplesapp.pairing.shownName
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.nicgeon.couplesapp.core.network.CountdownItem
import de.nicgeon.couplesapp.core.network.CountdownsResponse
import de.nicgeon.couplesapp.core.network.DailyQuestion
import de.nicgeon.couplesapp.core.network.MoodStatus
import de.nicgeon.couplesapp.core.network.PartnerStatus
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.network.StreakResponse
import de.nicgeon.couplesapp.points.PointsSummary
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Die Pflanze: Tage in Folge, Bestwert und Zustand (0 gesund, 1 welkt, 2 welkt stark, 3 zerfallen). */
@Serializable
data class WidgetStreak(val current: Int = 0, val best: Int = 0, val wilt: Int = 0)

/**
 * Die Frage des Tages. Nur, ob beide schon geantwortet haben: Die Antworten selbst gelangen nie in den Datenstand der Widgets
 * (Startbildschirm und Sperrbildschirm sind für andere sichtbar).
 */
@Serializable
data class WidgetDaily(val day: String, val text: String, val mine: Boolean, val partner: Boolean)

/** Der Punktestand der Person (nur der eigene, nie der des Partners). */
@Serializable
data class WidgetPoints(val balance: Int = 0)

/**
 * Alles, was die Widgets anzeigen, in einem kleinen Stand auf dem Gerät (nicht gesichert, beim Abmelden gelöscht). Die Widgets lesen
 * nur diesen Stand; geholt wird er vom [WidgetRefreshWorker] und bei Live-Meldungen. Ein Teil, der noch nie geladen wurde, ist null.
 */
@Serializable
data class WidgetSnapshot(
    val loggedIn: Boolean = false,
    val hasPartner: Boolean = false,
    val partnerName: String? = null,
    val myMood: String? = null,
    val partnerMood: String? = null,
    val streak: WidgetStreak? = null,
    val pet: PetResponse? = null,
    val countdowns: List<CountdownItem>? = null,
    val daily: WidgetDaily? = null,
    val points: WidgetPoints? = null,
    /** Der Look des Paars aus dem Shop (Rubrik zu Kennung); leer = Standard. Wand, Boden, Teppich, Fenster, Sessel, Fell und Outfit der Widgets folgen ihm. */
    val look: Map<String, String> = emptyMap(),
    /** Wann zuletzt etwas geladen werden konnte (Millisekunden); 0 = noch nie. */
    val updatedAt: Long = 0L,
    /** Der letzte Versuch ist gescheitert (kein Netz): die Widgets zeigen dann „Stand 14:02“. */
    val offline: Boolean = false
)

private val Context.widgetDataStore by preferencesDataStore(name = "widget_data")
private val SNAPSHOT_KEY = stringPreferencesKey("snapshot")
private val snapshotJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

class WidgetStore(private val context: Context) {
    suspend fun load(): WidgetSnapshot {
        val raw = context.widgetDataStore.data.first()[SNAPSHOT_KEY] ?: return WidgetSnapshot()
        return runCatching { snapshotJson.decodeFromString<WidgetSnapshot>(raw) }.getOrDefault(WidgetSnapshot())
    }

    suspend fun save(snapshot: WidgetSnapshot) {
        context.widgetDataStore.edit { it[SNAPSHOT_KEY] = snapshotJson.encodeToString(WidgetSnapshot.serializer(), snapshot) }
    }

    /** Liest, ändert und schreibt in einem Zug: Zwei gleichzeitige Änderungen (Durchgang im Hintergrund, neue Stimmung) überschreiben sich nicht. */
    suspend fun update(transform: (WidgetSnapshot) -> WidgetSnapshot) {
        context.widgetDataStore.edit { prefs ->
            val current = prefs[SNAPSHOT_KEY]?.let { runCatching { snapshotJson.decodeFromString<WidgetSnapshot>(it) }.getOrNull() } ?: WidgetSnapshot()
            prefs[SNAPSHOT_KEY] = snapshotJson.encodeToString(WidgetSnapshot.serializer(), transform(current))
        }
    }

    /** Beim Abmelden und beim Löschen des Kontos: nichts vom Paar bleibt in den Widgets zurück. */
    suspend fun clear() {
        context.widgetDataStore.edit { it.remove(SNAPSHOT_KEY) }
    }
}

/** Was ein Durchgang geholt hat; null = nicht versucht. Getrennt vom Netz, damit sich das Zusammenführen testen lässt. */
class WidgetFetch(
    val partner: PartnerStatus?,
    val myMood: MoodStatus?,
    val partnerMood: MoodStatus?,
    val streak: Result<StreakResponse>?,
    val pet: Result<PetResponse>?,
    val countdowns: Result<CountdownsResponse>?,
    val daily: Result<DailyQuestion>?,
    val points: Result<PointsSummary>? = null
)

/**
 * Führt einen Durchgang mit dem bisherigen Stand zusammen: Was geklappt hat, ersetzt den alten Wert; was gescheitert ist, lässt ihn stehen.
 * Ohne Partner ist alles leer. [WidgetSnapshot.offline] gilt, wenn nichts geklappt hat; [WidgetSnapshot.updatedAt] rückt nur bei Erfolg vor.
 */
fun mergeSnapshot(prev: WidgetSnapshot, fetch: WidgetFetch, now: Long): WidgetSnapshot {
    val any = fetch.partner is PartnerStatus.Found || fetch.partner is PartnerStatus.None ||
        fetch.myMood is MoodStatus.Found || fetch.myMood is MoodStatus.NotSet ||
        fetch.partnerMood is MoodStatus.Found || fetch.partnerMood is MoodStatus.NotSet ||
        fetch.streak?.isSuccess == true || fetch.pet?.isSuccess == true || fetch.countdowns?.isSuccess == true || fetch.daily?.isSuccess == true || fetch.points?.isSuccess == true

    if (fetch.partner is PartnerStatus.None) {
        return WidgetSnapshot(loggedIn = true, hasPartner = false, updatedAt = now)
    }
    var next = prev.copy(loggedIn = true)
    (fetch.partner as? PartnerStatus.Found)?.let { next = next.copy(hasPartner = true, partnerName = it.partner.shownName()) }
    when (val m = fetch.myMood) { is MoodStatus.Found -> next = next.copy(myMood = m.mood.mood); MoodStatus.NotSet -> next = next.copy(myMood = null); else -> {} }
    when (val m = fetch.partnerMood) { is MoodStatus.Found -> next = next.copy(partnerMood = m.mood.mood); MoodStatus.NotSet -> next = next.copy(partnerMood = null); else -> {} }
    fetch.streak?.getOrNull()?.let { next = next.copy(streak = WidgetStreak(it.current, it.best, if (it.crumbled) 3 else it.wilt)) }
    fetch.pet?.getOrNull()?.let { next = next.copy(pet = it) }
    fetch.countdowns?.getOrNull()?.let { next = next.copy(countdowns = it.countdowns) }
    fetch.daily?.getOrNull()?.let { next = next.copy(daily = WidgetDaily(it.day, it.text, mine = it.myAnswer != null, partner = it.partnerAnswered)) }
    fetch.points?.getOrNull()?.let { next = next.copy(points = WidgetPoints(it.balance), look = it.shopLook.picks) }
    return next.copy(updatedAt = if (any) now else prev.updatedAt, offline = !any)
}
