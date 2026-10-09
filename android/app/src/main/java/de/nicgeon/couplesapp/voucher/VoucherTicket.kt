package de.nicgeon.couplesapp.voucher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val longDate: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.GERMAN)
private val shortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun formatDay(iso: String): String = runCatching { LocalDate.parse(iso).format(longDate) }.getOrDefault(iso)
private fun formatMillis(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(shortDate)

/**
 * Gutschein als Ticket: Verlauf in der Theme-Farbe, Perforation mit echten Aussparungen (BlendMode.Clear auf
 * einer eigenen Ebene, damit der Seitenhintergrund durchscheint) und ein Abschnitt unten mit "Einlösen"
 * bzw. einem Stempel. Welche Knöpfe erscheinen, bestimmt allein `voucher.can` (vom Server berechnet).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoucherTicket(
    voucher: Voucher,
    partnerLabel: String,
    busy: Boolean,
    actionsEnabled: Boolean,
    onAction: (VoucherAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val ticketShape = MaterialTheme.shapes.large
    val surface = MaterialTheme.colorScheme.surface
    val accent = voucher.theme.accent

    val stamp: String? = when {
        voucher.status == VoucherStatus.REDEEMED -> "Eingelöst"
        voucher.status == VoucherStatus.CANCELLED -> "Zurückgezogen"
        voucher.expired && voucher.status == VoucherStatus.OPEN -> "Abgelaufen"
        else -> null
    }
    val finished = stamp != null
    val hasStub = voucher.can.redeem || stamp != null
    val enabled = actionsEnabled && !busy

    var splitY by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                shape = ticketShape
                clip = true
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .background(Brush.linearGradient(listOf(voucher.theme.base, surface)))
            .drawWithContent {
                drawContent()
                if (hasStub && splitY > 0f) {
                    val r = 10.dp.toPx()
                    drawLine(
                        color = Color.White.copy(alpha = 0.28f),
                        start = Offset(r * 1.6f, splitY),
                        end = Offset(size.width - r * 1.6f, splitY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx()))
                    )
                    drawCircle(Color.Black, r, Offset(0f, splitY), blendMode = BlendMode.Clear)
                    drawCircle(Color.Black, r, Offset(size.width, splitY), blendMode = BlendMode.Clear)
                }
            }
    ) {
        Column(
            modifier = Modifier
                .onSizeChanged { splitY = it.height.toFloat() }
                .alpha(if (finished) 0.7f else 1f)
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Text(voucher.emoji, fontSize = 34.sp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(voucher.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (voucher.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            voucher.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            val who = if (voucher.isGiver) "Für $partnerLabel" else "Von $partnerLabel"
            val meta = buildList {
                add(who)
                if (voucher.status == VoucherStatus.OPEN && voucher.validUntil != null) add("Gültig bis ${formatDay(voucher.validUntil)}")
                if (voucher.status == VoucherStatus.REDEEMED && voucher.redeemedAt != null) add("Eingelöst am ${formatMillis(voucher.redeemedAt)}")
            }
            Text(
                meta.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )

            if (voucher.status == VoucherStatus.REQUESTED) {
                Spacer(Modifier.height(10.dp))
                val badge = when {
                    voucher.can.confirm -> "🙋 $partnerLabel möchte einlösen"
                    voucher.can.withdraw -> "⏳ Wartet auf $partnerLabel"
                    else -> "⏳ Wird gerade eingelöst"
                }
                Text(
                    badge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            val hasActions = voucher.can.confirm || voucher.can.decline || voucher.can.withdraw || voucher.can.cancel
            if (hasActions) {
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (voucher.can.confirm) TicketButton("Erledigt", primary = true, enabled = enabled) { onAction(VoucherAction.CONFIRM) }
                    if (voucher.can.decline) TicketButton("Noch nicht", primary = false, enabled = enabled) { onAction(VoucherAction.DECLINE) }
                    if (voucher.can.withdraw) TicketButton("Anfrage zurückziehen", primary = false, enabled = enabled) { onAction(VoucherAction.WITHDRAW) }
                    if (voucher.can.cancel) {
                        TextButton(
                            onClick = { onAction(VoucherAction.CANCEL) },
                            enabled = enabled,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text("Zurückziehen", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)) }
                    }
                }
            }
        }

        if (hasStub) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                if (voucher.can.redeem) {
                    Button(
                        onClick = { onAction(VoucherAction.REDEEM) },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Einlösen") }
                } else if (stamp != null) {
                    Text(
                        stamp.uppercase(Locale.GERMAN),
                        color = accent,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier
                            .rotate(-4f)
                            .border(2.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketButton(label: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    if (primary) {
        Button(onClick = onClick, enabled = enabled, contentPadding = padding) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, enabled = enabled, contentPadding = padding) { Text(label) }
    }
}
