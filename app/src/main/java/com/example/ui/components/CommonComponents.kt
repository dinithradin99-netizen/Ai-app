package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ConnectionMode
import com.example.data.model.ConnectionStatus
import com.example.data.model.SignalState
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.BullGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.InstitutionalBlue
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WarningAmber

fun signalColor(signal: SignalState): Color = when (signal) {
    SignalState.STRONG_BUY -> BullBrightGreen
    SignalState.BUY -> BullGreen
    SignalState.STRONG_SELL -> BearRed
    SignalState.SELL -> Color(0xFFFF6E7F)
    SignalState.WAIT -> WarningAmber
}

@Composable
fun InstitutionalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = NavyBorder,
    backgroundColor: Color = NavySurface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content
        )
    }
}

@Composable
fun SignalBadge(
    signal: SignalState,
    modifier: Modifier = Modifier
) {
    val accent = signalColor(signal)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Text(
            text = signal.label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ConnectionPill(
    status: ConnectionStatus,
    modifier: Modifier = Modifier
) {
    val dotColor = when (status.mode) {
        ConnectionMode.WS_LIVE -> BullBrightGreen
        ConnectionMode.REST_POLL -> ElectricCyan
        ConnectionMode.CONNECTING -> WarningAmber
        ConnectionMode.STALE -> WarningAmber
        ConnectionMode.ERROR, ConnectionMode.DISCONNECTED -> BearRed
    }
    val ageSec = if (status.lastUpdateMs > 0L) {
        ((System.currentTimeMillis() - status.lastUpdateMs) / 1000L).coerceAtLeast(0L)
    } else null

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = NavySurfaceHigh,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.4f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = buildString {
                    append(status.exchange.name)
                    append(" • ")
                    append(status.mode.label)
                    if (ageSec != null && ageSec < 3600) {
                        append(" ${ageSec}s")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun ConfluenceMeter(
    score: Int,
    breakdown: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    val clamped = score.coerceIn(0, 100)
    val barColor = when {
        clamped >= 74 -> BullBrightGreen
        clamped >= 55 -> ElectricCyan
        else -> WarningAmber
    }
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CONFLUENCE SCORE",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Text(
                text = "$clamped / 100",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = barColor
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(NavySurfaceHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped / 100f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(InstitutionalBlue, barColor)
                        )
                    )
            )
        }
        if (breakdown.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                breakdown.forEach { (pillar, pts) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = pillar.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                        Text(
                            text = "+$pts",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun RiskDisclaimerBanner(
    modifier: Modifier = Modifier,
    text: String = "Probabilistic institutional analysis only — never guaranteed profits. Verify live execution levels and manage risk."
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = WarningAmber.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Risk warning",
                tint = WarningAmber,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = WarningAmber
            )
        }
    }
}
