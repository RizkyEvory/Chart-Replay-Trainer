package com.maditrade.replay

import com.maditrade.replay.data.db.SessionEntity
import com.maditrade.replay.data.db.StatEntity
import com.maditrade.replay.engine.stats.StatisticsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class StatisticsTest {

    private fun sampleStats(): List<StatEntity> = listOf(
        StatEntity(1, 101, "BBCA.JK", "LONG", "SMC", "A", "WIN", 2.0, 2.0, 0.8, 84, 1000L),
        StatEntity(2, 102, "BTCUSDT", "SHORT", "WYCKOFF", "D", "LOSS", -1.0, 1.8, 1.5, 42, 2000L)
    )

    private fun sampleSessions(): List<SessionEntity> = listOf(
        SessionEntity(101, "BBCA.JK", "1d", 1, 2, 30, 900, 1000, "A", 84, "WIN", 2.0),
        SessionEntity(102, "BTCUSDT", "1h", 1, 2, 35, 1900, 2000, "D", 42, "LOSS", -1.0)
    )

    @Test
    fun `export CSV twice produces byte-identical string`() {
        val rows = sampleStats()
        val csv1 = StatisticsCalculator.exportStatsToCsv(rows)
        val csv2 = StatisticsCalculator.exportStatsToCsv(rows)
        assertEquals(csv1, csv2)
    }

    @Test
    fun `statistics strictly separate process quality from outcome counts`() {
        val calc = StatisticsCalculator.calculate(sampleSessions(), sampleStats())
        assertEquals(2, calc.process.totalSessions)
        assertEquals(63.0, calc.process.avgScore, 1e-6)
        assertEquals(1, calc.process.gradeCounts["A"])
        assertEquals(1, calc.process.gradeCounts["D"])
        assertEquals(1, calc.outcome.winCount)
        assertEquals(1, calc.outcome.lossCount)
        assertEquals(1.0, calc.outcome.totalRealizedR, 1e-6)
    }
}
