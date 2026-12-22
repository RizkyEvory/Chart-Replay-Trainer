package com.maditrade.replay.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.maditrade.replay.data.db.SessionEntity
import com.maditrade.replay.data.db.SessionWithDetails
import com.maditrade.replay.data.db.StatEntity
import com.maditrade.replay.data.keys.KeyVault
import com.maditrade.replay.data.prefs.AppPrefs
import com.maditrade.replay.data.prefs.UserPreferences
import com.maditrade.replay.data.provider.FetchResult
import com.maditrade.replay.data.repo.ReplayRepository
import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.GradeResult
import com.maditrade.replay.domain.MarketBias
import com.maditrade.replay.domain.OutcomeResult
import com.maditrade.replay.domain.StrategyId
import com.maditrade.replay.domain.StrategySignal
import com.maditrade.replay.domain.SymbolCatalog
import com.maditrade.replay.domain.SymbolSpec
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.engine.export.SessionJsonCodec
import com.maditrade.replay.engine.replay.CommitOutcome
import com.maditrade.replay.engine.replay.ReplayEngine
import com.maditrade.replay.engine.replay.ReplayPhase
import com.maditrade.replay.engine.stats.FullStatistics
import com.maditrade.replay.engine.stats.StatisticsCalculator
import com.maditrade.replay.engine.strategies.StrategyEngine
import com.maditrade.replay.util.Indicators
import com.maditrade.replay.util.TimeUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream

data class DraftPlan(
    val direction: TradeDirection = TradeDirection.LONG,
    val entryText: String = "",
    val slText: String = "",
    val tpText: String = "",
    val lotText: String = "0.10",
    val allowLimitOrder: Boolean = true
) {
    val entry: Double? get() = TimeUtils.safeParseDouble(entryText)
    val sl: Double? get() = TimeUtils.safeParseDouble(slText)
    val tp: Double? get() = TimeUtils.safeParseDouble(tpText)
    val lotSize: Double? get() = TimeUtils.safeParseDouble(lotText)
}

data class ReplayUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val validationError: String? = null,
    val statusBanner: String? = null,
    val symbolSpec: SymbolSpec = SymbolCatalog.findSpec("BBCA.JK"),
    val timeframe: String = "1d",
    val dataSourceLabel: String = "",
    val phase: ReplayPhase = ReplayPhase.IDLE,
    val visibleCandles: List<Candle> = emptyList(),
    val currentIndex: Int = -1,
    val totalBars: Int = 0,
    val remainingHiddenBars: Int = 0,
    val atrAtCurrent: Double = 0.0,
    val activeBias: MarketBias = MarketBias.NONE,
    val strategySignals: List<StrategySignal> = emptyList(),
    val enabledOverlays: Set<StrategyId> = setOf(StrategyId.SMC, StrategyId.SUPPLY_DEMAND),
    val showVolume: Boolean = true,
    val showDecisionEditor: Boolean = false,
    val draft: DraftPlan = DraftPlan(),
    val committedDecision: Decision? = null,
    val gradeResult: GradeResult? = null,
    val outcomeResult: OutcomeResult? = null,
    val sessionSaved: Boolean = false,
    val playSpeedMs: Long = 350L,
    val hasTwelveDataKey: Boolean = false,
    val selectedSessionDetails: SessionWithDetails? = null
)

