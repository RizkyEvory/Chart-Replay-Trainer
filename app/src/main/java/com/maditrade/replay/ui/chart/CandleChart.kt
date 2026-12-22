package com.maditrade.replay.ui.chart

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.StrategyId
import com.maditrade.replay.domain.StrategySignal
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.ui.theme.AccentBlue
import com.maditrade.replay.ui.theme.AccentCyan
import com.maditrade.replay.ui.theme.AccentPurple
import com.maditrade.replay.ui.theme.AmberPrimary
import com.maditrade.replay.ui.theme.BgObsidian
import com.maditrade.replay.ui.theme.BgSurface1
import com.maditrade.replay.ui.theme.DownRed
import com.maditrade.replay.ui.theme.DownRedZone
import com.maditrade.replay.ui.theme.GhostBoxFill
import com.maditrade.replay.ui.theme.GhostBoxStroke
import com.maditrade.replay.ui.theme.LineSubtle
import com.maditrade.replay.ui.theme.TextMuted
import com.maditrade.replay.ui.theme.TextPrimary
import com.maditrade.replay.ui.theme.TextSecondary
import com.maditrade.replay.ui.theme.UpGreen
import com.maditrade.replay.ui.theme.UpGreenZone
import com.maditrade.replay.ui.theme.monoStyle
import com.maditrade.replay.util.Indicators
import com.maditrade.replay.util.TimeUtils
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Jetpack Compose Canvas candlestick chart engine.
 * - ZERO third-party chart libraries, ZERO WebView.
 * - Renders ONLY revealed candles; unrevealed slots on the right are gray "?" ghost boxes.
 * - Supports pan (strictly within revealed candles), pinch zoom, double-tap reset, crosshair OHLC.
 * - Overlays: active strategy key levels/EMA20, Decision Entry/SL/TP lines + Risk/Reward shaded zones.
 */
