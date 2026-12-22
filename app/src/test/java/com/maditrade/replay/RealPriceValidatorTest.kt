package com.maditrade.replay

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.domain.ValidationResult
import com.maditrade.replay.engine.grading.RealPriceValidator
import org.junit.Assert.assertTrue
import org.junit.Test

class RealPriceValidatorTest {

    private fun uniformCandles(count: Int = 30): List<Candle> {
        return (0 until count).map { i ->
            // Each bar range = 2.0 -> ATR(14) = 2.0
            Candle(1700000000000L + i * 3_600_000L, 100.0, 101.0, 99.0, 100.0, 500.0)
        }
    }

    @Test
    fun `rejects SL tighter than 0_5 ATR`() {
        val candles = uniformCandles(30)
        // ATR = 2.0, min SL = 1.0 -> SL dist 0.6 (0.3 ATR) must be rejected
        val decision = Decision(29, TradeDirection.LONG, 100.0, 99.4, 103.0, 1.0, 10_000.0, 0.01, 1.0)
        val res = RealPriceValidator.validate(candles, decision)
        assertTrue(res is ValidationResult.Invalid)
        assertTrue((res as ValidationResult.Invalid).message.contains("terlalu dekat"))
    }

    @Test
    fun `rejects SL wider than 5 ATR`() {
        val candles = uniformCandles(30)
        // ATR = 2.0, max SL = 10.0 -> SL dist 12.0 (6.0 ATR) must be rejected
        val decision = Decision(29, TradeDirection.LONG, 100.0, 88.0, 120.0, 1.0, 10_000.0, 0.01, 1.0)
        val res = RealPriceValidator.validate(candles, decision)
        assertTrue(res is ValidationResult.Invalid)
        assertTrue((res as ValidationResult.Invalid).message.contains("terlalu jauh"))
    }

    @Test
    fun `rejects inverted LONG sides`() {
        val candles = uniformCandles(30)
        val decision = Decision(29, TradeDirection.LONG, 100.0, 102.0, 104.0, 1.0, 10_000.0, 0.01, 1.0)
        val res = RealPriceValidator.validate(candles, decision)
        assertTrue(res is ValidationResult.Invalid)
    }

    @Test
    fun `rejects entry outside current candle range when limit disabled`() {
        val candles = uniformCandles(30)
        val decision = Decision(29, TradeDirection.LONG, 105.0, 103.0, 110.0, 1.0, 10_000.0, 0.01, 1.0)
        val res = RealPriceValidator.validate(candles, decision, allowLimitFromPreviousBars = false)
        assertTrue(res is ValidationResult.Invalid)
    }

    @Test
    fun `accepts valid LONG decision within ATR and price bounds`() {
        val candles = uniformCandles(30)
        val decision = Decision(29, TradeDirection.LONG, 100.0, 98.0, 104.0, 1.0, 10_000.0, 0.01, 1.0)
        val res = RealPriceValidator.validate(candles, decision)
        assertTrue(res is ValidationResult.Valid)
    }
}
