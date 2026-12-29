package com.example.domain.analysis

import com.example.data.model.AnnotationType
import com.example.data.model.Candle
import com.example.data.model.ChartAnnotation
import com.example.data.model.CompleteTradePlan
import com.example.data.model.Exchange
import com.example.data.model.MtfAlignmentItem
import com.example.data.model.SignalState
import com.example.data.model.Timeframe
import com.example.data.model.formatPrice
import kotlin.math.abs

object ConfluenceEngine {

    fun evaluate(
        symbol: String,
        exchange: Exchange,
        timeframe: Timeframe,
        candles: List<Candle>,
        mtfCandles: Map<Timeframe, List<Candle>> = emptyMap(),
        fetchedAtMs: Long = System.currentTimeMillis()
    ): CompleteTradePlan {
        val indicators = TechnicalIndicators.calculate(candles)
        val structure = IctSmcAnalyzer.analyze(candles, indicators.atr14)
        val price = candles.lastOrNull()?.close ?: 0.0
        val atr = (indicators.atr14 ?: (price * 0.008)).coerceAtLeast(price * 0.001)

        // Multi-timeframe alignment
        val mtfItems = buildMtfItems(timeframe, candles, mtfCandles)
        val htfBias = mtfItems.firstOrNull { it.role == "HTF BIAS" }?.bias ?: structure.swingTrend

        var bullScore = 0
        var bearScore = 0
        var ictScore = 0
        var smcScore = 0
        var paScore = 0
        var indScore = 0
        val reasons = mutableListOf<String>()
        val tags = mutableListOf<String>()

        // 1. ICT Pillar (max 30)
        if (structure.liquiditySweeps.any { it.contains("SSL", true) }) {
            bullScore += 12; ictScore += 12
            reasons.add("ICT: Sell-side liquidity (SSL) sweep detected")
            tags.add("SSL SWEEP")
        }
        if (structure.liquiditySweeps.any { it.contains("BSL", true) }) {
            bearScore += 12; ictScore += 12
            reasons.add("ICT: Buy-side liquidity (BSL) sweep detected")
            tags.add("BSL SWEEP")
        }
        if (structure.fvgList.any { it.startsWith("Bullish") }) {
            bullScore += 8; ictScore += 8; tags.add("BULL FVG")
        }
        if (structure.fvgList.any { it.startsWith("Bearish") }) {
            bearScore += 8; ictScore += 8; tags.add("BEAR FVG")
        }
        if (structure.premiumDiscountZone.startsWith("DISCOUNT")) {
            bullScore += 6; ictScore += 6
            reasons.add("ICT: Price in ${structure.premiumDiscountZone}")
            tags.add("DISCOUNT")
        } else if (structure.premiumDiscountZone.startsWith("PREMIUM")) {
            bearScore += 6; ictScore += 6
            reasons.add("ICT: Price in ${structure.premiumDiscountZone}")
            tags.add("PREMIUM")
        }
        if (structure.displacementDetected) {
            ictScore += 4
            if (candles.lastOrNull()?.isBullish == true) bullScore += 4 else bearScore += 4
            tags.add("DISPLACEMENT")
        }

        // 2. SMC Pillar (max 30)
        if (structure.swingTrend == "BULLISH") {
            bullScore += 10; smcScore += 10
            reasons.add("SMC: Bullish swing market structure")
        } else if (structure.swingTrend == "BEARISH") {
            bearScore += 10; smcScore += 10
            reasons.add("SMC: Bearish swing market structure")
        }
        if (structure.lastBos?.contains("Bullish") == true || structure.lastChoch?.contains("Bullish") == true) {
            bullScore += 10; smcScore += 10
            reasons.add("SMC: ${structure.lastChoch ?: structure.lastBos}")
            tags.add(if (structure.lastChoch != null) "CHoCH" else "BOS")
        } else if (structure.lastBos?.contains("Bearish") == true || structure.lastChoch?.contains("Bearish") == true) {
            bearScore += 10; smcScore += 10
            reasons.add("SMC: ${structure.lastChoch ?: structure.lastBos}")
            tags.add(if (structure.lastChoch != null) "CHoCH" else "BOS")
        }
        if (structure.orderBlocks.any { it.startsWith("Bullish") }) {
            bullScore += 6; smcScore += 6; tags.add("BULL OB")
        }
        if (structure.orderBlocks.any { it.startsWith("Bearish") }) {
            bearScore += 6; smcScore += 6; tags.add("BEAR OB")
        }
        if (htfBias == "BULLISH") {
            bullScore += 6; smcScore += 4; tags.add("MTF BULL")
        } else if (htfBias == "BEARISH") {
            bearScore += 6; smcScore += 4; tags.add("MTF BEAR")
        }

        // 3. Price Action Pillar (max 18)
        structure.priceActionPatterns.forEach { p ->
            when {
                p.contains("Bullish") -> {
                    bullScore += 7; paScore += 7
                    reasons.add("PA: $p")
                    if (p.contains("Momentum")) tags.add("MOMENTUM")
                }
                p.contains("Bearish") -> {
                    bearScore += 7; paScore += 7
                    reasons.add("PA: $p")
                    if (p.contains("Momentum")) tags.add("MOMENTUM")
                }
            }
        }
        if (structure.supportLevel != null && abs(price - structure.supportLevel) <= atr * 1.1) {
            bullScore += 5; paScore += 5
            reasons.add("PA: Testing structural support near ${formatPrice(structure.supportLevel)}")
        }
        if (structure.resistanceLevel != null && abs(price - structure.resistanceLevel) <= atr * 1.1) {
            bearScore += 5; paScore += 5
            reasons.add("PA: Testing structural resistance near ${formatPrice(structure.resistanceLevel)}")
        }

        // 4. Technical Indicators Pillar (max 22)
        val e9 = indicators.ema9
        val e21 = indicators.ema21
        val e50 = indicators.ema50
        val e200 = indicators.ema200
        if (e9 != null && e21 != null && e50 != null) {
            if (e9 > e21 && e21 > e50) {
                bullScore += 8; indScore += 8
                reasons.add("Indicators: Bullish EMA stack (9 > 21 > 50)")
            } else if (e9 < e21 && e21 < e50) {
                bearScore += 8; indScore += 8
                reasons.add("Indicators: Bearish EMA stack (9 < 21 < 50)")
            }
        }
        if (e200 != null) {
            if (price > e200) bullScore += 3 else bearScore += 3
        }
        indicators.rsi14?.let { rsi ->
            when {
                rsi in 42.0..66.0 && bullScore > bearScore -> {
                    bullScore += 5; indScore += 5
                    reasons.add("Indicators: RSI(14) at ${String.format("%.1f", rsi)} supports bullish momentum")
                }
                rsi in 34.0..58.0 && bearScore > bullScore -> {
                    bearScore += 5; indScore += 5
                    reasons.add("Indicators: RSI(14) at ${String.format("%.1f", rsi)} supports bearish pressure")
                }
                rsi < 30.0 -> {
                    bullScore += 5; indScore += 5
                    reasons.add("Indicators: RSI(14) oversold (${String.format("%.1f", rsi)})")
                }
                rsi > 70.0 -> {
                    bearScore += 5; indScore += 5
                    reasons.add("Indicators: RSI(14) overbought (${String.format("%.1f", rsi)})")
                }
            }
        }
        indicators.macdHistogram?.let { h ->
            if (h > 0) {
                bullScore += 4; indScore += 4
            } else if (h < 0) {
                bearScore += 4; indScore += 4
            }
        }
        indicators.vwap?.let { vwap ->
            if (price > vwap) bullScore += 2 else bearScore += 2
        }
        indicators.volumeRatio?.let { vr ->
            if (vr >= 1.25) {
                indScore += 2
                reasons.add("Indicators: Above-average volume (${String.format("%.2f", vr)}x)")
            }
        }

        val edge = abs(bullScore - bearScore)
        val rawWinner = maxOf(bullScore, bearScore)
        val confidence = ((rawWinner * 0.72 + edge * 0.65)).toInt().coerceIn(22, 94)

        val pillarsConfirmed = listOf(ictScore >= 6, smcScore >= 6, paScore >= 5, indScore >= 6).count { it }

        val signal = when {
            candles.size < 40 -> SignalState.WAIT
            pillarsConfirmed < 2 || edge < 10 -> SignalState.WAIT
            bullScore > bearScore && confidence >= 74 && htfBias != "BEARISH" -> SignalState.STRONG_BUY
            bullScore > bearScore && confidence >= 55 -> SignalState.BUY
            bearScore > bullScore && confidence >= 74 && htfBias != "BULLISH" -> SignalState.STRONG_SELL
            bearScore > bullScore && confidence >= 55 -> SignalState.SELL
            else -> SignalState.WAIT
        }

        val isLong = bullScore >= bearScore
        val entryLow: Double?
        val entryHigh: Double?
        val stopLoss: Double?
        val tp1: Double?
        val tp2: Double?
        val tp3: Double?
        val rrString: String
        val tradeAnnotations = structure.annotations.toMutableList()

        if (signal.isActionable && price > 0.0) {
            if (isLong) {
                entryHigh = price
                entryLow = (price - atr * 0.45).coerceAtLeast(price * 0.5)
                val structuralSl = structure.protectedLow?.takeIf { it < entryLow && (entryLow - it) < atr * 4.5 }
                stopLoss = structuralSl?.let { it - atr * 0.25 } ?: (entryLow - atr * 1.4)
                val risk = (entryHigh - stopLoss).coerceAtLeast(atr * 0.5)
                tp1 = entryHigh + risk * 1.5
                tp2 = structure.bslTarget?.takeIf { it > tp1 } ?: (entryHigh + risk * 2.4)
                tp3 = entryHigh + risk * 3.5
                rrString = "1:${String.format("%.1f", (tp2 - entryHigh) / risk)}"
            } else {
                entryLow = price
                entryHigh = price + atr * 0.45
                val structuralSl = structure.protectedHigh?.takeIf { it > entryHigh && (it - entryHigh) < atr * 4.5 }
                stopLoss = structuralSl?.let { it + atr * 0.25 } ?: (entryHigh + atr * 1.4)
                val risk = (stopLoss - entryLow).coerceAtLeast(atr * 0.5)
                tp1 = (entryLow - risk * 1.5).coerceAtLeast(price * 0.05)
                tp2 = structure.sslTarget?.takeIf { it < tp1 && it > 0 } ?: (entryLow - risk * 2.4).coerceAtLeast(price * 0.05)
                tp3 = (entryLow - risk * 3.5).coerceAtLeast(price * 0.05)
                rrString = "1:${String.format("%.1f", (entryLow - tp2) / risk)}"
            }

            tradeAnnotations.add(
                ChartAnnotation(AnnotationType.ENTRY_ZONE, "ENTRY", entryLow, entryHigh)
            )
            tradeAnnotations.add(
                ChartAnnotation(AnnotationType.STOP_LOSS, "SL ${formatPrice(stopLoss)}", stopLoss)
            )
            tradeAnnotations.add(
                ChartAnnotation(AnnotationType.TP1, "TP1 ${formatPrice(tp1)}", tp1)
            )
            tradeAnnotations.add(
                ChartAnnotation(AnnotationType.TP2, "TP2 ${formatPrice(tp2)}", tp2)
            )
            tradeAnnotations.add(
                ChartAnnotation(AnnotationType.TP3, "TP3 ${formatPrice(tp3)}", tp3)
            )
        } else {
            entryLow = null; entryHigh = null; stopLoss = null
            tp1 = null; tp2 = null; tp3 = null
            rrString = "WAIT"
        }

        val directionLabel = when {
            signal.isBullish -> "LONG (Bullish Confluence)"
            signal.isBearish -> "SHORT (Bearish Confluence)"
            else -> "WAIT — Mixed / Insufficient Confluence"
        }

        val invalidation = when {
            stopLoss != null && isLong ->
                "Candle close below ${formatPrice(stopLoss)} invalidates bullish structure."
            stopLoss != null && !isLong ->
                "Candle close above ${formatPrice(stopLoss)} invalidates bearish structure."
            else -> "Wait for decisive BOS/MSS outside active range before defining risk."
        }

        val altScenario = if (isLong) {
            "If price loses ${formatPrice(structure.protectedLow ?: (price - atr * 1.5))}, expect a sweep toward SSL ${formatPrice(structure.sslTarget)}."
        } else {
            "If price reclaims ${formatPrice(structure.protectedHigh ?: (price + atr * 1.5))}, expect expansion toward BSL ${formatPrice(structure.bslTarget)}."
        }

        val liqTarget = if (isLong) {
            "BSL ${formatPrice(structure.bslTarget)} / Equal Highs ${formatPrice(structure.equalHighsLevel)}"
        } else {
            "SSL ${formatPrice(structure.sslTarget)} / Equal Lows ${formatPrice(structure.equalLowsLevel)}"
        }

        return CompleteTradePlan(
            symbol = symbol.uppercase(),
            exchange = exchange.name,
            sourceType = "LIVE",
            timeframe = timeframe.label,
            signal = signal,
            currentPrice = price,
            entryLow = entryLow,
            entryHigh = entryHigh,
            stopLoss = stopLoss,
            tp1 = tp1,
            tp2 = tp2,
            tp3 = tp3,
            riskRewardRatio = rrString,
            confidenceScore = confidence,
            confidenceBreakdown = mapOf(
                "ICT" to ictScore.coerceAtMost(30),
                "SMC" to smcScore.coerceAtMost(30),
                "Price Action" to paScore.coerceAtMost(18),
                "Indicators" to indScore.coerceAtMost(22)
            ),
            marketDirection = directionLabel,
            higherTimeframeBias = "$htfBias (${structure.sessionKillZone})",
            liquidityTarget = liqTarget,
            importantOrderBlocks = structure.orderBlocks.ifEmpty { listOf("No unmitigated OB in lookback") }.joinToString(" • "),
            fvgIfvgSummary = (structure.fvgList + structure.ifvgList).ifEmpty { listOf("No fresh FVG/IFVG active") }.joinToString(" • "),
            bosChochMssSummary = listOfNotNull(structure.lastBos, structure.lastChoch, structure.lastMss)
                .ifEmpty { listOf("No fresh structural break in active swing") }.joinToString(" • "),
            entryConfirmation = if (signal.isActionable) {
                "$pillarsConfirmed/4 pillars aligned with ${structure.internalTrend} internal flow. Confirm LTF displacement before execution."
            } else {
                "Only $pillarsConfirmed/4 pillars aligned (edge $edge pts). Stand aside until liquidity sweep + MSS confirm."
            },
            tradeInvalidation = invalidation,
            alternativeScenario = altScenario,
            supportingReasons = reasons.ifEmpty {
                listOf("Structure is neutral/consolidating — waiting for displacement and clear BOS/CHoCH.")
            },
            strategyTags = tags.distinct().take(10),
            uncertaintyNote = "Computed from ${candles.size} live ${exchange.displayName} ${timeframe.label} OHLCV candles. Probabilistic analysis only — never guaranteed profit.",
            timestampMs = fetchedAtMs,
            structure = structure.copy(annotations = tradeAnnotations),
            indicators = indicators,
            mtfItems = mtfItems
        )
    }

