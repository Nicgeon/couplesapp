package de.nicgeon.couplesapp.core.network

import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequest(val email: String, val password: String, val deviceName: String? = null)

@Serializable
data class LoginRequest(val email: String, val password: String, val deviceName: String? = null)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ResetPasswordRequest(
    val email: String,
    val code: String,
    val newPassword: String
)

@Serializable
data class AuthResponse(val token: String, val userId: String, val email: String, val refreshToken: String? = null, val expiresIn: Long? = null)

@Serializable
data class MeResponse(val userId: String, val email: String)

@Serializable
data class InviteCodeResponse(val code: String, val expiresAt: String)

@Serializable
data class JoinRequest(val code: String)

@Serializable
data class PartnerResponse(
    val partnerId: String,
    val email: String,
    val displayName: String? = null,
    val pairedAt: String,
    val anniversaryDate: String? = null,
    /** Der Spitzname, den man selbst für den Partner vergeben hat. Nur man selbst sieht ihn, der Partner nie. */
    val nickname: String? = null,
    /** Die Sprache, die das Paar für Spiele mit Wörtern vorgibt („de“ oder „en“); null = keine Vorgabe. Beide dürfen sie ändern. */
    val gameLanguage: String? = null
)

@Serializable
data class UpdateAnniversaryRequest(val date: String)

/** Spitzname für den Partner; leer oder null entfernt ihn. */
@Serializable
data class SetNicknameRequest(val nickname: String? = null)

/** Die Sprache des Paars für Spiele mit Wörtern setzen; null nimmt die Vorgabe zurück. */
@Serializable
data class SetGameLanguageRequest(val language: String? = null)

@Serializable
data class SetMoodRequest(val mood: String)

@Serializable
data class MoodResponse(
    val userId: String,
    val mood: String,
    val updatedAt: String,
    /** Was gerade hilft (Roadmap Punkt 27): `listen`, `distract`, `tackle`, `rest` oder null */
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
data class ExportRequest(val password: String, val photos: Boolean = true)

/** Größe und Stand vor dem Export: [estimateBytes] mit, [estimateBytesWithoutPhotos] ohne Fotos; [retryAfterSec] > 0: der nächste Export geht erst dann. */
@Serializable
data class ExportSummary(
    val photos: Int = 0, val photoBytes: Long = 0, val jsonBytes: Long = 0,
    val estimateBytes: Long = 0, val estimateBytesWithoutPhotos: Long = 0, val retryAfterSec: Long = 0
)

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
    // Fehlt bei älteren Servern -> 0
    val answeredByPartnerCount: Int = 0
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
    val canFeedAgainAt: String?,
    val canPlayAgainAt: String?,
    val canPetAgainAt: String?,
    // Laufende Aktion ("FEED" | "PLAY" | "PAT"), wer sie ausführt ("me" | "partner") und bis wann
    val activity: String? = null,
    val activityBy: String? = null,
    val activityEndsAt: String? = null,
    // Bis dahin sind alle Aktionen gesperrt
    val busyUntil: String? = null,
    // "OK" | "HUNGRY" | "SAD" | "AWAY"
    val status: String = "OK",
    val awaySince: String? = null,
    // Wachstum: 0 Baby, 1 Jungtier, 2 Erwachsen, 3 Alt (ältere Server senden nichts: erwachsen) und Alter in Tagen seit der Adoption
    val phase: Int = 2,
    val ageDays: Int = 0,
    // Welches Tier (leer bei Servern, die nur eines kennen), ob es das erste ist, und Fell und Outfit (beim ersten gilt der Look des Paars)
    val id: String = "",
    val first: Boolean = true,
    val coat: String = "honey",
    val outfit: String = "none"
)

/** Alle Tiere des Paars in der Reihenfolge ihres Einzugs, dazu der Preis für ein weiteres ([canAdopt] = false: Sicherheitsgrenze des Servers erreicht). */
@Serializable
data class PetsResponse(val pets: List<PetResponse>, val price: Int = 150, val canAdopt: Boolean = true)

