package de.nicgeon.couplesapp.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.points.ShopLook
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.home.HeadDeco
import de.nicgeon.couplesapp.pet.poseLabel

/** Das gemeinsame Haustier in seiner Zimmerecke (Entwurf „Widgets“). Antippen öffnet die Haustier-Seite. */
class PetWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val input = loadWidgetInput(context)
        provideContent { PetContent(input, currentState<Preferences>().toSettings()) }
    }
}

@Composable
internal fun PetContent(input: WidgetInput, settings: WidgetSettings) {
    val context = LocalContext.current
    val size = LocalSize.current
    val dark = resolveDark(settings.theme, input.systemNight)
    val c = widgetColors(dark)
    WidgetGate(input, c) {
        val pet = input.snap.pet
        if (pet == null) {
            WidgetRoot(c, openTarget(context, WidgetTarget.PET), t(R.string.widget_name_pet)) {
                Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) { GText(t(R.string.pet_lade_haustier), c.sub, 14f, bold = true) }
            }
            return@WidgetGate
        }
        val pose = petPoseNow(pet)
        val mood = petMoodText(pet, pose)
        val attention = petNeedsAttention(pet)
        val look = ShopLook(input.snap.look)
        val hat = if (pet.status == "AWAY") HeadDeco.NONE else HeadDeco.of(anniversaryDecoFor(input), seasonDecoFor(input)).withOutfit(look.outfit)
        val description = t(R.string.home_haustier, pet.name, mood)
        val wide = size.isWide()
        val wDp = size.width.value
        val hDp = size.height.value
        val name = remember(pet.name, c.text, wide) { numberArt(context, pet.name, if (wide) 22f else 19f, c.text, if (wide) wDp - 208f else wDp - 40f) }
        if (!wide) {
            val corner = remember(pet.species, pose, dark, wDp, hDp, hat, look) {
                art(context, WidgetArt.petCorner(context, pet.species, pose, dark, wDp, hDp, minOf(hDp * 0.58f, wDp * 0.62f), hat, look = look, phase = de.nicgeon.couplesapp.pet.PetPhase.of(pet.phase)))
            }
            WidgetRoot(c, openTarget(context, WidgetTarget.PET), description, background = Color.Transparent, padding = 0.dp) {
                FullBleedImage(corner, null)
                Column(modifier = GlanceModifier.fillMaxSize().padding(14.dp)) {
                    ArtImage(name, null)
                    GText(mood, if (attention) c.honey else c.sub, 13.5f, bold = true)
                    StaleNote(input, c)
                }
                if (attention) {
                    Box(modifier = GlanceModifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.TopEnd) { RoundBox(c.honey, 6, GlanceModifier.size(12.dp)) }
                }
            }
        } else {
            val leftW = 176f
            val corner = remember(pet.species, pose, dark, wDp, hDp, hat, look) {
                art(context, WidgetArt.petCorner(context, pet.species, pose, dark, wDp, hDp, hDp * 0.62f, hat, artWidthDp = leftW, rightFill = c.surface, look = look, phase = de.nicgeon.couplesapp.pet.PetPhase.of(pet.phase)))
            }
            val barWidth = wDp - leftW - 32f
            WidgetRoot(c, openTarget(context, WidgetTarget.PET), description, background = Color.Transparent, padding = 0.dp) {
                FullBleedImage(corner, null)
                Row(modifier = GlanceModifier.fillMaxSize()) {
                    Spacer(GlanceModifier.width(leftW.dp))
                    Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
                        ArtImage(name, null)
                        GText(mood, if (attention) c.honey else c.sub, 14f, bold = true)
                        Spacer(GlanceModifier.defaultWeight())
                        StatBar(c, t(R.string.pet_hunger), pet.hunger, c.honey, barWidth)
                        Spacer(GlanceModifier.height(10.dp))
                        StatBar(c, t(R.string.pet_verspieltheit), pet.happiness, c.rose, barWidth)
                        StaleNote(input, c)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBar(c: WidgetColors, label: String, value: Int, color: Color, widthDp: Float) {
    val v = value.coerceIn(0, 100)
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GText(label, c.sub, 12.5f, bold = true)
            Spacer(GlanceModifier.defaultWeight())
            GText("$v %", c.text, 12.5f, bold = true)
        }
        Spacer(GlanceModifier.height(4.dp))
        RoundBox(c.track, 4, GlanceModifier.fillMaxWidth().height(8.dp)) {
            if (v > 0) RoundBox(color, 4, GlanceModifier.width((widthDp * v / 100f).coerceAtLeast(8f).dp).height(8.dp))
        }
    }
}
