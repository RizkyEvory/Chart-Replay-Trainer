package com.maditrade.replay.engine.replay

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.OutcomeResult
import com.maditrade.replay.domain.OutcomeType
import com.maditrade.replay.domain.TradeDirection

/**
 * Evaluates trade outcome strictly separate from grading score (BAGIAN 6).
 * Conservative rule: if both SL and TP are hit on the same candle, SL ALWAYS wins (LOSS).
 */
object OutcomeTracker {

    fun evaluate(
        candles: List<Candle>,
        decision: Decision,
        upToIndex: Int = candles.lastIndex
    ): OutcomeResult? {
        val start = decision.commitIndex + 1
        val end = upToIndex.coerceAtMost(candles.lastIndex)
        if (start > end) return null

        for (i in start..end) {
            val c = candles[i]
            val slHit = when (decision.direction) {
                TradeDirection.LONG -> c.low <= decision.sl
                TradeDirection.SHORT -> c.high >= decision.sl
            }
            val tpHit = when (decision.direction) {
                TradeDirection.LONG -> c.high >= decision.tp
                TradeDirection.SHORT -> c.low <= decision.tp
            }

            if (slHit && tpHit) {
                return OutcomeResult(
                    type = OutcomeType.LOSS,
                    hitIndex = i,
                    realizedR = -1.0,
                    hitCandleTime = c.t,
                    reason = "SL & TP tersentuh di candle yang sama (aturan konservatif: SL FIRST)."
                )
            }
            if (slHit) {
                return OutcomeResult(
                    type = OutcomeType.LOSS,
                    hitIndex = i,
                    realizedR = -1.0,
                    hitCandleTime = c.t,
                    reason = "SL tersentuh pada bar ${i + 1}."
                )
            }
            if (tpHit) {
                return OutcomeResult(
                    type = OutcomeType.WIN,
                    hitIndex = i,
                    realizedR = decision.rrRatio,
                    hitCandleTime = c.t,
                    reason = "TP tersentuh pada bar ${i + 1}."
                )
            }
        }
        return null
    }

    fun skipped(reason: String = "Sesi di-skip sebelum SL/TP tersentuh."): OutcomeResult =
        OutcomeResult(
            type = OutcomeType.SKIPPED,
            hitIndex = null,
            realizedR = 0.0,
            hitCandleTime = null,
            reason = reason
        )
}
