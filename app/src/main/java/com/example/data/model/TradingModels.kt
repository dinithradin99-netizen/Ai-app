package com.example.data.model

import kotlin.math.abs

enum class Exchange(
    val displayName: String,
    val supportsWs: Boolean
) {
    BINANCE("Binance", true),
    BYBIT("Bybit", false),
    MEXC("MEXC", false);

    companion object {
        fun fromName(raw: String?): Exchange =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BINANCE
    }
}

enum class Timeframe(
    val label: String,
    val binanceInterval: String,
    val bybitInterval: String,
    val mexcInterval: String,
    val durationMs: Long
) {
    M1("1m", "1m", "1", "1m", 60_000L),
    M3("3m", "3m", "3", "3m", 180_000L),
    M5("5m", "5m", "5", "5m", 300_000L),
    M15("15m", "15m", "15", "15m", 900_000L),
    M30("30m", "30m", "30", "30m", 1_800_000L),
    H1("1H", "1h", "60", "60m", 3_600_000L),
    H4("4H", "4h", "240", "4h", 14_400_000L),
    D1("1D", "1d", "D", "1d", 86_400_000L),
    W1("1W", "1w", "W", "1W", 604_800_000L);

    companion object {
        fun fromLabel(raw: String?): Timeframe =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: M15
    }
}

data class Candle(
    val openTimeMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closed: Boolean = true
) {
    val isBullish: Boolean get() = close >= open
    val bodySize: Double get() = abs(close - open)
    val rangeSize: Double get() = (high - low).coerceAtLeast(1e-10)
    val upperWick: Double get() = (high - maxOf(open, close)).coerceAtLeast(0.0)
    val lowerWick: Double get() = (minOf(open, close) - low).coerceAtLeast(0.0)
}

enum class SignalState(val label: String) {
    STRONG_BUY("STRONG BUY"),
    BUY("BUY"),
    STRONG_SELL("STRONG SELL"),
    SELL("SELL"),
    WAIT("WAIT");

    val isBullish: Boolean get() = this == STRONG_BUY || this == BUY
    val isBearish: Boolean get() = this == STRONG_SELL || this == SELL
    val isActionable: Boolean get() = this != WAIT

    companion object {
        fun fromRaw(raw: String?): SignalState {
            val normalized = raw?.trim()?.uppercase()?.replace(' ', '_') ?: return WAIT
            return entries.firstOrNull { it.name == normalized } ?: WAIT
        }
    }
}

enum class AnnotationType {
    ENTRY_ZONE,     // Blue
    STOP_LOSS,      // Red
    TP1,            // Green
    TP2,            // Bright Green
    TP3,            // Cyan
    LIQUIDITY,      // Purple
    BULLISH_OB,     // Transparent Green
    BEARISH_OB,     // Transparent Red
    FVG             // Yellow
}

data class ChartAnnotation(
    val type: AnnotationType,
    val label: String,
    val priceLow: Double,
    val priceHigh: Double = priceLow,
    val startIndex: Int = 0
) {
    val isZone: Boolean get() = priceHigh > priceLow && (type == AnnotationType.ENTRY_ZONE ||
        type == AnnotationType.BULLISH_OB || type == AnnotationType.BEARISH_OB || type == AnnotationType.FVG)
}

data class IndicatorSnapshot(
    val ema9: Double?,
    val ema21: Double?,
    val ema50: Double?,
    val ema200: Double?,
    val rsi14: Double?,
    val macd: Double?,
    val macdSignal: Double?,
    val macdHistogram: Double?,
    val atr14: Double?,
    val vwap: Double?,
    val bbUpper: Double?,
    val bbMiddle: Double?,
    val bbLower: Double?,
    val stochRsiK: Double?,
    val stochRsiD: Double?,
    val volumeRatio: Double?,
    val ema9Series: List<Double?> = emptyList(),
    val ema21Series: List<Double?> = emptyList(),
    val ema50Series: List<Double?> = emptyList(),
    val ema200Series: List<Double?> = emptyList(),
    val vwapSeries: List<Double?> = emptyList(),
    val bbUpperSeries: List<Double?> = emptyList(),
    val bbLowerSeries: List<Double?> = emptyList(),
    val rsiSeries: List<Double?> = emptyList(),
    val macdHistSeries: List<Double?> = emptyList()
)

data class StructureSummary(
    val swingTrend: String,
    val internalTrend: String,
    val lastBos: String?,
    val lastChoch: String?,
    val lastMss: String?,
    val equalHighsLevel: Double?,
    val equalLowsLevel: Double?,
    val bslTarget: Double?,
    val sslTarget: Double?,
    val liquiditySweeps: List<String>,
    val orderBlocks: List<String>,
    val breakerOrMitigation: List<String>,
    val fvgList: List<String>,
    val ifvgList: List<String>,
    val inducementNote: String,
    val displacementDetected: Boolean,
    val premiumDiscountZone: String,
    val sessionKillZone: String,
    val protectedHigh: Double?,
    val protectedLow: Double?,
    val supportLevel: Double?,
    val resistanceLevel: Double?,
    val priceActionPatterns: List<String>,
    val annotations: List<ChartAnnotation>
)

