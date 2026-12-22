package com.maditrade.replay.data.provider

import com.maditrade.replay.data.keys.KeyVault
import com.maditrade.replay.domain.Candle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Historical provider for Forex & Metals (XAU/USD, XAG/USD, EUR/USD, etc.)
 * via Twelve Data REST /time_series using Keystore-encrypted API key.
 */
class TwelveDataProvider(
    private val keyVault: KeyVault,
    private val client: OkHttpClient = BinanceProvider.defaultHttpClient()
) {
    suspend fun fetchHistorical(
        symbol: String,
        interval: String,
        outputSize: Int = 500
    ): FetchResult = withContext(Dispatchers.IO) {
        val apiKey = keyVault.getTwelveDataKey()
        if (apiKey.isNullOrBlank()) {
            return@withContext FetchResult.Error(
                "Kunci API Twelve Data belum diatur. Tambahkan di menu Setelan atau gunakan import CSV."
            )
        }

        val tdSymbol = formatSymbol(symbol)
        val tdInterval = mapInterval(interval)
        val size = outputSize.coerceIn(50, 5000)
        val url = "https://api.twelvedata.com/time_series?symbol=$tdSymbol&interval=$tdInterval&outputsize=$size&timezone=UTC&apikey=$apiKey"

        try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code} dari Twelve Data")
                }
                resp.body?.string() ?: throw IOException("Respons kosong dari Twelve Data")
            }

            val root = JSONObject(body)
            val status = root.optString("status", "")
            if (status.equals("error", ignoreCase = true)) {
                return@withContext FetchResult.Error(
                    root.optString("message", "Gagal mengambil data Twelve Data.")
                )
            }

            val values = root.optJSONArray("values")
                ?: return@withContext FetchResult.Error("Kolom 'values' tidak ditemukan di respons Twelve Data.")

            val out = ArrayList<Candle>(values.length())
            for (i in 0 until values.length()) {
                val obj = values.getJSONObject(i)
                val dt = obj.optString("datetime", "")
                val tMs = parseUtcDateTime(dt) ?: continue
                val o = obj.optString("open").toDoubleOrNull() ?: continue
                val h = obj.optString("high").toDoubleOrNull() ?: continue
                val l = obj.optString("low").toDoubleOrNull() ?: continue
                val c = obj.optString("close").toDoubleOrNull() ?: continue
                val v = obj.optString("volume").toDoubleOrNull() ?: 0.0
                out.add(Candle(t = tMs, open = o, high = h, low = l, close = c, volume = v, closed = true))
            }

            val sorted = out.distinctBy { it.t }.sortedBy { it.t }
            if (sorted.isEmpty()) {
                FetchResult.Error("Data historis Twelve Data kosong untuk $tdSymbol.")
            } else {
                FetchResult.Success(sorted, "Twelve Data REST")
            }
        } catch (e: Exception) {
            FetchResult.Error("Gagal mengambil data Twelve Data ($tdSymbol): ${e.message ?: "kesalahan jaringan"}")
        }
    }

    private fun formatSymbol(raw: String): String {
        val upper = raw.uppercase().trim()
        return if (upper.contains("/")) upper else if (upper.length == 6) "${upper.substring(0, 3)}/${upper.substring(3)}" else upper
    }

    private fun mapInterval(tf: String): String = when (tf.lowercase()) {
        "15m" -> "15min"
        "1h" -> "1h"
        "4h" -> "4h"
        "1d" -> "1day"
        else -> "1h"
    }

    private fun parseUtcDateTime(raw: String): Long? {
        val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd")
        for (pattern in patterns) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = runCatching { sdf.parse(raw)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }
}
