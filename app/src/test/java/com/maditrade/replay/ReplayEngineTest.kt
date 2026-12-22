package com.maditrade.replay

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.engine.replay.CommitOutcome
import com.maditrade.replay.engine.replay.ReplayEngine
import com.maditrade.replay.engine.replay.ReplayPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplayEngineTest {

    private fun buildDataset(total: Int = 60, tailSpike: Double = 0.0): List<Candle> {
        return (0 until total).map { i ->
            val extra = if (i >= 35) tailSpike else 0.0
            val p = 100.0 + extra
            Candle(1700000000000L + i * 3_600_000L, p, p + 1.0, p - 1.0, p, 1000.0)
        }
    }

    @Test
    fun `no lookahead - wildly changing future candles does not alter commit score`() {
        val datasetA = buildDataset(60, tailSpike = 0.0)
        val datasetB = buildDataset(60, tailSpike = 5000.0)

        val engineA = ReplayEngine(datasetA, initialRevealCount = 30)
        val engineB = ReplayEngine(datasetB, initialRevealCount = 30)

        val raw = Decision(29, TradeDirection.LONG, 100.0, 98.0, 104.0, 1.0, 10_000.0, 0.01, 1.0)
        val resA = engineA.commitDecision(raw) as CommitOutcome.Committed
        val resB = engineB.commitDecision(raw) as CommitOutcome.Committed

        assertEquals(resA.gradeResult.components, resB.gradeResult.components)
        assertEquals(resA.gradeResult.checklist, resB.gradeResult.checklist)
        assertEquals(30, engineA.visibleCandles().size)
    }

    @Test
    fun `anti hindsight - cannot edit, double commit, or step back once committed`() {
        val engine = ReplayEngine(buildDataset(50), initialRevealCount = 25)
        val raw = Decision(24, TradeDirection.LONG, 100.0, 98.0, 104.0, 1.0, 10_000.0, 0.01, 1.0)

        val first = engine.commitDecision(raw)
        assertTrue(first is CommitOutcome.Committed)
        assertEquals(ReplayPhase.DECIDED, engine.phase)
        assertTrue(engine.isLocked)

        val second = engine.commitDecision(raw.copy(tp = 110.0))
        assertTrue(second is CommitOutcome.Rejected)
        assertFalse(engine.stepPrev())
    }

    @Test
    fun `score does not change after play forward reaches outcome`() {
        val candles = buildDataset(50).toMutableList()
        candles[26] = Candle(candles[26].t, 100.0, 106.0, 99.5, 105.0, 2000.0)
        val engine = ReplayEngine(candles, initialRevealCount = 25)
        val raw = Decision(24, TradeDirection.LONG, 100.0, 98.0, 104.0, 1.0, 10_000.0, 0.01, 1.0)

        val committed = engine.commitDecision(raw) as CommitOutcome.Committed
        val scoreAtCommit = committed.gradeResult.components.total

        engine.skipToFinish()
        assertEquals(ReplayPhase.FINISHED, engine.phase)
        assertEquals(scoreAtCommit, engine.gradeResult?.components?.total)
    }
}
