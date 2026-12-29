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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.JournalEntryDoc
import com.example.data.model.formatPrice
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BearRed
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.DataUiState

@Composable
fun JournalScreen(
    journalState: DataUiState<List<JournalEntryDoc>>,
    onAddEntry: (JournalEntryDoc) -> Unit,
    onUpdateOutcome: (String, String, Double?, Double?, Double?, String) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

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
                    title = "Trading Journal",
                    subtitle = "Cloud-synced execution log & R-multiple tracker"
                )
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.height(48.dp).testTag("add_journal_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log", fontWeight = FontWeight.Bold)
                }
            }
        }

        when (journalState) {
            is DataUiState.Loading -> {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = ElectricCyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Syncing journal...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = BearRed.copy(alpha = 0.5f)) {
                        Text(journalState.message, style = MaterialTheme.typography.bodySmall, color = BearRed)
                    }
                }
            }
            is DataUiState.Success -> {
                val entries = journalState.data
                val closed = entries.filter { it.status == "WIN" || it.status == "LOSS" || it.status == "BREAKEVEN" }
                val wins = closed.count { it.status == "WIN" }
                val winRate = if (closed.isNotEmpty()) (wins * 100.0) / closed.size else 0.0
                val totalPnl = entries.mapNotNull { it.pnlUsd }.sum()
                val avgR = entries.mapNotNull { it.rMultiple }.takeIf { it.isNotEmpty() }?.average() ?: 0.0

                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricCyan.copy(alpha = 0.4f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            JournalStat("TRADES", "${entries.size}", TextPrimary)
                            JournalStat("WIN RATE", "${String.format("%.0f", winRate)}%", BullBrightGreen)
                            JournalStat("AVG R", "${String.format("%.2f", avgR)}R", ElectricCyan)
                            JournalStat("NET P&L", "$${String.format("%.0f", totalPnl)}", if (totalPnl >= 0) BullBrightGreen else BearRed)
                        }
                    }
                }

                if (entries.isEmpty()) {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Your journal is empty. Log a trade manually or tap 'Journal' from any complete Trade Plan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    items(entries, key = { it.id }) { item ->
                        val statusColor = when (item.status) {
                            "WIN" -> BullBrightGreen
                            "LOSS" -> BearRed
                            "OPEN" -> ElectricCyan
                            else -> WarningAmber
                        }
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${item.symbol} • ${item.direction} • ${item.timeframe}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        "Entry ${formatPrice(item.entryPrice)} | SL ${formatPrice(item.stopLoss)} | TP ${formatPrice(item.takeProfit)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    item.status,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = statusColor
                                )
                                IconButton(onClick = { onDeleteEntry(item.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete journal entry", tint = TextTertiary, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (item.notes.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(item.notes, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.status != "WIN") {
                                    OutlinedButton(
                                        onClick = { onUpdateOutcome(item.id, "WIN", item.takeProfit, item.positionSizeUsd * 0.02, 2.0, item.notes) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Mark Win", color = BullBrightGreen) }
                                }
                                if (item.status != "LOSS") {
                                    OutlinedButton(
                                        onClick = { onUpdateOutcome(item.id, "LOSS", item.stopLoss, -item.positionSizeUsd * 0.01, -1.0, item.notes) },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Mark Loss", color = BearRed) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddJournalDialog(
            onDismiss = { showAddDialog = false },
            onSave = { entry ->
                onAddEntry(entry)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun JournalStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@Composable
private fun AddJournalDialog(
    onDismiss: () -> Unit,
    onSave: (JournalEntryDoc) -> Unit
) {
    var symbol by remember { mutableStateOf("BTCUSDT") }
    var direction by remember { mutableStateOf("LONG") }
    var timeframe by remember { mutableStateOf("15m") }
    var entry by remember { mutableStateOf("") }
    var sl by remember { mutableStateOf("") }
    var tp by remember { mutableStateOf("") }
    var size by remember { mutableStateOf("1000") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Trade Setup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = symbol, onValueChange = { symbol = it.uppercase() }, label = { Text("Symbol") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = direction == "LONG", onClick = { direction = "LONG" }, label = { Text("LONG") })
                    FilterChip(selected = direction == "SHORT", onClick = { direction = "SHORT" }, label = { Text("SHORT") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = entry, onValueChange = { entry = it }, label = { Text("Entry") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sl, onValueChange = { sl = it }, label = { Text("SL") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tp, onValueChange = { tp = it }, label = { Text("TP") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text("Size $") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = timeframe, onValueChange = { timeframe = it }, label = { Text("Timeframe") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Confluence") }, maxLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        JournalEntryDoc(
                            symbol = symbol.trim().ifBlank { "BTCUSDT" },
                            exchange = "BINANCE",
                            timeframe = timeframe.trim().ifBlank { "15m" },
                            direction = direction,
                            status = "PLANNED",
                            entryPrice = entry.toDoubleOrNull() ?: 0.0,
                            stopLoss = sl.toDoubleOrNull() ?: 0.0,
                            takeProfit = tp.toDoubleOrNull() ?: 0.0,
                            positionSizeUsd = size.toDoubleOrNull() ?: 0.0,
                            setupTags = listOf("MANUAL"),
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
