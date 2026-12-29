package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.SavedAnalysisDoc
import com.example.data.model.formatPrice
import com.example.data.model.formatRange
import com.example.ui.components.ConfluenceMeter
import com.example.ui.components.ConnectionPill
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignalBadge
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.InstitutionalBlue
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VoidBlack
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.MarketUiState

@Composable
fun DashboardScreen(
    marketState: MarketUiState,
    analysesState: DataUiState<List<SavedAnalysisDoc>>,
    onRefresh: () -> Unit,
    onNavigateTo: (String) -> Unit,
    onOpenActivePlan: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_terminal_1798532823075)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.6f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(NavySurface)
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_terminal_1798532823075,
                    contentDescription = "CART3R AI Terminal Banner",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(VoidBlack.copy(alpha = 0.90f), VoidBlack.copy(alpha = 0.25f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "CART3R.JAILBREAK",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "CART3R AI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Institutional Chart Analyzer",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ConnectionPill(status = marketState.connection)
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("dashboard_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh live market data",
                                tint = ElectricCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live Pulse Ticker Strip
        if (marketState.pulseTickers.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(marketState.pulseTickers, key = { it.symbol }) { ticker ->
                        val positive = ticker.changePercent24h >= 0
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NavySurface,
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier
                                .clickable { onNavigateTo("charts") }
                                .padding(0.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = ticker.symbol.removeSuffix("USDT"),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${if (positive) "+" else ""}${String.format("%.2f", ticker.changePercent24h)}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (positive) BullBrightGreen else BearRed
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "$${formatPrice(ticker.lastPrice)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active Pair Live Signal Card
        marketState.activePlan?.let { plan ->
            item {
                InstitutionalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenActivePlan)
                        .testTag("active_signal_card"),
                    borderColor = ElectricCyan.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${plan.symbol} • ${plan.timeframe} • ${plan.exchange}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = "$${formatPrice(plan.currentPrice)}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary
                            )
                        }
                        SignalBadge(signal = plan.signal)
                    }
                    Spacer(Modifier.height(10.dp))
                    ConfluenceMeter(score = plan.confidenceScore, breakdown = plan.confidenceBreakdown)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniMetric("ENTRY", formatRange(plan.entryLow, plan.entryHigh), InstitutionalBlue)
                        MiniMetric("SL", formatPrice(plan.stopLoss), BearRed)
                        MiniMetric("R:R", plan.riskRewardRatio, BullBrightGreen)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = plan.higherTimeframeBias,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Command Hub Quick Actions (All 10 requested sections reachable cleanly)
        item {
            SectionHeader(title = "Command Hub", subtitle = "Institutional analysis modules")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "AI Scan",
                    modifier = Modifier.weight(1f).testTag("hub_ai_scan"),
                    onClick = { onNavigateTo("analyzer") }
                )
                QuickActionTile(
                    icon = Icons.Rounded.CandlestickChart,
                    label = "Live Chart",
                    modifier = Modifier.weight(1f).testTag("hub_charts"),
                    onClick = { onNavigateTo("charts") }
                )
                QuickActionTile(
                    icon = Icons.Rounded.Radar,
                    label = "Scanner",
                    modifier = Modifier.weight(1f).testTag("hub_scanner"),
                    onClick = { onNavigateTo("scanner") }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.TrendingUp,
                    label = "Signals",
                    modifier = Modifier.weight(1f).testTag("hub_signals"),
                    onClick = { onNavigateTo("signals") }
                )
                QuickActionTile(
                    icon = Icons.Rounded.Calculate,
                    label = "Risk Calc",
                    modifier = Modifier.weight(1f).testTag("hub_risk"),
                    onClick = { onNavigateTo("risk") }
                )
                QuickActionTile(
                    icon = Icons.Rounded.Book,
                    label = "Journal",
                    modifier = Modifier.weight(1f).testTag("hub_journal"),
                    onClick = { onNavigateTo("journal") }
                )
            }
        }

        // Top Scanner Signals Preview
        if (marketState.scannerRows.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(title = "Top Opportunities")
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NavySurfaceHigh,
                        modifier = Modifier.clickable { onNavigateTo("scanner") }
                    ) {
                        Text(
                            text = "View All",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            items(marketState.scannerRows.take(3), key = { "${it.exchange}_${it.symbol}_${it.timeframe}" }) { row ->
                InstitutionalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateTo("scanner") }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${row.symbol} • ${row.timeframe.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${row.primarySetup} • HTF ${row.htfBias}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            SignalBadge(signal = row.signal)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${row.confidence}% • ${row.riskReward}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    }
                }
            }
        }

        // Recent Cloud History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(title = "Recent History")
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NavySurfaceHigh,
                    modifier = Modifier.clickable { onNavigateTo("history") }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }
        when (analysesState) {
            is DataUiState.Success -> {
                if (analysesState.data.isEmpty()) {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No saved analyses yet. Run a Screenshot AI scan or save a Live Chart setup to build your institutional archive.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    items(analysesState.data.take(3), key = { it.id }) { doc ->
                        InstitutionalCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateTo("history") }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${doc.symbol} • ${doc.timeframe} (${doc.sourceType})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = doc.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                SignalBadge(signal = doc.toSignalState())
                            }
                        }
                    }
                }
            }
            is DataUiState.Loading -> {
                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Syncing cloud history...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = BearRed.copy(alpha = 0.4f)) {
                        Text(analysesState.message, style = MaterialTheme.typography.bodySmall, color = BearRed)
                    }
                }
            }
        }

        item {
            RiskDisclaimerBanner()
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(74.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = NavySurface,
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = ElectricCyan,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, valueColor: Color) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = valueColor)
    }
}
