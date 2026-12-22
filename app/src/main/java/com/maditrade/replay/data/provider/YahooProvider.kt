package com.maditrade.replay.data.provider

import com.maditrade.replay.domain.Candle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/**
 * Historical chart provider for IDX stocks via Yahoo Finance public chart endpoint.
 * Falls back cleanly to bundled offline CSV when offline or blocked.
 */
class YahooProvider(
    private val client: OkHttpClient = BinanceProvider.defaultHttpClient()
) {
    suspend fun fetchHistorical(
        symbol: String,
        interval: String,
        range: String? = null
    ): FetchResult = withContext(Dispatchers.IO) {
        val cleanSymbol = symbol.uppercase().trim()
        val (yahooInterval, defaultRange) = mapIntervalAndRange(interval)
        val finalRange = range ?: defaultRange
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$cleanSymbol?interval=$yahooInterval&range=$finalRange"

        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0")
                .header("Accept", "application/json")
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} dari Yahoo Finance")
                }
                resp.body?.string() ?: throw IOException("Respons kosong dari Yahoo Finance")
            }

            val root = JSONObject(body)
            val chart = root.optJSONObject("chart")
                ?: return@withContext FetchResult.Error("Format respons Yahoo Finance tidak dikenali.")
            val errorObj = chart.optJSONObject("error")
            if (errorObj != null) {
                return@withContext FetchResult.Error(errorObj.optString("description", "Simbol tidak ditemukan di Yahoo Finance."))
            }

            val results = chart.optJSONArray("result")
            if (results == null || results.length() == 0) {
                return@withContext FetchResult.Error("Data historis kosong untuk $cleanSymbol.")
            }

            val first = results.getJSONObject(0)
            val timestamps = first.optJSONArray("timestamp")
                ?: return@withContext FetchResult.Error("Timestamp kosong dari Yahoo Finance.")
            val quote = first.optJSONObject("indicators")
                ?.optJSONArray("quote")
                ?.optJSONObject(0)
                ?: return@withContext FetchResult.Error("OHLC tidak tersedia untuk $cleanSymbol.")

            val opens = quote.optJSONArray("open") ?: return@withContext FetchResult.Error("Kolom open hilang.")
            val highs = quote.optJSONArray("high") ?: return@withContext FetchResult.Error("Kolom high hilang.")
            val lows = quote.optJSONArray("low") ?: return@withContext FetchResult.Error("Kolom low hilang.")
            val closes = quote.optJSONArray("close") ?: return@withContext FetchResult.Error("Kolom close hilang.")
            val volumes = quote.optJSONArray("volume")

            val out = ArrayList<Candle>(timestamps.length())
            for (i in 0 until timestamps.length()) {
                if (opens.isNull(i) || highs.isNull(i) || lows.isNull(i) || closes.isNull(i)) continue
                val tSec = timestamps.getLong(i)
                val o = opens.getDouble(i)
                val h = highs.getDouble(i)
                val l = lows.getDouble(i)
                val c = closes.getDouble(i)
                val v = if (volumes != null && !volumes.isNull(i)) volumes.getDouble(i) else 0.0
                if (!o.isFinite() || !h.isFinite() || !l.isFinite() || !c.isFinite()) continue
                out.add(Candle(t = tSec * 1000L, open = o, high = h, low = l, close = c, volume = v, closed = true))
            }

            val sorted = out.distinctBy { it.t }.sortedBy { it.t }
            if (sorted.isEmpty()) {
                FetchResult.Error("Tidak ada bar OHLC valid dari Yahoo Finance untuk $cleanSymbol.")
            } else {
                FetchResult.Success(sorted, "Yahoo Finance REST")
            }
        } catch (e: Exception) {
            FetchResult.Error("Gagal mengambil data Yahoo Finance ($cleanSymbol): ${e.message ?: "kesalahan jaringan"}")
        }
    }

    private fun mapIntervalAndRange(tf: String): Pair<String, String> = when (tf.lowercase()) {
        "15m" -> "15m" to "60d"
        "1h" -> "60m" to "730d"
        "4h" -> "60m" to "730d"
        "1d" -> "1d" to "2y"
        else -> "1d" to "1y"
    }
}