@Composable
fun ReplayCandleChart(
    visibleCandles: List<Candle>,
    remainingHiddenBars: Int,
    timeframe: String,
    decimals: Int,
    showVolume: Boolean,
    committedDecision: Decision?,
    draftEntry: Double?,
    draftSl: Double?,
    draftTp: Double?,
    draftDirection: TradeDirection,
    enabledOverlays: Set<StrategyId>,
    strategySignals: List<StrategySignal>,
    modifier: Modifier = Modifier
) {
    // Viewport controls (max 500 bars rendered)
    var barsVisible by remember { mutableFloatStateOf(48f) }
    var scrollBackBars by remember { mutableFloatStateOf(0f) }
    var crosshairIndex by remember { mutableIntStateOf(-1) }
    var showCrosshair by remember { mutableStateOf(false) }

    val ghostSlotsToShow = remainingHiddenBars.coerceIn(0, 8)
    val ema20Series = remember(visibleCandles) {
        if (visibleCandles.isNotEmpty()) Indicators.emaSeries(visibleCandles, 20) else emptyList()
    }

    val activeDecisionEntry = committedDecision?.entry ?: draftEntry
    val activeDecisionSl = committedDecision?.sl ?: draftSl
    val activeDecisionTp = committedDecision?.tp ?: draftTp
    val activeCommitIdx = committedDecision?.commitIndex

    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = TextSecondary.toArgb()
            textSize = 26f
            typeface = Typeface.MONOSPACE
        }
    }
    val pillTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = BgObsidian.toArgb()
            textSize = 25f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val ghostTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = TextMuted.toArgb()
            textSize = 28f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .background(BgObsidian)
            .border(1.dp, LineSubtle, RoundedCornerShape(10.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(visibleCandles.size) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (visibleCandles.isEmpty()) return@detectTransformGestures
                        showCrosshair = false
                        val newVisible = (barsVisible / zoom).coerceIn(14f, 500f)
                        barsVisible = newVisible
                        val chartWidth = (size.width - 140f).coerceAtLeast(100f)
                        val barStep = chartWidth / (barsVisible + ghostSlotsToShow)
                        val deltaBars = pan.x / barStep
                        val maxScroll = (visibleCandles.size - barsVisible.toInt()).coerceAtLeast(0).toFloat()
                        scrollBackBars = (scrollBackBars + deltaBars).coerceIn(0f, maxScroll)
                    }
                }
                .pointerInput(visibleCandles.size, ghostSlotsToShow) {
                    detectTapGestures(
                        onDoubleTap = {
                            barsVisible = 48f
                            scrollBackBars = 0f
                            showCrosshair = false
                        },
                        onTap = { offset ->
                            if (visibleCandles.isEmpty()) return@detectTapGestures
                            val rightAxisW = 136f
                            val plotW = (size.width - rightAxisW).coerceAtLeast(60f)
                            if (offset.x > plotW) {
                                showCrosshair = false
                                return@detectTapGestures
                            }
                            val countToDraw = barsVisible.roundToInt().coerceIn(14, visibleCandles.size.coerceAtLeast(14))
                            val endIdx = (visibleCandles.size - 1 - scrollBackBars.roundToInt())
                                .coerceIn(0, visibleCandles.lastIndex)
                            val startIdx = (endIdx - countToDraw + 1).coerceAtLeast(0)
                            val totalSlots = (endIdx - startIdx + 1) + (if (scrollBackBars < 0.5f) ghostSlotsToShow else 0)
                            val step = plotW / totalSlots.coerceAtLeast(1)
                            val tappedSlot = (offset.x / step).toInt()
                            val idx = startIdx + tappedSlot
                            if (idx in startIdx..endIdx) {
                                if (showCrosshair && crosshairIndex == idx) {
                                    showCrosshair = false
                                } else {
                                    crosshairIndex = idx
                                    showCrosshair = true
                                }
                            } else {
                                showCrosshair = false
                            }
                        }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            val rightAxisW = 136f
            val bottomAxisH = 44f
            val topPad = 24f
            val plotW = (w - rightAxisW).coerceAtLeast(80f)
            val plotH = (h - bottomAxisH - topPad).coerceAtLeast(80f)
            val volumeH = if (showVolume) plotH * 0.18f else 0f
            val pricePlotH = plotH - volumeH

            // Horizontal & vertical gridlines
            for (g in 0..4) {
                val gy = topPad + (pricePlotH * g / 4f)
                drawLine(
                    color = LineSubtle,
                    start = Offset(0f, gy),
                    end = Offset(plotW, gy),
                    strokeWidth = 1f
                )
            }
            drawLine(
                color = LineSubtle,
                start = Offset(plotW, 0f),
                end = Offset(plotW, h - bottomAxisH),
                strokeWidth = 1.5f
            )
            drawLine(
                color = LineSubtle,
                start = Offset(0f, h - bottomAxisH),
                end = Offset(w, h - bottomAxisH),
                strokeWidth = 1.5f
            )

            if (visibleCandles.isEmpty()) {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawText(
                        "Memuat candle historis...",
                        plotW / 2f,
                        topPad + pricePlotH / 2f,
                        ghostTextPaint
                    )
                }
                return@Canvas
            }

            val windowBars = barsVisible.roundToInt().coerceIn(14, 500)
            val endIdx = (visibleCandles.size - 1 - scrollBackBars.roundToInt())
                .coerceIn(0, visibleCandles.lastIndex)
            val startIdx = (endIdx - windowBars + 1).coerceAtLeast(0)
            val slice = visibleCandles.subList(startIdx, endIdx + 1)
            val drawGhosts = scrollBackBars < 0.5f && ghostSlotsToShow > 0
            val activeGhostCount = if (drawGhosts) ghostSlotsToShow else 0
            val totalSlots = (slice.size + activeGhostCount).coerceAtLeast(1)
            val slotW = plotW / totalSlots
            val candleW = (slotW * 0.66f).coerceIn(3f, 26f)

            // Price bounds (auto-scale including decision overlay lines so SL/TP remain visible)
            var minP = slice.minOf { it.low }
            var maxP = slice.maxOf { it.high }
            if (activeDecisionEntry != null && activeDecisionEntry.isFinite()) {
                minP = min(minP, activeDecisionEntry)
                maxP = max(maxP, activeDecisionEntry)
            }
            if (activeDecisionSl != null && activeDecisionSl.isFinite()) {
                minP = min(minP, activeDecisionSl)
                maxP = max(maxP, activeDecisionSl)
            }
            if (activeDecisionTp != null && activeDecisionTp.isFinite()) {
                minP = min(minP, activeDecisionTp)
                maxP = max(maxP, activeDecisionTp)
            }
            val rawSpan = (maxP - minP).coerceAtLeast(maxP * 0.004)
            val pad = rawSpan * 0.10
            val pMin = minP - pad
            val pMax = maxP + pad
            val pSpan = (pMax - pMin).coerceAtLeast(1e-9)

            fun priceToY(p: Double): Float {
                val frac = ((p - pMin) / pSpan).toFloat().coerceIn(-0.2f, 1.2f)
                return topPad + pricePlotH * (1f - frac)
            }

            // Right price axis labels
            drawIntoCanvas { canvas ->
                for (g in 0..4) {
                    val priceVal = pMax - (pSpan * g / 4.0)
                    val gy = topPad + (pricePlotH * g / 4f)
                    labelPaint.color = TextSecondary.toArgb()
                    labelPaint.textAlign = Paint.Align.LEFT
                    canvas.nativeCanvas.drawText(
                        TimeUtils.formatPrice(priceVal, decimals),
                        plotW + 10f,
                        gy + 9f,
                        labelPaint
                    )
                }
            }

            // Risk & Reward shaded zones (drawn behind candles)
            if (activeDecisionEntry != null && activeDecisionSl != null && activeDecisionTp != null) {
                val zoneStartIdx = if (activeCommitIdx != null) {
                    (activeCommitIdx - startIdx).coerceIn(0, slice.size)
                } else {
                    (slice.size - 1).coerceAtLeast(0)
                }
                val startX = zoneStartIdx * slotW
                val zoneW = (plotW - startX).coerceAtLeast(0f)
                val yEntry = priceToY(activeDecisionEntry)
                val ySl = priceToY(activeDecisionSl)
                val yTp = priceToY(activeDecisionTp)

                // Risk zone (Entry -> SL)
                drawRect(
                    color = DownRedZone,
                    topLeft = Offset(startX, min(yEntry, ySl)),
                    size = Size(zoneW, kotlin.math.abs(ySl - yEntry))
                )
                // Reward zone (Entry -> TP)
                drawRect(
                    color = UpGreenZone,
                    topLeft = Offset(startX, min(yEntry, yTp)),
                    size = Size(zoneW, kotlin.math.abs(yTp - yEntry))
                )
            }

            // Strategy overlays strictly from revealed candles
            val activeLevelSignals = strategySignals.filter {
                it.triggered && it.strategy in enabledOverlays && it.keyPrice != null
            }
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            activeLevelSignals.forEach { sig ->
                val y = priceToY(sig.keyPrice!!)
                val col = when (sig.strategy) {
                    StrategyId.SMC -> AccentPurple
                    StrategyId.WYCKOFF -> AccentCyan
                    StrategyId.SUPPLY_DEMAND -> AccentBlue
                    StrategyId.VOLUME_PROFILE -> AmberPrimary
                    StrategyId.MOMENTUM_DIV -> UpGreen
                    StrategyId.VCP -> AccentBlue
                    StrategyId.FIBONACCI -> AmberPrimary
                }
                drawLine(
                    color = col.copy(alpha = 0.65f),
                    start = Offset(0f, y),
                    end = Offset(plotW, y),
                    strokeWidth = 1.6f,
                    pathEffect = dashEffect
                )
            }

            // EMA 20 line overlay when SMC/SD/VCP toggled
            if (enabledOverlays.isNotEmpty() && ema20Series.size == visibleCandles.size) {
                val path = Path()
                for (i in slice.indices) {
                    val emaVal = ema20Series[startIdx + i]
                    val x = i * slotW + slotW / 2f
                    val y = priceToY(emaVal)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color = AccentBlue.copy(alpha = 0.7f), style = Stroke(width = 2.2f))
            }

            // Volume bars
            val maxVol = if (showVolume) slice.maxOf { it.volume }.coerceAtLeast(1.0) else 1.0
            val volBottomY = topPad + plotH

            // Revealed Candlesticks
            for (i in slice.indices) {
                val c = slice[i]
                val cx = i * slotW + slotW / 2f
                val color = if (c.isBullish) UpGreen else DownRed

                if (showVolume) {
                    val vh = ((c.volume / maxVol) * (volumeH * 0.85f)).toFloat()
                    drawRect(
                        color = color.copy(alpha = 0.30f),
                        topLeft = Offset(cx - candleW / 2f, volBottomY - vh),
                        size = Size(candleW, vh)
                    )
                }

                // Wick
                drawLine(
                    color = color,
                    start = Offset(cx, priceToY(c.high)),
                    end = Offset(cx, priceToY(c.low)),
                    strokeWidth = 2f
                )

                // Body
                val yOpen = priceToY(c.open)
                val yClose = priceToY(c.close)
                val bodyTop = min(yOpen, yClose)
                val bodyH = kotlin.math.abs(yClose - yOpen).coerceAtLeast(2.2f)
                drawRect(
                    color = color,
                    topLeft = Offset(cx - candleW / 2f, bodyTop),
                    size = Size(candleW, bodyH)
                )

                // Mark commit bar subtly with amber vertical marker
                if (activeCommitIdx != null && (startIdx + i) == activeCommitIdx) {
                    drawLine(
                        color = AmberPrimary.copy(alpha = 0.45f),
                        start = Offset(cx, topPad),
                        end = Offset(cx, topPad + plotH),
                        strokeWidth = 1.6f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }
            }

            // Unrevealed FUTURE GHOST CANDLES ("?" gray boxes — NO future data leaked!)
            if (activeGhostCount > 0) {
                val ghostDash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                val boxTop = topPad + pricePlotH * 0.24f
                val boxH = pricePlotH * 0.52f
                for (g in 0 until activeGhostCount) {
                    val slotIdx = slice.size + g
                    val gx = slotIdx * slotW + slotW / 2f
                    val boxW = (slotW * 0.68f).coerceAtLeast(10f)
                    drawRoundRect(
                        color = GhostBoxFill,
                        topLeft = Offset(gx - boxW / 2f, boxTop),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = GhostBoxStroke,
                        topLeft = Offset(gx - boxW / 2f, boxTop),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 1.2f, pathEffect = ghostDash)
                    )
                    if (boxW >= 18f) {
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawText(
                                "?",
                                gx,
                                boxTop + boxH / 2f + 10f,
                                ghostTextPaint
                            )
                        }
                    }
                }
            }

            // Last revealed price line & pill
            val lastClose = visibleCandles.last().close
            val lastY = priceToY(lastClose)
            drawLine(
                color = AmberPrimary.copy(alpha = 0.55f),
                start = Offset(0f, lastY),
                end = Offset(plotW, lastY),
                strokeWidth = 1.4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
            )
            drawPricePill(
                plotW = plotW,
                y = lastY,
                text = TimeUtils.formatPrice(lastClose, decimals),
                bgColor = AmberPrimary,
                textPaint = pillTextPaint
            )

            // Decision Horizontal Lines (Entry / SL / TP)
            fun drawLevelLine(price: Double, tag: String, lineColor: Color) {
                val ly = priceToY(price)
                val lineStartX = if (activeCommitIdx != null) {
                    ((activeCommitIdx - startIdx).coerceIn(0, slice.size)) * slotW
                } else {
                    0f
                }
                drawLine(
                    color = lineColor,
                    start = Offset(lineStartX, ly),
                    end = Offset(plotW, ly),
                    strokeWidth = 2.6f
                )
                drawPricePill(
                    plotW = plotW,
                    y = ly,
                    text = "$tag ${TimeUtils.formatPrice(price, decimals)}",
                    bgColor = lineColor,
                    textPaint = pillTextPaint
                )
            }

            activeDecisionEntry?.let { drawLevelLine(it, "E", AmberPrimary) }
            activeDecisionSl?.let { drawLevelLine(it, "SL", DownRed) }
            activeDecisionTp?.let { drawLevelLine(it, "TP", UpGreen) }

            // Time Axis Labels (WIB)
            val labelCount = 3
            drawIntoCanvas { canvas ->
                labelPaint.color = TextMuted.toArgb()
                for (l in 0 until labelCount) {
                    val idxInSlice = ((slice.size - 1) * l / (labelCount - 1).coerceAtLeast(1)).coerceIn(0, slice.lastIndex)
                    val x = idxInSlice * slotW + slotW / 2f
                    labelPaint.textAlign = when (l) {
                        0 -> Paint.Align.LEFT
                        labelCount - 1 -> Paint.Align.RIGHT
                        else -> Paint.Align.CENTER
                    }
                    canvas.nativeCanvas.drawText(
                        TimeUtils.formatWibShort(slice[idxInSlice].t, timeframe),
                        x.coerceIn(8f, plotW - 8f),
                        h - 14f,
                        labelPaint
                    )
                }
            }

            // Crosshair
            if (showCrosshair && crosshairIndex in startIdx..endIdx) {
                val rel = crosshairIndex - startIdx
                val cx = rel * slotW + slotW / 2f
                val cy = priceToY(visibleCandles[crosshairIndex].close)
                drawLine(
                    color = TextSecondary.copy(alpha = 0.65f),
                    start = Offset(cx, topPad),
                    end = Offset(cx, topPad + plotH),
                    strokeWidth = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                )
                drawLine(
                    color = TextSecondary.copy(alpha = 0.65f),
                    start = Offset(0f, cy),
                    end = Offset(plotW, cy),
                    strokeWidth = 1.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                )
            }
        }

        // Crosshair OHLC floating strip
        if (showCrosshair && crosshairIndex in visibleCandles.indices) {
            val c = visibleCandles[crosshairIndex]
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(BgSurface1.copy(alpha = 0.92f), RoundedCornerShape(6.dp))
                    .border(1.dp, LineSubtle, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "#${crosshairIndex + 1}",
                    style = monoStyle(10, FontWeight.Bold, AmberPrimary)
                )
                Text("O ${TimeUtils.formatPrice(c.open, decimals)}", style = monoStyle(10, color = TextPrimary))
                Text("H ${TimeUtils.formatPrice(c.high, decimals)}", style = monoStyle(10, color = UpGreen))
                Text("L ${TimeUtils.formatPrice(c.low, decimals)}", style = monoStyle(10, color = DownRed))
                Text("C ${TimeUtils.formatPrice(c.close, decimals)}", style = monoStyle(10, color = TextPrimary))
            }
        }

        // Subtle direction badge if draft or locked decision active
        if (committedDecision != null) {
            val col = if (committedDecision.direction == TradeDirection.LONG) UpGreen else DownRed
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 56.dp, top = 8.dp)
                    .background(BgSurface1.copy(alpha = 0.9f), RoundedCornerShape(4.dp))
                    .border(1.dp, col.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    "LOCKED ${committedDecision.direction.label}",
                    style = monoStyle(9, FontWeight.Bold, col)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPricePill(
    plotW: Float,
    y: Float,
    text: String,
    bgColor: Color,
    textPaint: Paint
) {
    val pillW = (size.width - plotW - 6f).coerceAtLeast(80f)
    val pillH = 30f
    val clampedY = y.coerceIn(pillH / 2f + 2f, size.height - 62f)
    drawRoundRect(
        color = bgColor,
        topLeft = Offset(plotW + 3f, clampedY - pillH / 2f),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawIntoCanvas { canvas ->
        textPaint.textAlign = Paint.Align.LEFT
        val display = if (text.length > 10) text.take(10) else text
        canvas.nativeCanvas.drawText(
            display,
            plotW + 8f,
            clampedY + 9f,
            textPaint
        )
    }
}