    private fun buildMtfItems(
        activeTf: Timeframe,
        activeCandles: List<Candle>,
        mtfCandles: Map<Timeframe, List<Candle>>
    ): List<MtfAlignmentItem> {
        val htf = when (activeTf) {
            Timeframe.M1, Timeframe.M3, Timeframe.M5 -> Timeframe.H1
            Timeframe.M15, Timeframe.M30 -> Timeframe.H4
            Timeframe.H1, Timeframe.H4 -> Timeframe.D1
            Timeframe.D1, Timeframe.W1 -> Timeframe.W1
        }
        val itf = when (activeTf) {
            Timeframe.M1, Timeframe.M3, Timeframe.M5 -> Timeframe.M15
            Timeframe.M15, Timeframe.M30 -> Timeframe.H1
            Timeframe.H1 -> Timeframe.H4
            else -> activeTf
        }
        val ltf = activeTf
        val result = mutableListOf<MtfAlignmentItem>()
        listOf(htf to "HTF BIAS", itf to "STRUCTURE", ltf to "ENTRY LTF").forEach { (tf, role) ->
            val series = if (tf == activeTf) activeCandles else mtfCandles[tf]
            if (!series.isNullOrEmpty()) {
                val ind = TechnicalIndicators.calculate(series)
                val st = IctSmcAnalyzer.analyze(series, ind.atr14)
                val emaState = when {
                    ind.ema9 != null && ind.ema21 != null && ind.ema9 > ind.ema21 -> "BULL"
                    ind.ema9 != null && ind.ema21 != null && ind.ema9 < ind.ema21 -> "BEAR"
                    else -> "FLAT"
                }
                result.add(
                    MtfAlignmentItem(
                        timeframe = tf,
                        role = role,
                        bias = st.swingTrend,
                        structure = st.lastChoch ?: st.lastBos ?: st.internalTrend,
                        rsi = ind.rsi14,
                        emaAlignment = emaState
                    )
                )
            }
        }
        return result
    }
}
