package com.maditrade.replay.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ReplayDao {
    // --- Candles ---
    @Query("SELECT * FROM candles WHERE symbol = :symbol AND tf = :tf ORDER BY t ASC")
    suspend fun getCandles(symbol: String, tf: String): List<CandleEntity>

    @Query("SELECT COUNT(*) FROM candles WHERE symbol = :symbol AND tf = :tf")
    suspend fun countCandles(symbol: String, tf: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCandles(items: List<CandleEntity>)

    @Query("DELETE FROM candles WHERE symbol = :symbol AND tf = :tf AND t NOT IN (SELECT t FROM candles WHERE symbol = :symbol AND tf = :tf ORDER BY t DESC LIMIT :limit)")
    suspend fun trimCandles(symbol: String, tf: String, limit: Int = 5000)

    @Query("SELECT DISTINCT symbol FROM candles ORDER BY symbol ASC")
    fun observeCachedSymbols(): Flow<List<String>>

    @Query("SELECT MAX(t) FROM candles WHERE symbol = :symbol AND tf = :tf")
    suspend fun getLatestCandleTimestamp(symbol: String, tf: String): Long?

    // --- Sessions & Decisions ---
    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Insert
    suspend fun insertDecision(decision: DecisionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScoreComponents(score: ScoreComponentEntity)

    @Insert
    suspend fun insertStats(stats: List<StatEntity>)

    @Transaction
    suspend fun saveCompletedSession(
        session: SessionEntity,
        decision: DecisionEntity,
        scores: ScoreComponentEntity,
        strategiesTriggered: List<String>
    ): Long {
        val sessionId = insertSession(session)
        insertDecision(decision.copy(sessionId = sessionId))
        insertScoreComponents(scores.copy(sessionId = sessionId))
        val strategyTags = if (strategiesTriggered.isEmpty()) listOf("NONE") else strategiesTriggered
        val statRows = strategyTags.map { strat ->
            StatEntity(
                sessionId = sessionId,
                symbol = session.symbol,
                direction = decision.direction,
                strategy = strat,
                grade = session.grade,
                outcome = session.outcome,
                rMultiple = session.realizedR,
                decisionRr = decision.rrRatio,
                riskPct = decision.riskPct,
                totalScore = session.totalScore,
                createdAt = session.finishedAt
            )
        }
        insertStats(statRows)
        return sessionId
    }

    @Query("SELECT * FROM sessions ORDER BY finished_at DESC")
    fun observeSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY finished_at DESC")
    suspend fun getAllSessions(): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): SessionEntity?

    @Query("SELECT * FROM decisions WHERE session_id = :sessionId LIMIT 1")
    suspend fun getDecisionForSession(sessionId: Long): DecisionEntity?

    @Query("SELECT * FROM score_components WHERE session_id = :sessionId LIMIT 1")
    suspend fun getScoresForSession(sessionId: Long): ScoreComponentEntity?

    @Query("DELETE FROM sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    // --- Stats ---
    @Query("SELECT * FROM stats ORDER BY created_at DESC")
    fun observeAllStats(): Flow<List<StatEntity>>

    @Query("SELECT * FROM stats ORDER BY created_at ASC")
    suspend fun getAllStatsSync(): List<StatEntity>

    // --- Settings ---
    @Query("SELECT value FROM settings WHERE key = :key LIMIT 1")
    suspend fun getSetting(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSetting(setting: SettingEntity)
}
