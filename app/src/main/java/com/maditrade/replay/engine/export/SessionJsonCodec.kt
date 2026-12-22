package com.maditrade.replay.engine.export

import com.maditrade.replay.domain.Candle
import com.maditrade.replay.domain.Decision
import com.maditrade.replay.domain.GradeResult
import com.maditrade.replay.domain.OutcomeResult
import com.maditrade.replay.domain.TradeDirection
import org.json.JSONArray
import org.json.JSONObject

data class ReplaySessionExport(
    val version: Int = 1,
    val symbol: String,
    val timeframe: String,
    val candles: List<Candle>,
    val decision: Decision,
    val scoreTotal: Int,
    val grade: String,
    val outcome: String,
    val realizedR: Double
)

/**
 * Deterministic JSON session export/import for Axiom A6 (Reproducible Replay).
 */
object SessionJsonCodec {

    fun exportToJson(
        symbol: String,
        timeframe: String,
        candles: List<Candle>,
        decision: Decision,
        grade: GradeResult,
        outcome: OutcomeResult?
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("symbol", symbol)
        root.put("timeframe", timeframe)

        val dObj = JSONObject()
        dObj.put("commitIndex", decision.commitIndex)
        dObj.put("direction", decision.direction.name)
        dObj.put("entry", decision.entry)
        dObj.put("sl", decision.sl)
        dObj.put("tp", decision.tp)
        dObj.put("lotSize", decision.lotSize)
        dObj.put("accountBalance", decision.accountBalance)
        dObj.put("pipSize", decision.pipSize)
        dObj.put("contractSize", decision.contractSize)
        dObj.put("createdAt", decision.createdAt)
        dObj.put("locked", true)
        root.put("decision", dObj)

        val sObj = JSONObject()
        sObj.put("setup", grade.components.setup)
        sObj.put("entry", grade.components.entry)
        sObj.put("sl", grade.components.sl)
        sObj.put("tp", grade.components.tp)
        sObj.put("risk", grade.components.risk)
        sObj.put("bias", grade.components.bias)
        sObj.put("total", grade.components.total)
        sObj.put("grade", grade.components.grade)
        root.put("score", sObj)

        val oObj = JSONObject()
        oObj.put("type", outcome?.type?.name ?: "PENDING")
        oObj.put("realizedR", outcome?.realizedR ?: 0.0)
        oObj.put("reason", outcome?.reason ?: "")
        root.put("outcome", oObj)

        val cArr = JSONArray()
        for (c in candles) {
            val co = JSONObject()
            co.put("t", c.t)
            co.put("o", c.open)
            co.put("h", c.high)
            co.put("l", c.low)
            co.put("c", c.close)
            co.put("v", c.volume)
            cArr.put(co)
        }
        root.put("candles", cArr)
        return root.toString(2)
    }

    fun parseFromJson(jsonText: String): ReplaySessionExport {
        val root = JSONObject(jsonText)
        val symbol = root.getString("symbol")
        val tf = root.getString("timeframe")
        val dObj = root.getJSONObject("decision")
        val decision = Decision(
            commitIndex = dObj.getInt("commitIndex"),
            direction = TradeDirection.valueOf(dObj.getString("direction")),
            entry = dObj.getDouble("entry"),
            sl = dObj.getDouble("sl"),
            tp = dObj.getDouble("tp"),
            lotSize = dObj.getDouble("lotSize"),
            accountBalance = dObj.getDouble("accountBalance"),
            pipSize = dObj.getDouble("pipSize"),
            contractSize = dObj.getDouble("contractSize"),
            createdAt = dObj.optLong("createdAt", 0L),
            locked = true
        )
        val sObj = root.getJSONObject("score")
        val oObj = root.optJSONObject("outcome")
        val cArr = root.getJSONArray("candles")
        val candles = ArrayList<Candle>(cArr.length())
        for (i in 0 until cArr.length()) {
            val co = cArr.getJSONObject(i)
            candles.add(
                Candle(
                    t = co.getLong("t"),
                    open = co.getDouble("o"),
                    high = co.getDouble("h"),
                    low = co.getDouble("l"),
                    close = co.getDouble("c"),
                    volume = co.optDouble("v", 0.0),
                    closed = true
                )
            )
        }
        return ReplaySessionExport(
            version = root.optInt("version", 1),
            symbol = symbol,
            timeframe = tf,
            candles = candles,
            decision = decision,
            scoreTotal = sObj.getInt("total"),
            grade = sObj.getString("grade"),
            outcome = oObj?.optString("type", "PENDING") ?: "PENDING",
            realizedR = oObj?.optDouble("realizedR", 0.0) ?: 0.0
        )
    }
}
