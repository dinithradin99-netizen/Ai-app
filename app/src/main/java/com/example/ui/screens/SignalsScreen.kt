package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.CompleteTradePlan
import com.example.data.model.SignalState
import com.example.data.model.formatPrice
import com.example.data.model.formatRange
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignalBadge
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.BullGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.InstitutionalBlue
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.MarketUiState

@Composable
fun SignalsScreen(
    state: MarketUiState,
    onOpenPlan: (CompleteTradePlan) -> Unit
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    val allPlans = remember(state.activePlan, state.scannerRows) {
        buildList {
            state.activePlan?.let { add(it) }
            state.scannerRows.forEach { row ->
                if (none { it.symbol == row.symbol && it.timeframe == row.timeframe.label }) {
                    add(row.tradePlan)
                }
            }
        }
    }
    val filtered = remember(allPlans, selectedFilter) {
        when (selectedFilter) {
            "BUY" -> allPlans.filter { it.signal == SignalState.BUY || it.signal == SignalState.STRONG_BUY }
            "SELL" -> allPlans.filter { it.signal == SignalState.SELL || it.signal == SignalState.STRONG_SELL }
            "WAIT" -> allPlans.filter { it.signal == SignalState.WAIT }
            else -> allPlans
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "AI BUY / SELL Signals",
                subtitle = "Multi-pillar confluence signals — WAIT emitted when confirmation is weak"
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ALL", "BUY", "SELL", "WAIT")) { f ->
                    FilterChip(
                        selected = selectedFilter == f,
                        onClick = { selectedFilter = f },
                        label = { Text(f) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No signals in this category yet. Run a scan in Market Scanner to evaluate all pairs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(filtered, key = { "${it.exchange}_${it.symbol}_${it.timeframe}_${it.timestampMs}" }) { plan ->
                InstitutionalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlan(plan) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${plan.symbol} • ${plan.timeframe} • ${plan.exchange}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Confidence ${plan.confidenceScore}% • R:R ${plan.riskRewardRatio}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                        SignalBadge(signal = plan.signal)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SignalLevel("PRICE", formatPrice(plan.currentPrice), TextPrimary)
                        SignalLevel("ENTRY", formatRange(plan.entryLow, plan.entryHigh), InstitutionalBlue)
                        SignalLevel("SL", formatPrice(plan.stopLoss), BearRed)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SignalLevel("TP1", formatPrice(plan.tp1), BullGreen)
                        SignalLevel("TP2", formatPrice(plan.tp2), BullBrightGreen)
                        SignalLevel("TP3", formatPrice(plan.tp3), ElectricCyan)
                    }
                    Spacer(Modifier.height(8.dp))
                    plan.supportingReasons.take(2).forEach { r ->
                        Text("• $r", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Invalidation: ${plan.tradeInvalidation}", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                }
            }
        }

        item {
            RiskDisclaimerBanner()
        }
    }
}

@Composable
private fun SignalLevel(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