@Serializable
data class AdoptPetRequest(val species: String, val name: String)

@Serializable
data class PetHistoryItem(val kind: String, val by: String, val at: String)

@Serializable
data class PetHistoryResponse(val items: List<PetHistoryItem>)

// Spiegelt BonBonAssertionResponse aus dem Backend: Assertion für den Token-Austausch bei BonBon
// (Gutscheine). partnerId + pairedAt erkennen eine neue Paarung, auch mit demselben Partner.
@Serializable
data class BonBonAssertionResponse(
    val assertion: String,
    val baseUrl: String,
    val partnerId: String,
    val pairedAt: String
)

// Kommt über /ws/pet an: zum ersten Tier steht der Stand in [pet], zu jedem weiteren in [other]; ohne beides hat sich die Liste geändert (neu laden).
@Serializable
data class PetEvent(val action: String, val pet: PetResponse? = null, val other: PetResponse? = null)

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
    val freezeAvailable: Boolean = true,
    // 0 gesund, 1 welkt, 2 welkt stark; zerfallen: crumbled mit der Länge der verlorenen Serie
    val wilt: Int = 0,
    val crumbled: Boolean = false,
    val lostDays: Int = 0,
    val recentDays: List<StreakDay>
)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class DeviceBody(val deviceName: String? = null)

@Serializable
data class SessionDto(val id: String, val deviceName: String? = null, val createdAt: String, val lastUsedAt: String, val current: Boolean = false)

@Serializable
data class SessionsDto(val sessions: List<SessionDto> = emptyList())

@Serializable
data class PushStatusDto(val fcm: Boolean = false, val unifiedpush: Boolean = true)

// --- Erinnerungen (Fotos) ---

@Serializable
data class PhotoItem(
    val id: String,
    val takenAt: String,
    // "me" | "partner" | null (Immich kennt den Absender nicht)
    val by: String? = null,
    val caption: String? = null,
    val width: Int = 0,
    val height: Int = 0
)

/**
 * Ein Moment der Zeitleiste neben den Fotos: [kind] „daily“ (beantwortete Frage des Tages), „milestone“ ([code] „streak“, „anniversary“, „joined“; [n] Tage oder Jahre)
 * oder „pet“ ([code] „away“ oder „returned“). Die Antwort des Partners kommt erst, wenn man selbst geantwortet hat (das regelt der Server).
 */
@Serializable
data class MomentItem(
    val kind: String, val day: String, val code: String? = null, val n: Int = 0,
    val text: String? = null, val myAnswer: String? = null, val partnerAnswer: String? = null, val askedBy: String? = null, val petName: String? = null,
    /** Bei Partien (kind "game", code = Art): der Ausgang aus Sicht der Person: win, lose, draw oder done. */
    val result: String? = null,
    /** Bei erlebten Träumen (kind "dream", code = Art): das Foto der Erinnerungen, falls eines gewählt wurde. */
    val photoId: String? = null,
    /** Bei einer Frage von damals (kind "daily"): der Tag, an dem sie zuerst gefragt wurde. */
    val repeatOf: String? = null
)

/** Ein Tag im Stimmungsverlauf: das letzte Gefühl, das jede Person an diesem Tag gesetzt hat (null: nichts gesetzt). */
@Serializable
data class MoodDay(val date: String, val mine: String? = null, val partner: String? = null)

/** Das häufigste Gefühl einer Person im Zeitraum und an wie vielen Tagen es das letzte des Tages war. */
@Serializable
data class MoodTop(val mood: String, val days: Int = 0)

/** Der Stimmungsverlauf des Paars (älteste Tage zuerst, ohne Lücken) samt Zusammenfassung. */
@Serializable
data class MoodHistoryResponse(
    val from: String = "", val to: String = "", val days: List<MoodDay> = emptyList(),
    val mineTop: MoodTop? = null, val partnerTop: MoodTop? = null,
    val mineDays: Int = 0, val partnerDays: Int = 0, val bothDays: Int = 0, val sameDays: Int = 0
)

