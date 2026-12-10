package de.nicgeon.couplesapp.onboarding

import de.nicgeon.couplesapp.notify.NotifPrefs
import java.security.MessageDigest

/** Die Schritte der Einrichtung (Punkt 18); die Reihenfolge der ersten zehn ist die des Rundgangs. LANGUAGE ist die Sprache des Paars für Spiele mit Wörtern (erst mit Partner). */
enum class OnboardingStep { WELCOME, NOTIFS, PRIVACY, LOOK, WIDGETS, PARTNER, LANGUAGE, PET, PHOTOS, DONE, SHORT }

/**
 * Welcher Durchgang läuft. Fehlt der Stand (ältere Installation, bereits eingerichtet), gilt [DONE].
 * - [FULL]: nach der Registrierung und über Konto > Über („Rundgang erneut starten“)
 * - [SHORT]: Anmeldung mit einem bestehenden Konto auf einem Gerät, das es noch nicht kennt
 * - [PET]: die drei Schritte, die ein verknüpftes Paar braucht (Sprache, Haustier, Fotos), sobald es verknüpft ist, ohne dass das Haustier gewählt wurde
 */
enum class OnboardingMode(val wire: String) {
    FULL("full"), SHORT("short"), PET("pet"), DONE("done");

    companion object {
        fun fromWire(value: String?): OnboardingMode = entries.firstOrNull { it.wire == value } ?: DONE
    }
}

/** Reine Schrittfolge, damit sie sich ohne Oberfläche prüfen lässt. */
object OnboardingPlan {
    /** Der Rundgang zählt immer zehn Schritte, auch wenn Sprache, Haustier und Fotos mangels Partner entfallen (die Punkte springen dann nicht). */
    const val FULL_TOTAL = 10

    fun start(mode: OnboardingMode): OnboardingStep? = when (mode) {
        OnboardingMode.FULL -> OnboardingStep.WELCOME
        OnboardingMode.SHORT -> OnboardingStep.SHORT
        OnboardingMode.PET -> OnboardingStep.LANGUAGE
        OnboardingMode.DONE -> null
    }

    /** Die Schritte des Durchgangs in der Reihenfolge, in der sie erscheinen; Sprache, Haustier und Fotos nur mit verknüpftem Partner (alles gehört dem Paar). */
    fun steps(mode: OnboardingMode, paired: Boolean): List<OnboardingStep> = when (mode) {
        OnboardingMode.FULL -> buildList {
            add(OnboardingStep.WELCOME); add(OnboardingStep.NOTIFS); add(OnboardingStep.PRIVACY); add(OnboardingStep.LOOK)
            add(OnboardingStep.WIDGETS); add(OnboardingStep.PARTNER)
            if (paired) { add(OnboardingStep.LANGUAGE); add(OnboardingStep.PET); add(OnboardingStep.PHOTOS) }
            add(OnboardingStep.DONE)
        }
        OnboardingMode.SHORT -> listOf(OnboardingStep.SHORT)
        OnboardingMode.PET -> listOf(OnboardingStep.LANGUAGE, OnboardingStep.PET, OnboardingStep.PHOTOS)
        OnboardingMode.DONE -> emptyList()
    }

    /** Der nächste Schritt, oder null, wenn der Durchgang damit zu Ende ist. */
    fun next(mode: OnboardingMode, paired: Boolean, current: OnboardingStep): OnboardingStep? {
        val steps = steps(mode, paired)
        val index = steps.indexOf(current)
        // Ein Schritt, der nicht (mehr) in der Folge steht (das Haustier, wenn sich das Paar gelöst hat): zum nächsten späteren
        if (index < 0) return steps.firstOrNull { it.ordinal > current.ordinal }
        return steps.getOrNull(index + 1)
    }

