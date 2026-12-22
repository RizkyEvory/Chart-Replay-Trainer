package com.maditrade.replay

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.OutcomeType
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.engine.replay.OutcomeTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class OutcomeTrackerTest {

    @Test
    fun `same candle SL and TP touch resolves conservatively as LOSS (SL FIRST)`() {
        val candles = listOf(
            Candle(1L, 100.0, 101.0, 99.0, 100.0, 100.0),
            // Candle 1 touches BOTH SL (98) and TP (104)
            Candle(2L, 100.0, 105.0, 97.0, 101.0, 200.0)
        )
        val longDecision = Decision(0, TradeDirection.LONG, 100.0, 98.0, 104.0, 1.0, 10_000.0, 0.01, 1.0)
        val outcome = OutcomeTracker.evaluate(candles, longDecision)
        assertNotNull(outcome)
        assertEquals(OutcomeType.LOSS, outcome!!.type)
        assertEquals(-1.0, outcome.realizedR, 1e-6)
    }

    @Test
    fun `TP hit before SL resolves as WIN with realized R equal to decision RR`() {
        val candles = listOf(
            Candle(1L, 100.0, 101.0, 99.0, 100.0, 100.0),
            Candle(2L, 100.0, 102.0, 99.0, 101.5, 100.0),
            Candle(3L, 101.5, 105.0, 101.0, 104.5, 150.0)
        )
        val decision = Decision(0, TradeDirection.LONG, 100.0, 98.0, 104.0, 1.0, 10_000.0, 0.01, 1.0)
        val outcome = OutcomeTracker.evaluate(candles, decision)
        assertNotNull(outcome)
        assertEquals(OutcomeType.WIN, outcome!!.type)
        assertEquals(2.0, outcome.realizedR, 1e-6)
    }
}