@Serializable
data class MomentsResponse(val items: List<MomentItem> = emptyList(), val hasMore: Boolean = false)

@Serializable
data class PhotoListResponse(
    val items: List<PhotoItem> = emptyList(), val hasMore: Boolean = false,
    /** Alle Fotos der Quelle; ältere Server nennen die Zahl nicht */
    val total: Int? = null
)

@Serializable
data class PhotoSourceInfo(
    // "own" | "immich"
    val type: String = "own",
    val canUpload: Boolean = true,
    val usedBytes: Long? = null,
    val limitBytes: Long? = null,
    val immichHost: String? = null,
    val immichAlbum: String? = null,
    // Warum nichts angezeigt wird (z. B. fehlende Berechtigung bei Immich)
    val problem: String? = null,
    // Ein offener Vorschlag für eine andere Quelle; bis zur Annahme gilt die oben genannte
    val proposal: PhotoSourceProposal? = null
)

/** Der offene Vorschlag für die Fotoquelle (ohne Schlüssel). [mine]: von mir, dann wartet er auf den Partner. */
@Serializable
data class PhotoSourceProposal(val mine: Boolean, val type: String = "own", val immichHost: String? = null, val immichAlbum: String? = null)

@Serializable
data class SetPhotoSourceBody(val type: String, val url: String? = null, val apiKey: String? = null, val albumId: String? = null, val newAlbumName: String? = null)

@Serializable
data class ImmichAlbumsBody(val url: String, val apiKey: String)

@Serializable
data class ImmichAlbumDto(val id: String, val name: String, val count: Int = 0)

@Serializable
data class ImmichAlbumsDto(val albums: List<ImmichAlbumDto> = emptyList())

@Serializable
data class PatchPhotoBody(val caption: String?)

// --- Frage des Tages ---

@Serializable
data class DailyQuestion(
    val day: String,
    val questionKey: String,
    val category: String = "daily",
    val text: String,
    val myAnswer: String? = null,
    val myAnsweredAt: String? = null,
    val partnerAnswered: Boolean = false,
    val partnerAnswer: String? = null,
    val partnerAnsweredAt: String? = null,
    /** Eine eigene Frage des Paars; [askedBy] „me“ oder „partner“ */
    val own: Boolean = false,
    val askedBy: String? = null,
    /** Eine Frage von damals (Roadmap Punkt 28): der erste Tag und, sobald ich heute geantwortet habe, die Antworten von damals */
    val repeat: DailyRepeatInfo? = null,
    /** Reaktionen (Roadmap Punkt 27): meine auf die Antwort der anderen Person, ihre auf meine (`new`, `heart`, `more`) */
    val myReaction: String? = null,
    val partnerReaction: String? = null
)

/** Die Frage zuerst gefragt am [day]; die alten Antworten liefert der Server erst nach meiner heutigen, damit sie frisch bleibt. */
@Serializable
data class DailyRepeatInfo(val day: String, val myAnswer: String? = null, val partnerAnswer: String? = null)

@Serializable
data class DailyAnswerBody(val text: String)

@Serializable
data class DailyHistoryItem(
    val day: String,
    val category: String = "daily",
    val text: String,
    val myAnswer: String? = null,
    val partnerAnswered: Boolean = false,
    val partnerAnswer: String? = null,
    val own: Boolean = false,
    val askedBy: String? = null,
    /** Eine Frage von damals: der Tag, an dem sie zuerst gefragt wurde */
    val repeatOf: String? = null,
    val myReaction: String? = null,
    val partnerReaction: String? = null
)

@Serializable
data class OwnQuestion(val id: String, val text: String, val createdAt: String = "")

@Serializable
data class OwnQuestionBody(val text: String)

