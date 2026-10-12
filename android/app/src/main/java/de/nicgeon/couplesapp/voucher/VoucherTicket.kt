package de.nicgeon.couplesapp.voucher

import de.nicgeon.couplesapp.core.i18n.AppLocale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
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
import de.nicgeon.couplesapp.core.theme.CouplesTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import de.nicgeon.couplesapp.core.i18n.t
import de.nicgeon.couplesapp.R

private fun longDate(): DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(AppLocale.locale())
private fun shortDate(): DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(AppLocale.locale())

private fun formatDay(iso: String): String = runCatching { LocalDate.parse(iso).format(longDate()) }.getOrDefault(iso)
private fun formatMillis(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(shortDate())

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
    val outline = MaterialTheme.colorScheme.outlineVariant
    val look = voucher.theme.colors(CouplesTheme.extras.isDark)
    val partner = partnerLabel.substringBefore('@')

    val stamp: String? = when {
        voucher.status == VoucherStatus.REDEEMED -> t(R.string.voucher_eingeloest)
        voucher.status == VoucherStatus.CANCELLED -> t(R.string.voucher_zurueckgezogen)
        voucher.expired && voucher.status == VoucherStatus.OPEN -> t(R.string.voucher_abgelaufen)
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
            .background(surface)
            .drawWithContent {
                drawContent()
                if (hasStub && splitY > 0f) {
                    val r = 13.dp.toPx()
                    drawLine(
                        color = outline,
                        start = Offset(r * 1.6f, splitY),
                        end = Offset(size.width - r * 1.6f, splitY),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx()))
                    )
                    // Einkerbungen links und rechts am Abriss: Seitenhintergrund scheint durch
                    drawCircle(Color.Black, r, Offset(0f, splitY), blendMode = BlendMode.Clear)
                    drawCircle(Color.Black, r, Offset(size.width, splitY), blendMode = BlendMode.Clear)
                }
            }
            .border(1.dp, outline, ticketShape)
    ) {
        Column(
            modifier = Modifier
                .onSizeChanged { splitY = it.height.toFloat() }
                .alpha(if (finished) 0.72f else 1f)
        ) {
            // Kopf in der Farbe des Gutscheins
            Row(
                modifier = Modifier.fillMaxWidth().background(look.soft).padding(18.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.medium).background(surface),
                    contentAlignment = Alignment.Center
                ) { Text(voucher.emoji, fontSize = 30.sp) }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(voucher.title, style = MaterialTheme.typography.titleLarge, color = look.onSoft)
                    if (voucher.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            voucher.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = look.onSoft.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 16.dp)) {
                val who = if (voucher.isGiver) t(R.string.voucher_fuer, partner) else t(R.string.voucher_von, partner)
                val meta = buildList {
                    add(who)
                    if (voucher.status == VoucherStatus.OPEN && voucher.validUntil != null) add(t(R.string.voucher_gueltig_bis, formatDay(voucher.validUntil)))
                    if (voucher.status == VoucherStatus.REDEEMED && voucher.redeemedAt != null) add(t(R.string.voucher_eingeloest_am, formatMillis(voucher.redeemedAt)))
                }
                Text(
                    meta.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (voucher.status == VoucherStatus.REQUESTED) {
                    Spacer(Modifier.height(12.dp))
                    val badge = when {
                        voucher.can.confirm -> t(R.string.voucher_moechte_einloesen, partner)
                        voucher.can.withdraw -> t(R.string.common_wartet_auf, partner)
                        else -> t(R.string.voucher_wird_gerade_eingeloest)
                    }
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelLarge,
                        color = look.onSoft,
                        modifier = Modifier.clip(CircleShape).background(look.soft).padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }

                val hasActions = voucher.can.confirm || voucher.can.decline || voucher.can.withdraw || voucher.can.cancel
                if (hasActions) {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (voucher.can.confirm) TicketButton(t(R.string.voucher_erledigt), primary = true, enabled = enabled) { onAction(VoucherAction.CONFIRM) }
                        if (voucher.can.decline) TicketButton(t(R.string.voucher_noch_nicht), primary = false, enabled = enabled) { onAction(VoucherAction.DECLINE) }
                        if (voucher.can.withdraw) TicketButton(t(R.string.voucher_anfrage_zurueckziehen), primary = false, enabled = enabled) { onAction(VoucherAction.WITHDRAW) }
                        if (voucher.can.cancel) {
                            TextButton(
                                onClick = { onAction(VoucherAction.CANCEL) },
                                enabled = enabled,
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) { Text(t(R.string.voucher_zurueckziehen), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }

        if (hasStub) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (voucher.can.redeem) {
                    Button(
                        onClick = { onAction(VoucherAction.REDEEM) },
                        enabled = enabled,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text(t(R.string.voucher_einloesen)) }
                } else if (stamp != null) {
                    Text(
                        stamp.uppercase(AppLocale.locale()),
                        color = look.stamp,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .rotate(-4f)
                            .border(2.5.dp, look.stamp, RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TicketButton(label: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val modifier = Modifier.heightIn(min = 44.dp)
    if (primary) {
        Button(onClick = onClick, enabled = enabled, shape = CircleShape, modifier = modifier) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, enabled = enabled, shape = CircleShape, modifier = modifier) { Text(label) }
    }
}
