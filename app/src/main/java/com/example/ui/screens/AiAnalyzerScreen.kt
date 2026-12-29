package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CompleteTradePlan
import com.example.data.model.formatPrice
import com.example.data.model.formatRange
import com.example.ui.components.ConfluenceMeter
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
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AiAnalysisState
import com.example.ui.viewmodel.AiAnalyzerUiState
import com.example.ui.viewmodel.MarketUiState

@Composable
fun AiAnalyzerScreen(
    aiState: AiAnalyzerUiState,
    marketState: MarketUiState,
    onImagePicked: (android.content.Context, android.net.Uri) -> Unit,
    onClearImage: () -> Unit,
    onSymbolHintChange: (String) -> Unit,
    onTimeframeHintChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onRunScreenshotAnalysis: () -> Unit,
    onRunLiveBriefing: (CompleteTradePlan) -> Unit,
    onSavePlan: (CompleteTradePlan) -> Unit,
    onOpenFullTradePlan: (CompleteTradePlan) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImagePicked(context, uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Chart Analyzer",
                subtitle = "Dual engine: Screenshot Vision (Gemini) + Live OHLCV Synthesis"
            )
            Spacer(Modifier.height(10.dp))
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = NavySurface,
                contentColor = ElectricCyan
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Screenshot AI") },
                    modifier = Modifier.testTag("tab_screenshot_ai")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Live Market AI") },
                    modifier = Modifier.testTag("tab_live_ai")
                )
            }
        }

        if (selectedTab == 0) {
            // Upload Card
            item {
                InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                    if (aiState.selectedBitmap != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(VoidBlack)
                        ) {
                            Image(
                                bitmap = aiState.selectedBitmap.asImageBitmap(),
                                contentDescription = "Uploaded trading chart screenshot",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = onClearImage,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .background(VoidBlack.copy(alpha = 0.7f), RoundedCornerShape(50))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove screenshot",
                                    tint = TextPrimary
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NavySurfaceHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Upload TradingView or Exchange Screenshot",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Zero-permission Photo Picker • ICT / SMC / PA Vision",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pick_chart_image_button"),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp), tint = ElectricCyan)
                            Spacer(Modifier.width(6.dp))
                            Text(if (aiState.selectedBitmap == null) "Select Chart" else "Change", color = ElectricCyan)
                        }
                        Button(
                            onClick = onRunScreenshotAnalysis,
                            enabled = aiState.selectedBitmap != null && aiState.analysisState !is AiAnalysisState.Loading,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("analyze_screenshot_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack)
                        ) {
                            if (aiState.analysisState is AiAnalysisState.Loading) {
                                CircularProgressIndicator(Modifier.size(18.dp), color = VoidBlack, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Analyze", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = aiState.symbolHint,
                            onValueChange = onSymbolHintChange,
                            label = { Text("Symbol (optional)") },
                            placeholder = { Text("BTCUSDT") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("ai_symbol_hint_input")
                        )
                        OutlinedTextField(
                            value = aiState.timeframeHint,
                            onValueChange = onTimeframeHintChange,
                            label = { Text("Timeframe") },
                            placeholder = { Text("15m / 1H") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("ai_timeframe_hint_input")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = aiState.userNotes,
                        onValueChange = onNotesChange,
                        label = { Text("Bias or Context Notes (optional)") },
                        placeholder = { Text("e.g. Check London low sweep + H1 OB") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Screenshot Analysis Result
            when (val res = aiState.analysisState) {
                is AiAnalysisState.Loading -> {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(22.dp), color = ElectricCyan, strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Analyzing chart structure with Gemini...", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text("Mapping BOS/CHoCH, FVG, Order Blocks, Liquidity & Indicators", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
                is AiAnalysisState.Error -> {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = BearRed.copy(alpha = 0.6f)) {
                            Text("Analysis Error", style = MaterialTheme.typography.titleSmall, color = BearRed)
                            Spacer(Modifier.height(4.dp))
                            Text(res.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                is AiAnalysisState.Success -> {
                    val plan = res.plan
                    if (plan.needsUserInput) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = WarningAmber.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WarningAmber)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Missing chart info detected: ${plan.missingFields.ifEmpty { listOf("symbol", "timeframe") }.joinToString(", ")}. Enter them above and re-run for sharper analysis.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarningAmber
                                    )
                                }
                            }
                        }
                    }
                    item {
                        AnalysisResultCard(
                            plan = plan,
                            onSave = { onSavePlan(plan) },
                            onOpenPlan = { onOpenFullTradePlan(plan) }
                        )
                    }
                }
                else -> {}
            }
        } else {
            // Live Market AI Synthesis Tab
            item {
                val activePlan = marketState.activePlan
                InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                    if (activePlan == null) {
                        Text(
                            text = "No live OHLCV data loaded yet. Open Live Charts to connect to Binance, Bybit, or MEXC.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${activePlan.symbol} • ${activePlan.timeframe} (${activePlan.exchange})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Live Price: $${formatPrice(activePlan.currentPrice)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricCyan
                                )
                            }
                            SignalBadge(signal = activePlan.signal)
                        }
                        Spacer(Modifier.height(10.dp))
                        ConfluenceMeter(activePlan.confidenceScore, activePlan.confidenceBreakdown)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onRunLiveBriefing(activePlan) },
                            enabled = aiState.liveBriefingState !is AiAnalysisState.Loading,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_live_ai_briefing_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate Gemini Briefing from Live Data", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            when (val brief = aiState.liveBriefingState) {
                is AiAnalysisState.Loading -> {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = ElectricCyan, strokeWidth = 2.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("Streaming institutional briefing...", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                        }
                    }
                }
                is AiAnalysisState.StreamingNarrative -> {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = ElectricCyan.copy(alpha = 0.45f)) {
                            Text("LIVE AI BRIEFING", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Spacer(Modifier.height(6.dp))
                            Text(brief.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
                is AiAnalysisState.Success -> {
                    if (!brief.narrative.isNullOrBlank()) {
                        item {
                            InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = BullBrightGreen.copy(alpha = 0.45f)) {
                                Text("AI BRIEFING COMPLETE (LIVE DATA)", style = MaterialTheme.typography.labelSmall, color = BullBrightGreen)
                                Spacer(Modifier.height(6.dp))
                                Text(brief.narrative, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                        }
                    }
                }
                is AiAnalysisState.Error -> {
                    item {
                        InstitutionalCard(modifier = Modifier.fillMaxWidth(), borderColor = BearRed.copy(alpha = 0.6f)) {
                            Text(brief.message, style = MaterialTheme.typography.bodySmall, color = BearRed)
                        }
                    }
                }
                else -> {}
            }
        }

        item {
            RiskDisclaimerBanner()
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AnalysisResultCard(
    plan: CompleteTradePlan,
    onSave: () -> Unit,
    onOpenPlan: () -> Unit
) {
    InstitutionalCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = ElectricCyan.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${plan.symbol} • ${plan.timeframe} • ${plan.sourceType}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                Text(
                    text = plan.marketDirection,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            SignalBadge(signal = plan.signal)
        }
        Spacer(Modifier.height(10.dp))
        ConfluenceMeter(plan.confidenceScore, plan.confidenceBreakdown)
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("ENTRY ZONE", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                Text(formatRange(plan.entryLow, plan.entryHigh), style = MaterialTheme.typography.labelMedium, color = InstitutionalBlue)
            }
            Column {
                Text("STOP LOSS", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                Text(formatPrice(plan.stopLoss), style = MaterialTheme.typography.labelMedium, color = BearRed)
            }
            Column {
                Text("R:R", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                Text(plan.riskRewardRatio, style = MaterialTheme.typography.labelMedium, color = BullBrightGreen)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("KEY REASONS", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Spacer(Modifier.height(4.dp))
        plan.supportingReasons.take(5).forEach { reason ->
            Text("• $reason", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.height(8.dp))
        Text(plan.uncertaintyNote, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onSave,
                modifier = Modifier.weight(1f).height(48.dp).testTag("save_ai_analysis_button")
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save History")
            }
            Button(
                onClick = onOpenPlan,
                modifier = Modifier.weight(1f).height(48.dp).testTag("open_ai_trade_plan_button"),
                colors = ButtonDefaults.buttonColors(containerColor = InstitutionalBlue, contentColor = TextPrimary)
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Full Plan")
            }
        }
    }
}
