package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AnnotationType
import com.example.data.model.Candle
import com.example.data.model.ChartAnnotation
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.formatPrice
import com.example.ui.theme.BearObFill
import com.example.ui.theme.BearRed
import com.example.ui.theme.BlueEntry
import com.example.ui.theme.BullBrightGreen
import com.example.ui.theme.BullGreen
import com.example.ui.theme.BullObFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EntryZoneFill
import com.example.ui.theme.FvgFill
import com.example.ui.theme.FvgYellow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiquidityPurple
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.Tp3Cyan
import com.example.ui.theme.VoidBlack
import com.example.ui.viewmodel.ChartOverlayFlags
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CandlestickChart(
    candles: List<Candle>,
    indicators: IndicatorSnapshot?,
    annotations: List<ChartAnnotation>,
    overlays: ChartOverlayFlags,
    modifier: Modifier = Modifier
) {
    if (candles.isEmpty()) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(VoidBlack)
                .border(1.dp, NavyBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Awaiting live exchange OHLCV feed...",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        return
    }

    var visibleCount by remember(candles.firstOrNull()?.openTimeMs) { mutableIntStateOf(64.coerceAtMost(candles.size)) }
    var scrollOffset by remember(candles.firstOrNull()?.openTimeMs) { mutableFloatStateOf(0f) }
    var selectedIdx by remember { mutableStateOf<Int?>(null) }

    val textMeasurer = rememberTextMeasurer()
    val axisStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = TextTertiary
        )
    }
    val tagStyle = remember {
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.US) }

    val endIndex = (candles.size - scrollOffset.roundToInt()).coerceIn(visibleCount.coerceAtMost(candles.size), candles.size)
    val startIndex = (endIndex - visibleCount).coerceAtLeast(0)
    val visibleCandles = candles.subList(startIndex, endIndex)
    val inspected = selectedIdx?.let { idx -> visibleCandles.getOrNull(idx) } ?: visibleCandles.lastOrNull()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VoidBlack)
            .border(1.dp, NavyBorder, RoundedCornerShape(14.dp))
    ) {
        // Crosshair OHLCV HUD
        inspected?.let { c ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavySurface.copy(alpha = 0.85f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "O ${formatPrice(c.open)}  H ${formatPrice(c.high)}  L ${formatPrice(c.low)}  C ${formatPrice(c.close)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (c.isBullish) BullBrightGreen else BearRed
                )
                Text(
                    text = timeFormatter.format(Date(c.openTimeMs)),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }

        // Main Candlestick + Overlay Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(candles.size) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (abs(zoom - 1f) > 0.01f) {
                            val next = (visibleCount / zoom).roundToInt().coerceIn(22, candles.size.coerceAtLeast(22))
                            visibleCount = next
                        }
                        if (abs(pan.x) > 0.5f) {
                            val step = visibleCount.toFloat() / size.width.coerceAtLeast(1)
                            scrollOffset = (scrollOffset + pan.x * step).coerceIn(
                                0f,
                                (candles.size - visibleCount).coerceAtLeast(0).toFloat()
                            )
                        }
                    }
                }
                .pointerInput(candles.size) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        val step = visibleCount.toFloat() / size.width.coerceAtLeast(1)
                        scrollOffset = (scrollOffset + dragAmount * step).coerceIn(
                            0f,
                            (candles.size - visibleCount).coerceAtLeast(0).toFloat()
                        )
                    }
                }
                .pointerInput(visibleCandles.size) {
                    detectTapGestures(
                        onTap = { pos ->
                            val chartW = size.width * 0.80f
                            val ratio = (pos.x / chartW).coerceIn(0f, 0.999f)
                            selectedIdx = (ratio * visibleCandles.size).toInt().coerceIn(0, visibleCandles.lastIndex)
                        },
                        onDoubleTap = {
                            selectedIdx = null
                            scrollOffset = 0f
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rightAxisWidth = 68.dp.toPx()
                val topPad = 14.dp.toPx()
                val bottomPad = 20.dp.toPx()
                val plotW = (size.width - rightAxisWidth).coerceAtLeast(10f)
                val fullPlotH = (size.height - topPad - bottomPad).coerceAtLeast(20f)
                val volHeight = if (overlays.showVolume) fullPlotH * 0.16f else 0f
                val pricePlotH = fullPlotH - volHeight

                var minPrice = visibleCandles.minOf { it.low }
                var maxPrice = visibleCandles.maxOf { it.high }

                if (overlays.showAnnotations) {
                    annotations.forEach { ann ->
                        val insideRange = ann.priceLow > minPrice * 0.82 && ann.priceHigh < maxPrice * 1.18
                        if (insideRange) {
                            minPrice = minOf(minPrice, ann.priceLow)
                            maxPrice = maxOf(maxPrice, ann.priceHigh)
                        }
                    }
                }

                val pad = ((maxPrice - minPrice) * 0.08).coerceAtLeast(maxPrice * 0.001)
                minPrice -= pad
                maxPrice += pad
                val range = (maxPrice - minPrice).coerceAtLeast(1e-8)

                fun priceToY(p: Double): Float =
                    topPad + ((maxPrice - p) / range).toFloat() * pricePlotH

                val stepX = plotW / visibleCandles.size.coerceAtLeast(1)
                val bodyW = (stepX * 0.62f).coerceIn(2f, 18f)

                // Horizontal grid + price axis
                val gridLines = 5
                for (i in 0..gridLines) {
                    val frac = i.toFloat() / gridLines
                    val y = topPad + frac * pricePlotH
                    val p = maxPrice - frac * range
                    drawLine(
                        color = Color(0xFF102038),
                        start = Offset(0f, y),
                        end = Offset(plotW, y),
                        strokeWidth = 1f
                    )
                    val label = textMeasurer.measure(formatPrice(p), axisStyle)
                    drawText(
                        textLayoutResult = label,
                        topLeft = Offset(plotW + 6.dp.toPx(), y - label.size.height / 2f)
                    )
                }

                // Institutional Annotations (Section 6 color specification)
                if (overlays.showAnnotations) {
                    annotations.forEach { ann ->
                        val yTop = priceToY(ann.priceHigh).coerceIn(topPad, topPad + pricePlotH)
                        val yBot = priceToY(ann.priceLow).coerceIn(topPad, topPad + pricePlotH)
                        val localStart = ((ann.startIndex - startIndex).coerceAtLeast(0)) * stepX
                        when (ann.type) {
                            AnnotationType.ENTRY_ZONE -> {
                                drawRect(
                                    color = EntryZoneFill,
                                    topLeft = Offset(plotW * 0.35f, yTop),
                                    size = Size(plotW * 0.65f, (yBot - yTop).coerceAtLeast(6f))
                                )
                                drawLine(BlueEntry, Offset(plotW * 0.35f, yTop), Offset(plotW, yTop), 2f)
                                drawLine(BlueEntry, Offset(plotW * 0.35f, yBot), Offset(plotW, yBot), 2f)
                            }
                            AnnotationType.BULLISH_OB -> {
                                drawRect(
                                    color = BullObFill,
                                    topLeft = Offset(localStart, yTop),
                                    size = Size((plotW - localStart).coerceAtLeast(24f), (yBot - yTop).coerceAtLeast(8f))
                                )
                            }
                            AnnotationType.BEARISH_OB -> {
                                drawRect(
                                    color = BearObFill,
                                    topLeft = Offset(localStart, yTop),
                                    size = Size((plotW - localStart).coerceAtLeast(24f), (yBot - yTop).coerceAtLeast(8f))
                                )
                            }
                            AnnotationType.FVG -> {
                                drawRect(
                                    color = FvgFill,
                                    topLeft = Offset(localStart, yTop),
                                    size = Size((plotW - localStart).coerceAtLeast(24f), (yBot - yTop).coerceAtLeast(6f))
                                )
                            }
                            AnnotationType.STOP_LOSS -> drawDashedLevel(ann.label, yBot, plotW, BearRed, textMeasurer, tagStyle)
                            AnnotationType.TP1 -> drawDashedLevel(ann.label, yBot, plotW, BullGreen, textMeasurer, tagStyle)
                            AnnotationType.TP2 -> drawDashedLevel(ann.label, yBot, plotW, BullBrightGreen, textMeasurer, tagStyle)
                            AnnotationType.TP3 -> drawDashedLevel(ann.label, yBot, plotW, Tp3Cyan, textMeasurer, tagStyle)
                            AnnotationType.LIQUIDITY -> drawDashedLevel(ann.label, yBot, plotW, LiquidityPurple, textMeasurer, tagStyle, dash = floatArrayOf(10f, 8f))
                        }
                    }
                }

                // Bollinger Bands
                if (overlays.showBollinger && indicators != null) {
                    drawIndicatorLine(indicators.bbUpperSeries, startIndex, endIndex, stepX, Color(0x6640C4FF), ::priceToY)
                    drawIndicatorLine(indicators.bbLowerSeries, startIndex, endIndex, stepX, Color(0x6640C4FF), ::priceToY)
                }

                // Volume Histogram
                if (overlays.showVolume) {
                    val maxVol = visibleCandles.maxOf { it.volume }.coerceAtLeast(1e-8)
                    val volBaseY = topPad + fullPlotH
                    visibleCandles.forEachIndexed { idx, c ->
                        val x = idx * stepX + stepX / 2f
                        val h = ((c.volume / maxVol) * (volHeight * 0.9f)).toFloat()
                        drawRect(
                            color = (if (c.isBullish) BullGreen else BearRed).copy(alpha = 0.25f),
                            topLeft = Offset(x - bodyW / 2f, volBaseY - h),
                            size = Size(bodyW, h)
                        )
                    }
                }

                // Candlesticks
                visibleCandles.forEachIndexed { idx, c ->
                    val x = idx * stepX + stepX / 2f
                    val col = if (c.isBullish) BullBrightGreen else BearRed
                    drawLine(
                        color = col,
                        start = Offset(x, priceToY(c.high)),
                        end = Offset(x, priceToY(c.low)),
                        strokeWidth = 1.6f
                    )
                    val openY = priceToY(c.open)
                    val closeY = priceToY(c.close)
                    val topY = minOf(openY, closeY)
                    val bodyH = abs(closeY - openY).coerceAtLeast(2f)
                    drawRect(
                        color = col,
                        topLeft = Offset(x - bodyW / 2f, topY),
                        size = Size(bodyW, bodyH)
                    )
                }

                // EMAs & VWAP
                if (overlays.showEma && indicators != null) {
                    drawIndicatorLine(indicators.ema9Series, startIndex, endIndex, stepX, Color(0xFF00E5FF), ::priceToY)
                    drawIndicatorLine(indicators.ema21Series, startIndex, endIndex, stepX, Color(0xFF2979FF), ::priceToY)
                    drawIndicatorLine(indicators.ema50Series, startIndex, endIndex, stepX, Color(0xFFFFB74D), ::priceToY)
                    drawIndicatorLine(indicators.ema200Series, startIndex, endIndex, stepX, Color(0xFFE040FB), ::priceToY)
                }
                if (overlays.showVwap && indicators != null) {
                    drawIndicatorLine(indicators.vwapSeries, startIndex, endIndex, stepX, FvgYellow, ::priceToY)
                }

                // Current price line + pill
                val lastPrice = candles.last().close
                val curY = priceToY(lastPrice).coerceIn(topPad, topPad + pricePlotH)
                drawLine(
                    color = ElectricCyan.copy(alpha = 0.7f),
                    start = Offset(0f, curY),
                    end = Offset(plotW, curY),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
                val pillLayout = textMeasurer.measure(formatPrice(lastPrice), tagStyle)
                drawRoundRect(
                    color = ElectricCyan,
                    topLeft = Offset(plotW + 2.dp.toPx(), curY - 9.dp.toPx()),
                    size = Size(rightAxisWidth - 4.dp.toPx(), 18.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                )
                drawText(
                    textLayoutResult = pillLayout,
                    topLeft = Offset(plotW + 6.dp.toPx(), curY - pillLayout.size.height / 2f)
                )

                // Crosshair vertical line
                selectedIdx?.let { idx ->
                    if (idx in visibleCandles.indices) {
                        val x = idx * stepX + stepX / 2f
                        drawLine(
                            color = TextSecondary.copy(alpha = 0.65f),
                            start = Offset(x, topPad),
                            end = Offset(x, topPad + fullPlotH),
                            strokeWidth = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))
                        )
                    }
                }

                // Time axis labels
                val ticks = 4
                for (t in 0..ticks) {
                    val idx = ((visibleCandles.lastIndex * t) / ticks).coerceIn(0, visibleCandles.lastIndex)
                    val x = idx * stepX
                    val lbl = textMeasurer.measure(timeFormatter.format(Date(visibleCandles[idx].openTimeMs)), axisStyle)
                    drawText(
                        textLayoutResult = lbl,
                        topLeft = Offset(x.coerceIn(2f, plotW - lbl.size.width), size.height - bottomPad + 4.dp.toPx())
                    )
                }
            }
        }

        // Optional RSI Sub-Pane
        if (overlays.showRsiPane && indicators != null && indicators.rsiSeries.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(Color(0xFF050A13))
                    .border(0.5.dp, NavyBorder)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val plotW = size.width - 68.dp.toPx()
                    val stepX = plotW / visibleCandles.size.coerceAtLeast(1)
                    val y70 = size.height * (1f - 70f / 100f)
                    val y30 = size.height * (1f - 30f / 100f)
                    drawLine(BearRed.copy(alpha = 0.35f), Offset(0f, y70), Offset(plotW, y70), 1f)
                    drawLine(BullGreen.copy(alpha = 0.35f), Offset(0f, y30), Offset(plotW, y30), 1f)
                    val path = Path()
                    var started = false
                    for (i in startIndex until endIndex) {
                        val v = indicators.rsiSeries.getOrNull(i) ?: continue
                        val x = (i - startIndex) * stepX + stepX / 2f
                        val y = size.height * (1f - (v.toFloat().coerceIn(0f, 100f) / 100f))
                        if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                    }
                    drawPath(path, ElectricCyan, style = Stroke(width = 2f))
                }
                Text(
                    text = "RSI(14) ${indicators.rsi14?.let { String.format("%.1f", it) } ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Optional MACD Histogram Sub-Pane
        if (overlays.showMacdPane && indicators != null && indicators.macdHistSeries.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Color(0xFF050A13))
                    .border(0.5.dp, NavyBorder)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val plotW = size.width - 68.dp.toPx()
                    val stepX = plotW / visibleCandles.size.coerceAtLeast(1)
                    val slice = indicators.macdHistSeries.subList(
                        startIndex.coerceAtMost(indicators.macdHistSeries.size),
                        endIndex.coerceAtMost(indicators.macdHistSeries.size)
                    )
                    val maxAbs = slice.filterNotNull().maxOfOrNull { abs(it) }?.coerceAtLeast(1e-8) ?: 1.0
                    val midY = size.height / 2f
                    slice.forEachIndexed { idx, v ->
                        if (v != null) {
                            val h = ((abs(v) / maxAbs) * (midY * 0.85f)).toFloat()
                            val x = idx * stepX + stepX / 2f
                            drawRect(
                                color = if (v >= 0) BullGreen.copy(alpha = 0.7f) else BearRed.copy(alpha = 0.7f),
                                topLeft = Offset(x - stepX * 0.3f, if (v >= 0) midY - h else midY),
                                size = Size((stepX * 0.6f).coerceAtLeast(2f), h.coerceAtLeast(1f))
                            )
                        }
                    }
                }
                Text(
                    text = "MACD",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIndicatorLine(
    series: List<Double?>,
    startIndex: Int,
    endIndex: Int,
    stepX: Float,
    color: Color,
    priceToY: (Double) -> Float
) {
    if (series.isEmpty()) return
    val path = Path()
    var started = false
    val safeEnd = endIndex.coerceAtMost(series.size)
    for (i in startIndex until safeEnd) {
        val v = series[i] ?: continue
        val x = (i - startIndex) * stepX + stepX / 2f
        val y = priceToY(v)
        if (!started) {
            path.moveTo(x, y)
            started = true
        } else {
            path.lineTo(x, y)
        }
    }
    if (started) {
        drawPath(path = path, color = color, style = Stroke(width = 1.9f))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDashedLevel(
    label: String,
    y: Float,
    plotW: Float,
    color: Color,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    textStyle: TextStyle,
    dash: FloatArray = floatArrayOf(8f, 6f)
) {
    drawLine(
        color = color.copy(alpha = 0.85f),
        start = Offset(0f, y),
        end = Offset(plotW, y),
        strokeWidth = 1.8f,
        pathEffect = PathEffect.dashPathEffect(dash)
    )
    val measured = textMeasurer.measure(label, textStyle)
    drawRoundRect(
        color = color.copy(alpha = 0.88f),
        topLeft = Offset(4.dp.toPx(), y - measured.size.height - 2.dp.toPx()),
        size = Size(measured.size.width + 8.dp.toPx(), measured.size.height + 2.dp.toPx()),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(8.dp.toPx(), y - measured.size.height - 1.dp.toPx())
    )
}
