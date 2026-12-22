package com.maditrade.replay

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.engine.grading.Grader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GraderTest {

    private fun fixtureCandles(count: Int = 40): List<Candle> {
        val base = 100.0
        return (0 until count).map { i ->
            val close = base + i * 0.5
            Candle(
                t = 1700000000000L + i * 3_600_000L,
                open = close - 0.3,
                high = close + 0.8,
                low = close - 0.8,
                close = close,
                volume = 1000.0 + i * 10
            )
        }
    }

    @Test
    fun `deterministic grading produces identical score across 100 calls`() {
        val candles = fixtureCandles(40)
        val decision = Decision(
            commitIndex = 39,
            direction = TradeDirection.LONG,
            entry = candles.last().close,
            sl = candles.last().close - 2.0,
            tp = candles.last().close + 4.5,
            lotSize = 0.5,
            accountBalance = 10_000.0,
            pipSize = 0.01,
            contractSize = 10.0,
            createdAt = 1L
        )
        val baseline = Grader.grade(candles, decision)
        repeat(100) {
            val current = Grader.grade(candles, decision)
            assertEquals(baseline.components, current.components)
            assertEquals(baseline.checklist, current.checklist)
        }
    }

    @Test
    fun `risk sizing awards 6 for le 1pct, 3 for le 2pct, 0 for gt 5pct`() {
        val candles = fixtureCandles(40)
        val last = candles.last().close

        // Risk = 2.0 * 1.0 * 40 = 80 / 10000 = 0.8% -> 6/10
        val lowRisk = Decision(39, TradeDirection.LONG, last, last - 2.0, last + 4.0, 40.0, 10_000.0, 0.01, 1.0)
        assertEquals(6, Grader.grade(candles, lowRisk).components.risk)

        // Risk = 2.0 * 1.0 * 80 = 160 / 10000 = 1.6% -> 3/10
        val midRisk = Decision(39, TradeDirection.LONG, last, last - 2.0, last + 4.0, 80.0, 10_000.0, 0.01, 1.0)
        assertEquals(3, Grader.grade(candles, midRisk).components.risk)

        // Risk = 2.0 * 1.0 * 300 = 600 / 10000 = 6.0% -> 0/10
        val highRisk = Decision(39, TradeDirection.LONG, last, last - 2.0, last + 4.0, 300.0, 10_000.0, 0.01, 1.0)
        assertEquals(0, Grader.grade(candles, highRisk).components.risk)
    }

    @Test
    fun `tp quality awards 12 points for RR ge 2_0 and 8 points for RR 1_5`() {
        val candles = fixtureCandles(40)
        val last = candles.last().close
        val rr15 = Decision(39, TradeDirection.LONG, last, last - 2.0, last + 3.0, 10.0, 10_000.0, 0.01, 1.0)
        val rr22 = Decision(39, TradeDirection.LONG, last, last - 2.0, last + 4.4, 10.0, 10_000.0, 0.01, 1.0)
        assertTrue(Grader.grade(candles, rr15).components.tp >= 8)
        assertTrue(Grader.grade(candles, rr22).components.tp >= 12)
    }
}