data class MtfAlignmentItem(
    val timeframe: Timeframe,
    val role: String,
    val bias: String,
    val structure: String,
    val rsi: Double?,
    val emaAlignment: String
)

data class CompleteTradePlan(
    val symbol: String,
    val exchange: String,
    val sourceType: String,
    val timeframe: String,
    val signal: SignalState,
    val currentPrice: Double?,
    val entryLow: Double?,
    val entryHigh: Double?,
    val stopLoss: Double?,
    val tp1: Double?,
    val tp2: Double?,
    val tp3: Double?,
    val riskRewardRatio: String,
    val confidenceScore: Int,
    val confidenceBreakdown: Map<String, Int>,
    val marketDirection: String,
    val higherTimeframeBias: String,
    val liquidityTarget: String,
    val importantOrderBlocks: String,
    val fvgIfvgSummary: String,
    val bosChochMssSummary: String,
    val entryConfirmation: String,
    val tradeInvalidation: String,
    val alternativeScenario: String,
    val supportingReasons: List<String>,
    val strategyTags: List<String>,
    val uncertaintyNote: String,
    val timestampMs: Long,
    val structure: StructureSummary? = null,
    val indicators: IndicatorSnapshot? = null,
    val mtfItems: List<MtfAlignmentItem> = emptyList(),
    val needsUserInput: Boolean = false,
    val missingFields: List<String> = emptyList()
) {
    fun formatFullPlanText(): String = buildString {
        appendLine("1. Market Direction: $marketDirection")
        appendLine("2. Higher Timeframe Bias: $higherTimeframeBias")
        appendLine("3. Liquidity Target: $liquidityTarget")
        appendLine("4. Important Order Blocks: $importantOrderBlocks")
        appendLine("5. FVG / IFVG: $fvgIfvgSummary")
        appendLine("6. BOS / CHoCH / MSS: $bosChochMssSummary")
        appendLine("7. Entry Confirmation: $entryConfirmation")
        appendLine("8. Entry Zone: ${formatRange(entryLow, entryHigh)}")
        appendLine("9. Stop Loss: ${formatPrice(stopLoss)}")
        appendLine("10. Take Profits: TP1 ${formatPrice(tp1)} | TP2 ${formatPrice(tp2)} | TP3 ${formatPrice(tp3)}")
        appendLine("11. Risk-to-Reward: $riskRewardRatio")
        appendLine("12. Trade Invalidation: $tradeInvalidation")
        append("13. Alternative Scenario: $alternativeScenario")
    }
}

enum class ConnectionMode(val label: String) {
    DISCONNECTED("OFFLINE"),
    CONNECTING("CONNECTING"),
    WS_LIVE("WS LIVE"),
    REST_POLL("REST LIVE"),
    STALE("STALE"),
    ERROR("ERROR")
}

data class ConnectionStatus(
    val exchange: Exchange,
    val mode: ConnectionMode,
    val lastUpdateMs: Long = 0L,
    val latencyMs: Long = 0L,
    val message: String = ""
)

data class LiveTicker(
    val symbol: String,
    val exchange: Exchange,
    val lastPrice: Double,
    val changePercent24h: Double,
    val high24h: Double,
    val low24h: Double,
    val quoteVolume24h: Double,
    val updatedAtMs: Long
)

data class ScannerRow(
    val symbol: String,
    val exchange: Exchange,
    val timeframe: Timeframe,
    val price: Double,
    val changePercent24h: Double,
    val signal: SignalState,
    val confidence: Int,
    val htfBias: String,
    val primarySetup: String,
    val tags: List<String>,
    val riskReward: String,
    val tradePlan: CompleteTradePlan
)

object MarketSymbols {
    val defaultPairs = listOf(
        "BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT",
        "XRPUSDT", "AVAXUSDT", "DOGEUSDT", "LINKUSDT",
        "SUIUSDT", "ARBUSDT", "OPUSDT", "ADAUSDT"
    )
}

fun formatPrice(value: Double?): String {
    if (value == null || value.isNaN() || value.isInfinite()) return "—"
    return when {
        value >= 10_000 -> String.format("%.1f", value)
        value >= 1_000 -> String.format("%.2f", value)
        value >= 10 -> String.format("%.3f", value)
        value >= 1 -> String.format("%.4f", value)
        else -> String.format("%.6f", value)
    }
}

fun formatRange(low: Double?, high: Double?): String {
    if (low == null && high == null) return "—"
    if (low == null) return formatPrice(high)
    if (high == null || abs(high - low) < 1e-9) return formatPrice(low)
    return "${formatPrice(low)} – ${formatPrice(high)}"
}