/** Meine wartenden Fragen; vom Partner nur die Anzahl. */
@Serializable
data class OwnQuestions(val mine: List<OwnQuestion> = emptyList(), val partnerOpen: Int = 0, val maxOpen: Int = 5, val maxText: Int = 200)

@Serializable
data class DailyHistory(val items: List<DailyHistoryItem> = emptyList(), val hasMore: Boolean = false)

@Serializable
data class ReviewDay(
    val day: String,
    val complete: Boolean = false,
    val wilt: Int = 0,
    val moodMine: String? = null,
    val moodPartner: String? = null
)

@Serializable
data class ReviewHighlight(val day: String, val question: String, val myAnswer: String, val partnerAnswer: String)

@Serializable
data class ReviewDaily(val answered: Int = 0, val total: Int = 0, val highlight: ReviewHighlight? = null)

@Serializable
data class ReviewPhotos(val count: Int = 0, val featured: PhotoItem? = null)

@Serializable
data class ReviewPet(
    val name: String? = null,
    val species: String? = null,
    val fed: Int = 0,
    val played: Int = 0,
    val patted: Int = 0,
    val away: Int = 0,
    val returned: Int = 0,
    val luredBy: String? = null,
    /** Die Namen aller Tiere (ältere Server senden nur [name]); die Zahlen gelten für alle zusammen. */
    val names: List<String> = emptyList()
)

@Serializable
data class ReviewTouches(
    val sentMe: Int = 0,
    val sentPartner: Int = 0,
    val kiss: Int = 0,
    val nudge: Int = 0,
    val think: Int = 0,
    val hug: Int = 0,
    val hugsTogether: Int = 0
)

@Serializable
data class ReviewListHighlight(val text: String, val kind: String, val hasPhoto: Boolean = false, val waitedDays: Int = 0)

@Serializable
data class ReviewLists(
    val done: Int = 0,
    val wish: Int = 0,
    val dates: Int = 0,
    val bucket: Int = 0,
    val free: Int = 0,
    val highlights: List<ReviewListHighlight> = emptyList()
)

@Serializable
data class ReviewCountdown(val kind: String = "custom", val title: String = "", val icon: String = "heart", val date: String = "", val daysLeft: Int = 0, val years: Int = 0)

@Serializable
data class ReviewCountdowns(val reached: List<ReviewCountdown> = emptyList(), val next: ReviewCountdown? = null)

/** Die Punkte der Woche aus Sicht der Person: eigene Aktivitäts-Punkte, geschenkt, bekommen und Käufe im Shop (beider). */
@Serializable
data class ReviewPoints(val earned: Int = 0, val gave: Int = 0, val received: Int = 0, val purchases: Int = 0)

/** Eine Art Spiel in den Partien der Woche. */
@Serializable
data class ReviewGameKind(val kind: String, val count: Int)

/** Die Partien der Woche aus Sicht der Person: gespielt, gewonnen, verloren, unentschieden, gemeinsam beendet, dazu die Arten nach Häufigkeit. */
@Serializable
data class ReviewGames(val played: Int = 0, val won: Int = 0, val lost: Int = 0, val draw: Int = 0, val together: Int = 0, val kinds: List<ReviewGameKind> = emptyList())

@Serializable
data class ReviewWeek(
    val weekStart: String,
    val weekEnd: String,
    val weekNumber: Int,
    val weekIndex: Int = 1,
    val isCurrent: Boolean = false,
    val hasPrev: Boolean = false,
    val hasNext: Boolean = false,
    val days: List<ReviewDay> = emptyList(),
    val daysComplete: Int = 0,
    val streak: Int = 0,
    val daily: ReviewDaily = ReviewDaily(),
    val photos: ReviewPhotos = ReviewPhotos(),
    val pet: ReviewPet = ReviewPet(),
    val quizzesFinished: Int = 0,
    val starter: String = "",
    val touches: ReviewTouches = ReviewTouches(),
    val lists: ReviewLists = ReviewLists(),
    val countdowns: ReviewCountdowns = ReviewCountdowns(),
    val points: ReviewPoints = ReviewPoints(),
    val games: ReviewGames = ReviewGames(),
    /** Das Wochengespräch der Woche (der Brief der anderen Person nur, wenn beide versiegelt haben) */
    val talk: de.nicgeon.couplesapp.talk.WeekTalk? = null,
    /** Die Danke-Zettel der Woche (eigene immer, an mich nur aufgefaltete; nur im Brief mit „Antworten und Foto“) */
    val thanks: List<de.nicgeon.couplesapp.thanks.WeekThanks> = emptyList()
)

