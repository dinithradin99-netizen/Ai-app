package com.example.domain.analysis

import com.example.data.model.AnnotationType
import com.example.data.model.Candle
import com.example.data.model.ChartAnnotation
import com.example.data.model.StructureSummary
import com.example.data.model.formatPrice
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

data class SwingPoint(
    val index: Int,
    val price: Double,
    val isHigh: Boolean
)

object IctSmcAnalyzer {

    fun analyze(candles: List<Candle>, atr: Double?): StructureSummary {
        if (candles.size < 30) {
            return StructureSummary(
                swingTrend = "NEUTRAL",
                internalTrend = "NEUTRAL",
                lastBos = null,
                lastChoch = null,
                lastMss = null,
                equalHighsLevel = null,
                equalLowsLevel = null,
                bslTarget = null,
                sslTarget = null,
                liquiditySweeps = emptyList(),
                orderBlocks = emptyList(),
                breakerOrMitigation = emptyList(),
                fvgList = emptyList(),
                ifvgList = emptyList(),
                inducementNote = "Insufficient candles for structure mapping.",
                displacementDetected = false,
                premiumDiscountZone = "EQUILIBRIUM",
                sessionKillZone = currentKillZone(),
                protectedHigh = null,
                protectedLow = null,
                supportLevel = null,
                resistanceLevel = null,
                priceActionPatterns = emptyList(),
                annotations = emptyList()
            )
        }

        val lastClose = candles.last().close
        val safeAtr = (atr ?: (lastClose * 0.005)).coerceAtLeast(1e-8)
        val swings = detectSwings(candles, lookback = 3)
        val swingHighs = swings.filter { it.isHigh }
        val swingLows = swings.filter { !it.isHigh }

        val internalSwings = detectSwings(candles.takeLast(60), lookback = 2)
        val internalTrend = evaluateTrend(
            internalSwings.filter { it.isHigh },
            internalSwings.filter { !it.isHigh }
        )
        val swingTrend = evaluateTrend(swingHighs, swingLows)

        val annotations = mutableListOf<ChartAnnotation>()

        // BOS / CHoCH / MSS detection
        val prevHigh = swingHighs.dropLast(1).lastOrNull()
        val lastHigh = swingHighs.lastOrNull()
        val prevLow = swingLows.dropLast(1).lastOrNull()
        val lastLow = swingLows.lastOrNull()

        var lastBos: String? = null
        var lastChoch: String? = null
        var lastMss: String? = null

        val recentHighClose = candles.takeLast(12).maxOf { it.close }
        val recentLowClose = candles.takeLast(12).minOf { it.close }

        if (lastHigh != null && lastClose > lastHigh.price) {
            if (swingTrend == "BEARISH") {
                lastChoch = "Bullish CHoCH above ${formatPrice(lastHigh.price)}"
                lastMss = "Bullish MSS confirmed (${formatPrice(lastHigh.price)})"
            } else {
                lastBos = "Bullish BOS above ${formatPrice(lastHigh.price)}"
            }
        } else if (lastLow != null && lastClose < lastLow.price) {
            if (swingTrend == "BULLISH") {
                lastChoch = "Bearish CHoCH below ${formatPrice(lastLow.price)}"
                lastMss = "Bearish MSS confirmed (${formatPrice(lastLow.price)})"
            } else {
                lastBos = "Bearish BOS below ${formatPrice(lastLow.price)}"
            }
        } else if (prevHigh != null && recentHighClose > prevHigh.price) {
            lastBos = "Prior Bullish BOS at ${formatPrice(prevHigh.price)}"
        } else if (prevLow != null && recentLowClose < prevLow.price) {
            lastBos = "Prior Bearish BOS at ${formatPrice(prevLow.price)}"
        }

        // Equal Highs / Equal Lows & Liquidity Pools (BSL / SSL)
        val eqTolerance = safeAtr * 0.35
        val eqHigh = findEqualLevel(swingHighs, eqTolerance)
        val eqLow = findEqualLevel(swingLows, eqTolerance)

        val bslTarget = swingHighs.filter { it.price > lastClose }.minByOrNull { it.price }?.price
            ?: swingHighs.maxByOrNull { it.price }?.price
        val sslTarget = swingLows.filter { it.price < lastClose }.maxByOrNull { it.price }?.price
            ?: swingLows.minByOrNull { it.price }?.price

        if (bslTarget != null) {
            annotations.add(
                ChartAnnotation(
                    type = AnnotationType.LIQUIDITY,
                    label = "BSL ${formatPrice(bslTarget)}",
                    priceLow = bslTarget
                )
            )
        }
        if (sslTarget != null) {
            annotations.add(
                ChartAnnotation(
                    type = AnnotationType.LIQUIDITY,
                    label = "SSL ${formatPrice(sslTarget)}",
                    priceLow = sslTarget
                )
            )
        }

        // Liquidity Sweeps (last 10 candles wicking above/below prior swing & closing back inside)
        val sweeps = mutableListOf<String>()
        val recentSlice = candles.takeLast(12)
        if (lastHigh != null) {
            val swept = recentSlice.any { it.high > lastHigh.price && it.close < lastHigh.price }
            if (swept) sweeps.add("BSL Sweep at ${formatPrice(lastHigh.price)} (Bearish rejection)")
        }
        if (lastLow != null) {
            val swept = recentSlice.any { it.low < lastLow.price && it.close > lastLow.price }
            if (swept) sweeps.add("SSL Sweep at ${formatPrice(lastLow.price)} (Bullish rejection)")
        }

        // Fair Value Gaps (FVG) & Inverse FVGs (IFVG)
        val fvgList = mutableListOf<String>()
        val ifvgList = mutableListOf<String>()
        val startIdx = (candles.size - 70).coerceAtLeast(2)
        var addedFvgCount = 0
        for (i in candles.size - 2 downTo startIdx) {
            val c0 = candles[i - 2]
            val c1 = candles[i - 1]
            val c2 = candles[i]
            // Bullish FVG: c2.low > c0.high
            if (c2.low > c0.high && (c2.low - c0.high) > safeAtr * 0.15) {
                val mitigated = candles.subList(i + 1, candles.size).any { it.low <= c0.high }
                val inverted = candles.subList(i + 1, candles.size).any { it.close < c0.high }
                if (inverted) {
                    if (ifvgList.size < 2) {
                        ifvgList.add("Bearish IFVG ${formatPrice(c0.high)}–${formatPrice(c2.low)}")
                    }
                } else if (!mitigated && fvgList.size < 4) {
                    fvgList.add("Bullish FVG ${formatPrice(c0.high)}–${formatPrice(c2.low)}")
                    if (addedFvgCount < 2) {
                        annotations.add(
                            ChartAnnotation(
                                type = AnnotationType.FVG,
                                label = "Bull FVG",
                                priceLow = c0.high,
                                priceHigh = c2.low,
                                startIndex = i - 1
                            )
                        )
                        addedFvgCount++
                    }
                }
            }
            // Bearish FVG: c2.high < c0.low
            if (c2.high < c0.low && (c0.low - c2.high) > safeAtr * 0.15) {
                val mitigated = candles.subList(i + 1, candles.size).any { it.high >= c0.low }
                val inverted = candles.subList(i + 1, candles.size).any { it.close > c0.low }
                if (inverted) {
                    if (ifvgList.size < 2) {
                        ifvgList.add("Bullish IFVG ${formatPrice(c2.high)}–${formatPrice(c0.low)}")
                    }
                } else if (!mitigated && fvgList.size < 4) {
                    fvgList.add("Bearish FVG ${formatPrice(c2.high)}–${formatPrice(c0.low)}")
                    if (addedFvgCount < 2) {
                        annotations.add(
                            ChartAnnotation(
                                type = AnnotationType.FVG,
                                label = "Bear FVG",
                                priceLow = c2.high,
                                priceHigh = c0.low,
                                startIndex = i - 1
                            )
                        )
                        addedFvgCount++
                    }
                }
            }
            if (fvgList.size >= 4 && ifvgList.size >= 2) break
        }

        // Order Blocks & Breaker/Mitigation detection
        val orderBlocks = mutableListOf<String>()
        val breakers = mutableListOf<String>()
        var bullObAdded = false
        var bearObAdded = false
        for (i in candles.size - 4 downTo (candles.size - 80).coerceAtLeast(1)) {
            val ob = candles[i]
            val disp = candles[i + 1]
            val disp2 = candles[i + 2]
            val impulseUp = (disp2.close - ob.low) > safeAtr * 1.4 && disp.isBullish
            val impulseDown = (ob.high - disp2.close) > safeAtr * 1.4 && !disp.isBullish

            if (!ob.isBullish && impulseUp) {
                val brokenDown = candles.subList(i + 2, candles.size).any { it.close < ob.low }
                if (brokenDown) {
                    if (breakers.size < 2) {
                        breakers.add("Bearish Breaker ${formatPrice(ob.low)}–${formatPrice(ob.high)}")
                    }
                } else if (!bullObAdded) {
                    orderBlocks.add("Bullish OB ${formatPrice(ob.low)}–${formatPrice(ob.high)}")
                    annotations.add(
                        ChartAnnotation(
                            type = AnnotationType.BULLISH_OB,
                            label = "Bull OB",
                            priceLow = ob.low,
                            priceHigh = ob.high,
                            startIndex = i
                        )
                    )
                    bullObAdded = true
                }
            }

            if (ob.isBullish && impulseDown) {
                val brokenUp = candles.subList(i + 2, candles.size).any { it.close > ob.high }
                if (brokenUp) {
                    if (breakers.size < 2) {
                        breakers.add("Bullish Breaker ${formatPrice(ob.low)}–${formatPrice(ob.high)}")
                    }
                } else if (!bearObAdded) {
                    orderBlocks.add("Bearish OB ${formatPrice(ob.low)}–${formatPrice(ob.high)}")
                    annotations.add(
                        ChartAnnotation(
                            type = AnnotationType.BEARISH_OB,
                            label = "Bear OB",
                            priceLow = ob.low,
                            priceHigh = ob.high,
                            startIndex = i
                        )
                    )
                    bearObAdded = true
                }
            }
            if (bullObAdded && bearObAdded && breakers.size >= 2) break
        }

        // Displacement in last 5 bars
        val displacementDetected = candles.takeLast(5).any { it.bodySize > safeAtr * 1.45 }

        // Premium / Discount / Equilibrium based on active dealing range (last 80 bars)
        val rangeSlice = candles.takeLast(80)
        val rangeHigh = rangeSlice.maxOf { it.high }
        val rangeLow = rangeSlice.minOf { it.low }
        val eq = (rangeHigh + rangeLow) / 2.0
        val pdPct = if (rangeHigh > rangeLow) ((lastClose - rangeLow) / (rangeHigh - rangeLow)) * 100.0 else 50.0
        val pdZone = when {
            pdPct >= 62.0 -> "PREMIUM (${pdPct.toInt()}%)"
            pdPct <= 38.0 -> "DISCOUNT (${pdPct.toInt()}%)"
            else -> "EQUILIBRIUM (${pdPct.toInt()}%)"
        }

        // Price Action Patterns
        val paPatterns = detectPriceActionPatterns(candles.takeLast(6), safeAtr)

        // Inducement note
        val inducement = when {
            internalTrend == "BULLISH" && lastLow != null ->
                "Minor pullback lows above ${formatPrice(lastLow.price)} act as sell-side inducement."
            internalTrend == "BEARISH" && lastHigh != null ->
                "Minor pullback highs below ${formatPrice(lastHigh.price)} act as buy-side inducement."
            else -> "Range-bound internal flow; wait for inducement sweep prior to entry."
        }

        return StructureSummary(
            swingTrend = swingTrend,
            internalTrend = internalTrend,
            lastBos = lastBos,
            lastChoch = lastChoch,
            lastMss = lastMss,
            equalHighsLevel = eqHigh,
            equalLowsLevel = eqLow,
            bslTarget = bslTarget,
            sslTarget = sslTarget,
            liquiditySweeps = sweeps,
            orderBlocks = orderBlocks,
            breakerOrMitigation = breakers,
            fvgList = fvgList,
            ifvgList = ifvgList,
            inducementNote = inducement,
            displacementDetected = displacementDetected,
            premiumDiscountZone = pdZone,
            sessionKillZone = currentKillZone(),
            protectedHigh = if (swingTrend == "BEARISH") lastHigh?.price ?: rangeHigh else rangeHigh,
            protectedLow = if (swingTrend == "BULLISH") lastLow?.price ?: rangeLow else rangeLow,
            supportLevel = lastLow?.price ?: eq,
            resistanceLevel = lastHigh?.price ?: eq,
            priceActionPatterns = paPatterns,
            annotations = annotations
        )
    }

