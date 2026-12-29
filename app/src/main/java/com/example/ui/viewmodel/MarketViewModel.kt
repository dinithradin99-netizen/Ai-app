package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.market.MarketRepository
import com.example.data.model.Candle
import com.example.data.model.CompleteTradePlan
import com.example.data.model.ConnectionMode
import com.example.data.model.ConnectionStatus
import com.example.data.model.Exchange
import com.example.data.model.LiveTicker
import com.example.data.model.ScannerRow
import com.example.data.model.Timeframe
import com.example.domain.analysis.ConfluenceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ChartOverlayFlags(
    val showEma: Boolean = true,
    val showBollinger: Boolean = false,
    val showVwap: Boolean = true,
    val showVolume: Boolean = true,
    val showAnnotations: Boolean = true,
    val showRsiPane: Boolean = true,
    val showMacdPane: Boolean = false
)

data class MarketUiState(
    val exchange: Exchange = Exchange.BINANCE,
    val symbol: String = "BTCUSDT",
    val timeframe: Timeframe = Timeframe.M15,
    val candles: List<Candle> = emptyList(),
    val activePlan: CompleteTradePlan? = null,
    val selectedTradePlan: CompleteTradePlan? = null,
    val pulseTickers: List<LiveTicker> = emptyList(),
    val scannerRows: List<ScannerRow> = emptyList(),
    val isLoadingChart: Boolean = true,
    val isScanning: Boolean = false,
    val chartError: String? = null,
    val scannerError: String? = null,
    val connection: ConnectionStatus = ConnectionStatus(Exchange.BINANCE, ConnectionMode.CONNECTING),
    val overlays: ChartOverlayFlags = ChartOverlayFlags(),
    val lastScannerMs: Long = 0L,
    val useWebSocket: Boolean = true
)

