package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.UserSettings
import com.example.data.model.Exchange
import com.example.data.model.PriceAlertDoc
import com.example.data.model.Timeframe
import com.example.data.model.formatPrice
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BearRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.DataUiState

@Composable
fun SettingsScreen(
    userEmail: String,
    settings: UserSettings,
    alertsState: DataUiState<List<PriceAlertDoc>>,
    onExchangeChange: (Exchange) -> Unit,
    onTimeframeChange: (Timeframe) -> Unit,
    onBalanceChange: (Double) -> Unit,
    onRiskChange: (Double) -> Unit,
    onWebSocketChange: (Boolean) -> Unit,
    onToggleAlert: (String, Boolean) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var balText by remember(settings.accountBalanceUsd) { mutableStateOf(settings.accountBalanceUsd.toInt().toString()) }
    var riskText by remember(settings.defaultRiskPercent) { mutableStateOf(settings.defaultRiskPercent.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Settings & Alerts", subtitle = "CART3R.JAILBREAK terminal configuration")
        }

        // Account Card
        item {
            InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                Text("ACCOUNT", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Spacer(Modifier.height(4.dp))
                Text(userEmail.ifBlank { "Signed-in Trader" }, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Cloud history, journal & alerts isolated per UID.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.height(48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, tint = BearRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out", color = BearRed)
                }
            }
        }

        // Market Defaults
        item {
            InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                Text("DEFAULT EXCHANGE", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Exchange.entries) { ex ->
                        FilterChip(
                            selected = settings.defaultExchange == ex,
                            onClick = { onExchangeChange(ex) },
                            label = { Text(ex.displayName) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("DEFAULT TIMEFRAME", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Timeframe.entries) { tf ->
                        FilterChip(
                            selected = settings.defaultTimeframe == tf,
                            onClick = { onTimeframeChange(tf) },
                            label = { Text(tf.label) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live WebSocket Stream (Binance)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("Falls back to REST polling automatically", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(checked = settings.useWebSocket, onCheckedChange = onWebSocketChange)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = balText,
                        onValueChange = {
                            balText = it
                            it.toDoubleOrNull()?.let(onBalanceChange)
                        },
                        label = { Text("Balance ($)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = riskText,
                        onValueChange = {
                            riskText = it
                            it.toDoubleOrNull()?.let(onRiskChange)
                        },
                        label = { Text("Default Risk (%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Pinned Scanner Alerts
        item {
            Text("PINNED ALERTS", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
        }
        when (alertsState) {
            is DataUiState.Success -> {
                if (alertsState.data.isEmpty()) {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No pinned alerts yet. Tap the bell icon in Market Scanner to pin setups.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                } else {
                    items(alertsState.data, key = { it.id }) { alert ->
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${alert.symbol} • ${alert.timeframe} • ${alert.conditionType}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(
                                        "${alert.exchange} • ${formatPrice(alert.targetPrice)} • ${alert.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Switch(
                                    checked = alert.active,
                                    onCheckedChange = { onToggleAlert(alert.id, it) }
                                )
                                IconButton(onClick = { onDeleteAlert(alert.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete alert", tint = TextTertiary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = BearRed.copy(alpha = 0.5f)) {
                        Text(alertsState.message, style = MaterialTheme.typography.bodySmall, color = BearRed)
                    }
                }
            }
            is DataUiState.Loading -> {
                item { Text("Loading alerts...", style = MaterialTheme.typography.bodySmall, color = TextSecondary) }
            }
        }

        item {
            RiskDisclaimerBanner(
                text = "CART3R AI separates image-based Gemini estimates from live exchange OHLCV calculations. Trading involves substantial risk of loss."
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
