package com.maditrade.replay.util

import com.maditrade.replay.domain.Candle

data class SwingPoint(
    val index: Int,
    val price: Double,
    val isHigh: Boolean
)

/**
 * Strictly causal swing detector. A pivot at index i is only confirmed
 * when index i + rightBars <= candles.lastIndex (no lookahead).
 */
object SwingDetector {

    fun findSwings(
        candles: List<Candle>,
        leftBars: Int = 2,
        rightBars: Int = 2
    ): List<SwingPoint> {
        val out = mutableListOf<SwingPoint>()
        if (candles.size < leftBars + rightBars + 1) return out

        val lastCandidate = candles.size - 1 - rightBars
        for (i in leftBars..lastCandidate) {
            val h = candles[i].high
            val l = candles[i].low

            var isSwingHigh = true
            var isSwingLow = true

            for (j in (i - leftBars)..(i + rightBars)) {
                if (j == i) continue
                if (candles[j].high >= h) isSwingHigh = false
                if (candles[j].low <= l) isSwingLow = false
                if (!isSwingHigh && !isSwingLow) break
            }

            if (isSwingHigh) out.add(SwingPoint(i, h, isHigh = true))
            if (isSwingLow) out.add(SwingPoint(i, l, isHigh = false))
        }
        return out
    }

    fun recentSwingHigh(candles: List<Candle>, leftBars: Int = 2, rightBars: Int = 2): SwingPoint? {
        return findSwings(candles, leftBars, rightBars).lastOrNull { it.isHigh }
    }

    fun recentSwingLow(candles: List<Candle>, leftBars: Int = 2, rightBars: Int = 2): SwingPoint? {
        return findSwings(candles, leftBars, rightBars).lastOrNull { !it.isHigh }
    }
}
