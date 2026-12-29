package com.example.data.market

import com.example.data.model.Candle
import com.example.data.model.CompleteTradePlan
import com.example.data.model.ConnectionStatus
import com.example.data.model.Exchange
import com.example.data.model.LiveTicker
import com.example.data.model.MarketSymbols
import com.example.data.model.ScannerRow
import com.example.data.model.Timeframe
import com.example.domain.analysis.ConfluenceEngine
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

class MarketRepository(
    private val api: MarketApiService = MarketApiService()
) {
    suspend fun fetchKlines(
        exchange: Exchange,
        symbol: String,
        timeframe: Timeframe,
        limit: Int = 220
    ): Result<KlineResponse> = api.fetchKlines(exchange, symbol, timeframe, limit)

    suspend fun fetchTicker(exchange: Exchange, symbol: String): Result<LiveTicker> =
        api.fetchTicker(exchange, symbol)

    fun observeBinanceWs(
        symbol: String,
        timeframe: Timeframe,
        onStatus: (ConnectionStatus) -> Unit
    ): Flow<Candle> = api.observeBinanceKlineWs(symbol, timeframe, onStatus)

    suspend fun fetchMultiTimeframe(
        exchange: Exchange,
        symbol: String,
        activeTimeframe: Timeframe
    ): Map<Timeframe, List<Candle>> = coroutineScope {
        val extras = when (activeTimeframe) {
            Timeframe.M1, Timeframe.M3, Timeframe.M5 -> listOf(Timeframe.M15, Timeframe.H1)
            Timeframe.M15, Timeframe.M30 -> listOf(Timeframe.H1, Timeframe.H4)
            Timeframe.H1 -> listOf(Timeframe.H4, Timeframe.D1)
            Timeframe.H4 -> listOf(Timeframe.D1)
            Timeframe.D1, Timeframe.W1 -> listOf(Timeframe.W1)
        }.distinct().filter { it != activeTimeframe }

        extras.map { tf ->
            async {
                val res = api.fetchKlines(exchange, symbol, tf, limit = 120)
                res.getOrNull()?.candles?.let { tf to it }
            }
        }.awaitAll().filterNotNull().toMap()
    }

    suspend fun fetchPulseTickers(exchange: Exchange): List<LiveTicker> = coroutineScope {
        listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT").map { sym ->
            async { api.fetchTicker(exchange, sym).getOrNull() }
        }.awaitAll().filterNotNull()
    }

    suspend fun scanMarket(
        exchange: Exchange,
        timeframe: Timeframe,
        symbols: List<String> = MarketSymbols.defaultPairs
    ): List<ScannerRow> = coroutineScope {
        symbols.map { sym ->
            async {
                val klines = api.fetchKlines(exchange, sym, timeframe, limit = 160).getOrNull()
                    ?: return@async null
                val ticker = api.fetchTicker(exchange, sym).getOrNull()
                val plan: CompleteTradePlan = ConfluenceEngine.evaluate(
                    symbol = sym,
                    exchange = exchange,
                    timeframe = timeframe,
                    candles = klines.candles,
                    fetchedAtMs = klines.fetchedAtMs
                )
                val primarySetup = plan.strategyTags.firstOrNull()
                    ?: plan.structure?.lastChoch
                    ?: plan.structure?.lastBos
                    ?: "Consolidation"
                ScannerRow(
                    symbol = sym,
                    exchange = exchange,
                    timeframe = timeframe,
                    price = ticker?.lastPrice ?: klines.candles.last().close,
                    changePercent24h = ticker?.changePercent24h ?: 0.0,
                    signal = plan.signal,
                    confidence = plan.confidenceScore,
                    htfBias = plan.higherTimeframeBias.substringBefore(" "),
                    primarySetup = primarySetup,
                    tags = plan.strategyTags,
                    riskReward = plan.riskRewardRatio,
                    tradePlan = plan
                )
            }
        }.awaitAll().filterNotNull().sortedByDescending {
            (if (it.signal.isActionable) 100 else 0) + it.confidence
        }
    }
}
