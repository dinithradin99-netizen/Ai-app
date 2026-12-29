package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.UserSettings
import com.example.data.model.CompleteTradePlan
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlin.math.abs

@Composable
fun RiskCalculatorScreen(
    settings: UserSettings,
    activePlan: CompleteTradePlan?
) {
    var balanceText by remember(settings.accountBalanceUsd) {
        mutableStateOf(String.format("%.0f", settings.accountBalanceUsd))
    }
    var riskPctText by remember(settings.defaultRiskPercent) {
        mutableStateOf(String.format("%.2f", settings.defaultRiskPercent))
    }
    var entryText by remember(activePlan?.entryHigh, activePlan?.currentPrice) {
        mutableStateOf((activePlan?.entryHigh ?: activePlan?.currentPrice)?.let { String.format("%.2f", it) } ?: "")
    }
    var slText by remember(activePlan?.stopLoss) {
        mutableStateOf(activePlan?.stopLoss?.let { String.format("%.2f", it) } ?: "")
    }
    var tpText by remember(activePlan?.tp2) {
        mutableStateOf(activePlan?.tp2?.let { String.format("%.2f", it) } ?: "")
    }

    val balance = balanceText.toDoubleOrNull() ?: 0.0
    val riskPct = riskPctText.toDoubleOrNull() ?: 0.0
    val entry = entryText.toDoubleOrNull() ?: 0.0
    val sl = slText.toDoubleOrNull() ?: 0.0
    val tp = tpText.toDoubleOrNull() ?: 0.0

    val riskDollars = balance * (riskPct / 100.0)
    val slDistance = abs(entry - sl)
    val slPct = if (entry > 0) (slDistance / entry) * 100.0 else 0.0
    val units = if (slDistance > 0) riskDollars / slDistance else 0.0
    val positionUsd = units * entry
    val rewardUnits = if (tp > 0 && slDistance > 0) abs(tp - entry) / slDistance else 0.0
    val estProfit = riskDollars * rewardUnits

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Risk Calculator",
                subtitle = "Position sizing, stop distance & R-multiple projection"
            )
        }

        item {
            InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it },
                        label = { Text("Account ($)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = riskPctText,
                        onValueChange = { riskPctText = it },
                        label = { Text("Risk (%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = entryText,
                        onValueChange = { entryText = it },
                        label = { Text("Entry") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = slText,
                        onValueChange = { slText = it },
                        label = { Text("Stop Loss") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = tpText,
                    onValueChange = { tpText = it },
                    label = { Text("Take Profit Target") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricCyan.copy(alpha = 0.5f)) {
                Text("CALCULATED SIZING", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Spacer(Modifier.height(10.dp))
                CalcRow("Dollar Risk", "$${String.format("%.2f", riskDollars)}", BearRed)
                CalcRow("Stop Distance", "${String.format("%.2f", slPct)}%", TextPrimary)
                CalcRow("Position Size (USD)", "$${String.format("%.2f", positionUsd)}", ElectricCyan)
                CalcRow("Units / Coins", String.format("%.4f", units), TextPrimary)
                CalcRow("Reward : Risk", if (rewardUnits > 0) "1:${String.format("%.2f", rewardUnits)}" else "—", BullBrightGreen)
                CalcRow("Projected Profit", if (estProfit > 0) "$${String.format("%.2f", estProfit)}" else "—", BullBrightGreen)
                if (entry > 0 && balance > 0 && positionUsd > balance * 5) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Caution: Required notional exceeds 5x account balance. Verify leverage and liquidation risk.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BearRed
                    )
                }
            }
        }

        item {
            RiskDisclaimerBanner()
        }
    }
}

@Composable
private fun CalcRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
    }
    Spacer(Modifier.height(6.dp))
}
