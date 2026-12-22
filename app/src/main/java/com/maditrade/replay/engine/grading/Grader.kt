package com.maditrade.replay.engine.grading

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.ChecklistItem
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.GradeResult
import com.maditrade.replay.domain.MarketBias
import com.maditrade.replay.domain.ScoreComponents
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.engine.strategies.StrategyEngine
import com.maditrade.replay.util.Indicators
import java.util.Locale
import kotlin.math.abs

/**
 * Deterministic 6-component grading engine (Axioms A1, A3, A5, A8).
 * Accepts ONLY candlesUpToIndex (0..commitIndex). Never sees future bars.
 * Identical inputs ALWAYS produce identical scores and checklists.
 */
object Grader {

    fun grade(candlesUpToIndex: List<Candle>, decision: Decision): GradeResult {
        require(candlesUpToIndex.isNotEmpty()) { "candlesUpToIndex cannot be empty" }
        val atr = Indicators.atr(candlesUpToIndex, 14).coerceAtLeast(1e-9)
        val structure = StrategyEngine.extractStructureLevels(candlesUpToIndex)
        val allSignals = StrategyEngine.evaluateAll(candlesUpToIndex)
        val bias = StrategyEngine.computeBias(candlesUpToIndex)

        // 1. SETUP QUALITY (0..30)
        val alignedTriggered = allSignals.filter {
            it.triggered && (it.direction == decision.direction)
        }
        val setupScore = alignedTriggered.sumOf { it.strategy.weight }.coerceAtMost(30)
        val setupDetail = if (alignedTriggered.isEmpty()) {
            "Tidak ada strategi memicu sinyal ${decision.direction.label}"
        } else {
            alignedTriggered.joinToString(" + ") { "${it.strategy.shortName} (${it.strategy.weight})" }
        }

        // 2. ENTRY QUALITY (0..20)
        var entryScore = 0
        val entryReasons = mutableListOf<String>()

        val nearestDist = structure.levels.minOfOrNull { abs(decision.entry - it) }
        val nearestAtrRatio = if (nearestDist != null) nearestDist / atr else Double.POSITIVE_INFINITY
        if (nearestAtrRatio <= 0.3) {
            entryScore += 10
            entryReasons.add("${fmt(nearestAtrRatio)} ATR dari struktur (+10)")
        } else {
            entryReasons.add("${fmt(nearestAtrRatio)} ATR dari struktur (max 0.3, +0)")
        }

        val refLevel = structure.ema20.takeIf { it > 0.0 } ?: candlesUpToIndex.last().close
        val chasingRatio = abs(decision.entry - refLevel) / atr
        if (chasingRatio <= 1.5) {
            entryScore += 6
            entryReasons.add("bukan chasing (${fmt(chasingRatio)} ATR, +6)")
        } else {
            entryReasons.add("chasing zone (${fmt(chasingRatio)} ATR > 1.5, +0)")
        }

        val rangeWindow = candlesUpToIndex.takeLast(20)
        val rHigh = rangeWindow.maxOf { it.high }
        val rLow = rangeWindow.minOf { it.low }
        val posInRange = if (rHigh > rLow) (decision.entry - rLow) / (rHigh - rLow) else 0.5
        if (posInRange < 0.35 || posInRange > 0.65) {
            entryScore += 4
            entryReasons.add("di tepi range 20-bar (+4)")
        } else {
            entryReasons.add("di tengah range 20-bar (${(posInRange * 100).toInt()}%, +0)")
        }

        // 3. SL QUALITY (0..20)
        var slScore = 0
        val slReasons = mutableListOf<String>()
        val sideCorrect = when (decision.direction) {
            TradeDirection.LONG -> decision.sl < decision.entry
            TradeDirection.SHORT -> decision.sl > decision.entry
        }
        val slAtrRatio = abs(decision.entry - decision.sl) / atr

        if (!sideCorrect) {
            slScore = 0
            slReasons.add("SL di sisi yang salah (+0)")
        } else {
            if (slAtrRatio in 0.5..3.0) {
                slScore += 10
                slReasons.add("jarak ${fmt(slAtrRatio)} ATR valid (+10)")
            } else {
                slReasons.add("jarak ${fmt(slAtrRatio)} ATR di luar 0.5–3.0 (+0)")
            }

            val outsideSwing = when (decision.direction) {
                TradeDirection.LONG -> structure.nearestSwingLow?.let { decision.sl < it } ?: false
                TradeDirection.SHORT -> structure.nearestSwingHigh?.let { decision.sl > it } ?: false
            }
            if (outsideSwing) {
                slScore += 6
                slReasons.add("di luar swing terdekat (+6)")
            } else {
                slReasons.add("belum di luar swing (+0)")
            }

            if (slAtrRatio <= 3.0) {
                slScore += 4
                slReasons.add("tidak overshoot (+4)")
            } else {
                slReasons.add("overshoot > 3 ATR (+0)")
            }
        }

        // 4. TP QUALITY (0..15)
        var tpScore = 0
        val tpReasons = mutableListOf<String>()
        val rr = decision.rrRatio
        if (rr >= 1.5) {
            tpScore += 8
            tpReasons.add("R:R ${fmt(rr)} >= 1.5 (+8)")
        } else {
            tpReasons.add("R:R ${fmt(rr)} < 1.5 (+0)")
        }
        if (rr >= 2.0) {
            tpScore += 4
            tpReasons.add("bonus R:R >= 2.0 (+4)")
        }

        val tpAheadOfLiquidity = when (decision.direction) {
            TradeDirection.LONG -> structure.nearestSwingHigh?.let {
                decision.tp <= it + atr * 0.25 && decision.tp >= it - atr * 1.5
            } ?: false
            TradeDirection.SHORT -> structure.nearestSwingLow?.let {
                decision.tp >= it - atr * 0.25 && decision.tp <= it + atr * 1.5
            } ?: false
        }
        if (tpAheadOfLiquidity) {
            tpScore += 3
            tpReasons.add("di depan likuiditas struktur (+3)")
        } else {
            tpReasons.add("belum di depan level likuiditas (+0)")
        }

        // 5. RISK SIZING (0..10)
        val riskPct = decision.riskPct
        val riskScore = when {
            riskPct <= 1.0 -> 6
            riskPct <= 2.0 -> 3
            riskPct <= 5.0 -> 1
            else -> 0
        }
        val riskDetail = when {
            riskPct <= 1.0 -> "${fmt(riskPct)}% dari saldo (<= 1%)"
            riskPct <= 2.0 -> "${fmt(riskPct)}% dari saldo (<= 2%)"
            riskPct <= 5.0 -> "${fmt(riskPct)}% dari saldo (tinggi: 2–5%)"
            else -> "${fmt(riskPct)}% dari saldo (berbahaya > 5%)"
        }

        // 6. BIAS ALIGNMENT (0..5)
        val biasScore = when {
            bias == MarketBias.NONE -> 2
            (bias == MarketBias.BULLISH && decision.direction == TradeDirection.LONG) ||
                (bias == MarketBias.BEARISH && decision.direction == TradeDirection.SHORT) -> 5
            else -> 0
        }
        val biasDetail = when (biasScore) {
            5 -> "HTF ${bias.label} searah ${decision.direction.label}"
            2 -> "Bias NETRAL vs ${decision.direction.label}"
            else -> "HTF ${bias.label} berlawanan ${decision.direction.label}"
        }

        val components = ScoreComponents(
            setup = setupScore,
            entry = entryScore.coerceAtMost(20),
            sl = slScore.coerceAtMost(20),
            tp = tpScore.coerceAtMost(15),
            risk = riskScore.coerceAtMost(10),
            bias = biasScore.coerceAtMost(5)
        )

        val checklist = listOf(
            ChecklistItem("setup", "Setup", components.setup, 30, components.setup >= 8, setupDetail),
            ChecklistItem("entry", "Entry", components.entry, 20, components.entry >= 10, entryReasons.joinToString("; ")),
            ChecklistItem("sl", "SL", components.sl, 20, components.sl >= 10, slReasons.joinToString("; ")),
            ChecklistItem("tp", "TP", components.tp, 15, components.tp >= 8, tpReasons.joinToString("; ")),
            ChecklistItem("risk", "Risk", components.risk, 10, components.risk >= 6, riskDetail),
            ChecklistItem("bias", "Bias", components.bias, 5, components.bias >= 5, biasDetail)
        )

        return GradeResult(
            components = components,
            checklist = checklist,
            triggeredStrategies = alignedTriggered,
            bias = bias,
            atrAtCommit = atr,
            rrRatio = rr,
            riskPct = riskPct
        )
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)
}
