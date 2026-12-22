package com.maditrade.replay.data.repo

import com.maditrade.replay.data.db.CandleEntity
import com.maditrade.replay.data.db.DecisionEntity
import com.maditrade.replay.data.db.ReplayDao
import com.maditrade.replay.data.db.ScoreComponentEntity
import com.maditrade.replay.data.db.SessionEntity
import com.maditrade.replay.data.db.SessionWithDetails
import com.maditrade.replay.data.db.SettingEntity
import com.maditrade.replay.data.db.StatEntity
import com.maditrade.replay.data.provider.BinanceProvider
import com.maditrade.replay.data.provider.CsvImportProvider
import com.maditrade.replay.data.provider.FetchResult
import com.maditrade.replay.data.provider.Lq45AssetProvider
import com.maditrade.replay.data.provider.TwelveDataProvider
import com.maditrade.replay.data.provider.YahooProvider
import com.maditrade.replay.domain.AssetClass
import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.GradeResult
import com.maditrade.replay.domain.OutcomeResult
import com.maditrade.replay.domain.SymbolCatalog
import kotlinx.coroutines.flow.Flow
import java.io.InputStream

class ReplayRepository(
    private val dao: ReplayDao,
    private val binanceProvider: BinanceProvider,
    private val yahooProvider: YahooProvider,
    private val twelveDataProvider: TwelveDataProvider,
    private val lq45AssetProvider: Lq45AssetProvider
) {
    val sessions: Flow<List<SessionEntity>> = dao.observeSessions()
    val stats: Flow<List<StatEntity>> = dao.observeAllStats()
    val cachedSymbols: Flow<List<String>> = dao.observeCachedSymbols()

    suspend fun loadCandles(
        symbol: String,
        timeframe: String,
        forceRefresh: Boolean = false
    ): FetchResult {
        val cleanSymbol = symbol.uppercase().trim()
        val cleanTf = timeframe.lowercase().trim()

        val cached = dao.getCandles(cleanSymbol, cleanTf)
        val cachedKey = "cache_ts_${cleanSymbol}_${cleanTf}"
        val lastFetchTs = dao.getSetting(cachedKey)?.toLongOrNull() ?: 0L
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        val cacheFresh = (System.currentTimeMillis() - lastFetchTs) < sevenDaysMs

        if (!forceRefresh && cached.size >= 40 && cacheFresh) {
            val sourceLabel = dao.getSetting("cache_src_${cleanSymbol}_${cleanTf}") ?: "Cache Room"
            return FetchResult.Success(cached.map { it.toDomain() }, "$sourceLabel (cache)")
        }

        val spec = SymbolCatalog.findSpec(cleanSymbol)
        val remoteResult: FetchResult = when (spec.assetClass) {
            AssetClass.CRYPTO -> binanceProvider.fetchHistorical(cleanSymbol, cleanTf, maxBars = 500)
            AssetClass.IDX -> yahooProvider.fetchHistorical(cleanSymbol, cleanTf)
            AssetClass.FOREX -> twelveDataProvider.fetchHistorical(cleanSymbol, cleanTf, outputSize = 500)
            AssetClass.CUSTOM -> {
                if (cached.isNotEmpty()) {
                    FetchResult.Success(cached.map { it.toDomain() }, "CSV Custom (tersimpan)")
                } else {
                    FetchResult.Error("Belum ada CSV untuk $cleanSymbol. Silakan import file CSV.")
                }
            }
        }

        return when (remoteResult) {
            is FetchResult.Success -> {
                saveCandles(cleanSymbol, cleanTf, remoteResult.candles, remoteResult.sourceLabel)
                remoteResult
            }
            is FetchResult.Error -> {
                if (cached.size >= 40) {
                    val sourceLabel = dao.getSetting("cache_src_${cleanSymbol}_${cleanTf}") ?: "Cache Room"
                    FetchResult.Success(
                        cached.map { it.toDomain() },
                        "$sourceLabel (offline)"
                    )
                } else if (spec.assetClass != AssetClass.CUSTOM) {
                    val offline = lq45AssetProvider.loadOffline(cleanSymbol, cleanTf)
                    if (offline is FetchResult.Success) {
                        saveCandles(cleanSymbol, cleanTf, offline.candles, offline.sourceLabel)
                        offline
                    } else {
                        remoteResult
                    }
                } else {
                    remoteResult
                }
            }
        }
    }

    suspend fun importCustomCsv(symbol: String, timeframe: String, stream: InputStream): FetchResult {
        val cleanSymbol = symbol.uppercase().trim().ifEmpty { "CUSTOM" }
        val cleanTf = timeframe.lowercase().trim()
        val result = CsvImportProvider.parseCsv(stream)
        if (result is FetchResult.Success) {
            saveCandles(cleanSymbol, cleanTf, result.candles, "Import CSV Custom")
        }
        return result
    }

    private suspend fun saveCandles(symbol: String, tf: String, candles: List<Candle>, sourceLabel: String) {
        val entities = candles.map {
            CandleEntity(
                symbol = symbol,
                tf = tf,
                t = it.t,
                open = it.open,
                high = it.high,
                low = it.low,
                close = it.close,
                volume = it.volume,
                closed = true
            )
        }
        dao.insertCandles(entities)
        dao.trimCandles(symbol, tf, limit = 5000)
        dao.putSetting(SettingEntity("cache_ts_${symbol}_${tf}", System.currentTimeMillis().toString()))
        dao.putSetting(SettingEntity("cache_src_${symbol}_${tf}", sourceLabel))
    }

    suspend fun saveCompletedSession(
        symbol: String,
        timeframe: String,
        candles: List<Candle>,
        decision: Decision,
        gradeResult: GradeResult,
        outcome: OutcomeResult
    ): Long {
        val now = System.currentTimeMillis()
        val session = SessionEntity(
            symbol = symbol.uppercase(),
            tf = timeframe,
            startTs = candles.firstOrNull()?.t ?: 0L,
            endTs = candles.lastOrNull()?.t ?: 0L,
            commitIndex = decision.commitIndex,
            createdAt = decision.createdAt,
            finishedAt = now,
            grade = gradeResult.components.grade,
            totalScore = gradeResult.components.total,
            outcome = outcome.type.name,
            realizedR = outcome.realizedR
        )
        val decisionEntity = DecisionEntity(
            sessionId = 0L,
            direction = decision.direction.name,
            entry = decision.entry,
            sl = decision.sl,
            tp = decision.tp,
            lotSize = decision.lotSize,
            riskPct = decision.riskPct,
            rrRatio = decision.rrRatio,
            accountBalance = decision.accountBalance,
            createdAt = decision.createdAt,
            locked = true
        )
        val scoreEntity = ScoreComponentEntity(
            sessionId = 0L,
            setup = gradeResult.components.setup,
            entry = gradeResult.components.entry,
            sl = gradeResult.components.sl,
            tp = gradeResult.components.tp,
            risk = gradeResult.components.risk,
            bias = gradeResult.components.bias,
            total = gradeResult.components.total
        )
        val triggeredIds = gradeResult.triggeredStrategies.map { it.strategy.name }
        return dao.saveCompletedSession(session, decisionEntity, scoreEntity, triggeredIds)
    }

    suspend fun getSessionDetails(sessionId: Long): SessionWithDetails? {
        val s = dao.getSessionById(sessionId) ?: return null
        val d = dao.getDecisionForSession(sessionId)
        val sc = dao.getScoresForSession(sessionId)
        return SessionWithDetails(s, d, sc)
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.deleteSession(sessionId)
    }

    suspend fun getAllStatsSync(): List<StatEntity> = dao.getAllStatsSync()

    suspend fun getCandlesForSession(symbol: String, tf: String): List<Candle> {
        return dao.getCandles(symbol.uppercase(), tf.lowercase()).map { it.toDomain() }
    }

    private fun CandleEntity.toDomain() = Candle(
        t = t,
        open = open,
        high = high,
        low = low,
        close = close,
        volume = volume,
        closed = closed
    )
}