    /** Der Schritt davor, oder null, wo es kein Zurück gibt (erster Schritt, Kurzfassung, erster Schritt nach der Verknüpfung). */
    fun back(mode: OnboardingMode, paired: Boolean, current: OnboardingStep): OnboardingStep? {
        val steps = steps(mode, paired)
        val index = steps.indexOf(current)
        if (index < 0) return steps.lastOrNull { it.ordinal < current.ordinal }
        return steps.getOrNull(index - 1)
    }

    /** „Schritt N von M“ (nur im Rundgang; die Kurzfassung und die Schritte nach der Verknüpfung stehen für sich und tragen eine eigene Überschrift). */
    fun position(mode: OnboardingMode, step: OnboardingStep): Pair<Int, Int>? =
        if (mode == OnboardingMode.FULL && step.ordinal < FULL_TOTAL) (step.ordinal + 1) to FULL_TOTAL else null

    /** Welcher Durchgang beginnt nach einer Anmeldung: nach der Registrierung der ganze, mit einem schon bekannten Konto keiner. */
    fun afterLogin(registered: Boolean, knownOnThisDevice: Boolean): OnboardingMode = when {
        registered -> OnboardingMode.FULL
        knownOnThisDevice -> OnboardingMode.DONE
        else -> OnboardingMode.SHORT
    }

    /** Die Schritte nach der Verknüpfung (Sprache, Haustier, Fotos) sind fällig: Rundgang vorbei, Paar verknüpft, Haustier noch nicht gewählt. */
    fun petStepDue(mode: OnboardingMode, paired: Boolean, petChosen: Boolean): Boolean =
        mode == OnboardingMode.DONE && paired && !petChosen

    /**
     * Kurzer Schlüssel eines Kontos für „auf diesem Gerät schon eingerichtet“: ein Hash der E-Mail-Adresse, damit nach dem Abmelden
     * keine Adresse auf dem Gerät zurückbleibt.
     */
    fun accountKey(email: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(email.trim().lowercase().toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    /** Wie viele Konten sich das Gerät als eingerichtet merkt (die ältesten fallen heraus). */
    const val KNOWN_ACCOUNTS_MAX = 8

    fun remember(known: List<String>, key: String): List<String> = (known.filter { it != key } + key).takeLast(KNOWN_ACCOUNTS_MAX)

    /** Ob das System Animationen abgeschaltet hat (Entwickleroption oder „Animationen entfernen“): dann startet „Bewegung reduzieren“ an. */
    fun systemReducesMotion(animatorScale: Float): Boolean = animatorScale == 0f
}

/** Die Meldungsarten, wie der Rundgang sie zu einem Schalter zusammenfasst (der Entwurf zeigt vier Zeilen statt zwölf). */
enum class NotifGroup { MOOD_TOUCH, DAILY_QUIZ, CARE, MORE }

/** An, sobald eine der Meldungen der Gruppe an ist. */
fun NotifPrefs.isOn(group: NotifGroup): Boolean = when (group) {
    NotifGroup.MOOD_TOUCH -> partnerMood || touch || thanks || goodNews || quarrel
    NotifGroup.DAILY_QUIZ -> daily || partnerQuiz
    NotifGroup.CARE -> pet || streak
    NotifGroup.MORE -> vouchers || points || countdown || anniversary || review || lists || memories || games || dreams || adventures || offline
}

fun NotifPrefs.withGroup(group: NotifGroup, on: Boolean): NotifPrefs = when (group) {
    NotifGroup.MOOD_TOUCH -> copy(partnerMood = on, touch = on, thanks = on, goodNews = on, quarrel = on)
    NotifGroup.DAILY_QUIZ -> copy(daily = on, partnerQuiz = on)
    NotifGroup.CARE -> copy(pet = on, streak = on)
    NotifGroup.MORE -> copy(vouchers = on, points = on, countdown = on, anniversary = on, review = on, lists = on, memories = on, games = on, dreams = on, adventures = on, offline = on)
}

/** Ob irgendeine Meldung gewünscht ist (sonst fragt der Rundgang Android gar nicht erst nach der Erlaubnis). */
fun NotifPrefs.wantsAny(): Boolean = NotifGroup.entries.any { isOn(it) }
