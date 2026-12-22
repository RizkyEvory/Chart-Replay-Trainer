package com.maditrade.replay

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.StrategyId
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.engine.strategies.StrategyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrategyFixturesTest {

    @Test
    fun `wyckoff spring triggers LONG when bar sweeps 20-bar low and closes back inside`() {
        val bars = MutableList(25) { i ->
            Candle(1000L + i * 1000L, 100.0, 103.0, 98.0, 100.5, 1000.0)
        }
        // Final bar sweeps below 98 (to 96.5) and closes bullish at 99.5 on elevated volume
        bars.add(Candle(30_000L, 98.0, 100.0, 96.5, 99.5, 1500.0))

        val sig = StrategyEngine.evaluateWyckoff(bars)
        assertTrue("Expected Wyckoff Spring to trigger", sig.triggered)
        assertEquals(TradeDirection.LONG, sig.direction)
    }

    @Test
    fun `all 7 strategies return deterministic results with matching IDs`() {
        val bars = (0 until 40).map { i ->
            val p = 100.0 + (i % 5) * 0.5
            Candle(1000L + i * 1000L, p, p + 1.5, p - 1.2, p + 0.3, 1200.0)
        }
        val first = StrategyEngine.evaluateAll(bars)
        val second = StrategyEngine.evaluateAll(bars)
        assertEquals(7, first.size)
        assertEquals(StrategyId.entries.toSet(), first.map { it.strategy }.toSet())
        assertEquals(first, second)
    }
}
