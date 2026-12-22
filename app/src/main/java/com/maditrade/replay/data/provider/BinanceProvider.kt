package com.maditrade.replay.data.provider

import com.maditrade.replay.domain.Candle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class FetchResult {
    data class Success(val candles: List<Candle>, val sourceLabel: String) : FetchResult()
    data class Error(val message: String) : FetchResult()
}

class BinanceProvider(
    private val client: OkHttpClient = defaultHttpClient()
) {
    private val hosts = listOf(
        "https://api.binance.com",
        "https://data-api.binance.vision"
    )

    suspend fun fetchHistorical(
        symbol: String,
        interval: String,
        startTimeMs: Long? = null,
        endTimeMs: Long? = null,
        maxBars: Int = 1000
    ): FetchResult = withContext(Dispatchers.IO) {
        val cleanSymbol = symbol.uppercase().trim()
        val binanceInterval = mapInterval(interval)
        val targetLimit = maxBars.coerceIn(50, 5000)

        var lastError = "Tidak dapat terhubung ke Binance."
        for (host in hosts) {
            try {
                val collected = ArrayList<Candle>(targetLimit)
                var cursorEnd = endTimeMs ?: System.currentTimeMillis()
                var remaining = targetLimit

                while (remaining > 0) {
                    val batchSize = remaining.coerceAtMost(1000)
                    val urlBuilder = StringBuilder("$host/api/v3/klines?symbol=$cleanSymbol&interval=$binanceInterval&limit=$batchSize")
                    if (startTimeMs != null) {
                        urlBuilder.append("&startTime=").append(startTimeMs)
                    }
                    urlBuilder.append("&endTime=").append(cursorEnd)

                    val req = Request.Builder()
                        .url(urlBuilder.toString())
                        .header("Accept", "application/json")
                        .build()

                    val body = client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IOException("HTTP ${resp.code} dari $host")
                        }
                        resp.body?.string() ?: throw IOException("Respons kosong dari Binance")
                    }

                    val arr = JSONArray(body)
                    if (arr.length() == 0) break

                    val batch = ArrayList<Candle>(arr.length())
                    for (i in 0 until arr.length()) {
                        val row = arr.getJSONArray(i)
                        val openTime = row.getLong(0)
                        val o = row.getString(1).toDouble()
                        val h = row.getString(2).toDouble()
                        val l = row.getString(3).toDouble()
                        val c = row.getString(4).toDouble()
                        val v = row.getString(5).toDouble()
                        batch.add(Candle(t = openTime, open = o, high = h, low = l, close = c, volume = v, closed = true))
                    }

                    collected.addAll(0, batch)
                    remaining -= batch.size
                    if (batch.size < batchSize) break

                    val earliest = batch.first().t
                    if (startTimeMs != null && earliest <= startTimeMs) break
                    cursorEnd = earliest - 1L
                }

                val deduped = collected
                    .distinctBy { it.t }
                    .sortedBy { it.t }
                    .let { if (it.size > targetLimit) it.takeLast(targetLimit) else it }

                if (deduped.isEmpty()) {
                    lastError = "Data historis Binance kosong untuk $cleanSymbol ($interval)."
                } else {
                    val hostLabel = if (host.contains("vision")) "Binance Vision REST" else "Binance REST"
                    return@withContext FetchResult.Success(deduped, hostLabel)
                }
            } catch (e: Exception) {
                lastError = "Gagal mengambil data Binance ($cleanSymbol): ${e.message ?: "kesalahan jaringan"}"
            }
        }
        FetchResult.Error(lastError)
    }

    private fun mapInterval(tf: String): String = when (tf.lowercase()) {
        "15m" -> "15m"
        "1h" -> "1h"
        "4h" -> "4h"
        "1d" -> "1d"
        else -> "1h"
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
