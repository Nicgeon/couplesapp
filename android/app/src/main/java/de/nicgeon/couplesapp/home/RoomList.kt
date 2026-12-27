package de.nicgeon.couplesapp.home

import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.QuestionAnswer
import de.nicgeon.couplesapp.core.i18n.tPlural
import de.nicgeon.couplesapp.pet.poseDrawable
import de.nicgeon.couplesapp.core.theme.MoodFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import de.nicgeon.couplesapp.core.theme.moodColorOf
import de.nicgeon.couplesapp.pet.poseLabel
import de.nicgeon.couplesapp.streak.PlantImage
import de.nicgeon.couplesapp.streak.plantDescription
import de.nicgeon.couplesapp.core.i18n.t

/**
 * Startseite als Liste (Konto > Darstellung > Startseite): dieselben Ziele wie in der Wohnzimmer-Szene,
 * aber als großzügige Karten mit allem Wichtigen im Klartext.
 */
@Composable
fun RoomList(
    state: RoomState,
    onMood: () -> Unit,
    /** Die Kachel der anderen Person: das Blatt an ihrer Lampe (Antworten, Roadmap Punkt 27) */
    onPartnerMood: () -> Unit = onMood,
    /** Ein Tier (seine Kennung) oder, solange noch keines geladen ist, die Seite */
    onPet: (String?) -> Unit,
    onQuiz: () -> Unit,
    onVouchers: () -> Unit,
    onStreak: () -> Unit = {},
    onMemories: () -> Unit = {},
    onDaily: () -> Unit = {},
    onReview: () -> Unit = {},
    onLists: () -> Unit = {},
    onDreams: () -> Unit = {},
    onAdventures: () -> Unit = {},
    onThanks: () -> Unit = {},
    onCountdown: () -> Unit = {},
    onPoints: () -> Unit = {},
    onGames: () -> Unit = {},
    /** Ein Paket im Zimmer: auspacken oder ansehen (in der Szene liegt es auf dem Teppich) */
    onGift: (de.nicgeon.couplesapp.points.ShopGift) -> Unit = {},
    /** Die Kerze auf dem Regal: zusammen offline */
    onOffline: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extras = CouplesTheme.extras
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Stimmung: zwei Lampen nebeneinander, die Farbe zeigt die Stimmungsfamilie. Jede Kachel ist ein eigener Knopf: meine öffnet die Auswahl,
        // die der anderen Person das Blatt mit den Antworten (wie die Lampen in der Szene); darunter steht, was gerade hilft
        Surface(
            shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(t(R.string.home_stimmung), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                val myHelp = de.nicgeon.couplesapp.gesture.helpsText(state.myHelp)?.let { " $it." }.orEmpty()
                val partnerHelp = de.nicgeon.couplesapp.gesture.helpsText(state.partnerHelp)?.let { " $it." }.orEmpty()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                    MoodTile(
                        t(R.string.common_du), state.myMoodLabel, state.myMoodId, state.myHelp, extras.isDark,
                        de.nicgeon.couplesapp.mood.myLampDescription(state.myMoodId, state.myMoodLabel) + myHelp, onMood, Modifier.weight(1f).fillMaxHeight()
                    )
                    MoodTile(
                        state.partnerName.substringBefore('@'), state.partnerMoodLabel, state.partnerMoodId, state.partnerHelp, extras.isDark,
                        de.nicgeon.couplesapp.mood.partnerLampDescription(state.partnerName, state.partnerMoodId, state.partnerMoodLabel) + partnerHelp + " " + t(R.string.gesture_lamp_tap),
                        onPartnerMood, Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
        // Haustiere: je Tier eine Karte mit dem gezeichneten Tier in seiner Pose; ab fünf fasst die letzte Karte den Rest zusammen
        val pets = state.scenePets()
        val shownPets = if (pets.size <= PET_CARDS) pets else pets.take(PET_CARDS - 1)
        shownPets.forEach { pet ->
            PetCard(pet, state, t(R.string.home_haustier_2, "${pet.name}, ${poseLabel(pet.pose)}"), pet.name, poseLabel(pet.pose)) { onPet(pet.id) }
        }
        if (pets.isEmpty()) PetCard(null, state, t(R.string.home_haustier_2, t(R.string.home_laedt)), t(R.string.common_haustier), t(R.string.home_laedt_2)) { onPet(null) }
        if (pets.size > shownPets.size) {
            val rest = pets.drop(shownPets.size)
            val names = de.nicgeon.couplesapp.pet.petNamesText(rest.map { it.name })
            PetCard(rest.first(), state, t(R.string.home_haustier_2, names), tPlural(R.plurals.pets_more, rest.size), names) { onPet(rest.first().id) }
        }
        ListCard(
            description = t(R.string.home_streak_tage_in_folge_tippen, state.streakDays, plantDescription(state.streakDays, state.plantWilt)),
            onClick = onStreak
        ) {
            Box(
                modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.BottomCenter
            ) { PlantImage(state.streakDays, Modifier.size(width = 40.dp, height = 50.dp), state.plantWilt) }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(t(R.string.home_streak), style = MaterialTheme.typography.titleLarge)
                Text(
                    when (state.plantWilt) {
                        3 -> t(R.string.streak_zerfallen_short)
                        1, 2 -> t(R.string.streak_welkt_short, tPlural(R.plurals.streak_in_a_row, state.streakDays))
                        else -> tPlural(R.plurals.streak_in_a_row, state.streakDays)
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        ListLink(
            title = t(R.string.common_quiz),
            subtitle = t(R.string.home_beantwortet_fragen_und_vergleicht),
            icon = Icons.AutoMirrored.Outlined.HelpOutline,
            family = MoodFamily.CALM,
            dark = extras.isDark,
            onClick = onQuiz
        )
        ListLink(
            title = t(R.string.daily_title),
            subtitle = when {
                state.dailyOpen && state.dailyRepeat -> t(R.string.hub_daily_repeat)
                state.dailyOpen -> t(R.string.daily_note_open)
                else -> t(R.string.daily_list_subtitle)
            },
            icon = Icons.Outlined.QuestionAnswer,
            family = MoodFamily.JOY,
            dark = extras.isDark,
            onClick = onDaily
        )
        ListLink(
            title = t(R.string.thanks_title),
            subtitle = LivelyTexts.subtitle(LivelyTexts.jar(state.scene?.thanks, state.thanksUnread, state.partnerName), t(R.string.thanks_list_subtitle)),
            icon = Icons.AutoMirrored.Outlined.StickyNote2,
            family = MoodFamily.AFFECTION,
            dark = extras.isDark,
            onClick = onThanks
        )
        ListLink(
            title = t(R.string.lists_title),
            subtitle = LivelyTexts.subtitle(LivelyTexts.ideas(state.scene?.ideas), t(R.string.lists_home_subtitle)),
            icon = Icons.AutoMirrored.Outlined.ListAlt,
            family = MoodFamily.CALM,
            dark = extras.isDark,
            onClick = onLists
        )
        ListLink(
            title = t(R.string.dreams_title),
            subtitle = LivelyTexts.subtitle(LivelyTexts.board(state.scene?.board), t(R.string.dreams_list_subtitle)),
            icon = Icons.Outlined.PushPin,
            family = MoodFamily.AFFECTION,
            dark = extras.isDark,
            onClick = onDreams
        )
        ListLink(
            title = t(R.string.adventure_title),
            subtitle = if (state.scene == null && state.adventureWaiting == 0) t(R.string.adventure_list_subtitle)
            else LivelyTexts.subtitle(LivelyTexts.pack(SceneLogic.pack(state.scene?.pack, state.adventureWaiting), state.partnerName), t(R.string.adventure_list_subtitle)),
            icon = Icons.Outlined.Backpack,
            family = MoodFamily.JOY,
            dark = extras.isDark,
            onClick = onAdventures
        )
        ListLink(
            title = t(R.string.offline_title),
            subtitle = if (state.offlineLit) LivelyTexts.candle(true, state.offlineMinutesLeft)?.let { "${t(R.string.offline_running_title)}, $it" } ?: t(R.string.offline_running_title)
            else t(R.string.offline_list_subtitle),
            icon = de.nicgeon.couplesapp.offline.OfflineIcons.Candle,
            family = MoodFamily.JOY,
            dark = extras.isDark,
            onClick = onOffline
        )
        ListLink(
            title = t(R.string.countdown_title),
            subtitle = countdownSubtitle(state.countdown),
            icon = Icons.Outlined.HourglassTop,
            family = MoodFamily.AFFECTION,
            dark = extras.isDark,
            onClick = onCountdown
        )
        // Überraschungen im Zimmer: eine Zeile je Paket, gleich über den Punkten
        state.gifts.forEach { gift ->
            ListLink(
                title = if (gift.fromMe) t(R.string.points_gift_cd_mine) else t(R.string.points_gift_title_theirs, state.partnerName),
                subtitle = if (gift.fromMe) t(R.string.points_gift_take_back_info) else t(R.string.points_gift_sub_theirs),
                icon = Icons.Outlined.CardGiftcard,
                family = MoodFamily.JOY,
                dark = extras.isDark,
                onClick = { onGift(gift) }
            )
        }
        ListLink(
            title = t(R.string.points_title),
            subtitle = state.points?.let { t(R.string.points_list_sub, it) } ?: t(R.string.points_shop),
            icon = Icons.Outlined.Savings,
            family = MoodFamily.JOY,
            dark = extras.isDark,
            onClick = onPoints
        )
        ListLink(
            title = t(R.string.review_title),
            subtitle = if (state.reviewNew) t(R.string.review_note_new) else t(R.string.review_list_subtitle),
            icon = Icons.Outlined.CalendarMonth,
            family = MoodFamily.QUIET,
            dark = extras.isDark,
            onClick = onReview
        )
        ListLink(
            title = t(R.string.memories_title),
            subtitle = t(R.string.memories_list_subtitle),
            icon = Icons.Outlined.PhotoLibrary,
            family = MoodFamily.AFFECTION,
            dark = extras.isDark,
            onClick = onMemories
        )
        ListLink(
            title = t(R.string.games_title),
            subtitle = LivelyTexts.subtitle(LivelyTexts.games(state.gameBoard, state.partnerName), t(R.string.games_list_subtitle)),
            icon = Icons.Outlined.SportsEsports,
            family = MoodFamily.WONDER,
            dark = extras.isDark,
            onClick = onGames
        )
        ListLink(
            title = t(R.string.common_gutscheine),
            subtitle = LivelyTexts.subtitle(LivelyTexts.gifts(state.giftsOpen, state.giftConfirm), t(R.string.home_verschenken_einloesen_bestaetigen)),
            icon = Icons.Outlined.ConfirmationNumber,
            family = MoodFamily.JOY,
            dark = extras.isDark,
            onClick = onVouchers
        )
    }
}

@Composable
private fun ListCard(description: String, onClick: () -> Unit, showChevron: Boolean = true, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
            if (showChevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ListLink(title: String, subtitle: String, icon: ImageVector, family: MoodFamily, dark: Boolean, onClick: () -> Unit) {
    ListCard(description = "$title. $subtitle", onClick = onClick) {
        Box(
            modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.medium).background((if (dark) family.dark else family.light).copy(alpha = if (dark) 0.2f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (dark) family.dark else family.light, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MoodTile(who: String, label: String, moodId: String?, help: String?, dark: Boolean, description: String, onClick: () -> Unit, modifier: Modifier) {
    val color: Color = moodColorOf(moodId) ?: MaterialTheme.colorScheme.outline
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.clip(MaterialTheme.shapes.large).background(color.copy(alpha = if (dark) 0.16f else 0.12f))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description; role = Role.Button }
            .padding(vertical = 16.dp, horizontal = 8.dp)
    ) {
        Icon(painter = painterResource(R.drawable.ic_lightbulb), contentDescription = null, tint = color, modifier = Modifier.size(44.dp))
        // Ein langer Name füllt die Breite der Kachel: zentriert und mit Auslassung, sonst klebt er links und wird abgeschnitten
        Text(who, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (help != null) de.nicgeon.couplesapp.gesture.HelpChipLine(help)
    }
}

/** Zeile unter „Countdown“ in der Liste: der nächste Termin mit den Tagen bis dahin, sonst ein Satz zur Funktion. */
private fun countdownSubtitle(c: de.nicgeon.couplesapp.countdown.CountdownCalendar): String =
    if (c is de.nicgeon.couplesapp.countdown.CountdownCalendar.Next) "${c.name} · ${de.nicgeon.couplesapp.countdown.relativeDays(c.days)}" else t(R.string.countdown_list_subtitle)

/** So viele Haustier-Karten zeigt die Liste höchstens. */
private const val PET_CARDS = 4

@Composable
private fun PetCard(pet: ScenePet?, state: RoomState, description: String, title: String, subtitle: String, onClick: () -> Unit) {
    ListCard(description = description, onClick = onClick) {
        Box(
            modifier = Modifier.size(88.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (pet != null) de.nicgeon.couplesapp.pet.PetImage(
                pet.species, pet.pose, Modifier.size(76.dp), look = state.look.forPet(false, pet.coat, pet.outfit), phase = pet.phase, animate = false
            ) else Icon(Icons.Outlined.Pets, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
