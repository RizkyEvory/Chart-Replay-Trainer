package com.maditrade.replay.domain

/**
 * Immutable closed historical candle bar.
 * By design (Axiom A1), contains NO references to future candles.
 */
data class Candle(
    val t: Long,       // epoch millis (UTC)
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closed: Boolean = true
) {
    val isBullish: Boolean get() = close >= open
    val bodyHigh: Double get() = if (close >= open) close else open
    val bodyLow: Double get() = if (close >= open) open else close
    val range: Double get() = (high - low).coerceAtLeast(0.0)
}

enum class TradeDirection(val label: String) {
    LONG("LONG"),
    SHORT("SHORT")
}

enum class AssetClass(val label: String) {
    CRYPTO("Kripto"),
    IDX("Saham IDX"),
    FOREX("Forex / Logam"),
    CUSTOM("CSV Custom")
}

data class SymbolSpec(
    val symbol: String,
    val displayName: String,
    val assetClass: AssetClass,
    val provider: String, // "BINANCE", "YAHOO", "TWELVEDATA", "ASSET_CSV", "USER_CSV"
    val decimals: Int,
    val pipSize: Double,
    val contractSize: Double,
    val description: String = ""
)

/**
 * Immutable trade decision captured at commitIndex.
 * Once committed (Axiom A2), this instance is locked and never mutated.
 */
data class Decision(
    val commitIndex: Int,
    val direction: TradeDirection,
    val entry: Double,
    val sl: Double,
    val tp: Double,
    val lotSize: Double,
    val accountBalance: Double,
    val pipSize: Double,
    val contractSize: Double,
    val createdAt: Long = System.currentTimeMillis(),
    val locked: Boolean = true
) {
    val riskPerUnit: Double get() = kotlin.math.abs(entry - sl)
    val rewardPerUnit: Double get() = kotlin.math.abs(tp - entry)
    val rrRatio: Double
        get() = if (riskPerUnit > 0.0) rewardPerUnit / riskPerUnit else 0.0

    /**
     * Risk amount in account currency using pipSize and contractSize:
     * riskCurrency = (|entry - sl| / pipSize) * (pipSize * contractSize * lotSize)
     * Simplified mathematically = |entry - sl| * contractSize * lotSize.
     */
    val riskAmount: Double
        get() = riskPerUnit * contractSize * lotSize

    val riskPct: Double
        get() = if (accountBalance > 0.0) (riskAmount / accountBalance) * 100.0 else 100.0
}

enum class OutcomeType(val label: String) {
    WIN("WIN"),
    LOSS("LOSS"),
    SKIPPED("SKIPPED")
}

data class OutcomeResult(
    val type: OutcomeType,
    val hitIndex: Int?,
    val realizedR: Double,
    val hitCandleTime: Long?,
    val reason: String
)

enum class StrategyId(val label: String, val shortName: String, val weight: Int) {
    SMC("Smart Money Concepts", "SMC", 6),
    WYCKOFF("Wyckoff Method", "WYK", 5),
    SUPPLY_DEMAND("Supply / Demand", "S&D", 5),
    VOLUME_PROFILE("Volume Profile", "VP", 4),
    MOMENTUM_DIV("Momentum Divergence", "DIV", 4),
    VCP("Volatility Contraction", "VCP", 3),
    FIBONACCI("Fibonacci Retracement", "FIB", 3)
}

enum class MarketBias(val label: String) {
    BULLISH("BULLISH"),
    BEARISH("BEARISH"),
    NONE("NETRAL")
}

data class StrategySignal(
    val strategy: StrategyId,
    val triggered: Boolean,
    val direction: TradeDirection?,
    val reason: String,
    val keyPrice: Double? = null
)

data class ScoreComponents(
    val setup: Int,   // 0..30
    val entry: Int,   // 0..20
    val sl: Int,      // 0..20
    val tp: Int,      // 0..15
    val risk: Int,    // 0..10
    val bias: Int     // 0..5
) {
    val total: Int get() = (setup + entry + sl + tp + risk + bias).coerceIn(0, 100)
    val grade: String
        get() = when {
            total >= 80 -> "A"
            total >= 65 -> "B"
            total >= 50 -> "C"
            else -> "D"
        }
    val gradeSubtitle: String
        get() = when (grade) {
            "A" -> "Excellent setup"
            "B" -> "Good setup"
            "C" -> "Acceptable setup"
            else -> "Weak setup — banyak hal bisa diperbaiki"
        }
}

data class ChecklistItem(
    val key: String,
    val label: String,
    val score: Int,
    val maxScore: Int,
    val passed: Boolean,
    val detail: String
)

data class GradeResult(
    val components: ScoreComponents,
    val checklist: List<ChecklistItem>,
    val triggeredStrategies: List<StrategySignal>,
    val bias: MarketBias,
    val atrAtCommit: Double,
    val rrRatio: Double,
    val riskPct: Double
)

