package com.couplesapp.models

import kotlinx.serialization.Serializable

@Serializable
/** Antwort auf `GET /ping`; an [service] erkennt die App beim ersten Start, dass unter der Adresse ein CouplesApp-Server antwortet. */
data class PingResponse(val status: String, val message: String, val service: String)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val displayName: String? = null,
    val deviceName: String? = null
)

@Serializable
data class LoginRequest(val email: String, val password: String, val deviceName: String? = null)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class SessionResponse(val id: String, val deviceName: String?, val createdAt: String, val lastUsedAt: String, val current: Boolean)

@Serializable
data class SessionsResponse(val sessions: List<SessionResponse>)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ResetPasswordRequest(
    val email: String,
    val code: String,
    val newPassword: String
)

@Serializable
data class AuthResponse(
    // Zugriffs-Token (kurz gültig); mit dem Refresh-Token holt die App ein neues
    val token: String,
    val userId: String,
    val email: String,
    val refreshToken: String? = null,
    val expiresIn: Long? = null
)

@Serializable
data class MeResponse(
    val userId: String,
    val email: String
)

@Serializable
data class InviteCodeResponse(
    val code: String,
    val expiresAt: String
)

@Serializable
data class JoinRequest(val code: String)

@Serializable
data class PartnerResponse(
    val partnerId: String,
    val email: String,
    val displayName: String? = null,
    val pairedAt: String,
    val anniversaryDate: String? = null,
    /** Der Spitzname, den die anfragende Person für den Partner vergeben hat (nur sie sieht ihn), sonst null. */
    val nickname: String? = null,
    /** Die Sprache, die das Paar für Spiele mit Wörtern vorgibt („de“ oder „en“), sonst null (keine Vorgabe). */
    val gameLanguage: String? = null
)

/** Spitzname für den Partner setzen; leer oder null entfernt ihn. */
@Serializable
data class SetNicknameRequest(val nickname: String? = null)

/** Die Sprache des Paars für Spiele setzen („de“ oder „en“); leer oder null nimmt die Vorgabe zurück. */
@Serializable
data class SetGameLanguageRequest(val language: String? = null)

@Serializable
data class UpdateAnniversaryRequest(val date: String)

@Serializable
data class SetMoodRequest(val mood: String)

@Serializable
data class MoodResponse(
    val userId: String,
    val mood: String,
    val updatedAt: String,
    /** Was gerade hilft (Roadmap Punkt 27), null = nichts angegeben */
    val help: String? = null
)

@Serializable
data class AccountResponse(
    val email: String,
    val displayName: String?,
    val notificationsEnabled: Boolean
)

@Serializable
data class UpdateProfileRequest(
    val displayName: String? = null,
    val notificationsEnabled: Boolean? = null
)

@Serializable
data class DeleteAccountRequest(val password: String)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)

@Serializable
data class StatusResponse(val status: String)

@Serializable
data class ErrorResponse(val error: String, val code: String? = null, val retryAt: String? = null)

@Serializable
data class QuizPackResponse(
    val id: String,
    val title: String,
    val description: String?,
    val questionCount: Int,
    val answeredByMeCount: Int,
    val isCustom: Boolean,
    // Fortschritt des Partners (nur die Anzahl, nie die Antworten) für die Paketliste; 0 ohne Partner.
    val answeredByPartnerCount: Int
)

@Serializable
data class QuizAnswerResponse(
    val userId: String,
    val selectedOptionIndex: Int?
)

@Serializable
data class QuizQuestionResponse(
    val id: String,
    val type: String,
    val prompt: String,
    val options: List<String>?,
    val myAnswer: QuizAnswerResponse?,
    // Nur befüllt, wenn myAnswer bereits gesetzt ist - siehe QuizRoutes.kt.
    val partnerAnswer: QuizAnswerResponse?
)

@Serializable
data class QuizQuestionsResponse(
    val questions: List<QuizQuestionResponse>,
    val partnerAnsweredCount: Int
)

@Serializable
data class SubmitQuizAnswerRequest(val selectedOptionIndex: Int)

@Serializable
data class CreateQuizQuestionRequest(val prompt: String, val options: List<String>)

