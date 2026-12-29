package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Exchange
import com.example.data.model.PriceAlertDoc
import com.example.data.model.ScannerRow
import com.example.data.model.Timeframe
import com.example.data.model.formatPrice
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignalBadge
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VoidBlack
import com.example.ui.viewmodel.MarketUiState

@Composable
fun MarketScannerScreen(
    state: MarketUiState,
    onRunScan: (Exchange, Timeframe) -> Unit,
    onOpenPair: (ScannerRow) -> Unit,
    onPinAlert: (PriceAlertDoc) -> Unit
) {
    var filterSignal by remember { mutableStateOf("ALL") }
    var filterStrategy by remember { mutableStateOf("ALL") }
    var scanExchange by remember(state.exchange) { mutableStateOf(state.exchange) }
    var scanTf by remember(state.timeframe) { mutableStateOf(state.timeframe) }

    val strategies = listOf("ALL", "SWEEP", "BOS", "CHoCH", "FVG", "OB", "MOMENTUM", "MTF")
    val signalFilters = listOf("ALL", "ACTIONABLE", "STRONG", "BULL", "BEAR")

    val filtered = remember(state.scannerRows, filterSignal, filterStrategy) {
        state.scannerRows.filter { row ->
            val signalOk = when (filterSignal) {
                "ACTIONABLE" -> row.signal.isActionable
                "STRONG" -> row.signal.name.startsWith("STRONG")
                "BULL" -> row.signal.isBullish
                "BEAR" -> row.signal.isBearish
                else -> true
            }
            val stratOk = if (filterStrategy == "ALL") true else {
                row.tags.any { it.contains(filterStrategy, ignoreCase = true) } ||
                    row.primarySetup.contains(filterStrategy, ignoreCase = true)
            }
            signalOk && stratOk
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_scanner_empty_1798532824115)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Market Scanner",
                    subtitle = "${filtered.size} setups across ${scanExchange.displayName} ${scanTf.label}"
                )
                Button(
                    onClick = { onRunScan(scanExchange, scanTf) },
                    enabled = !state.isScanning,
                    modifier = Modifier.height(48.dp).testTag("run_scanner_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack)
                ) {
                    if (state.isScanning) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = VoidBlack, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Exchange & Timeframe Selectors
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Exchange.entries) { ex ->
                    FilterChip(
                        selected = scanExchange == ex,
                        onClick = { scanExchange = ex },
                        label = { Text(ex.displayName) }
                    )
                }
                items(listOf(Timeframe.M5, Timeframe.M15, Timeframe.H1, Timeframe.H4, Timeframe.D1)) { tf ->
                    FilterChip(
                        selected = scanTf == tf,
                        onClick = { scanTf = tf },
                        label = { Text(tf.label) }
                    )
                }
            }
        }

        // Signal Strength & Strategy Filters
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(signalFilters) { f ->
                    FilterChip(
                        selected = filterSignal == f,
                        onClick = { filterSignal = f },
                        label = { Text(f) }
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(strategies) { s ->
                    FilterChip(
                        selected = filterStrategy == s,
                        onClick = { filterStrategy = s },
                        label = { Text(s) }
                    )
                }
            }
        }

        if (filtered.isEmpty() && !state.isScanning) {
            item {
                InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_scanner_empty_1798532824115,
                        contentDescription = "Market radar scanner",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.scannerError ?: "No pairs match the current filter criteria. Tap Scan or relax filters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(filtered, key = { "${it.exchange}_${it.symbol}_${it.timeframe}" }) { row ->
                InstitutionalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPair(row) }
                        .testTag("scanner_row_${row.symbol}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(row.symbol, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${if (row.changePercent24h >= 0) "+" else ""}${String.format("%.2f", row.changePercent24h)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (row.changePercent24h >= 0) BullBrightGreen else BearRed
                                )
                            }
                            Text(
                                text = "$${formatPrice(row.price)} • HTF ${row.htfBias} • R:R ${row.riskReward}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        SignalBadge(signal = row.signal)
                        IconButton(
                            onClick = {
                                onPinAlert(
                                    PriceAlertDoc(
                                        symbol = row.symbol,
                                        exchange = row.exchange.name,
                                        timeframe = row.timeframe.label,
                                        conditionType = row.primarySetup.take(32),
                                        targetPrice = row.price,
                                        note = "${row.signal.label} (${row.confidence}%) setup pinned from scanner",
                                        active = true
                                    )
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Pin alert for ${row.symbol}",
                                tint = ElectricCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (row.tags.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(row.tags.take(5)) { tag ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = NavySurface,
                                    border = BorderStroke(1.dp, NavyBorder)
                                ) {
                                    Text(
                                        tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextTertiary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
