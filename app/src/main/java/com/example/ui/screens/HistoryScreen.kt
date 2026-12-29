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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.model.SavedAnalysisDoc
import com.example.data.model.formatPrice
import com.example.data.model.formatRange
import com.example.ui.components.InstitutionalCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SignalBadge
import com.example.ui.theme.BearRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.DataUiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HistoryScreen(
    analysesState: DataUiState<List<SavedAnalysisDoc>>,
    onDeleteAnalysis: (String) -> Unit
) {
    var sourceFilter by remember { mutableStateOf("ALL") }
    val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Analysis History",
                subtitle = "Cloud-synced AI screenshot & live market evaluations"
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ALL", "LIVE", "IMAGE")) { f ->
                    FilterChip(
                        selected = sourceFilter == f,
                        onClick = { sourceFilter = f },
                        label = { Text(f) }
                    )
                }
            }
        }

        when (analysesState) {
            is DataUiState.Loading -> {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = ElectricCyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Loading cloud archive...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = BearRed.copy(alpha = 0.5f)) {
                        Text(analysesState.message, style = MaterialTheme.typography.bodySmall, color = BearRed)
                    }
                }
            }
            is DataUiState.Success -> {
                val filtered = analysesState.data.filter {
                    sourceFilter == "ALL" || it.sourceType.equals(sourceFilter, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "No saved analyses match this filter yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { doc ->
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${doc.symbol} • ${doc.timeframe} • ${doc.sourceType}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${doc.exchange} • ${doc.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Syncing..."} • ${doc.confidence}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextTertiary
                                    )
                                }
                                SignalBadge(signal = doc.toSignalState())
                                IconButton(onClick = { onDeleteAnalysis(doc.id) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete analysis",
                                        tint = TextTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(doc.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Entry: ${formatRange(doc.entryLow, doc.entryHigh)}  |  SL: ${formatPrice(doc.stopLoss)}  |  TP2: ${formatPrice(doc.tp2)}  |  R:R ${doc.riskReward}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            if (doc.uncertaintyNote.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(doc.uncertaintyNote, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                            }
                        }
                    }
                }
            }
        }
    }
}
