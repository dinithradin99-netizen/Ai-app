package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CompleteTradePlan
import com.example.data.model.Exchange
import com.example.data.model.MarketSymbols
import com.example.data.model.Timeframe
import com.example.data.model.formatPrice
import com.example.ui.components.CandlestickChart
import com.example.ui.components.ConfluenceMeter
import com.example.ui.components.ConnectionPill
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.SignalBadge
import com.example.ui.theme.BearRed
import com.example.ui.theme.BlueEntry
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.BullGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FvgYellow
import com.example.ui.theme.LiquidityPurple
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.Tp3Cyan
import com.example.ui.theme.VoidBlack
import com.example.ui.viewmodel.ChartOverlayFlags
import com.example.ui.viewmodel.MarketUiState

@Composable
fun LiveChartsScreen(
    state: MarketUiState,
    onExchangeSelected: (Exchange) -> Unit,
    onSymbolSelected: (String) -> Unit,
    onTimeframeSelected: (Timeframe) -> Unit,
    onToggleOverlay: ((ChartOverlayFlags) -> ChartOverlayFlags) -> Unit,
    onRefresh: () -> Unit,
    onSavePlan: (CompleteTradePlan) -> Unit,
    onOpenTradePlan: (CompleteTradePlan) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Exchange & Live Connection Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConnectionPill(status = state.connection)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Exchange.entries.forEach { ex ->
                        val active = ex == state.exchange
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) ElectricCyan.copy(alpha = 0.2f) else NavySurface,
                            border = BorderStroke(1.dp, if (active) ElectricCyan else NavyBorder),
                            modifier = Modifier
                                .clickable { onExchangeSelected(ex) }
                                .testTag("exchange_${ex.name.lowercase()}")
                        ) {
                            Text(
                                text = ex.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ElectricCyan else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("chart_refresh_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh chart", tint = ElectricCyan)
                    }
                }
            }
        }

        // Symbol Selector Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MarketSymbols.defaultPairs, key = { it }) { sym ->
                    FilterChip(
                        selected = state.symbol == sym,
                        onClick = { onSymbolSelected(sym) },
                        label = { Text(sym.removeSuffix("USDT")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.18f),
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }
        }

        // All 9 Timeframes Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(Timeframe.entries, key = { it.label }) { tf ->
                    val selected = state.timeframe == tf
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) ElectricCyan else NavySurface,
                        border = BorderStroke(1.dp, if (selected) ElectricCyan else NavyBorder),
                        modifier = Modifier
                            .clickable { onTimeframeSelected(tf) }
                            .testTag("tf_${tf.label}")
                    ) {
                        Text(
                            text = tf.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) VoidBlack else TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Live Chart Canvas
        item {
            val plan = state.activePlan
            if (state.isLoadingChart && state.candles.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            } else if (state.chartError != null && state.candles.isEmpty()) {
                InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = BearRed.copy(alpha = 0.5f)) {
                    Text("Live Feed Unavailable", style = MaterialTheme.typography.titleSmall, color = BearRed)
                    Spacer(Modifier.height(4.dp))
                    Text(state.chartError, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onRefresh) { Text("Retry Live Fetch") }
                }
            } else {
                CandlestickChart(
                    candles = state.candles,
                    indicators = plan?.indicators,
                    annotations = plan?.structure?.annotations ?: emptyList(),
                    overlays = state.overlays,
                    modifier = Modifier.fillMaxWidth().height(390.dp)
                )
            }
        }

        // Overlay Toggle Chips + Color Legend
        item {
            val o = state.overlays
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { OverlayChip("SMC/ICT", o.showAnnotations) { onToggleOverlay { it.copy(showAnnotations = !it.showAnnotations) } } }
                item { OverlayChip("EMA", o.showEma) { onToggleOverlay { it.copy(showEma = !it.showEma) } } }
                item { OverlayChip("VWAP", o.showVwap) { onToggleOverlay { it.copy(showVwap = !it.showVwap) } } }
                item { OverlayChip("BB", o.showBollinger) { onToggleOverlay { it.copy(showBollinger = !it.showBollinger) } } }
                item { OverlayChip("VOL", o.showVolume) { onToggleOverlay { it.copy(showVolume = !it.showVolume) } } }
                item { OverlayChip("RSI", o.showRsiPane) { onToggleOverlay { it.copy(showRsiPane = !it.showRsiPane) } } }
                item { OverlayChip("MACD", o.showMacdPane) { onToggleOverlay { it.copy(showMacdPane = !it.showMacdPane) } } }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item { LegendDot("Entry", BlueEntry) }
                item { LegendDot("SL", BearRed) }
                item { LegendDot("TP1", BullGreen) }
                item { LegendDot("TP2", BullBrightGreen) }
                item { LegendDot("TP3", Tp3Cyan) }
                item { LegendDot("LIQ", LiquidityPurple) }
                item { LegendDot("FVG", FvgYellow) }
            }
        }

        // Signal, Confluence & Indicator Readouts
        state.activePlan?.let { plan ->
            item {
                InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${plan.symbol} • ${plan.timeframe}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = plan.structure?.sessionKillZone ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                        SignalBadge(signal = plan.signal)
                    }
                    Spacer(Modifier.height(10.dp))
                    ConfluenceMeter(plan.confidenceScore, plan.confidenceBreakdown)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onSavePlan(plan) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_live_plan_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save")
                        }
                        Button(
                            onClick = { onOpenTradePlan(plan) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("open_live_trade_plan_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Trade Plan", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // MTF Alignment Matrix
            if (plan.mtfItems.isNotEmpty()) {
                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                        Text("MULTI-TIMEFRAME INTELLIGENCE", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Spacer(Modifier.height(8.dp))
                        plan.mtfItems.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${item.timeframe.label} • ${item.role}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    Text(item.structure, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                val bColor = when (item.bias) {
                                    "BULLISH" -> BullBrightGreen
                                    "BEARISH" -> BearRed
                                    else -> TextSecondary
                                }
                                Text(
                                    text = "${item.bias} • RSI ${item.rsi?.let { String.format("%.0f", it) } ?: "—"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = bColor
                                )
                            }
                        }
                    }
                }
            }

            // Technical Indicator Grid
            plan.indicators?.let { ind ->
                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                        Text("LIVE INDICATOR TELEMETRY", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Spacer(Modifier.height(8.dp))
                        IndicatorRow("EMA 9 / 21", "${formatPrice(ind.ema9)} / ${formatPrice(ind.ema21)}")
                        IndicatorRow("EMA 50 / 200", "${formatPrice(ind.ema50)} / ${formatPrice(ind.ema200)}")
                        IndicatorRow("RSI(14)", ind.rsi14?.let { String.format("%.2f", it) } ?: "—")
                        IndicatorRow("MACD / Signal", "${ind.macd?.let { String.format("%.3f", it) } ?: "—"} / ${ind.macdSignal?.let { String.format("%.3f", it) } ?: "—"}")
                        IndicatorRow("ATR(14)", formatPrice(ind.atr14))
                        IndicatorRow("VWAP", formatPrice(ind.vwap))
                        IndicatorRow("Bollinger U/L", "${formatPrice(ind.bbUpper)} / ${formatPrice(ind.bbLower)}")
                        IndicatorRow("Stoch RSI K/D", "${ind.stochRsiK?.let { String.format("%.1f", it) } ?: "—"} / ${ind.stochRsiD?.let { String.format("%.1f", it) } ?: "—"}")
                        IndicatorRow("Volume Ratio", ind.volumeRatio?.let { "${String.format("%.2f", it)}x avg" } ?: "—")
                    }
                }
            }

            // ICT/SMC Structure Details
            plan.structure?.let { st ->
                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                        Text("ICT / SMC STRUCTURE MAP", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Spacer(Modifier.height(8.dp))
                        IndicatorRow("Swing / Internal", "${st.swingTrend} / ${st.internalTrend}")
                        IndicatorRow("Premium / Discount", st.premiumDiscountZone)
                        IndicatorRow("BSL / SSL Pools", "${formatPrice(st.bslTarget)} / ${formatPrice(st.sslTarget)}")
                        IndicatorRow("EQH / EQL", "${formatPrice(st.equalHighsLevel)} / ${formatPrice(st.equalLowsLevel)}")
                        IndicatorRow("Order Blocks", st.orderBlocks.ifEmpty { listOf("None active") }.joinToString(" | "))
                        IndicatorRow("FVG / IFVG", (st.fvgList + st.ifvgList).ifEmpty { listOf("None active") }.joinToString(" | "))
                        IndicatorRow("Inducement", st.inducementNote)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayChip(label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) ElectricCyan.copy(alpha = 0.18f) else NavySurfaceHigh,
        border = BorderStroke(1.dp, if (enabled) ElectricCyan else NavyBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) ElectricCyan else TextSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(modifier = Modifier.size(8.dp), shape = RoundedCornerShape(2.dp), color = color) {}
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
    }
}

@Composable
private fun IndicatorRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            value,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