class MarketViewModel(
    private val repository: MarketRepository = MarketRepository()
) : ViewModel() {

    private val _state = MutableStateFlow(MarketUiState())
    val state: StateFlow<MarketUiState> = _state.asStateFlow()

    private var streamJob: Job? = null
    private var mtfCache: Map<Timeframe, List<Candle>> = emptyMap()

    init {
        refreshChart()
        refreshPulse()
        runScanner()
    }

    fun setExchange(exchange: Exchange) {
        if (_state.value.exchange == exchange) return
        _state.update { it.copy(exchange = exchange) }
        refreshChart()
        refreshPulse()
    }

    fun setSymbol(symbol: String) {
        val clean = symbol.trim().uppercase()
        if (clean.isBlank() || _state.value.symbol == clean) return
        _state.update { it.copy(symbol = clean) }
        refreshChart()
    }

    fun setTimeframe(timeframe: Timeframe) {
        if (_state.value.timeframe == timeframe) return
        _state.update { it.copy(timeframe = timeframe) }
        refreshChart()
    }

    fun openChartFor(exchange: Exchange, symbol: String, timeframe: Timeframe) {
        _state.update { it.copy(exchange = exchange, symbol = symbol.uppercase(), timeframe = timeframe) }
        refreshChart()
    }

    fun selectTradePlan(plan: CompleteTradePlan) {
        _state.update { it.copy(selectedTradePlan = plan) }
    }

    fun toggleOverlay(transform: (ChartOverlayFlags) -> ChartOverlayFlags) {
        _state.update { it.copy(overlays = transform(it.overlays)) }
    }

    fun setUseWebSocket(enabled: Boolean) {
        _state.update { it.copy(useWebSocket = enabled) }
        startLiveFeed()
    }

    fun refreshPulse() {
        viewModelScope.launch {
            val tickers = repository.fetchPulseTickers(_state.value.exchange)
            if (tickers.isNotEmpty()) {
                _state.update { it.copy(pulseTickers = tickers) }
            }
        }
    }

    fun refreshChart() {
        val snap = _state.value
        streamJob?.cancel()
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoadingChart = true,
                    chartError = null,
                    connection = ConnectionStatus(snap.exchange, ConnectionMode.CONNECTING, message = "Loading live OHLCV...")
                )
            }
            val result = repository.fetchKlines(snap.exchange, snap.symbol, snap.timeframe, limit = 220)
            result.onSuccess { resp ->
                mtfCache = try {
                    repository.fetchMultiTimeframe(snap.exchange, snap.symbol, snap.timeframe)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyMap()
                }
                val plan = ConfluenceEngine.evaluate(
                    symbol = snap.symbol,
                    exchange = snap.exchange,
                    timeframe = snap.timeframe,
                    candles = resp.candles,
                    mtfCandles = mtfCache,
                    fetchedAtMs = resp.fetchedAtMs
                )
                _state.update {
                    it.copy(
                        candles = resp.candles,
                        activePlan = plan,
                        selectedTradePlan = it.selectedTradePlan ?: plan,
                        isLoadingChart = false,
                        chartError = null,
                        connection = ConnectionStatus(
                            exchange = snap.exchange,
                            mode = ConnectionMode.REST_POLL,
                            lastUpdateMs = resp.fetchedAtMs,
                            latencyMs = resp.latencyMs,
                            message = "${resp.candles.size} live candles"
                        )
                    )
                }
                startLiveFeed()
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoadingChart = false,
                        chartError = err.message ?: "Unable to fetch live market data from ${snap.exchange.displayName}.",
                        connection = ConnectionStatus(
                            exchange = snap.exchange,
                            mode = ConnectionMode.ERROR,
                            lastUpdateMs = System.currentTimeMillis(),
                            message = err.message ?: "API error"
                        )
                    )
                }
            }
        }
    }

    private fun startLiveFeed() {
        streamJob?.cancel()
        val snap = _state.value
        streamJob = viewModelScope.launch {
            if (snap.exchange == Exchange.BINANCE && snap.useWebSocket) {
                try {
                    repository.observeBinanceWs(snap.symbol, snap.timeframe) { status ->
                        _state.update { it.copy(connection = status) }
                    }.collect { incoming ->
                        mergeLiveCandle(incoming)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Fallback to REST polling below
                }
            }
            // Polling fallback for Bybit, MEXC, or if WS drops
            while (isActive) {
                delay(12_000L)
                val cur = _state.value
                val res = repository.fetchKlines(cur.exchange, cur.symbol, cur.timeframe, limit = 220)
                res.onSuccess { resp ->
                    val plan = ConfluenceEngine.evaluate(
                        symbol = cur.symbol,
                        exchange = cur.exchange,
                        timeframe = cur.timeframe,
                        candles = resp.candles,
                        mtfCandles = mtfCache,
                        fetchedAtMs = resp.fetchedAtMs
                    )
                    _state.update {
                        it.copy(
                            candles = resp.candles,
                            activePlan = plan,
                            connection = ConnectionStatus(
                                exchange = cur.exchange,
                                mode = ConnectionMode.REST_POLL,
                                lastUpdateMs = resp.fetchedAtMs,
                                latencyMs = resp.latencyMs,
                                message = "REST refreshed"
                            )
                        )
                    }
                }
            }
        }
    }

    private fun mergeLiveCandle(incoming: Candle) {
        val current = _state.value.candles
        if (current.isEmpty()) return
        val updated = current.toMutableList()
        val last = updated.last()
        if (incoming.openTimeMs == last.openTimeMs) {
            updated[updated.lastIndex] = incoming
        } else if (incoming.openTimeMs > last.openTimeMs) {
            updated.add(incoming)
            if (updated.size > 260) updated.removeAt(0)
        } else {
            return
        }
        val curState = _state.value
        val plan = ConfluenceEngine.evaluate(
            symbol = curState.symbol,
            exchange = curState.exchange,
            timeframe = curState.timeframe,
            candles = updated,
            mtfCandles = mtfCache,
            fetchedAtMs = System.currentTimeMillis()
        )
        _state.update { it.copy(candles = updated, activePlan = plan) }
    }

    fun runScanner(
        exchange: Exchange = _state.value.exchange,
        timeframe: Timeframe = _state.value.timeframe
    ) {
        viewModelScope.launch {
            _state.update { it.copy(isScanning = true, scannerError = null) }
            try {
                val rows = repository.scanMarket(exchange, timeframe)
                if (rows.isEmpty()) {
                    _state.update {
                        it.copy(
                            isScanning = false,
                            scannerError = "No pairs returned live candles from ${exchange.displayName}."
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isScanning = false,
                            scannerRows = rows,
                            lastScannerMs = System.currentTimeMillis(),
                            scannerError = null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isScanning = false,
                        scannerError = e.message ?: "Market scan failed."
                    )
                }
            }
        }
    }
}
