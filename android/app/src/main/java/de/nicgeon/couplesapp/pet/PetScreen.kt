package de.nicgeon.couplesapp.pet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/**
 * Eingebettet auf dem Start-Tab unter den Mood-Settings (nur sichtbar, wenn
 * ein Partner verknüpft ist). Zeigt nur die kompakte Zimmer-Szene - Details
 * (Füttern/Spielen/Streicheln) öffnen sich per Tap in einem Bottom-Sheet,
 * Name/Tierart übers Zahnrad in einem Dialog (derselbe Dialog läuft auch
 * einmalig als Onboarding direkt nach dem Pairing).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetSection(viewModel: AppViewModel, token: String) {
    val petRepository = viewModel.petRepository
    val scope = rememberCoroutineScope()

    val petFlow = remember(petRepository, token) { petRepository.observePet(token) }
    val petResource by petFlow.collectAsState(initial = Resource.Loading(null))
    val pet = petResource.data

    // Für live nachtickende Abklingzeit-Anzeigen, ohne dafür extra einen
    // Netzwerk-Refresh anzustoßen - die Werte selbst kommen weiter aus dem Cache.
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = Instant.now()
        }
    }

    // Kurzzeitig die Füttern-/Spielen-/Streicheln-Pose zeigen, unabhängig vom Server-Zustand.
    var transientPose by remember { mutableStateOf<PetPose?>(null) }
    LaunchedEffect(transientPose) {
        if (transientPose != null) {
            delay(2000)
            transientPose = null
        }
    }

    var showDetailSheet by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var actionStatusText by remember { mutableStateOf("") }

    if (pet == null && petResource is Resource.Loading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Text("Lade Haustier …")
        }
        return
    }
    if (pet == null) {
        Text("Haustier konnte nicht geladen werden.")
        return
    }

    // Direkt nach dem Pairing einmalig Name/Tierart abfragen - danach nie
    // wieder ungefragt, jederzeit übers Zahnrad erreichbar.
    if (!viewModel.petOnboardingShown) {
        PetSettingsDialog(
            initialName = pet.name,
            initialSpecies = pet.species,
            title = "Wählt euer gemeinsames Haustier 🐾",
            confirmLabel = "Los geht's",
            dismissLabel = "Später",
            onDismiss = { viewModel.markPetOnboardingShown() },
            onSave = { name, species ->
                scope.launch {
                    if (species != pet.species) petRepository.updateSpecies(token, species)
                    if (name != pet.name) petRepository.updateName(token, name)
                }
                viewModel.markPetOnboardingShown()
            }
        )
    }

    PetScene(
        pet = pet,
        pose = transientPose ?: basePose(pet.hunger, pet.happiness),
        onClick = { showDetailSheet = true },
        onSettingsClick = { showSettings = true }
    )

    if (showDetailSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(onDismissRequest = { showDetailSheet = false }, sheetState = sheetState) {
            PetDetailSheetContent(
                pet = pet,
                now = now,
                actionStatusText = actionStatusText,
                onFeed = {
                    transientPose = PetPose.EATING
                    scope.launch {
                        actionStatusText = ""
                        petRepository.feed(token).onFailure { actionStatusText = it.message ?: "" }
                    }
                },
                onPlay = {
                    transientPose = PetPose.PLAYING
                    scope.launch {
                        actionStatusText = ""
                        petRepository.play(token).onFailure { actionStatusText = it.message ?: "" }
                    }
                },
                onPat = {
                    transientPose = PetPose.HAPPY
                    scope.launch {
                        actionStatusText = ""
                        petRepository.pat(token).onFailure { actionStatusText = it.message ?: "" }
                    }
                }
            )
        }
    }

    if (showSettings) {
        PetSettingsDialog(
            initialName = pet.name,
            initialSpecies = pet.species,
            title = "Haustier-Einstellungen",
            confirmLabel = "Speichern",
            dismissLabel = "Abbrechen",
            onDismiss = { showSettings = false },
            onSave = { name, species ->
                scope.launch {
                    if (species != pet.species) petRepository.updateSpecies(token, species)
                    if (name != pet.name) petRepository.updateName(token, name)
                }
                showSettings = false
            }
        )
    }
}

/** Gemütliche Zimmer-Szene: Hintergrund-Illustration + Haustier-Pose obendrauf, antippbar für Details. */
@Composable
private fun PetScene(pet: PetResponse, pose: PetPose, onClick: () -> Unit, onSettingsClick: () -> Unit) {
    // Einfarbige Umriss-Illustrationen statt Stickern - eingefärbt mit dem
    // App-Akzent statt fester Bildfarben, damit sie zum dunklen Lila-Theme
    // passen (siehe core/theme/Theme.kt) und ohne neue Assets themefähig bleiben.
    val tint = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surface)))
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(poseDrawable(pet.species, pose)),
            contentDescription = pet.name,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
                .size(130.dp)
        )
        // Fressen hat keine eigene "Katze/Hund am Napf"-Illustration je Tierart -
        // der Napf wird stattdessen auf die vorhandene Pose gelegt (Katze: die
        // "Reach"-Pose, die genau dafür gedacht ist; Hund: die Sitzpose), an der
        // Seite, zu der das Tier greift bzw. blickt.
        if (pose == PetPose.EATING) {
            val bowlAlignment = if (pet.species == "dog") Alignment.BottomEnd else Alignment.BottomStart
            Image(
                painter = painterResource(R.drawable.pet_bowl),
                contentDescription = null,
                colorFilter = ColorFilter.tint(tint),
                modifier = Modifier
                    .align(bowlAlignment)
                    .padding(bottom = 16.dp, start = 20.dp, end = 20.dp)
                    .size(50.dp)
            )
        }
        Text(
            pet.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
        )
        IconButton(onClick = onSettingsClick, modifier = Modifier.align(Alignment.TopEnd)) {
            Icon(Icons.Filled.Settings, contentDescription = "Haustier-Einstellungen", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PetDetailSheetContent(
    pet: PetResponse,
    now: Instant,
    actionStatusText: String,
    onFeed: () -> Unit,
    onPlay: () -> Unit,
    onPat: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
        Text(pet.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))

        PetStatBar(label = "Hunger", emoji = "🍖", value = pet.hunger)
        Spacer(Modifier.height(12.dp))
        PetStatBar(label = "Verspieltheit", emoji = "🎾", value = pet.happiness)
        Spacer(Modifier.height(20.dp))

        PetActionRow(label = "Füttern", remaining = remainingCooldownText(pet.canFeedAgainAt, now), onClick = onFeed)
        Spacer(Modifier.height(12.dp))
        PetActionRow(label = "Spielen", remaining = remainingCooldownText(pet.canPlayAgainAt, now), onClick = onPlay)
        Spacer(Modifier.height(12.dp))
        PetActionRow(label = "Streicheln", remaining = remainingCooldownText(pet.canPetAgainAt, now), onClick = onPat)

        if (actionStatusText.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(actionStatusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PetActionRow(label: String, remaining: String?, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Button(onClick = onClick, enabled = remaining == null) {
            Text(label)
        }
        if (remaining != null) {
            Text(remaining, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PetStatBar(label: String, emoji: String, value: Int) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$emoji $label", style = MaterialTheme.typography.labelMedium)
            Text("$value/100", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { value / 100f },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Name + Tierart ändern - sowohl fürs Zahnrad als auch (parametrisiert) fürs einmalige Onboarding nach dem Pairing. */
@Composable
private fun PetSettingsDialog(
    initialName: String,
    initialSpecies: String,
    title: String,
    confirmLabel: String,
    dismissLabel: String,
    onDismiss: () -> Unit,
    onSave: (name: String, species: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var species by remember { mutableStateOf(initialSpecies) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = species == "cat",
                        onClick = { species = "cat" },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) { Text("🐱 Katze") }
                    SegmentedButton(
                        selected = species == "dog",
                        onClick = { species = "dog" },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) { Text("🐶 Hund") }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, species) }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissLabel) }
        }
    )
}

/** Null, sobald die Abklingzeit vorbei ist - lässt den Button wieder aktiv werden. */
private fun remainingCooldownText(canAgainAt: String?, now: Instant): String? {
    val target = canAgainAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
    val remaining = Duration.between(now, target)
    if (remaining.isNegative || remaining.isZero) return null
    val minutes = remaining.toMinutes()
    val seconds = remaining.minusMinutes(minutes).seconds
    return if (minutes > 0) "noch ${minutes + 1} Min." else "noch $seconds Sek."
}
