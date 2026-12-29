package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SavedAnalysisDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceType: String = "LIVE",
    val exchange: String = "BINANCE",
    val symbol: String = "BTCUSDT",
    val timeframe: String = "15m",
    val signal: String = "WAIT",
    val confidence: Long = 0L,
    val currentPrice: Double? = null,
    val entryLow: Double? = null,
    val entryHigh: Double? = null,
    val stopLoss: Double? = null,
    val tp1: Double? = null,
    val tp2: Double? = null,
    val tp3: Double? = null,
    val riskReward: String = "—",
    val htfBias: String = "NEUTRAL",
    val summary: String = "",
    val reasons: List<String> = emptyList(),
    val tradePlan: String = "",
    val invalidation: String = "",
    val alternativeScenario: String = "",
    val strategyTags: List<String> = emptyList(),
    val uncertaintyNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toSignalState(): SignalState = SignalState.fromRaw(signal)
}

@Keep
@IgnoreExtraProperties
data class JournalEntryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "BTCUSDT",
    val exchange: String = "BINANCE",
    val timeframe: String = "15m",
    val direction: String = "LONG",
    val status: String = "PLANNED",
    val entryPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val takeProfit: Double = 0.0,
    val exitPrice: Double? = null,
    val positionSizeUsd: Double = 0.0,
    val pnlUsd: Double? = null,
    val rMultiple: Double? = null,
    val setupTags: List<String> = emptyList(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PriceAlertDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val symbol: String = "BTCUSDT",
    val exchange: String = "BINANCE",
    val timeframe: String = "15m",
    val conditionType: String = "LIQUIDITY_SWEEP",
    val targetPrice: Double? = null,
    val note: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
