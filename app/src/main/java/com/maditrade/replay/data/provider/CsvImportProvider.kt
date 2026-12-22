package com.maditrade.replay.data.provider

import com.maditrade.replay.domain.Candle
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Strict CSV historical importer expecting columns: t, o, h, l, c, v (or timestamp/date + OHLCV).
 * Rejects malformed files with explicit row/column errors.
 */
object CsvImportProvider {

    fun parseCsv(inputStream: InputStream): FetchResult {
        return BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            parseLines(reader.readLines())
        }
    }

    fun parseCsvText(csvText: String): FetchResult {
        return parseLines(csvText.lines())
    }

    private fun parseLines(rawLines: List<String>): FetchResult {
        val lines = rawLines.map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) {
            return FetchResult.Error("File CSV harus memiliki header dan minimal 1 baris data candle.")
        }

        val delimiter = if (lines.first().contains(';')) ';' else ','
        val headers = lines.first().split(delimiter).map { it.trim().lowercase() }

        val idxT = findCol(headers, listOf("t", "time", "timestamp", "date", "datetime"))
        val idxO = findCol(headers, listOf("o", "open"))
        val idxH = findCol(headers, listOf("h", "high"))
        val idxL = findCol(headers, listOf("l", "low"))
        val idxC = findCol(headers, listOf("c", "close"))
        val idxV = findCol(headers, listOf("v", "vol", "volume"))

        if (idxT < 0 || idxO < 0 || idxH < 0 || idxL < 0 || idxC < 0) {
            return FetchResult.Error(
                "Header CSV tidak valid. Wajib ada kolom: t, o, h, l, c (v opsional). Ditemukan: ${headers.joinToString(", ")}"
            )
        }

        val candles = ArrayList<Candle>(lines.size - 1)
        for (rowIdx in 1 until lines.size) {
            val parts = lines[rowIdx].split(delimiter).map { it.trim() }
            if (parts.size <= maxOf(idxT, idxO, idxH, idxL, idxC)) {
                return FetchResult.Error("Baris ${rowIdx + 1} tidak lengkap.")
            }

            val t = parseTimestamp(parts[idxT])
                ?: return FetchResult.Error("Baris ${rowIdx + 1}: timestamp '${parts[idxT]}' tidak valid.")
            val o = parts[idxO].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
                ?: return FetchResult.Error("Baris ${rowIdx + 1}: harga open tidak valid.")
            val h = parts[idxH].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
                ?: return FetchResult.Error("Baris ${rowIdx + 1}: harga high tidak valid.")
            val l = parts[idxL].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
                ?: return FetchResult.Error("Baris ${rowIdx + 1}: harga low tidak valid.")
            val c = parts[idxC].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
                ?: return FetchResult.Error("Baris ${rowIdx + 1}: harga close tidak valid.")
            val v = if (idxV >= 0 && idxV < parts.size) {
                parts[idxV].toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: 0.0
            } else {
                0.0
            }

            if (h < maxOf(o, c) || l > minOf(o, c) || h < l) {
                return FetchResult.Error("Baris ${rowIdx + 1}: range OHLC tidak konsisten (high < low atau di luar body).")
            }

            candles.add(Candle(t = t, open = o, high = h, low = l, close = c, volume = v, closed = true))
        }

        val sorted = candles.distinctBy { it.t }.sortedBy { it.t }
        if (sorted.size < 20) {
            return FetchResult.Error("CSV terlalu pendek (${sorted.size} bar). Minimal 20 candle untuk replay dan ATR(14).")
        }
        return FetchResult.Success(sorted, "Import CSV Custom")
    }

    private fun findCol(headers: List<String>, aliases: List<String>): Int {
        return headers.indexOfFirst { h -> aliases.contains(h) }
    }

    private fun parseTimestamp(raw: String): Long? {
        raw.toLongOrNull()?.let { numeric ->
            // Distinguish seconds vs milliseconds
            return if (numeric in 1_000_000_000L..9_999_999_999L) numeric * 1000L else numeric
        }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd",
            "dd/MM/yyyy"
        )
        for (p in patterns) {
            val sdf = SimpleDateFormat(p, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val parsed = runCatching { sdf.parse(raw)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }
}
