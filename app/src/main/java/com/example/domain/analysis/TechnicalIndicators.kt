package com.example.domain.analysis

import com.example.data.model.Candle
import com.example.data.model.IndicatorSnapshot
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

object TechnicalIndicators {

    fun calculate(candles: List<Candle>): IndicatorSnapshot {
        if (candles.isEmpty()) {
            return IndicatorSnapshot(
                ema9 = null, ema21 = null, ema50 = null, ema200 = null,
                rsi14 = null, macd = null, macdSignal = null, macdHistogram = null,
                atr14 = null, vwap = null, bbUpper = null, bbMiddle = null, bbLower = null,
                stochRsiK = null, stochRsiD = null, volumeRatio = null
            )
        }
        val closes = candles.map { it.close }
        val ema9Series = computeEmaSeries(closes, 9)
        val ema21Series = computeEmaSeries(closes, 21)
        val ema50Series = computeEmaSeries(closes, 50)
        val ema200Series = computeEmaSeries(closes, 200)
        val rsiSeries = computeRsiSeries(closes, 14)
        val (macdLine, signalLine, histSeries) = computeMacd(closes)
        val atr14 = computeAtr(candles, 14)
        val vwapSeries = computeVwapSeries(candles)
        val (bbUpperSeries, bbMidSeries, bbLowerSeries) = computeBollinger(closes, 20, 2.0)
        val (stochK, stochD) = computeStochRsi(rsiSeries, 14, 3, 3)

        val volumes = candles.map { it.volume }
        val volRatio = if (volumes.size >= 21) {
            val recentAvg = volumes.subList(volumes.size - 21, volumes.size - 1).average()
            if (recentAvg > 0) volumes.last() / recentAvg else null
        } else null

        return IndicatorSnapshot(
            ema9 = ema9Series.lastOrNull(),
            ema21 = ema21Series.lastOrNull(),
            ema50 = ema50Series.lastOrNull(),
            ema200 = ema200Series.lastOrNull(),
            rsi14 = rsiSeries.lastOrNull(),
            macd = macdLine.lastOrNull(),
            macdSignal = signalLine.lastOrNull(),
            macdHistogram = histSeries.lastOrNull(),
            atr14 = atr14,
            vwap = vwapSeries.lastOrNull(),
            bbUpper = bbUpperSeries.lastOrNull(),
            bbMiddle = bbMidSeries.lastOrNull(),
            bbLower = bbLowerSeries.lastOrNull(),
            stochRsiK = stochK,
            stochRsiD = stochD,
            volumeRatio = volRatio,
            ema9Series = ema9Series,
            ema21Series = ema21Series,
            ema50Series = ema50Series,
            ema200Series = ema200Series,
            vwapSeries = vwapSeries,
            bbUpperSeries = bbUpperSeries,
            bbLowerSeries = bbLowerSeries,
            rsiSeries = rsiSeries,
            macdHistSeries = histSeries
        )
    }

    fun computeEmaSeries(values: List<Double>, period: Int): List<Double?> {
        val out = MutableList<Double?>(values.size) { null }
        if (values.size < period || period <= 0) return out
        val k = 2.0 / (period + 1.0)
        var ema = values.subList(0, period).average()
        out[period - 1] = ema
        for (i in period until values.size) {
            ema = (values[i] - ema) * k + ema
            out[i] = ema
        }
        return out
    }

