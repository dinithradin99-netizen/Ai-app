package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CompleteTradePlan
import com.example.data.model.JournalEntryDoc
import com.example.data.model.formatPrice
import com.example.data.model.formatRange
import com.example.ui.components.ConfluenceMeter
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignalBadge
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.BullGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.InstitutionalBlue
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.WarningAmber

@Composable
fun TradePlanScreen(
    plan: CompleteTradePlan?,
    onSaveToHistory: (CompleteTradePlan) -> Unit,
    onLogToJournal: (JournalEntryDoc) -> Unit,
    onOpenRiskCalc: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Complete Trade Plan",
                subtitle = "13-point institutional execution blueprint"
            )
        }

        if (plan == null) {
            item {
                InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Select any signal from the Dashboard, Live Charts, Scanner, or AI Analyzer to inspect its complete 13-point trade plan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            return@LazyColumn
        }

        item {
            InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricCyan.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "${plan.symbol} • ${plan.timeframe} • ${plan.sourceType}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        Text(
                            "Price: $${formatPrice(plan.currentPrice)}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                    }
                    SignalBadge(signal = plan.signal)
                }
                Spacer(Modifier.height(10.dp))
                ConfluenceMeter(plan.confidenceScore, plan.confidenceBreakdown)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSaveToHistory(plan) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("plan_save_button")
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                    OutlinedButton(
                        onClick = {
                            onLogToJournal(
                                JournalEntryDoc(
                                    symbol = plan.symbol,
                                    exchange = plan.exchange,
                                    timeframe = plan.timeframe,
                                    direction = if (plan.signal.isBearish) "SHORT" else "LONG",
                                    status = "PLANNED",
                                    entryPrice = plan.entryHigh ?: plan.currentPrice ?: 0.0,
                                    stopLoss = plan.stopLoss ?: 0.0,
                                    takeProfit = plan.tp2 ?: plan.tp1 ?: 0.0,
                                    positionSizeUsd = 500.0,
                                    setupTags = plan.strategyTags.take(5),
                                    notes = plan.marketDirection
                                )
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("plan_log_journal_button")
                    ) {
                        Icon(Icons.Rounded.Book, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Journal")
                    }
                    Button(
                        onClick = onOpenRiskCalc,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("plan_risk_calc_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack)
                    ) {
                        Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Size", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 13-Point Execution Blueprint
        item {
            InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                PlanRow("1. Market Direction", plan.marketDirection)
                PlanDivider()
                PlanRow("2. Higher Timeframe Bias", plan.higherTimeframeBias)
                PlanDivider()
                PlanRow("3. Liquidity Target", plan.liquidityTarget)
                PlanDivider()
                PlanRow("4. Important Order Blocks", plan.importantOrderBlocks)
                PlanDivider()
                PlanRow("5. FVG / IFVG", plan.fvgIfvgSummary)
                PlanDivider()
                PlanRow("6. BOS / CHoCH / MSS", plan.bosChochMssSummary)
                PlanDivider()
                PlanRow("7. Entry Confirmation", plan.entryConfirmation)
                PlanDivider()
                PlanRow("8. Entry Zone", formatRange(plan.entryLow, plan.entryHigh), InstitutionalBlue)
                PlanDivider()
                PlanRow("9. Stop Loss", formatPrice(plan.stopLoss), BearRed)
                PlanDivider()
                PlanRow("10. Take Profit 1", formatPrice(plan.tp1), BullGreen)
                PlanRow("     Take Profit 2", formatPrice(plan.tp2), BullBrightGreen)
                PlanRow("     Take Profit 3", formatPrice(plan.tp3), ElectricCyan)
                PlanDivider()
                PlanRow("11. Risk-to-Reward", plan.riskRewardRatio, BullBrightGreen)
                PlanDivider()
                PlanRow("12. Trade Invalidation", plan.tradeInvalidation, BearRed)
                PlanDivider()
                PlanRow("13. Alternative Scenario", plan.alternativeScenario, WarningAmber)
            }
        }

        if (plan.supportingReasons.isNotEmpty()) {
            item {
                InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                    Text("SUPPORTING CONFLUENCE EVIDENCE", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    plan.supportingReasons.forEach { r ->
                        Text("• $r", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }

        item {
            Text(plan.uncertaintyNote, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            Spacer(Modifier.height(8.dp))
            RiskDisclaimerBanner()
        }
    }
}

@Composable
private fun PlanRow(
    title: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = TextPrimary
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
    }
}

@Composable
private fun PlanDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = NavyBorder.copy(alpha = 0.5f))
}
