package com.maditrade.replay.engine.strategies

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.MarketBias
import com.maditrade.replay.domain.StrategyId
import com.maditrade.replay.domain.StrategySignal
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.util.Indicators
import com.maditrade.replay.util.SwingDetector
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class StructureLevels(
    val levels: List<Double>,
    val orderBlockPrice: Double?,
    val fvgPrice: Double?,
    val ema20: Double,
    val nearestSwingHigh: Double?,
    val nearestSwingLow: Double?
)

/**
 * Deterministic 7-strategy rule engine.
 * Strictly causal: ONLY inspects the supplied candle slice (0..commitIndex).
 * Zero randomness, zero ML, zero future access.
 */
object StrategyEngine {

    fun evaluateAll(candles: List<Candle>): List<StrategySignal> {
        if (candles.size < 15) {
            return StrategyId.entries.map {
                StrategySignal(it, triggered = false, direction = null, reason = "Data kurang (< 15 bar)")
            }
        }
        return listOf(
            evaluateSmc(candles),
            evaluateWyckoff(candles),
            evaluateSupplyDemand(candles),
            evaluateVolumeProfile(candles),
            evaluateMomentumDivergence(candles),
            evaluateVcp(candles),
            evaluateFibonacci(candles)
        )
    }

    /**
     * Deterministic HTF-proxy bias derived strictly from revealed candles.
     */
    fun computeBias(candles: List<Candle>): MarketBias {
        if (candles.size < 20) return MarketBias.NONE
        val ema20 = Indicators.emaSeries(candles, 20)
        val slowPeriod = if (candles.size >= 50) 50 else 30
        val emaSlow = Indicators.emaSeries(candles, slowPeriod)
        val last = candles.last().close
        val fast = ema20.last()
        val slow = emaSlow.last()
        val atr = Indicators.atr(candles, 14).coerceAtLeast(1e-9)
        val spread = (fast - slow) / atr
        val prevSlow = emaSlow[(emaSlow.size - 5).coerceAtLeast(0)]
        val rising = slow >= prevSlow
        val falling = slow <= prevSlow

        return when {
            spread > 0.25 && last >= fast * 0.995 && rising -> MarketBias.BULLISH
            spread < -0.25 && last <= fast * 1.005 && falling -> MarketBias.BEARISH
            else -> MarketBias.NONE
        }
    }

    fun extractStructureLevels(candles: List<Candle>): StructureLevels {
        val levels = mutableListOf<Double>()
        val ema20 = Indicators.emaLast(candles, 20)
        if (ema20 > 0.0) levels.add(ema20)

        val swings = SwingDetector.findSwings(candles, leftBars = 2, rightBars = 2)
        val swingHigh = swings.lastOrNull { it.isHigh }?.price
        val swingLow = swings.lastOrNull { !it.isHigh }?.price
        if (swingHigh != null) levels.add(swingHigh)
        if (swingLow != null) levels.add(swingLow)

        val obPrice = detectOrderBlock(candles)?.second
        val fvgPrice = detectFvg(candles)?.second
        if (obPrice != null) levels.add(obPrice)
        if (fvgPrice != null) levels.add(fvgPrice)

        return StructureLevels(
            levels = levels,
            orderBlockPrice = obPrice,
            fvgPrice = fvgPrice,
            ema20 = ema20,
            nearestSwingHigh = swingHigh,
            nearestSwingLow = swingLow
        )
    }

    // 1. SMC: Break of Structure / Order Block / Fair Value Gap retest
    fun evaluateSmc(candles: List<Candle>): StrategySignal {
        val atr = Indicators.atr(candles, 14).coerceAtLeast(1e-9)
        val last = candles.last()
        val swings = SwingDetector.findSwings(candles, 2, 2)
        val lastHigh = swings.lastOrNull { it.isHigh }
        val lastLow = swings.lastOrNull { !it.isHigh }

        val ob = detectOrderBlock(candles)
        val fvg = detectFvg(candles)

        // Bullish BOS or OB/FVG touch
        if (lastHigh != null && last.close > lastHigh.price && last.isBullish) {
            return StrategySignal(
                StrategyId.SMC, true, TradeDirection.LONG,
                "Bullish BOS di atas swing high", lastHigh.price
            )
        }
        if (lastLow != null && last.close < lastLow.price && !last.isBullish) {
            return StrategySignal(
                StrategyId.SMC, true, TradeDirection.SHORT,
                "Bearish BOS di bawah swing low", lastLow.price
            )
        }
        if (ob != null && abs(last.close - ob.second) <= atr * 0.8) {
            return StrategySignal(
                StrategyId.SMC, true, ob.first,
                "Retest Order Block (${ob.first.label})", ob.second
            )
        }
        if (fvg != null && abs(last.close - fvg.second) <= atr * 0.6) {
            return StrategySignal(
                StrategyId.SMC, true, fvg.first,
                "Retest Fair Value Gap (${fvg.first.label})", fvg.second
            )
        }
        return StrategySignal(StrategyId.SMC, false, null, "Tidak ada BOS/OB/FVG aktif")
    }

