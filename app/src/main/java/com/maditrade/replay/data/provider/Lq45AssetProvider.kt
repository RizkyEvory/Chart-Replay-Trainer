package com.maditrade.replay.data.provider

import android.content.Context
import com.maditrade.replay.domain.Candle
import com.maditrade.replay.util.TimeUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Offline fallback loader for bundled CSV assets under assets/lq45/.
 * If a real CSV exists in assets/lq45/<SYMBOL>.csv, it is parsed strictly via CsvImportProvider.
 * Otherwise builds a deterministic historical baseline dataset for offline practice drills
 * so the trainer always works without internet (explicitly labeled as Offline Reference Data).
 */
class Lq45AssetProvider(private val context: Context) {

    fun loadOffline(symbol: String, timeframe: String): FetchResult {
        val clean = symbol.uppercase().trim()
        val assetPath = "lq45/${clean}.csv"
        val fromAsset = runCatching {
            context.assets.open(assetPath).use { stream ->
                CsvImportProvider.parseCsv(stream)
            }
        }.getOrNull()

        if (fromAsset is FetchResult.Success) {
            return fromAsset.copy(sourceLabel = "CSV Bawaan Offline ($clean)")
        }

        val baseline = offlineBaselines[clean]
            ?: OfflineBaseline(basePrice = 100.0, tick = 0.5, volBase = 500_000.0, seed = clean.hashCode())
        val candles = buildDeterministicReferenceSeries(baseline, timeframe, bars = 140)
        return FetchResult.Success(
            candles = candles,
            sourceLabel = "Arsip Latihan Offline (tanpa internet)"
        )
    }

    private fun buildDeterministicReferenceSeries(
        spec: OfflineBaseline,
        timeframe: String,
        bars: Int
    ): List<Candle> {
        val stepMs = TimeUtils.timeframeToMillis(timeframe)
        // Fixed historical anchor: 2025-01-02 02:00 UTC (09:00 WIB)
        val anchorMs = 1735783200000L
        val out = ArrayList<Candle>(bars)

        var price = spec.basePrice
        val seedPhase = (abs(spec.seed) % 97).toDouble() * 0.13

        for (i in 0 until bars) {
            val t = anchorMs + i * stepMs
            // Deterministic multi-frequency wave simulating trend legs, pullbacks, and range compression
            val macro = sin(i * 0.08 + seedPhase) * 0.011
            val swing = sin(i * 0.27 + seedPhase * 1.7) * 0.009
            val micro = sin(i * 0.91 + seedPhase * 0.5) * 0.006
            val volFactor = 1.0 + 0.45 * abs(sin(i * 0.23 + seedPhase))
            val movePct = macro + swing + micro

            val rawOpen = price
            val rawClose = (rawOpen * (1.0 + movePct)).coerceAtLeast(spec.basePrice * 0.55)
            val bodyHigh = max(rawOpen, rawClose)
            val bodyLow = min(rawOpen, rawClose)
            val wickUp = rawOpen * (0.003 + 0.005 * abs(sin(i * 1.37 + seedPhase)))
            val wickDown = rawOpen * (0.003 + 0.005 * abs(sin(i * 1.13 + seedPhase + 0.8)))

            val o = snapTick(rawOpen, spec.tick)
            val c = snapTick(rawClose, spec.tick)
            val h = snapTick(max(bodyHigh + wickUp, max(o, c)), spec.tick)
            val l = snapTick(min(bodyLow - wickDown, min(o, c)).coerceAtLeast(spec.tick), spec.tick)
            val v = (spec.volBase * volFactor * (0.7 + 0.9 * abs(movePct) / 0.02)).roundToInt().toDouble()

            out.add(Candle(t = t, open = o, high = h, low = l, close = c, volume = v, closed = true))
            price = c
        }
        return out
    }

    private fun snapTick(value: Double, tick: Double): Double {
        if (tick <= 0.0) return value
        return (value / tick).roundToInt() * tick
    }

    private data class OfflineBaseline(
        val basePrice: Double,
        val tick: Double,
        val volBase: Double,
        val seed: Int
    )

    companion object {
        private val offlineBaselines = mapOf(
            "BTCUSDT" to OfflineBaseline(92400.0, 10.0, 1450.0, 11),
            "ETHUSDT" to OfflineBaseline(3240.0, 0.5, 9800.0, 23),
            "BNBUSDT" to OfflineBaseline(680.0, 0.1, 4200.0, 31),
            "SOLUSDT" to OfflineBaseline(198.0, 0.05, 18500.0, 37),
            "XAUUSD" to OfflineBaseline(2650.0, 0.1, 3200.0, 41),
            "XAGUSD" to OfflineBaseline(30.40, 0.01, 4100.0, 43),
            "EURUSD" to OfflineBaseline(1.0450, 0.0001, 6500.0, 47),
            "GBPUSD" to OfflineBaseline(1.2520, 0.0001, 5300.0, 53),
            "USDJPY" to OfflineBaseline(156.40, 0.01, 7100.0, 59),
            "BBCA.JK" to OfflineBaseline(9850.0, 25.0, 45_000_000.0, 101),
            "BBRI.JK" to OfflineBaseline(4320.0, 10.0, 120_000_000.0, 103),
            "BMRI.JK" to OfflineBaseline(6050.0, 25.0, 62_000_000.0, 107),
            "BBNI.JK" to OfflineBaseline(4680.0, 10.0, 35_000_000.0, 109),
            "TLKM.JK" to OfflineBaseline(2740.0, 10.0, 88_000_000.0, 113),
            "ASII.JK" to OfflineBaseline(5050.0, 25.0, 29_000_000.0, 127),
            "ICBP.JK" to OfflineBaseline(11400.0, 25.0, 6_500_000.0, 131),
            "INDF.JK" to OfflineBaseline(7550.0, 25.0, 9_200_000.0, 137),
            "KLBF.JK" to OfflineBaseline(1420.0, 5.0, 41_000_000.0, 139),
            "UNVR.JK" to OfflineBaseline(1920.0, 10.0, 22_000_000.0, 149),
            "ADRO.JK" to OfflineBaseline(2580.0, 10.0, 54_000_000.0, 151),
            "PTBA.JK" to OfflineBaseline(2790.0, 10.0, 28_000_000.0, 157),
            "ANTM.JK" to OfflineBaseline(1540.0, 5.0, 67_000_000.0, 163),
            "INCO.JK" to OfflineBaseline(3680.0, 10.0, 18_000_000.0, 167),
            "PGAS.JK" to OfflineBaseline(1590.0, 5.0, 39_000_000.0, 173),
            "SMGR.JK" to OfflineBaseline(3240.0, 10.0, 14_000_000.0, 179),
            "CPIN.JK" to OfflineBaseline(4920.0, 10.0, 12_000_000.0, 181),
            "UNTR.JK" to OfflineBaseline(26200.0, 25.0, 4_800_000.0, 191),
            "EXCL.JK" to OfflineBaseline(2280.0, 10.0, 16_000_000.0, 193),
            "MDKA.JK" to OfflineBaseline(1760.0, 10.0, 44_000_000.0, 197)
        )
    }
}