    fun computeRsiSeries(closes: List<Double>, period: Int = 14): List<Double?> {
        val out = MutableList<Double?>(closes.size) { null }
        if (closes.size <= period) return out
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) gainSum += diff else lossSum += -diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        out[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        for (i in period + 1 until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
            out[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return out
    }

    private fun computeMacd(closes: List<Double>): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val ema12 = computeEmaSeries(closes, 12)
        val ema26 = computeEmaSeries(closes, 26)
        val macdLine = MutableList<Double?>(closes.size) { null }
        val nonNullMacd = mutableListOf<Double>()
        val nonNullIndices = mutableListOf<Int>()
        for (i in closes.indices) {
            val a = ema12[i]
            val b = ema26[i]
            if (a != null && b != null) {
                val m = a - b
                macdLine[i] = m
                nonNullMacd.add(m)
                nonNullIndices.add(i)
            }
        }
        val signalCompact = computeEmaSeries(nonNullMacd, 9)
        val signalLine = MutableList<Double?>(closes.size) { null }
        val hist = MutableList<Double?>(closes.size) { null }
        for (j in signalCompact.indices) {
            val idx = nonNullIndices[j]
            val s = signalCompact[j]
            signalLine[idx] = s
            val m = macdLine[idx]
            if (m != null && s != null) {
                hist[idx] = m - s
            }
        }
        return Triple(macdLine, signalLine, hist)
    }

    fun computeAtr(candles: List<Candle>, period: Int = 14): Double? {
        if (candles.size <= period) return null
        val trs = ArrayList<Double>(candles.size - 1)
        for (i in 1 until candles.size) {
            val curr = candles[i]
            val prevClose = candles[i - 1].close
            val tr = maxOf(
                curr.high - curr.low,
                abs(curr.high - prevClose),
                abs(curr.low - prevClose)
            )
            trs.add(tr)
        }
        var atr = trs.subList(0, period).average()
        for (i in period until trs.size) {
            atr = ((atr * (period - 1)) + trs[i]) / period
        }
        return atr
    }

    private fun computeVwapSeries(candles: List<Candle>): List<Double?> {
        val out = MutableList<Double?>(candles.size) { null }
        var cumPv = 0.0
        var cumVol = 0.0
        // Use rolling window anchored to recent 100 bars for responsive intraday VWAP
        val startIdx = (candles.size - 100).coerceAtLeast(0)
        for (i in startIdx until candles.size) {
            val c = candles[i]
            val tp = (c.high + c.low + c.close) / 3.0
            cumPv += tp * c.volume
            cumVol += c.volume
            out[i] = if (cumVol > 0) cumPv / cumVol else null
        }
        return out
    }

    private fun computeBollinger(
        closes: List<Double>,
        period: Int = 20,
        mult: Double = 2.0
    ): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val upper = MutableList<Double?>(closes.size) { null }
        val mid = MutableList<Double?>(closes.size) { null }
        val lower = MutableList<Double?>(closes.size) { null }
        if (closes.size < period) return Triple(upper, mid, lower)
        for (i in period - 1 until closes.size) {
            val slice = closes.subList(i - period + 1, i + 1)
            val mean = slice.average()
            val variance = slice.sumOf { (it - mean).pow(2) } / period
            val std = sqrt(variance)
            mid[i] = mean
            upper[i] = mean + mult * std
            lower[i] = mean - mult * std
        }
        return Triple(upper, mid, lower)
    }

    private fun computeStochRsi(
        rsiSeries: List<Double?>,
        period: Int = 14,
        smoothK: Int = 3,
        smoothD: Int = 3
    ): Pair<Double?, Double?> {
        val validRsi = rsiSeries.filterNotNull()
        if (validRsi.size < period + smoothK + smoothD) return null to null
        val rawStoch = mutableListOf<Double>()
        for (i in period - 1 until validRsi.size) {
            val window = validRsi.subList(i - period + 1, i + 1)
            val min = window.minOrNull() ?: 0.0
            val max = window.maxOrNull() ?: 100.0
            val value = if (max - min > 1e-6) ((validRsi[i] - min) / (max - min)) * 100.0 else 50.0
            rawStoch.add(value)
        }
        val kSeries = rawStoch.windowed(smoothK, 1) { it.average() }
        val dSeries = kSeries.windowed(smoothD, 1) { it.average() }
        return kSeries.lastOrNull() to dSeries.lastOrNull()
    }
}