    private fun detectSwings(candles: List<Candle>, lookback: Int): List<SwingPoint> {
        val swings = mutableListOf<SwingPoint>()
        if (candles.size < lookback * 2 + 1) return swings
        for (i in lookback until candles.size - lookback) {
            val c = candles[i]
            var isHigh = true
            var isLow = true
            for (j in i - lookback..i + lookback) {
                if (j == i) continue
                if (candles[j].high >= c.high) isHigh = false
                if (candles[j].low <= c.low) isLow = false
            }
            if (isHigh) swings.add(SwingPoint(i, c.high, true))
            if (isLow) swings.add(SwingPoint(i, c.low, false))
        }
        return swings
    }

    private fun evaluateTrend(highs: List<SwingPoint>, lows: List<SwingPoint>): String {
        if (highs.size < 2 || lows.size < 2) return "NEUTRAL"
        val hh = highs.last().price > highs[highs.size - 2].price
        val hl = lows.last().price > lows[lows.size - 2].price
        val lh = highs.last().price < highs[highs.size - 2].price
        val ll = lows.last().price < lows[lows.size - 2].price
        return when {
            hh && hl -> "BULLISH"
            lh && ll -> "BEARISH"
            else -> "NEUTRAL"
        }
    }

    private fun findEqualLevel(points: List<SwingPoint>, tolerance: Double): Double? {
        if (points.size < 2) return null
        val recent = points.takeLast(6)
        for (i in recent.size - 1 downTo 1) {
            for (j in i - 1 downTo 0) {
                if (abs(recent[i].price - recent[j].price) <= tolerance) {
                    return (recent[i].price + recent[j].price) / 2.0
                }
            }
        }
        return null
    }

