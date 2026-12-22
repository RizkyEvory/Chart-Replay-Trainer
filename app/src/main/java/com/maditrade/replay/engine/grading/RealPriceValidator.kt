package com.maditrade.replay.engine.grading

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.domain.ValidationResult
import com.maditrade.replay.util.Indicators
import java.util.Locale
import kotlin.math.abs

/**
 * Enforces Axiom A4 (Real Prices Only) strictly at commit time.
 * Inspects ONLY candlesUpToCommit (indices 0..commitIndex).
 */
object RealPriceValidator {

    const val MIN_SL_ATR_MULTIPLE = 0.5
    const val MAX_SL_ATR_MULTIPLE = 5.0

    fun validate(
        candlesUpToCommit: List<Candle>,
        decision: Decision,
        allowLimitFromPreviousBars: Boolean = true
    ): ValidationResult {
        if (candlesUpToCommit.isEmpty()) {
            return ValidationResult.Invalid("Data candle kosong.")
        }
        if (decision.commitIndex !in candlesUpToCommit.indices) {
            return ValidationResult.Invalid("commitIndex di luar range candle yang telah dibuka.")
        }
        if (!decision.entry.isFinite() || decision.entry <= 0.0) {
            return ValidationResult.Invalid("Harga Entry harus berupa angka positif valid.")
        }
        if (!decision.sl.isFinite() || decision.sl <= 0.0) {
            return ValidationResult.Invalid("Harga SL harus berupa angka positif valid.")
        }
        if (!decision.tp.isFinite() || decision.tp <= 0.0) {
            return ValidationResult.Invalid("Harga TP harus berupa angka positif valid.")
        }
        if (!decision.lotSize.isFinite() || decision.lotSize <= 0.0) {
            return ValidationResult.Invalid("Ukuran lot harus lebih dari 0.")
        }

        val commitCandle = candlesUpToCommit[decision.commitIndex]
        val minAllowedEntry: Double
        val maxAllowedEntry: Double
        if (allowLimitFromPreviousBars) {
            val lookbackStart = (decision.commitIndex - 4).coerceAtLeast(0)
            val slice = candlesUpToCommit.subList(lookbackStart, decision.commitIndex + 1)
            minAllowedEntry = slice.minOf { it.low }
            maxAllowedEntry = slice.maxOf { it.high }
        } else {
            minAllowedEntry = commitCandle.low
            maxAllowedEntry = commitCandle.high
        }

        if (decision.entry < minAllowedEntry || decision.entry > maxAllowedEntry) {
            val scope = if (allowLimitFromPreviousBars) "5 bar terakhir" else "candle saat commit"
            return ValidationResult.Invalid(
                "Entry ${fmt(decision.entry)} berada di luar range harga $scope [${fmt(minAllowedEntry)} – ${fmt(maxAllowedEntry)}]."
            )
        }

        // Strict side validation
        when (decision.direction) {
            TradeDirection.LONG -> {
                if (!(decision.sl < decision.entry && decision.entry < decision.tp)) {
                    return ValidationResult.Invalid("Arah LONG wajib memenuhi: SL < Entry < TP.")
                }
            }
            TradeDirection.SHORT -> {
                if (!(decision.sl > decision.entry && decision.entry > decision.tp)) {
                    return ValidationResult.Invalid("Arah SHORT wajib memenuhi: SL > Entry > TP.")
                }
            }
        }

        val atr = Indicators.atr(candlesUpToCommit, 14)
        if (atr > 0.0) {
            val slDist = abs(decision.entry - decision.sl)
            val ratio = slDist / atr
            if (ratio < MIN_SL_ATR_MULTIPLE) {
                return ValidationResult.Invalid(
                    "SL terlalu dekat: ${fmt(ratio)} × ATR, minimum ${fmt(MIN_SL_ATR_MULTIPLE)} × ATR."
                )
            }
            if (ratio > MAX_SL_ATR_MULTIPLE) {
                return ValidationResult.Invalid(
                    "SL terlalu jauh: ${fmt(ratio)} × ATR, maksimum ${fmt(MAX_SL_ATR_MULTIPLE)} × ATR."
                )
            }
        }

        return ValidationResult.Valid
    }

    private fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)
}
