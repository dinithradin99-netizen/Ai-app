package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.CompleteTradePlan
import com.example.data.model.SignalState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "Cart3rAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val SYSTEM_INSTRUCTIONS = """
You are CART3R AI, an institutional-style trading analysis engine (Brand: CART3R.JAILBREAK).
Combine ICT (BOS, CHoCH, MSS, FVG, IFVG, Liquidity Sweeps, BSL/SSL, Premium/Discount, Order Blocks, Breaker/Mitigation Blocks, Inducement, Displacement, Kill Zones),
SMC (Swing & Internal structure, Supply/Demand, EQH/EQL, Liquidity Pools, Institutional Order Flow, Protected Highs/Lows),
Price Action (S/R, Trendlines, Breakouts/Retests, Rejections, Engulfing, Pin Bars, Momentum, Consolidation),
and Technical Indicators (EMA 9/21/50/200, RSI 14, MACD, ATR, VWAP, Bollinger Bands, Stoch RSI, Volume).

RELIABILITY RULES (MANDATORY):
- NEVER invent invisible prices, candles, symbols, or timeframes.
- If a chart screenshot does not clearly show the symbol or timeframe, set needsUserInput=true and list missingFields (e.g. ["symbol", "timeframe"]).
- Clearly distinguish visual screenshot estimates from live OHLCV calculations in uncertaintyNote.
- If evidence is insufficient or mixed, output signal = "WAIT".
- Confidence score (0-100) must reflect explicit confluence across pillars, never arbitrary optimism.
- NEVER claim guaranteed profits or financial advice.
"""

class Cart3rAiRepository {

    private val tradePlanSchema = Schema.obj(
        properties = mapOf(
            "symbol" to Schema.string(description = "Detected trading pair or UNKNOWN if not visible"),
            "exchange" to Schema.string(description = "Detected platform/exchange or SCREENSHOT"),
            "timeframe" to Schema.string(description = "Detected timeframe (e.g. 15m, 1H, 4H) or UNKNOWN"),
            "needsUserInput" to Schema.boolean(description = "True if symbol or timeframe is missing/unreadable and user input is needed"),
            "missingFields" to Schema.array(
                items = Schema.string(),
                description = "Missing fields like symbol, timeframe, or price axis"
            ),
            "signal" to Schema.enumeration(
                values = listOf("STRONG_BUY", "BUY", "STRONG_SELL", "SELL", "WAIT"),
                description = "Final confluence signal state"
            ),
            "confidenceScore" to Schema.integer(description = "0-100 weighted confluence score"),
            "ictScore" to Schema.integer(description = "0-30 ICT confluence score"),
            "smcScore" to Schema.integer(description = "0-30 SMC confluence score"),
            "paScore" to Schema.integer(description = "0-18 Price Action confluence score"),
            "indicatorScore" to Schema.integer(description = "0-22 Indicator confluence score"),
            "currentPrice" to Schema.double(description = "Visible current price, or 0 if unreadable", nullable = true),
            "entryLow" to Schema.double(description = "Lower bound of entry zone if visible", nullable = true),
            "entryHigh" to Schema.double(description = "Upper bound of entry zone if visible", nullable = true),
            "stopLoss" to Schema.double(description = "Invalidation stop loss price if visible", nullable = true),
            "tp1" to Schema.double(description = "Take profit 1 price if visible", nullable = true),
            "tp2" to Schema.double(description = "Take profit 2 price if visible", nullable = true),
            "tp3" to Schema.double(description = "Take profit 3 price if visible", nullable = true),
            "riskRewardRatio" to Schema.string(description = "e.g. 1:2.4 or WAIT"),
            "marketDirection" to Schema.string(description = "Market direction summary"),
            "higherTimeframeBias" to Schema.string(description = "HTF directional bias"),
            "liquidityTarget" to Schema.string(description = "Key BSL/SSL liquidity targets"),
            "importantOrderBlocks" to Schema.string(description = "Visible Order/Breaker/Mitigation Blocks"),
            "fvgIfvgSummary" to Schema.string(description = "Visible FVG and IFVG zones"),
            "bosChochMssSummary" to Schema.string(description = "Visible BOS, CHoCH, MSS events"),
            "entryConfirmation" to Schema.string(description = "Required entry confirmation trigger"),
            "tradeInvalidation" to Schema.string(description = "Explicit invalidation level and condition"),
            "alternativeScenario" to Schema.string(description = "Alternative market scenario if setup fails"),
            "supportingReasons" to Schema.array(
                items = Schema.string(),
                description = "Exact observable reasons supporting the signal"
            ),
            "strategyTags" to Schema.array(
                items = Schema.string(),
                description = "Short tags like BOS, FVG, OB, SSL, SWEEP, PIN BAR"
            ),
            "uncertaintyNote" to Schema.string(description = "Honest data limitations and risk warning")
        ),
        optionalProperties = listOf("currentPrice", "entryLow", "entryHigh", "stopLoss", "tp1", "tp2", "tp3")
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = tradePlanSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = content { text(SYSTEM_INSTRUCTIONS) }
        )
    }

    private val fallbackStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content { text(SYSTEM_INSTRUCTIONS) }
        )
    }

    private val primaryNarrativeModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW),
            systemInstruction = content { text(SYSTEM_INSTRUCTIONS) }
        )
    }

    private val fallbackNarrativeModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content { text(SYSTEM_INSTRUCTIONS) }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeChartScreenshot(
        bitmap: Bitmap,
        symbolHint: String,
        timeframeHint: String,
        userNotes: String
    ): CompleteTradePlan {
        val promptText = buildString {
            appendLine("Analyze this uploaded trading chart screenshot using ICT, SMC, Price Action, and visible Technical Indicators.")
            if (symbolHint.isNotBlank()) appendLine("User-supplied symbol hint: ${symbolHint.trim().uppercase()}")
            if (timeframeHint.isNotBlank()) appendLine("User-supplied timeframe hint: ${timeframeHint.trim()}")
            if (userNotes.isNotBlank()) appendLine("User context notes: ${userNotes.trim()}")
            appendLine("Do not invent invisible candles or price levels. If the symbol or timeframe is unreadable and no hint was provided, set needsUserInput=true and explain in missingFields.")
            appendLine("Label uncertaintyNote clearly as an IMAGE-BASED ESTIMATE requiring live chart verification.")
        }

        val inputContent = content {
            image(bitmap)
            text(promptText)
        }

        val jsonString = runWithFallback(
            primary = primaryStructuredModel,
            fallback = fallbackStructuredModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty analysis response.")
        }

        return parseTradePlanJson(jsonString, symbolHint, timeframeHint)
    }

    suspend fun synthesizeLiveAnalysis(
        plan: CompleteTradePlan,
        onChunk: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("Provide a concise institutional trader briefing (max 220 words) interpreting ONLY the verified live OHLCV metrics below. Do NOT invent new prices.")
            appendLine("Pair: ${plan.symbol} (${plan.exchange}) | Timeframe: ${plan.timeframe}")
            appendLine("Signal: ${plan.signal.label} | Confidence: ${plan.confidenceScore}/100 (${plan.confidenceBreakdown})")
            appendLine("Current Price: ${plan.currentPrice} | Entry: ${plan.entryLow} - ${plan.entryHigh} | SL: ${plan.stopLoss}")
            appendLine("TP1: ${plan.tp1} | TP2: ${plan.tp2} | TP3: ${plan.tp3} | R:R: ${plan.riskRewardRatio}")
            appendLine("HTF Bias: ${plan.higherTimeframeBias}")
            appendLine("Liquidity Target: ${plan.liquidityTarget}")
            appendLine("Order Blocks: ${plan.importantOrderBlocks}")
            appendLine("FVG / IFVG: ${plan.fvgIfvgSummary}")
            appendLine("Structure: ${plan.bosChochMssSummary}")
            appendLine("Reasons: ${plan.supportingReasons.joinToString("; ")}")
            appendLine("Invalidation: ${plan.tradeInvalidation}")
            appendLine("Alternative: ${plan.alternativeScenario}")
            appendLine("End with a single-line probabilistic risk disclaimer.")
        }

        return runWithFallback(
            primary = primaryNarrativeModel,
            fallback = fallbackNarrativeModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    private fun parseTradePlanJson(
        rawJson: String,
        symbolHint: String,
        timeframeHint: String
    ): CompleteTradePlan {
        val json = JSONObject(rawJson)
        val detectedSymbol = json.optString("symbol", "UNKNOWN").trim().ifBlank { "UNKNOWN" }
        val finalSymbol = if (detectedSymbol.equals("UNKNOWN", true) && symbolHint.isNotBlank()) {
            symbolHint.trim().uppercase()
        } else {
            detectedSymbol.uppercase()
        }
        val detectedTf = json.optString("timeframe", "UNKNOWN").trim().ifBlank { "UNKNOWN" }
        val finalTf = if (detectedTf.equals("UNKNOWN", true) && timeframeHint.isNotBlank()) {
            timeframeHint.trim()
        } else {
            detectedTf
        }

        fun optPosDouble(key: String): Double? {
            if (!json.has(key) || json.isNull(key)) return null
            val v = json.optDouble(key, Double.NaN)
            return if (v.isNaN() || v.isInfinite() || v <= 0.0) null else v
        }

        val reasonsArr = json.optJSONArray("supportingReasons")
        val reasons = buildList {
            if (reasonsArr != null) {
                for (i in 0 until reasonsArr.length()) {
                    val item = reasonsArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        val tagsArr = json.optJSONArray("strategyTags")
        val tags = buildList {
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val item = tagsArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        val missingArr = json.optJSONArray("missingFields")
        val missing = buildList {
            if (missingArr != null) {
                for (i in 0 until missingArr.length()) {
                    val item = missingArr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }

        return CompleteTradePlan(
            symbol = finalSymbol,
            exchange = json.optString("exchange", "SCREENSHOT").ifBlank { "SCREENSHOT" },
            sourceType = "IMAGE",
            timeframe = finalTf,
            signal = SignalState.fromRaw(json.optString("signal", "WAIT")),
            currentPrice = optPosDouble("currentPrice"),
            entryLow = optPosDouble("entryLow"),
            entryHigh = optPosDouble("entryHigh"),
            stopLoss = optPosDouble("stopLoss"),
            tp1 = optPosDouble("tp1"),
            tp2 = optPosDouble("tp2"),
            tp3 = optPosDouble("tp3"),
            riskRewardRatio = json.optString("riskRewardRatio", "WAIT").ifBlank { "WAIT" },
            confidenceScore = json.optInt("confidenceScore", 50).coerceIn(0, 100),
            confidenceBreakdown = mapOf(
                "ICT" to json.optInt("ictScore", 0).coerceIn(0, 30),
                "SMC" to json.optInt("smcScore", 0).coerceIn(0, 30),
                "Price Action" to json.optInt("paScore", 0).coerceIn(0, 18),
                "Indicators" to json.optInt("indicatorScore", 0).coerceIn(0, 22)
            ),
            marketDirection = json.optString("marketDirection", "WAIT — Visual inspection required"),
            higherTimeframeBias = json.optString("higherTimeframeBias", "UNCONFIRMED"),
            liquidityTarget = json.optString("liquidityTarget", "Not clearly visible"),
            importantOrderBlocks = json.optString("importantOrderBlocks", "Not clearly visible"),
            fvgIfvgSummary = json.optString("fvgIfvgSummary", "Not clearly visible"),
            bosChochMssSummary = json.optString("bosChochMssSummary", "Not clearly visible"),
            entryConfirmation = json.optString("entryConfirmation", "Verify live candle structure before executing."),
            tradeInvalidation = json.optString("tradeInvalidation", "Re-check invalidation against live chart."),
            alternativeScenario = json.optString("alternativeScenario", "If structure fails, stand aside for fresh displacement."),
            supportingReasons = reasons,
            strategyTags = tags.take(10),
            uncertaintyNote = "IMAGE-BASED ESTIMATE: " + json.optString(
                "uncertaintyNote",
                "Values estimated from uploaded screenshot pixels; verify exact pricing on a live exchange feed."
            ),
            timestampMs = System.currentTimeMillis(),
            needsUserInput = json.optBoolean("needsUserInput", false) ||
                finalSymbol.equals("UNKNOWN", true) ||
                finalTf.equals("UNKNOWN", true),
            missingFields = missing
        )
    }
}
