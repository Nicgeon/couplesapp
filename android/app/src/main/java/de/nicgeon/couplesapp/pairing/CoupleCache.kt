package de.nicgeon.couplesapp.pairing

import de.nicgeon.couplesapp.core.data.AppDatabase
import de.nicgeon.couplesapp.core.network.PartnerResponse
import de.nicgeon.couplesapp.mood.MOOD_OWNER_PARTNER
import de.nicgeon.couplesapp.pet.ACTION_UPDATE_PET_NAME
import de.nicgeon.couplesapp.pet.ACTION_UPDATE_PET_SPECIES
import de.nicgeon.couplesapp.quiz.ACTION_ANSWER_QUIZ_QUESTION
import java.time.Duration
import java.time.Instant

/*
 * Haustier, Quiz, Partner-Stimmung und wartende Änderungen gehören zu einer Beziehung. Endet sie (egal wer trennt) oder beginnt eine neue, darf nichts davon
 * liegen bleiben: Sonst zeigt die App das alte Tier, bis der Server antwortet, und trägt dessen Namen womöglich in die neue Beziehung hinein.
 */

/**
 * Gehört [fresh] (Antwort des Servers, null = kein Partner) zu einer anderen Beziehung als der gemerkte Stand? Auch dieselbe Person nach einer Trennung ist
 * eine neue; rückt nur der Beginn zurück (Debug-Werkzeug), ist es dieselbe. Ohne gemerkten Stand gibt es nichts, das enden könnte.
 */
internal fun coupleEnded(cached: PartnerCacheEntity?, fresh: PartnerResponse?): Boolean {
    if (cached == null) return false
    if (fresh == null || fresh.partnerId != cached.partnerId) return true
    val before = runCatching { Instant.parse(cached.pairedAt) }.getOrNull() ?: return false
    val now = runCatching { Instant.parse(fresh.pairedAt) }.getOrNull() ?: return false
    // Die Antwort auf das Verbinden und die spätere Abfrage können sich um Bruchteile einer Sekunde unterscheiden
    return Duration.between(before, now) > Duration.ofSeconds(5)
}

/**
 * Verwirft alles aus dem Zwischenspeicher, was zur Beziehung gehört; die eigene Stimmung und wartende eigene Stimmungen bleiben. Das Quiz geht nur, wenn
 * wirklich eine Beziehung zu Ende ist ([ended]): Es lässt sich auch ohne Partner spielen, und diese Funktion läuft dann bei jeder Abfrage.
 */
internal suspend fun clearCoupleCache(db: AppDatabase, ended: Boolean) {
    db.pendingActionDao().deleteTypes(listOf(ACTION_UPDATE_PET_NAME, ACTION_UPDATE_PET_SPECIES))
    db.petDao().clear()
    db.moodDao().clear(MOOD_OWNER_PARTNER)
    if (ended) {
        db.pendingActionDao().deleteTypes(listOf(ACTION_ANSWER_QUIZ_QUESTION))
        db.quizDao().clearQuestions()
        db.quizDao().clearPacks()
    }
}
