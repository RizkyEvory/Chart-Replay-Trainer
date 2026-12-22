package com.maditrade.replay.engine.stats

import com.maditrade.replay.data.db.SessionEntity
import com.maditrade.replay.data.db.StatEntity
import java.util.Locale

data class CategoryBreakdown(
    val label: String,
    val count: Int,
    val avgScore: Double,
    val avgGrade: String
)

data class ProcessStats(
    val totalSessions: Int,
    val gradeCounts: Map<String, Int>, // A, B, C, D
    val avgScore: Double,
    val avgDecisionRr: Double,
    val avgRiskPct: Double,
    val strategyBreakdown: List<CategoryBreakdown>,
    val symbolBreakdown: List<CategoryBreakdown>,
    val directionBreakdown: List<CategoryBreakdown>
)

data class OutcomeStats(
    val winCount: Int,
    val lossCount: Int,
    val skippedCount: Int,
    val totalRealizedR: Double
)

data class FullStatistics(
    val process: ProcessStats,
    val outcome: OutcomeStats
)

/**
 * Deterministic statistics calculator (BAGIAN 7).
 * Strictly separates PROCESS QUALITY from TRADE OUTCOME.
 * Never outputs or labels "win rate".
 */
object StatisticsCalculator {

    fun calculate(sessions: List<SessionEntity>, stats: List<StatEntity>): FullStatistics {
        val gradeCounts = linkedMapOf("A" to 0, "B" to 0, "C" to 0, "D" to 0)
        sessions.forEach { s ->
            gradeCounts[s.grade] = (gradeCounts[s.grade] ?: 0) + 1
        }

        // Deduplicate by sessionId for session-level averages (since 1 session can have multiple strategy rows)
        val perSession = stats.groupBy { it.sessionId }.mapNotNull { (_, rows) -> rows.firstOrNull() }
        val avgScore = if (sessions.isNotEmpty()) sessions.map { it.totalScore }.average() else 0.0
        val avgRr = if (perSession.isNotEmpty()) perSession.map { it.decisionRr }.average() else 0.0
        val avgRisk = if (perSession.isNotEmpty()) perSession.map { it.riskPct }.average() else 0.0

        val strategyBreakdown = stats
            .groupBy { it.strategy }
            .entries
            .sortedBy { it.key }
            .map { (k, rows) ->
                val avg = rows.map { it.totalScore }.average()
                CategoryBreakdown(k, rows.size, avg, scoreToGrade(avg))
            }

        val symbolBreakdown = perSession
            .groupBy { it.symbol }
            .entries
            .sortedBy { it.key }
            .map { (k, rows) ->
                val avg = rows.map { it.totalScore }.average()
                CategoryBreakdown(k, rows.size, avg, scoreToGrade(avg))
            }

        val directionBreakdown = perSession
            .groupBy { it.direction }
            .entries
            .sortedBy { it.key }
            .map { (k, rows) ->
                val avg = rows.map { it.totalScore }.average()
                CategoryBreakdown(k, rows.size, avg, scoreToGrade(avg))
            }

        val winCount = sessions.count { it.outcome == "WIN" }
        val lossCount = sessions.count { it.outcome == "LOSS" }
        val skippedCount = sessions.count { it.outcome == "SKIPPED" }
        val totalR = sessions.sumOf { it.realizedR }

        return FullStatistics(
            process = ProcessStats(
                totalSessions = sessions.size,
                gradeCounts = gradeCounts,
                avgScore = avgScore,
                avgDecisionRr = avgRr,
                avgRiskPct = avgRisk,
                strategyBreakdown = strategyBreakdown,
                symbolBreakdown = symbolBreakdown,
                directionBreakdown = directionBreakdown
            ),
            outcome = OutcomeStats(
                winCount = winCount,
                lossCount = lossCount,
                skippedCount = skippedCount,
                totalRealizedR = totalR
            )
        )
    }

    /**
     * Deterministic CSV export with explicit columns and stable ordering.
     * Calling twice on identical records ALWAYS produces byte-identical output.
     */
    fun exportStatsToCsv(stats: List<StatEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("session_id,symbol,direction,strategy,grade,total_score,decision_rr,risk_pct,outcome,r_multiple,created_at")
        val sorted = stats.sortedWith(compareBy<StatEntity> { it.createdAt }.thenBy { it.sessionId }.thenBy { it.strategy })
        for (row in sorted) {
            sb.append(row.sessionId).append(',')
                .append(row.symbol).append(',')
                .append(row.direction).append(',')
                .append(row.strategy).append(',')
                .append(row.grade).append(',')
                .append(row.totalScore).append(',')
                .append(String.format(Locale.US, "%.4f", row.decisionRr)).append(',')
                .append(String.format(Locale.US, "%.4f", row.riskPct)).append(',')
                .append(row.outcome).append(',')
                .append(String.format(Locale.US, "%.4f", row.rMultiple)).append(',')
                .append(row.createdAt)
                .append('\n')
        }
        return sb.toString()
    }

    fun scoreToGrade(score: Double): String = when {
        score >= 80.0 -> "A"
        score >= 65.0 -> "B"
        score >= 50.0 -> "C"
        else -> "D"
    }
}