@Serializable
data class SharedListSummary(
    val id: String, val kind: String, val title: String, val open: Int = 0, val done: Int = 0,
    val mine: Int = 0, val partner: Int = 0, val partnerNew: Boolean = false, val updatedAt: String = ""
)

@Serializable
data class SharedListsResponse(val lists: List<SharedListSummary> = emptyList())

@Serializable
data class SharedListItem(
    val id: String, val text: String, val note: String? = null, val mine: Boolean = false, val by: String = "me",
    val done: Boolean = false, val doneAt: String? = null, val doneBy: String? = null, val photoId: String? = null,
    val reserved: String? = null, val createdAt: String = ""
)

@Serializable
data class SharedListDetail(val id: String, val kind: String, val title: String, val items: List<SharedListItem> = emptyList())

@Serializable
data class CreateListBody(val kind: String, val title: String, val withSuggestions: Boolean = false)

@Serializable
data class TitleBody(val title: String)

@Serializable
data class CreateItemBody(val text: String, val note: String? = null)

@Serializable
data class PatchItemBody(val text: String? = null, val note: String? = null, val done: Boolean? = null, val photoId: String? = null, val clearPhoto: Boolean = false)

@Serializable
data class ReserveBody(val reserved: Boolean)

@Serializable
data class TouchBody(val kind: String)

/** Umarmung aus meiner Sicht: none | sent | invited | holding | both | done */
@Serializable
data class HugState(
    val state: String = "none", val meHolding: Boolean = false, val partnerHolding: Boolean = false,
    val bothMs: Long = 0, val expiresInSec: Long = 0,
    /** Der Partner ist gerade auf dem Umarmungs-Bildschirm (nicht nur irgendwann eingeladen). */
    val partnerHere: Boolean = false
)

@Serializable
data class TouchSendResult(val ok: Boolean = true, val hug: HugState? = null)

/**
 * Ein Countdown. [kind] ist "custom" oder "anniversary" (der Standard-Countdown aus dem Paar-Datum, ohne eigenen [title]). Die App rechnet Tage,
 * nächsten Termin und Jahre für die Anzeige selbst aus [date] und [yearly] (siehe CountdownCalc), damit Zeitzonen und Mitternacht nicht stören;
 * [nextDate], [daysLeft], [years] und [past] sind der Stand des Servers. [by] ist "me", "partner" oder null (Jahrestag).
 */
@Serializable
data class CountdownItem(
    val id: String, val kind: String, val title: String = "", val date: String, val nextDate: String = "", val daysLeft: Int = 0,
    val yearly: Boolean = false, val icon: String = "heart", val remind: List<Int> = emptyList(), val years: Int = 0,
    val past: Boolean = false, val by: String? = null, val createdAt: String = "",
    val linkKind: String? = null, val linkId: String? = null
)

@Serializable
data class CountdownsResponse(val countdowns: List<CountdownItem> = emptyList(), val today: String = "")

@Serializable
data class CountdownBody(val title: String, val date: String, val icon: String, val yearly: Boolean, val remind: List<Int>)

@Serializable
data class PatchCountdownBody(val title: String? = null, val date: String? = null, val icon: String? = null, val yearly: Boolean? = null, val remind: List<Int>? = null)