@Serializable
data class CreateQuizPackRequest(
    val title: String,
    val description: String? = null,
    val questions: List<CreateQuizQuestionRequest>
)

@Serializable
data class PetResponse(
    val name: String,
    val species: String,
    val hunger: Int,
    val happiness: Int,
    // null = kann sofort (wieder) gefüttert/bespielt werden
    val canFeedAgainAt: String?,
    val canPlayAgainAt: String?,
    val canPetAgainAt: String?,
    // Laufende Aktion ("FEED" | "PLAY" | "PAT"), wer sie ausführt ("me" | "partner") und bis wann; sonst null
    val activity: String? = null,
    val activityBy: String? = null,
    val activityEndsAt: String? = null,
    // Bis dahin sind alle Aktionen gesperrt (laufende Aktion plus kurzes Abklingen)
    val busyUntil: String? = null,
    // "OK" | "HUNGRY" | "SAD" | "AWAY"
    val status: String = "OK",
    val awaySince: String? = null,
    val lastCareAt: String? = null,
    // Wachstum: 0 Baby, 1 Jungtier, 2 Erwachsen, 3 Alt; Alter in Tagen seit der Adoption (das Wachstum selbst bleibt auf dem Server)
    val phase: Int = 2,
    val ageDays: Int = 0,
    // Welches Tier (leer nur bei älteren Servern), ob es das erste ist, und was es trägt (Kennungen der Rubriken coat und outfit)
    val id: String = "",
    val first: Boolean = true,
    val coat: String = "honey",
    val outfit: String = "none"
)

/** Alle Tiere des Paars in der Reihenfolge ihres Einzugs; [price] kostet ein weiteres, [canAdopt] = false nur an der großzügigen Sicherheitsgrenze. */
@Serializable
data class PetsResponse(val pets: List<PetResponse>, val price: Int, val canAdopt: Boolean = true)

@Serializable
data class AdoptPetRequest(val species: String, val name: String)

/**
 * Live-Meldung zu einem weiteren Tier ([other]) oder dazu, dass sich die Liste geändert hat ([other] null, [action] "PETS"). Bewusst ohne das Feld `pet`:
 * Ältere Apps kennen nur ein Tier, können diese Meldung nicht lesen und halten ein weiteres Tier deshalb nicht für ihres.
 */
@Serializable
data class OtherPetEvent(val action: String, val other: PetResponse? = null)

@Serializable
data class PetHistoryItem(
    // "pet_feed" | "pet_play" | "pet_pat" | "pet_away" | "pet_returned"
    val kind: String,
    // "me" | "partner" | "system"
    val by: String,
    val at: String
)

@Serializable
data class PetHistoryResponse(val items: List<PetHistoryItem>)

// Antwort von POST /integrations/bonbon/assertion. partnerId + pairedAt dienen der App
// dazu, eine neue Paarung zu erkennen (auch mit demselben Partner), ohne die Assertion zu öffnen.
@Serializable
data class BonBonAssertionResponse(
    val assertion: String,
    val baseUrl: String,
    val partnerId: String,
    val pairedAt: String
)

// Über /ws/pet an den Partner gepusht, wenn gefüttert/gespielt/gestreichelt
// wurde. action ist "FEED" | "PLAY" | "PAT" und sagt dem Client, welche
// Reaktionspose er zeigen soll - aus den Statuswerten allein ist das nicht
// ableitbar (Spielen und Streicheln erhöhen beide happiness, bei 100 gedeckelt).
@Serializable
data class PetEvent(val action: String, val pet: PetResponse)

@Serializable
data class UpdatePetNameRequest(val name: String)

@Serializable
data class UpdatePetSpeciesRequest(val species: String)

@Serializable
data class StreakDay(val date: String, val mine: Boolean, val partner: Boolean, val wilted: Boolean = false)

@Serializable
data class StreakResponse(
    val current: Int,
    val best: Int,
    val todayMine: Boolean,
    val todayPartner: Boolean,
    val freezeAvailable: Boolean,
    // 0 gesund, 1 welkt, 2 welkt stark; zerfallen: crumbled mit der Länge der verlorenen Serie
    val wilt: Int = 0,
    val crumbled: Boolean = false,
    val lostDays: Int = 0,
    val recentDays: List<StreakDay>
)