class ReplayViewModel(
    private val repository: ReplayRepository,
    private val preferences: UserPreferences,
    private val keyVault: KeyVault
) : ViewModel() {

    private var engine: ReplayEngine? = null
    private var playJob: Job? = null
    private var allSessionCandles: List<Candle> = emptyList()

    private val _uiState = MutableStateFlow(
        ReplayUiState(hasTwelveDataKey = keyVault.hasTwelveDataKey())
    )
    val uiState: StateFlow<ReplayUiState> = _uiState.asStateFlow()

    val prefs: StateFlow<AppPrefs> = preferences.prefs
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPrefs())

    val sessions: StateFlow<List<SessionEntity>> = repository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allStats: StateFlow<List<StatEntity>> = repository.stats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cachedSymbols: StateFlow<List<String>> = repository.cachedSymbols
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statistics: StateFlow<FullStatistics> = combine(sessions, allStats) { s, st ->
        StatisticsCalculator.calculate(s, st)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        StatisticsCalculator.calculate(emptyList(), emptyList())
    )

    init {
        loadSession(
            symbol = prefs.value.lastSymbol,
            timeframe = prefs.value.lastTimeframe,
            forceRefresh = false
        )
    }

    fun acceptDisclaimer() {
        viewModelScope.launch { preferences.setDisclaimerAccepted(true) }
    }

    fun updateDefaultBalance(balance: Double) {
        viewModelScope.launch { preferences.setDefaultBalance(balance) }
    }

    fun updateDefaultRiskPct(riskPct: Double) {
        viewModelScope.launch { preferences.setDefaultRiskPct(riskPct) }
    }

    fun toggleVolume(show: Boolean) {
        viewModelScope.launch { preferences.setShowVolume(show) }
        _uiState.update { it.copy(showVolume = show) }
    }

    fun saveTwelveDataKey(key: String) {
        keyVault.saveTwelveDataKey(key)
        _uiState.update {
            it.copy(
                hasTwelveDataKey = keyVault.hasTwelveDataKey(),
                statusBanner = if (key.isBlank()) "Kunci API dihapus dari Keystore." else "Kunci Twelve Data dienkripsi di Android Keystore."
            )
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null, errorMessage = null, validationError = null) }
    }

    fun loadSession(
        symbol: String,
        timeframe: String,
        forceRefresh: Boolean = false
    ) {
        stopPlayback()
        val spec = SymbolCatalog.findSpec(symbol)
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                    validationError = null,
                    symbolSpec = spec,
                    timeframe = timeframe,
                    sessionSaved = false
                )
            }
            preferences.setLastSelection(spec.symbol, timeframe)

            when (val res = repository.loadCandles(spec.symbol, timeframe, forceRefresh)) {
                is FetchResult.Success -> {
                    allSessionCandles = res.candles
                    val initialReveal = 35.coerceAtMost(res.candles.size.coerceAtLeast(1))
                    engine = ReplayEngine(res.candles, initialRevealCount = initialReveal)
                    syncFromEngine(
                        dataSourceLabel = res.sourceLabel,
                        prefillDraft = true,
                        resetSaved = true
                    )
                    _uiState.update { it.copy(isLoading = false) }
                }
                is FetchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun importCsv(symbol: String, timeframe: String, context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream: InputStream ->
                    repository.importCustomCsv(symbol, timeframe, stream)
                } ?: FetchResult.Error("Gagal membuka file CSV.")
            }.getOrElse { e ->
                FetchResult.Error("Gagal membaca CSV: ${e.message}")
            }

            when (result) {
                is FetchResult.Success -> {
                    val spec = SymbolCatalog.findSpec(symbol)
                    allSessionCandles = result.candles
                    val initialReveal = 35.coerceAtMost(result.candles.size)
                    engine = ReplayEngine(result.candles, initialRevealCount = initialReveal)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            symbolSpec = spec,
                            timeframe = timeframe,
                            statusBanner = "CSV ${spec.symbol} diimpor (${result.candles.size} bar)."
                        )
                    }
                    syncFromEngine(result.sourceLabel, prefillDraft = true, resetSaved = true)
                }
                is FetchResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun stepNextBar() {
        val eng = engine ?: return
        if (eng.stepNext()) {
            val wasJustFinished = eng.phase == ReplayPhase.FINISHED
            syncFromEngine(prefillDraft = !eng.isLocked)
            if (wasJustFinished) {
                stopPlayback()
                persistSessionIfNeeded()
            }
        }
    }

    fun stepPrevBar() {
        val eng = engine ?: return
        if (eng.stepPrev()) {
            syncFromEngine(prefillDraft = true)
        }
    }

    fun toggleOverlay(strategy: StrategyId) {
        _uiState.update { state ->
            val updated = state.enabledOverlays.toMutableSet()
            if (!updated.add(strategy)) updated.remove(strategy)
            state.copy(enabledOverlays = updated)
        }
    }

    fun setDecisionEditorOpen(open: Boolean) {
        val eng = engine ?: return
        if (eng.isLocked) {
            _uiState.update { it.copy(showDecisionEditor = true) }
            return
        }
        if (open) {
            prefillDraftAtCurrentBar()
        }
        _uiState.update { it.copy(showDecisionEditor = open, validationError = null) }
    }

    fun updateDraftDirection(dir: TradeDirection) {
        if (engine?.isLocked == true) return
        val visible = engine?.visibleCandles() ?: return
        val last = visible.lastOrNull() ?: return
        val atr = Indicators.atr(visible, 14).coerceAtLeast(last.close * 0.005)
        val dec = _uiState.value.symbolSpec.decimals
        val entryVal = last.close
        val slVal = if (dir == TradeDirection.LONG) entryVal - atr * 1.2 else entryVal + atr * 1.2
        val tpVal = if (dir == TradeDirection.LONG) entryVal + atr * 2.4 else entryVal - atr * 2.4
        val suggestedLot = suggestLotSize(entryVal, slVal)
        _uiState.update {
            it.copy(
                validationError = null,
                draft = it.draft.copy(
                    direction = dir,
                    entryText = TimeUtils.formatPrice(entryVal, dec),
                    slText = TimeUtils.formatPrice(slVal, dec),
                    tpText = TimeUtils.formatPrice(tpVal, dec),
                    lotText = TimeUtils.formatDouble(suggestedLot, 2)
                )
            )
        }
    }

    fun updateDraftField(
        entryText: String? = null,
        slText: String? = null,
        tpText: String? = null,
        lotText: String? = null,
        allowLimitOrder: Boolean? = null
    ) {
        if (engine?.isLocked == true) return
        _uiState.update {
            it.copy(
                validationError = null,
                draft = it.draft.copy(
                    entryText = entryText ?: it.draft.entryText,
                    slText = slText ?: it.draft.slText,
                    tpText = tpText ?: it.draft.tpText,
                    lotText = lotText ?: it.draft.lotText,
                    allowLimitOrder = allowLimitOrder ?: it.draft.allowLimitOrder
                )
            )
        }
    }

    fun applySuggestedLot() {
        if (engine?.isLocked == true) return
        val d = _uiState.value.draft
        val e = d.entry ?: return
        val s = d.sl ?: return
        val lot = suggestLotSize(e, s)
        _uiState.update {
            it.copy(draft = it.draft.copy(lotText = TimeUtils.formatDouble(lot, 2)))
        }
    }

    private fun suggestLotSize(entry: Double, sl: Double): Double {
        val balance = prefs.value.defaultBalance
        val riskPct = prefs.value.defaultRiskPct
        val riskMoney = balance * (riskPct / 100.0)
        val dist = kotlin.math.abs(entry - sl)
        val contract = _uiState.value.symbolSpec.contractSize
        if (dist <= 0.0 || contract <= 0.0) return 0.01
        return (riskMoney / (dist * contract)).coerceIn(0.01, 100.0)
    }

    fun prefillDraftAtCurrentBar() {
        val visible = engine?.visibleCandles() ?: return
        if (visible.isEmpty()) return
        val last = visible.last()
        val atr = Indicators.atr(visible, 14).coerceAtLeast(last.close * 0.005)
        val dec = _uiState.value.symbolSpec.decimals
        val dir = _uiState.value.draft.direction
        val entry = last.close
        val sl = if (dir == TradeDirection.LONG) entry - atr * 1.2 else entry + atr * 1.2
        val tp = if (dir == TradeDirection.LONG) entry + atr * 2.4 else entry - atr * 2.4
        val lot = suggestLotSize(entry, sl)
        _uiState.update {
            it.copy(
                draft = it.draft.copy(
                    entryText = TimeUtils.formatPrice(entry, dec),
                    slText = TimeUtils.formatPrice(sl, dec),
                    tpText = TimeUtils.formatPrice(tp, dec),
                    lotText = TimeUtils.formatDouble(lot, 2)
                )
            )
        }
    }

    fun commitDecision(): Boolean {
        val eng = engine ?: return false
        val d = _uiState.value.draft
        val entry = d.entry
        val sl = d.sl
        val tp = d.tp
        val lot = d.lotSize

        if (entry == null || sl == null || tp == null || lot == null) {
            _uiState.update {
                it.copy(validationError = "Semua kolom (Entry, SL, TP, Lot) wajib diisi angka valid.")
            }
            return false
        }

        val spec = _uiState.value.symbolSpec
        val raw = Decision(
            commitIndex = eng.currentIndex,
            direction = d.direction,
            entry = entry,
            sl = sl,
            tp = tp,
            lotSize = lot,
            accountBalance = prefs.value.defaultBalance,
            pipSize = spec.pipSize,
            contractSize = spec.contractSize,
            locked = true
        )

        return when (val out = eng.commitDecision(raw, allowLimitFromPreviousBars = d.allowLimitOrder)) {
            is CommitOutcome.Committed -> {
                syncFromEngine()
                _uiState.update {
                    it.copy(
                        validationError = null,
                        showDecisionEditor = false,
                        statusBanner = "Keputusan dikunci (Grade ${out.gradeResult.components.grade}: ${out.gradeResult.components.total}/100). Tekan Play Forward."
                    )
                }
                true
            }
            is CommitOutcome.Rejected -> {
                _uiState.update { it.copy(validationError = out.reason) }
                false
            }
        }
    }

    fun togglePlayForward() {
        val eng = engine ?: return
        if (!eng.isLocked) {
            // Allow gentle stepping forward preview? Prompt says play forward after commit.
            _uiState.update { it.copy(statusBanner = "Kunci rencana trade terlebih dahulu untuk Play Forward.") }
            return
        }
        if (eng.phase == ReplayPhase.PLAYING) {
            stopPlayback()
            eng.pausePlayingForward()
            syncFromEngine()
        } else if (eng.phase != ReplayPhase.FINISHED) {
            eng.startPlayingForward()
            syncFromEngine()
            playJob?.cancel()
            playJob = viewModelScope.launch {
                while (eng.phase == ReplayPhase.PLAYING) {
                    delay(_uiState.value.playSpeedMs)
                    val advanced = eng.stepNext()
                    syncFromEngine()
                    if (!advanced || eng.phase == ReplayPhase.FINISHED) {
                        if (eng.phase != ReplayPhase.FINISHED) {
                            eng.skipToFinish()
                            syncFromEngine()
                        }
                        persistSessionIfNeeded()
                        break
                    }
                }
            }
        }
    }

    fun skipToOutcome() {
        val eng = engine ?: return
        stopPlayback()
        if (!eng.isLocked) {
            _uiState.update { it.copy(statusBanner = "Commit decision terlebih dahulu sebelum Skip.") }
            return
        }
        eng.skipToFinish()
        syncFromEngine()
        persistSessionIfNeeded()
    }

    fun setPlaySpeed(speedMs: Long) {
        _uiState.update { it.copy(playSpeedMs = speedMs.coerceIn(100L, 1200L)) }
    }

    fun resetSession() {
        stopPlayback()
        val eng = engine ?: return
        eng.resetSession()
        syncFromEngine(prefillDraft = true, resetSaved = true)
        _uiState.update {
            it.copy(
                showDecisionEditor = false,
                validationError = null,
                statusBanner = "Sesi baru dimulai. Semua input dibuka kembali."
            )
        }
    }

    private fun stopPlayback() {
        playJob?.cancel()
        playJob = null
    }

    private fun persistSessionIfNeeded() {
        val eng = engine ?: return
        val decision = eng.committedDecision ?: return
        val grade = eng.gradeResult ?: return
        val outcome = eng.outcomeResult ?: return
        if (_uiState.value.sessionSaved) return

        viewModelScope.launch {
            repository.saveCompletedSession(
                symbol = _uiState.value.symbolSpec.symbol,
                timeframe = _uiState.value.timeframe,
                candles = allSessionCandles,
                decision = decision,
                gradeResult = grade,
                outcome = outcome
            )
            _uiState.update { it.copy(sessionSaved = true) }
        }
    }

    fun loadSessionDetails(sessionId: Long) {
        viewModelScope.launch {
            val details = repository.getSessionDetails(sessionId)
            _uiState.update { it.copy(selectedSessionDetails = details) }
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            _uiState.update {
                if (it.selectedSessionDetails?.session?.id == sessionId) it.copy(selectedSessionDetails = null) else it
            }
        }
    }

    fun buildCurrentSessionExportJson(): String? {
        val eng = engine ?: return null
        val decision = eng.committedDecision ?: return null
        val grade = eng.gradeResult ?: return null
        return SessionJsonCodec.exportToJson(
            symbol = _uiState.value.symbolSpec.symbol,
            timeframe = _uiState.value.timeframe,
            candles = allSessionCandles,
            decision = decision,
            grade = grade,
            outcome = eng.outcomeResult
        )
    }

    fun buildStatsCsvExport(): String {
        return StatisticsCalculator.exportStatsToCsv(allStats.value)
    }

    private fun syncFromEngine(
        dataSourceLabel: String? = null,
        prefillDraft: Boolean = false,
        resetSaved: Boolean = false
    ) {
        val eng = engine ?: return
        val visible = eng.visibleCandles()
        val atr = Indicators.atr(visible, 14)
        val signals = StrategyEngine.evaluateAll(visible)
        val bias = StrategyEngine.computeBias(visible)

        _uiState.update { state ->
            state.copy(
                dataSourceLabel = dataSourceLabel ?: state.dataSourceLabel,
                phase = eng.phase,
                visibleCandles = visible,
                currentIndex = eng.currentIndex,
                totalBars = eng.totalBars,
                remainingHiddenBars = eng.remainingHiddenBars,
                atrAtCurrent = atr,
                activeBias = bias,
                strategySignals = signals,
                committedDecision = eng.committedDecision,
                gradeResult = eng.gradeResult,
                outcomeResult = eng.outcomeResult,
                sessionSaved = if (resetSaved) false else state.sessionSaved
            )
        }
        if (prefillDraft && !eng.isLocked) {
            prefillDraftAtCurrentBar()
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPlayback()
    }

    class Factory(
        private val repository: ReplayRepository,
        private val preferences: UserPreferences,
        private val keyVault: KeyVault
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReplayViewModel(repository, preferences, keyVault) as T
        }
    }
}
