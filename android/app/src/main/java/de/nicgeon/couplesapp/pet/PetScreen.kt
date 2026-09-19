package de.nicgeon.couplesapp.pet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.nicgeon.couplesapp.core.data.Resource
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.core.session.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

@Composable
fun PetScreen(viewModel: AppViewModel) {
    val token = viewModel.token ?: return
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

    var nameInput by remember { mutableStateOf("") }
    var nameStatusText by remember { mutableStateOf("") }
    var actionStatusText by remember { mutableStateOf("") }

    LaunchedEffect(pet?.name) {
        pet?.let { nameInput = it.name }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text("Euer Haustier", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Kümmert euch gemeinsam darum - beide sehen denselben Stand.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        if (pet == null && petResource is Resource.Loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(12.dp))
                Text("Lade Haustier …")
            }
        } else if (pet == null) {
            Text("Haustier konnte nicht geladen werden.")
        } else {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(petFace(pet), style = MaterialTheme.typography.displayLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(pet.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(20.dp))

                    PetStatBar(label = "Hunger", emoji = "🍖", value = pet.hunger)
                    Spacer(Modifier.height(12.dp))
                    PetStatBar(label = "Verspieltheit", emoji = "🎾", value = pet.happiness)
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val feedRemaining = remainingCooldownText(pet.canFeedAgainAt, now)
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(
                        onClick = {
                            scope.launch {
                                actionStatusText = ""
                                petRepository.feed(token).onFailure { actionStatusText = it.message ?: "" }
                            }
                        },
                        enabled = feedRemaining == null
                    ) {
                        Text("Füttern")
                    }
                    if (feedRemaining != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(feedRemaining, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(Modifier.width(16.dp))

                val playRemaining = remainingCooldownText(pet.canPlayAgainAt, now)
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(
                        onClick = {
                            scope.launch {
                                actionStatusText = ""
                                petRepository.play(token).onFailure { actionStatusText = it.message ?: "" }
                            }
                        },
                        enabled = playRemaining == null
                    ) {
                        Text("Spielen")
                    }
                    if (playRemaining != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(playRemaining, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (actionStatusText.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(actionStatusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(24.dp))

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Name ändern", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = {
                        scope.launch {
                            nameStatusText = "Speichere …"
                            petRepository.updateName(token, nameInput)
                                .onSuccess { nameStatusText = "Gespeichert" }
                                .onFailure { nameStatusText = it.message ?: "Fehler" }
                        }
                    }) {
                        Text("Speichern")
                    }
                    if (nameStatusText.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(nameStatusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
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

private fun petFace(pet: PetResponse): String {
    val average = (pet.hunger + pet.happiness) / 2
    return when {
        average >= 80 -> "😻"
        average >= 50 -> "😺"
        average >= 20 -> "😿"
        else -> "🙀"
    }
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
