package com.maditrade.replay.util

import com.maditrade.replay.domain.Candle
import kotlin.math.abs
import kotlin.math.max

object Indicators {

    /**
     * Wilder's Average True Range (deterministic, operates strictly on supplied candles).
     */
    fun atr(candles: List<Candle>, period: Int = 14): Double {
        if (candles.isEmpty()) return 0.0
        if (candles.size == 1) return candles[0].high - candles[0].low

        val trueRanges = DoubleArray(candles.size - 1)
        for (i in 1 until candles.size) {
            val curr = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                curr.high - curr.low,
                max(abs(curr.high - prevClose), abs(curr.low - prevClose))
            )
            trueRanges[i - 1] = tr
        }

        val p = period.coerceAtLeast(1)
        if (trueRanges.size <= p) {
            return trueRanges.average()
        }

        var value = 0.0
        for (i in 0 until p) {
            value += trueRanges[i]
        }
        value /= p.toDouble()

        for (i in p until trueRanges.size) {
            value = ((value * (p - 1)) + trueRanges[i]) / p.toDouble()
        }
        return value
    }

    /**
     * Exponential Moving Average series aligned with input candles.
     */
    fun emaSeries(candles: List<Candle>, period: Int): List<Double> {
        if (candles.isEmpty()) return emptyList()
        val p = period.coerceAtLeast(1)
        val k = 2.0 / (p + 1.0)
        val out = ArrayList<Double>(candles.size)
        var ema = candles[0].close
        out.add(ema)
        for (i in 1 until candles.size) {
            ema = candles[i].close * k + ema * (1.0 - k)
            out.add(ema)
        }
        return out
    }

    fun emaLast(candles: List<Candle>, period: Int): Double {
        return emaSeries(candles, period).lastOrNull() ?: 0.0
    }

    /**
     * Wilder RSI(14) series aligned with input candles.
     */
    fun rsiSeries(candles: List<Candle>, period: Int = 14): List<Double> {
        val n = candles.size
        if (n == 0) return emptyList()
        val result = MutableList(n) { 50.0 }
        if (n <= period) return result

        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = candles[i].close - candles[i - 1].close
            if (diff >= 0) gainSum += diff else lossSum -= diff
        }

        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        result[period] = computeRsi(avgGain, avgLoss)

        for (i in (period + 1) until n) {
            val diff = candles[i].close - candles[i - 1].close
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
            result[i] = computeRsi(avgGain, avgLoss)
        }
        return result
    }

    private fun computeRsi(avgGain: Double, avgLoss: Double): Double {
        if (avgLoss == 0.0) return if (avgGain == 0.0) 50.0 else 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    fun avgVolume(candles: List<Candle>, lookback: Int = 20): Double {
        if (candles.isEmpty()) return 0.0
        val start = (candles.size - lookback).coerceAtLeast(0)
        var sum = 0.0
        for (i in start until candles.size) {
            sum += candles[i].volume
        }
        return sum / (candles.size - start).coerceAtLeast(1)
    }
}