    // 2. Wyckoff: Spring (sweep below range low then close back inside) / Upthrust
    fun evaluateWyckoff(candles: List<Candle>): StrategySignal {
        if (candles.size < 22) {
            return StrategySignal(StrategyId.WYCKOFF, false, null, "Window range < 22 bar")
        }
        val window = candles.subList(candles.size - 21, candles.size - 1)
        val rangeHigh = window.maxOf { it.high }
        val rangeLow = window.minOf { it.low }
        val last = candles.last()
        val avgVol = Indicators.avgVolume(candles, 20)

        val isSpring = last.low < rangeLow && last.close > rangeLow && last.isBullish
        val isUpthrust = last.high > rangeHigh && last.close < rangeHigh && !last.isBullish
        val strongVol = avgVol <= 0.0 || last.volume >= avgVol * 0.9

        return when {
            isSpring && strongVol -> StrategySignal(
                StrategyId.WYCKOFF, true, TradeDirection.LONG,
                "Spring di bawah range 20-bar dengan close masuk", rangeLow
            )
            isUpthrust && strongVol -> StrategySignal(
                StrategyId.WYCKOFF, true, TradeDirection.SHORT,
                "Upthrust di atas range 20-bar dengan close masuk", rangeHigh
            )
            else -> StrategySignal(StrategyId.WYCKOFF, false, null, "Tidak ada Spring/Upthrust")
        }
    }

    // 3. Supply / Demand: reaction off strong impulse base zone
    fun evaluateSupplyDemand(candles: List<Candle>): StrategySignal {
        val atr = Indicators.atr(candles, 14).coerceAtLeast(1e-9)
        val last = candles.last()
        val lookbackStart = (candles.size - 25).coerceAtLeast(1)

        // Scan recent impulse departures backwards
        for (i in candles.size - 4 downTo lookbackStart) {
            val base = candles[i - 1]
            val impulse = candles[i]
            val body = abs(impulse.close - impulse.open)
            if (body >= atr * 1.4) {
                val isDemand = impulse.isBullish
                val zoneMid = (base.high + base.low) / 2.0
                if (isDemand && last.low <= base.high && last.close >= base.low && abs(last.close - zoneMid) <= atr * 1.0) {
                    return StrategySignal(
                        StrategyId.SUPPLY_DEMAND, true, TradeDirection.LONG,
                        "Harga merespons zona Demand", zoneMid
                    )
                }
                if (!isDemand && last.high >= base.low && last.close <= base.high && abs(last.close - zoneMid) <= atr * 1.0) {
                    return StrategySignal(
                        StrategyId.SUPPLY_DEMAND, true, TradeDirection.SHORT,
                        "Harga merespons zona Supply", zoneMid
                    )
                }
            }
        }
        return StrategySignal(StrategyId.SUPPLY_DEMAND, false, null, "Di luar zona Supply/Demand")
    }

    // 4. Volume Profile: proximity to high-volume node (POC) with rejection
    fun evaluateVolumeProfile(candles: List<Candle>): StrategySignal {
        val window = candles.takeLast(40)
        val minP = window.minOf { it.low }
        val maxP = window.maxOf { it.high }
        if (maxP <= minP) {
            return StrategySignal(StrategyId.VOLUME_PROFILE, false, null, "Range harga datar")
        }
        val bins = 12
        val step = (maxP - minP) / bins
        val volBins = DoubleArray(bins)
        for (c in window) {
            val typical = (c.high + c.low + c.close) / 3.0
            val idx = ((typical - minP) / step).toInt().coerceIn(0, bins - 1)
            volBins[idx] += c.volume.coerceAtLeast(1.0)
        }
        val pocIdx = volBins.indices.maxByOrNull { volBins[it] } ?: 0
        val pocPrice = minP + (pocIdx + 0.5) * step
        val atr = Indicators.atr(candles, 14).coerceAtLeast(1e-9)
        val last = candles.last()

        return if (abs(last.close - pocPrice) <= atr * 0.7) {
            val dir = if (last.isBullish) TradeDirection.LONG else TradeDirection.SHORT
            StrategySignal(
                StrategyId.VOLUME_PROFILE, true, dir,
                "Reaksi di dekat POC Volume Profile", pocPrice
            )
        } else {
            StrategySignal(StrategyId.VOLUME_PROFILE, false, null, "Jauh dari POC Volume Profile", pocPrice)
        }
    }

