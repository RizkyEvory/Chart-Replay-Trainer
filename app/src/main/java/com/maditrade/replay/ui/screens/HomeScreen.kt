package com.maditrade.replay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.maditrade.replay.domain.AssetClass
import com.maditrade.replay.domain.SymbolCatalog
import com.maditrade.replay.engine.stats.FullStatistics
import com.maditrade.replay.ui.theme.AmberDim
import com.maditrade.replay.ui.theme.AmberPrimary
import com.maditrade.replay.ui.theme.BgObsidian
import com.maditrade.replay.ui.theme.BgSurface1
import com.maditrade.replay.ui.theme.BgSurface2
import com.maditrade.replay.ui.theme.LineStrong
import com.maditrade.replay.ui.theme.LineSubtle
import com.maditrade.replay.ui.theme.TextPrimary
import com.maditrade.replay.ui.theme.TextSecondary
import com.maditrade.replay.ui.theme.UpGreen
import com.maditrade.replay.ui.theme.monoStyle
import com.maditrade.replay.util.TimeUtils

@Composable
fun HomeScreen(
    stats: FullStatistics,
    currentSymbol: String,
    currentTimeframe: String,
    onStartReplay: (symbol: String, tf: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickSymbols = listOf(
        SymbolCatalog.findSpec("BBCA.JK"),
        SymbolCatalog.findSpec("BTCUSDT"),
        SymbolCatalog.findSpec("ETHUSDT"),
        SymbolCatalog.findSpec("BBRI.JK"),
        SymbolCatalog.findSpec("TLKM.JK"),
        SymbolCatalog.findSpec("XAUUSD")
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(16.dp))
                .border(1.dp, AmberPrimary.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(AmberDim, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chart_line),
                        contentDescription = null,
                        tint = AmberPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text("Chart Replay Trainer", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Bar-by-bar · Zero Lookahead · Rule-Based Grading",
                        style = monoStyle(10, FontWeight.SemiBold, AmberPrimary)
                    )
                }
            }
            Text(
                stringResource(R.string.honesty_line_1),
                style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
            )
            Button(
                onClick = { onStartReplay(currentSymbol, currentTimeframe) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_continue_replay"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = BgObsidian
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = null,
                    tint = BgObsidian,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Mulai Replay ($currentSymbol · ${currentTimeframe.uppercase()})", fontWeight = FontWeight.Bold)
            }
        }

        // Quick Process Metrics (No win-rate headline!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniStatCard(
                title = "TOTAL SESI",
                value = stats.process.totalSessions.toString(),
                accent = AmberPrimary,
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                title = "AVG SKOR",
                value = if (stats.process.totalSessions > 0) TimeUtils.formatDouble(stats.process.avgScore, 1) else "-",
                accent = UpGreen,
                modifier = Modifier.weight(1f)
            )
            MiniStatCard(
                title = "AVG R:R",
                value = if (stats.process.totalSessions > 0) TimeUtils.formatDouble(stats.process.avgDecisionRr, 2) else "-",
                accent = TextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        // Quick Pick Instruments
        Text("Pilih Cepat Instrumen Latihan", style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            quickSymbols.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { spec ->
                        val tf = if (spec.assetClass == AssetClass.IDX) "1d" else "1h"
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BgSurface1)
                                .border(1.dp, LineSubtle, RoundedCornerShape(12.dp))
                                .clickable { onStartReplay(spec.symbol, tf) }
                                .padding(12.dp)
                                .testTag("quick_sym_${spec.symbol}"),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(spec.symbol, style = monoStyle(13, FontWeight.Bold, TextPrimary))
                                Text(tf.uppercase(), style = monoStyle(9, FontWeight.Bold, AmberPrimary))
                            }
                            Text(spec.displayName, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp))
                            Text(spec.assetClass.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Integrity Axioms Summary Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(14.dp))
                .border(1.dp, LineStrong, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lock),
                    contentDescription = null,
                    tint = AmberPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text("Mekanisme Integritas Aktif", style = MaterialTheme.typography.titleMedium)
            }
            AxiomRow("A1 No Lookahead", "Engine hanya membaca candle 0..commitIndex.")
            AxiomRow("A2 Anti-Hindsight", "Keputusan dikunci permanen setelah Commit.")
            AxiomRow("A3 Deterministik", "Input sama menghasilkan skor & checklist identik.")
            AxiomRow("A4 Real Prices", "Entry, SL, TP divalidasi dalam range candle & ATR(14).")
            AxiomRow("SL-First Rule", "Jika SL & TP kena di bar sama, outcome = LOSS.")
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MiniStatCard(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(BgSurface1, RoundedCornerShape(12.dp))
            .border(1.dp, LineSubtle, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = monoStyle(9, FontWeight.SemiBold, TextSecondary))
        Text(value, style = monoStyle(18, FontWeight.Bold, accent))
    }
}

@Composable
private fun AxiomRow(title: String, desc: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgSurface2, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = UpGreen,
            modifier = Modifier.size(14.dp)
        )
        Column {
            Text(title, style = monoStyle(11, FontWeight.Bold, TextPrimary))
            Text(desc, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp))
        }
    }
}