    private fun detectPriceActionPatterns(recent: List<Candle>, atr: Double): List<String> {
        val patterns = mutableListOf<String>()
        if (recent.size < 2) return patterns
        val curr = recent.last()
        val prev = recent[recent.size - 2]

        // Bullish / Bearish Engulfing
        if (!prev.isBullish && curr.isBullish && curr.close >= prev.open && curr.open <= prev.close && curr.bodySize > prev.bodySize * 1.05) {
            patterns.add("Bullish Engulfing")
        }
        if (prev.isBullish && !curr.isBullish && curr.close <= prev.open && curr.open >= prev.close && curr.bodySize > prev.bodySize * 1.05) {
            patterns.add("Bearish Engulfing")
        }

        // Pin Bar / Rejection Candle
        if (curr.lowerWick > curr.bodySize * 2.0 && curr.lowerWick > curr.rangeSize * 0.55) {
            patterns.add("Bullish Pin Bar / Rejection")
        }
        if (curr.upperWick > curr.bodySize * 2.0 && curr.upperWick > curr.rangeSize * 0.55) {
            patterns.add("Bearish Pin Bar / Rejection")
        }

        // Momentum / Consolidation
        val avgRange = recent.map { it.rangeSize }.average()
        if (curr.bodySize > atr * 1.35) {
            patterns.add(if (curr.isBullish) "Bullish Momentum Expansion" else "Bearish Momentum Expansion")
        } else if (avgRange < atr * 0.65) {
            patterns.add("Tight Consolidation")
        }
        return patterns
    }

    fun currentKillZone(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 0..4 -> "Asian Session (Liquidity Build)"
            in 7..10 -> "London Kill Zone"
            in 12..15 -> "New York AM Kill Zone"
            in 18..20 -> "New York PM Session"
            else -> "Off-Kill Zone (Standard Flow)"
        }
    }
}