    // 5. Momentum Divergence: price vs RSI(14) divergence across last two swings
    fun evaluateMomentumDivergence(candles: List<Candle>): StrategySignal {
        if (candles.size < 25) {
            return StrategySignal(StrategyId.MOMENTUM_DIV, false, null, "Data < 25 bar untuk RSI div")
        }
        val rsi = Indicators.rsiSeries(candles, 14)
        val swings = SwingDetector.findSwings(candles, 2, 2)
        val lows = swings.filter { !it.isHigh }
        val highs = swings.filter { it.isHigh }

        if (lows.size >= 2) {
            val prev = lows[lows.size - 2]
            val curr = lows.last()
            if (curr.price < prev.price && rsi[curr.index] > rsi[prev.index] + 2.0) {
                return StrategySignal(
                    StrategyId.MOMENTUM_DIV, true, TradeDirection.LONG,
                    "Bullish RSI divergence (LL harga vs HL RSI)", curr.price
                )
            }
        }
        if (highs.size >= 2) {
            val prev = highs[highs.size - 2]
            val curr = highs.last()
            if (curr.price > prev.price && rsi[curr.index] < rsi[prev.index] - 2.0) {
                return StrategySignal(
                    StrategyId.MOMENTUM_DIV, true, TradeDirection.SHORT,
                    "Bearish RSI divergence (HH harga vs LH RSI)", curr.price
                )
            }
        }
        return StrategySignal(StrategyId.MOMENTUM_DIV, false, null, "Tidak ada divergensi RSI")
    }

    // 6. VCP: Volatility Contraction Pattern (recent 5-bar range < 55% of prior 15-bar range)
    fun evaluateVcp(candles: List<Candle>): StrategySignal {
        if (candles.size < 21) {
            return StrategySignal(StrategyId.VCP, false, null, "Data < 21 bar untuk VCP")
        }
        val prior = candles.subList(candles.size - 21, candles.size - 6)
        val tight = candles.subList(candles.size - 6, candles.size - 1)
        val last = candles.last()

        val priorRange = prior.maxOf { it.high } - prior.minOf { it.low }
        val tightRange = tight.maxOf { it.high } - tight.minOf { it.low }
        val tightHigh = tight.maxOf { it.high }
        val tightLow = tight.minOf { it.low }

        if (priorRange > 0.0 && tightRange < priorRange * 0.60) {
            if (last.close > tightHigh) {
                return StrategySignal(
                    StrategyId.VCP, true, TradeDirection.LONG,
                    "Breakout naik dari kontraksi VCP", tightHigh
                )
            }
            if (last.close < tightLow) {
                return StrategySignal(
                    StrategyId.VCP, true, TradeDirection.SHORT,
                    "Breakdown dari kontraksi VCP", tightLow
                )
            }
        }
        return StrategySignal(StrategyId.VCP, false, null, "Belum ada breakout VCP")
    }

    // 7. Fibonacci Retracement: close near 0.382 / 0.5 / 0.618 retracement of recent swing leg
    fun evaluateFibonacci(candles: List<Candle>): StrategySignal {
        val window = candles.takeLast(30)
        val high = window.maxOf { it.high }
        val low = window.minOf { it.low }
        val span = high - low
        if (span <= 0.0) {
            return StrategySignal(StrategyId.FIBONACCI, false, null, "Range datar")
        }
        val last = candles.last()
        val atr = Indicators.atr(candles, 14).coerceAtLeast(1e-9)
        val highIdx = window.indexOfFirst { it.high == high }
        val lowIdx = window.indexOfFirst { it.low == low }
        val isUpswing = lowIdx < highIdx

        val fibRatios = listOf(0.382, 0.5, 0.618)
        for (ratio in fibRatios) {
            val level = if (isUpswing) high - span * ratio else low + span * ratio
            if (abs(last.close - level) <= atr * 0.4) {
                val dir = if (isUpswing) TradeDirection.LONG else TradeDirection.SHORT
                return StrategySignal(
                    StrategyId.FIBONACCI, true, dir,
                    "Di area Fib ${String.format(java.util.Locale.US, "%.3f", ratio)}", level
                )
            }
        }
        return StrategySignal(StrategyId.FIBONACCI, false, null, "Di luar rasio emas Fib 0.382–0.618")
    }

    private fun detectOrderBlock(candles: List<Candle>): Pair<TradeDirection, Double>? {
        val atr = Indicators.atr(candles, 14).coerceAtLeast(1e-9)
        val end = (candles.size - 2).coerceAtLeast(1)
        val start = (candles.size - 22).coerceAtLeast(1)
        for (i in end downTo start) {
            val prev = candles[i - 1]
            val curr = candles[i]
            val body = abs(curr.close - curr.open)
            if (body >= atr * 1.2) {
                if (curr.isBullish && !prev.isBullish) {
                    return TradeDirection.LONG to ((prev.open + prev.low) / 2.0)
                }
                if (!curr.isBullish && prev.isBullish) {
                    return TradeDirection.SHORT to ((prev.open + prev.high) / 2.0)
                }
            }
        }
        return null
    }

    private fun detectFvg(candles: List<Candle>): Pair<TradeDirection, Double>? {
        val start = (candles.size - 16).coerceAtLeast(2)
        for (i in candles.size - 1 downTo start) {
            val c1 = candles[i - 2]
            val c3 = candles[i]
            if (c3.low > c1.high) {
                return TradeDirection.LONG to ((c3.low + c1.high) / 2.0)
            }
            if (c3.high < c1.low) {
                return TradeDirection.SHORT to ((c3.high + c1.low) / 2.0)
            }
        }
        return null
    }
}
