package com.example.data.market

import android.util.Log
import com.example.data.model.Candle
import com.example.data.model.ConnectionMode
import com.example.data.model.ConnectionStatus
import com.example.data.model.Exchange
import com.example.data.model.LiveTicker
import com.example.data.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val TAG = "MarketApiService"

data class KlineResponse(
    val candles: List<Candle>,
    val latencyMs: Long,
    val fetchedAtMs: Long,
    val sourceExchange: Exchange
)

class MarketApiService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchKlines(
        exchange: Exchange,
        symbol: String,
        timeframe: Timeframe,
        limit: Int = 220
    ): Result<KlineResponse> = withContext(Dispatchers.IO) {
        val cleanSymbol = symbol.trim().uppercase()
        val start = System.currentTimeMillis()
        try {
            val url = when (exchange) {
                Exchange.BINANCE -> "https://api.binance.com/api/v3/klines?symbol=$cleanSymbol&interval=${timeframe.binanceInterval}&limit=$limit"
                Exchange.BYBIT -> "https://api.bybit.com/v5/market/kline?category=spot&symbol=$cleanSymbol&interval=${timeframe.bybitInterval}&limit=$limit"
                Exchange.MEXC -> "https://api.mexc.com/api/v3/klines?symbol=$cleanSymbol&interval=${timeframe.mexcInterval}&limit=$limit"
            }
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("${exchange.displayName} API HTTP ${resp.code} for $cleanSymbol")
                    )
                }
                val body = resp.body?.string().orEmpty()
                val candles = when (exchange) {
                    Exchange.BINANCE, Exchange.MEXC -> parseBinanceStyleKlines(body)
                    Exchange.BYBIT -> parseBybitKlines(body)
                }
                if (candles.isEmpty()) {
                    return@withContext Result.failure(
                        IOException("No live candles returned by ${exchange.displayName} for $cleanSymbol")
                    )
                }
                val now = System.currentTimeMillis()
                Result.success(
                    KlineResponse(
                        candles = candles.sortedBy { it.openTimeMs },
                        latencyMs = (now - start).coerceAtLeast(1L),
                        fetchedAtMs = now,
                        sourceExchange = exchange
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "fetchKlines failed on ${exchange.displayName} $cleanSymbol ${timeframe.label}: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun fetchTicker(exchange: Exchange, symbol: String): Result<LiveTicker> =
        withContext(Dispatchers.IO) {
            val cleanSymbol = symbol.trim().uppercase()
            try {
                val url = when (exchange) {
                    Exchange.BINANCE -> "https://api.binance.com/api/v3/ticker/24hr?symbol=$cleanSymbol"
                    Exchange.BYBIT -> "https://api.bybit.com/v5/market/tickers?category=spot&symbol=$cleanSymbol"
                    Exchange.MEXC -> "https://api.mexc.com/api/v3/ticker/24hr?symbol=$cleanSymbol"
                }
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IOException("${exchange.displayName} ticker HTTP ${resp.code}")
                        )
                    }
                    val body = resp.body?.string().orEmpty()
                    val now = System.currentTimeMillis()
                    val ticker = when (exchange) {
                        Exchange.BINANCE, Exchange.MEXC -> {
                            val obj = JSONObject(body)
                            LiveTicker(
                                symbol = cleanSymbol,
                                exchange = exchange,
                                lastPrice = obj.getString("lastPrice").toDouble(),
                                changePercent24h = obj.optString("priceChangePercent", "0").toDoubleOrNull() ?: 0.0,
                                high24h = obj.optString("highPrice", "0").toDoubleOrNull() ?: 0.0,
                                low24h = obj.optString("lowPrice", "0").toDoubleOrNull() ?: 0.0,
                                quoteVolume24h = obj.optString("quoteVolume", "0").toDoubleOrNull() ?: 0.0,
                                updatedAtMs = now
                            )
                        }
                        Exchange.BYBIT -> {
                            val root = JSONObject(body)
                            val list = root.getJSONObject("result").getJSONArray("list")
                            val obj = list.getJSONObject(0)
                            LiveTicker(
                                symbol = cleanSymbol,
                                exchange = exchange,
                                lastPrice = obj.getString("lastPrice").toDouble(),
                                changePercent24h = (obj.optString("price24hPcnt", "0").toDoubleOrNull() ?: 0.0) * 100.0,
                                high24h = obj.optString("highPrice24h", "0").toDoubleOrNull() ?: 0.0,
                                low24h = obj.optString("lowPrice24h", "0").toDoubleOrNull() ?: 0.0,
                                quoteVolume24h = obj.optString("turnover24h", "0").toDoubleOrNull() ?: 0.0,
                                updatedAtMs = now
                            )
                        }
                    }
                    Result.success(ticker)
                }
            } catch (e: Exception) {
                Log.w(TAG, "fetchTicker failed on ${exchange.displayName} $cleanSymbol: ${e.message}")
                Result.failure(e)
            }
        }

    fun observeBinanceKlineWs(
        symbol: String,
        timeframe: Timeframe,
        onStatus: (ConnectionStatus) -> Unit
    ): Flow<Candle> = callbackFlow {
        val stream = "${symbol.trim().lowercase()}@kline_${timeframe.binanceInterval}"
        val url = "wss://stream.binance.com:9443/ws/$stream"
        onStatus(
            ConnectionStatus(
                exchange = Exchange.BINANCE,
                mode = ConnectionMode.CONNECTING,
                message = "Connecting WebSocket $stream"
            )
        )
        val request = Request.Builder().url(url).build()
        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onStatus(
                    ConnectionStatus(
                        exchange = Exchange.BINANCE,
                        mode = ConnectionMode.WS_LIVE,
                        lastUpdateMs = System.currentTimeMillis(),
                        message = "WebSocket connected"
                    )
                )
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    val k = root.optJSONObject("k") ?: return
                    val candle = Candle(
                        openTimeMs = k.getLong("t"),
                        open = k.getString("o").toDouble(),
                        high = k.getString("h").toDouble(),
                        low = k.getString("l").toDouble(),
                        close = k.getString("c").toDouble(),
                        volume = k.getString("v").toDouble(),
                        closed = k.optBoolean("x", false)
                    )
                    onStatus(
                        ConnectionStatus(
                            exchange = Exchange.BINANCE,
                            mode = ConnectionMode.WS_LIVE,
                            lastUpdateMs = System.currentTimeMillis(),
                            message = "Live stream"
                        )
                    )
                    trySend(candle)
                } catch (e: Exception) {
                    Log.w(TAG, "WS parse error: ${e.message}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "WS failure: ${t.message}")
                onStatus(
                    ConnectionStatus(
                        exchange = Exchange.BINANCE,
                        mode = ConnectionMode.ERROR,
                        lastUpdateMs = System.currentTimeMillis(),
                        message = t.message ?: "WebSocket disconnected"
                    )
                )
                close()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                close()
            }
        })
        awaitClose {
            try {
                ws.close(1000, "Subscriber closed")
            } catch (_: Exception) {
            }
        }
    }

    private fun parseBinanceStyleKlines(json: String): List<Candle> {
        val arr = JSONArray(json)
        val result = ArrayList<Candle>(arr.length())
        for (i in 0 until arr.length()) {
            val row = arr.getJSONArray(i)
            result.add(
                Candle(
                    openTimeMs = row.getLong(0),
                    open = row.getString(1).toDouble(),
                    high = row.getString(2).toDouble(),
                    low = row.getString(3).toDouble(),
                    close = row.getString(4).toDouble(),
                    volume = row.getString(5).toDouble(),
                    closed = true
                )
            )
        }
        return result
    }

    private fun parseBybitKlines(json: String): List<Candle> {
        val root = JSONObject(json)
        val retCode = root.optInt("retCode", -1)
        if (retCode != 0) return emptyList()
        val list = root.getJSONObject("result").getJSONArray("list")
        val result = ArrayList<Candle>(list.length())
        for (i in 0 until list.length()) {
            val row = list.getJSONArray(i)
            result.add(
                Candle(
                    openTimeMs = row.getString(0).toLong(),
                    open = row.getString(1).toDouble(),
                    high = row.getString(2).toDouble(),
                    low = row.getString(3).toDouble(),
                    close = row.getString(4).toDouble(),
                    volume = row.getString(5).toDouble(),
                    closed = true
                )
            )
        }
        return result
    }
}
