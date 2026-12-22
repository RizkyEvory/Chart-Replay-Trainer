package com.maditrade.replay.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "candles",
    primaryKeys = ["symbol", "tf", "t"]
)
data class CandleEntity(
    val symbol: String,
    val tf: String,
    val t: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closed: Boolean = true
)

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val symbol: String,
    val tf: String,
    @ColumnInfo(name = "start_ts") val startTs: Long,
    @ColumnInfo(name = "end_ts") val endTs: Long,
    @ColumnInfo(name = "commit_index") val commitIndex: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "finished_at") val finishedAt: Long,
    val grade: String,
    @ColumnInfo(name = "total_score") val totalScore: Int,
    val outcome: String, // WIN, LOSS, SKIPPED
    @ColumnInfo(name = "realized_r") val realizedR: Double
)

@Entity(
    tableName = "decisions",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("session_id")]
)
data class DecisionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    val direction: String,
    val entry: Double,
    val sl: Double,
    val tp: Double,
    @ColumnInfo(name = "lot_size") val lotSize: Double,
    @ColumnInfo(name = "risk_pct") val riskPct: Double,
    @ColumnInfo(name = "rr_ratio") val rrRatio: Double,
    @ColumnInfo(name = "account_balance") val accountBalance: Double,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val locked: Boolean = true
)

@Entity(
    tableName = "score_components",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ScoreComponentEntity(
    @PrimaryKey @ColumnInfo(name = "session_id") val sessionId: Long,
    val setup: Int,
    val entry: Int,
    val sl: Int,
    val tp: Int,
    val risk: Int,
    val bias: Int,
    @ColumnInfo(name = "TOTAL") val total: Int
)

@Entity(tableName = "stats")
data class StatEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    val symbol: String,
    val direction: String,
    val strategy: String, // e.g., "SMC", "WYCKOFF", or "NONE"
    val grade: String,
    val outcome: String,
    @ColumnInfo(name = "r_multiple") val rMultiple: Double,
    @ColumnInfo(name = "decision_rr") val decisionRr: Double,
    @ColumnInfo(name = "risk_pct") val riskPct: Double,
    @ColumnInfo(name = "total_score") val totalScore: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String
)

data class SessionWithDetails(
    val session: SessionEntity,
    val decision: DecisionEntity?,
    val scores: ScoreComponentEntity?
)
