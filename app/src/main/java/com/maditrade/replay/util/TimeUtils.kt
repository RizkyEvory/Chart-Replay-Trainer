package com.maditrade.replay.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object TimeUtils {
    private val wibZone: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun formatWibDateTime(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yy HH:mm", Locale("id", "ID"))
        sdf.timeZone = wibZone
        return "${sdf.format(Date(epochMillis))} WIB"
    }

    fun formatWibShort(epochMillis: Long, timeframe: String): String {
        val pattern = if (timeframe == "1d") "dd/MM" else "dd/MM HH:mm"
        val sdf = SimpleDateFormat(pattern, Locale.US)
        sdf.timeZone = wibZone
        return sdf.format(Date(epochMillis))
    }

    fun formatWibDate(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
        sdf.timeZone = wibZone
        return sdf.format(Date(epochMillis))
    }

    fun timeframeToMillis(tf: String): Long = when (tf.lowercase()) {
        "15m" -> 15L * 60L * 1000L
        "1h" -> 60L * 60L * 1000L
        "4h" -> 4L * 60L * 60L * 1000L
        "1d" -> 24L * 60L * 60L * 1000L
        else -> 60L * 60L * 1000L
    }

    fun formatPrice(value: Double, decimals: Int): String {
        val safeDecimals = decimals.coerceIn(0, 6)
        return String.format(Locale.US, "%.${safeDecimals}f", value)
    }

    fun formatDouble(value: Double, decimals: Int = 2): String {
        return String.format(Locale.US, "%.${decimals}f", value)
    }

    fun formatSignedR(r: Double): String {
        val prefix = if (r > 0) "+" else ""
        return "$prefix${String.format(Locale.US, "%.2f", r)}R"
    }

    fun safeParseDouble(text: String): Double? {
        return text.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun approxEqual(a: Double, b: Double, eps: Double = 1e-6): Boolean {
        return abs(a - b) <= eps
    }
}
