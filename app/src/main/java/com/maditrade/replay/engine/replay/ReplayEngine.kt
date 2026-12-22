package com.maditrade.replay.engine.replay

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.GradeResult
import com.maditrade.replay.domain.OutcomeResult
import com.maditrade.replay.domain.ValidationResult
import com.maditrade.replay.engine.grading.Grader
import com.maditrade.replay.engine.grading.RealPriceValidator

enum class ReplayPhase {
    IDLE,
    RUNNING,
    DECIDED,   // Locked immutable decision
    PLAYING,   // Auto-advancing forward after commit
    FINISHED   // Outcome reached (WIN / LOSS / SKIPPED)
}

/**
 * State machine enforcing Anti-Lookahead (Axiom A1) and Anti-Hindsight (Axiom A2).
 * Once phase reaches DECIDED, decision & gradeResult are immutable until Reset Session.
 */
class ReplayEngine(
    allCandles: List<Candle>,
    private val initialRevealCount: Int = 35
) {
    private val candles: List<Candle> = allCandles.toList()

    var phase: ReplayPhase = if (candles.isEmpty()) ReplayPhase.IDLE else ReplayPhase.RUNNING
        private set

    var currentIndex: Int = if (candles.isEmpty()) -1 else {
        (initialRevealCount - 1).coerceIn(0, (candles.size - 1).coerceAtLeast(0))
    }
        private set

    var committedDecision: Decision? = null
        private set

    var gradeResult: GradeResult? = null
        private set

    var outcomeResult: OutcomeResult? = null
        private set

    val totalBars: Int get() = candles.size
    val revealedCount: Int get() = if (candles.isEmpty()) 0 else (currentIndex + 1).coerceAtLeast(0)
    val remainingHiddenBars: Int get() = (candles.size - revealedCount).coerceAtLeast(0)
    val isLocked: Boolean get() = committedDecision != null

    /**
     * Returns ONLY revealed candles [0..upToIndex] INCLUSIVE.
     * Returns an independent defensive copy to prevent caller mutation or leakage.
     */
    fun visibleCandles(upToIndex: Int = currentIndex): List<Candle> {
        if (candles.isEmpty() || upToIndex < 0) return emptyList()
        val safeEnd = upToIndex.coerceAtMost(candles.lastIndex)
        return candles.subList(0, safeEnd + 1).toList()
    }

    fun stepNext(): Boolean {
        if (candles.isEmpty() || currentIndex >= candles.lastIndex) return false
        currentIndex += 1
        if (isLocked && phase != ReplayPhase.FINISHED) {
            val outcome = OutcomeTracker.evaluate(candles, committedDecision!!, currentIndex)
            if (outcome != null) {
                outcomeResult = outcome
                phase = ReplayPhase.FINISHED
            }
        }
        return true
    }

    fun stepPrev(): Boolean {
        // Prevent rewinding before commit once locked (anti-hindsight)
        if (isLocked) return false
        if (currentIndex <= 14.coerceAtMost(candles.lastIndex)) return false
        currentIndex -= 1
        return true
    }

    fun startPlayingForward(): Boolean {
        if (!isLocked || phase == ReplayPhase.FINISHED) return false
        phase = ReplayPhase.PLAYING
        return true
    }

    fun pausePlayingForward() {
        if (phase == ReplayPhase.PLAYING) {
            phase = ReplayPhase.DECIDED
        }
    }

    /**
     * Validates and commits the decision immutably.
     * Grading runs ONCE strictly on candles[0..commitIndex].
     */
    fun commitDecision(
        rawDecision: Decision,
        allowLimitFromPreviousBars: Boolean = true
    ): CommitOutcome {
        if (isLocked) {
            return CommitOutcome.Rejected("Keputusan sudah dikunci. Tidak bisa edit atau undo.")
        }
        if (candles.isEmpty()) {
            return CommitOutcome.Rejected("Belum ada data candle yang dimuat.")
        }
        val lockedDecision = rawDecision.copy(
            commitIndex = currentIndex,
            locked = true
        )
        val visibleForGrading = visibleCandles(lockedDecision.commitIndex)
        val validation = RealPriceValidator.validate(
            candlesUpToCommit = visibleForGrading,
            decision = lockedDecision,
            allowLimitFromPreviousBars = allowLimitFromPreviousBars
        )
        if (validation is ValidationResult.Invalid) {
            return CommitOutcome.Rejected(validation.message)
        }
        val graded = grade(lockedDecision)
        committedDecision = lockedDecision
        gradeResult = graded
        phase = ReplayPhase.DECIDED
        return CommitOutcome.Committed(lockedDecision, graded)
    }

    /**
     * Public grading entry point that strictly passes ONLY visibleCandles(decision.commitIndex).
     */
    fun grade(decision: Decision): GradeResult {
        val candlesUpToCommit = visibleCandles(decision.commitIndex)
        return Grader.grade(candlesUpToCommit, decision)
    }

    fun skipToFinish(): OutcomeResult? {
        if (!isLocked) return null
        if (phase == ReplayPhase.FINISHED) return outcomeResult
        val evaluated = OutcomeTracker.evaluate(candles, committedDecision!!, candles.lastIndex)
        val finalOutcome = evaluated ?: OutcomeTracker.skipped()
        currentIndex = evaluated?.hitIndex ?: candles.lastIndex
        outcomeResult = finalOutcome
        phase = ReplayPhase.FINISHED
        return finalOutcome
    }

    fun resetSession(newRevealCount: Int = initialRevealCount) {
        committedDecision = null
        gradeResult = null
        outcomeResult = null
        currentIndex = if (candles.isEmpty()) -1 else {
            (newRevealCount - 1).coerceIn(0, candles.lastIndex)
        }
        phase = if (candles.isEmpty()) ReplayPhase.IDLE else ReplayPhase.RUNNING
    }
}

sealed class CommitOutcome {
    data class Committed(val decision: Decision, val gradeResult: GradeResult) : CommitOutcome()
    data class Rejected(val reason: String) : CommitOutcome()
}