sealed class ValidationResult {
    data object Valid : ValidationResult()
    data class Invalid(val message: String) : ValidationResult()
}

object SymbolCatalog {
    val defaultSymbols: List<SymbolSpec> = listOf(
        // Crypto (Binance historical REST)
        SymbolSpec("BTCUSDT", "Bitcoin / USDT", AssetClass.CRYPTO, "BINANCE", 2, 0.01, 1.0, "Binance Historical"),
        SymbolSpec("ETHUSDT", "Ethereum / USDT", AssetClass.CRYPTO, "BINANCE", 2, 0.01, 1.0, "Binance Historical"),
        SymbolSpec("BNBUSDT", "BNB / USDT", AssetClass.CRYPTO, "BINANCE", 2, 0.01, 1.0, "Binance Historical"),
        SymbolSpec("SOLUSDT", "Solana / USDT", AssetClass.CRYPTO, "BINANCE", 2, 0.01, 1.0, "Binance Historical"),
        // Forex & Metals (Twelve Data / offline)
        SymbolSpec("XAUUSD", "Gold / USD", AssetClass.FOREX, "TWELVEDATA", 2, 0.01, 100.0, "Twelve Data / CSV"),
        SymbolSpec("XAGUSD", "Silver / USD", AssetClass.FOREX, "TWELVEDATA", 3, 0.001, 5000.0, "Twelve Data / CSV"),
        SymbolSpec("EURUSD", "EUR / USD", AssetClass.FOREX, "TWELVEDATA", 5, 0.0001, 100000.0, "Twelve Data / CSV"),
        SymbolSpec("GBPUSD", "GBP / USD", AssetClass.FOREX, "TWELVEDATA", 5, 0.0001, 100000.0, "Twelve Data / CSV"),
        SymbolSpec("USDJPY", "USD / JPY", AssetClass.FOREX, "TWELVEDATA", 3, 0.01, 100000.0, "Twelve Data / CSV"),
        // 20 LQ45 IDX stocks (Yahoo Finance + offline bundled CSV fallback)
        SymbolSpec("BBCA.JK", "Bank Central Asia", AssetClass.IDX, "YAHOO", 0, 25.0, 100.0, "IDX LQ45"),
        SymbolSpec("BBRI.JK", "Bank Rakyat Indonesia", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("BMRI.JK", "Bank Mandiri", AssetClass.IDX, "YAHOO", 0, 25.0, 100.0, "IDX LQ45"),
        SymbolSpec("BBNI.JK", "Bank Negara Indonesia", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("TLKM.JK", "Telkom Indonesia", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("ASII.JK", "Astra International", AssetClass.IDX, "YAHOO", 0, 25.0, 100.0, "IDX LQ45"),
        SymbolSpec("ICBP.JK", "Indofood CBP", AssetClass.IDX, "YAHOO", 0, 25.0, 100.0, "IDX LQ45"),
        SymbolSpec("INDF.JK", "Indofood Sukses", AssetClass.IDX, "YAHOO", 0, 25.0, 100.0, "IDX LQ45"),
        SymbolSpec("KLBF.JK", "Kalbe Farma", AssetClass.IDX, "YAHOO", 0, 5.0, 100.0, "IDX LQ45"),
        SymbolSpec("UNVR.JK", "Unilever Indonesia", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("ADRO.JK", "Adaro Energy", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("PTBA.JK", "Bukit Asam", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("ANTM.JK", "Aneka Tambang", AssetClass.IDX, "YAHOO", 0, 5.0, 100.0, "IDX LQ45"),
        SymbolSpec("INCO.JK", "Vale Indonesia", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("PGAS.JK", "Perusahaan Gas Negara", AssetClass.IDX, "YAHOO", 0, 5.0, 100.0, "IDX LQ45"),
        SymbolSpec("SMGR.JK", "Semen Indonesia", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("CPIN.JK", "Charoen Pokphand", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("UNTR.JK", "United Tractors", AssetClass.IDX, "YAHOO", 0, 25.0, 100.0, "IDX LQ45"),
        SymbolSpec("EXCL.JK", "XL Axiata", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45"),
        SymbolSpec("MDKA.JK", "Merdeka Copper Gold", AssetClass.IDX, "YAHOO", 0, 10.0, 100.0, "IDX LQ45")
    )

    fun findSpec(symbol: String): SymbolSpec {
        return defaultSymbols.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
            ?: SymbolSpec(
                symbol = symbol.uppercase(),
                displayName = symbol.uppercase(),
                assetClass = AssetClass.CUSTOM,
                provider = "USER_CSV",
                decimals = 2,
                pipSize = 0.01,
                contractSize = 1.0,
                description = "Simbol Custom (CSV)"
            )
    }

    val supportedTimeframes = listOf("15m", "1h", "4h", "1d")
}
