package com.maditrade.replay.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.maditrade.replay.engine.stats.CategoryBreakdown
import com.maditrade.replay.engine.stats.FullStatistics
import com.maditrade.replay.ui.components.gradeColor
import com.maditrade.replay.ui.theme.AmberPrimary
import com.maditrade.replay.ui.theme.BgObsidian
import com.maditrade.replay.ui.theme.BgSurface1
import com.maditrade.replay.ui.theme.BgSurface2
import com.maditrade.replay.ui.theme.DownRed
import com.maditrade.replay.ui.theme.LineStrong
import com.maditrade.replay.ui.theme.LineSubtle
import com.maditrade.replay.ui.theme.TextPrimary
import com.maditrade.replay.ui.theme.TextSecondary
import com.maditrade.replay.ui.theme.UpGreen
import com.maditrade.replay.ui.theme.monoStyle
import com.maditrade.replay.util.TimeUtils

/**
 * Deterministic Statistics screen (BAGIAN 7).
 * Strictly separates PROCESS QUALITY (grades/R:R/risk) from OUTCOME (WIN/LOSS/SKIPPED).
 * Never displays "win rate" headlines or profit claims.
 */
@Composable
fun StatsScreen(
    stats: FullStatistics,
    onExportCsv: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val total = stats.process.totalSessions.coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Statistik Deterministik", style = MaterialTheme.typography.headlineMedium)
                Text("Kualitas proses dipisah dari outcome", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(
                onClick = {
                    val csv = onExportCsv()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "Replay Trainer Stats CSV")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    context.startActivity(Intent.createChooser(intent, "Export Statistik CSV"))
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("btn_export_csv"),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.6f))
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_share),
                    contentDescription = null,
                    tint = AmberPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("CSV", color = AmberPrimary)
            }
        }

        // SECTION 1: PROCESS QUALITY
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(14.dp))
                .border(1.dp, AmberPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "1. KUALITAS PROSES (RULE-BASED)",
                style = monoStyle(11, FontWeight.Bold, AmberPrimary)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatPair("Total Sesi", stats.process.totalSessions.toString())
                StatPair("Avg Skor", TimeUtils.formatDouble(stats.process.avgScore, 1))
                StatPair("Avg R:R Plan", TimeUtils.formatDouble(stats.process.avgDecisionRr, 2))
                StatPair("Avg Risk %", "${TimeUtils.formatDouble(stats.process.avgRiskPct, 2)}%")
            }

            // Grade Distribution A/B/C/D
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("A", "B", "C", "D").forEach { g ->
                    val count = stats.process.gradeCounts[g] ?: 0
                    val ratio = if (stats.process.totalSessions > 0) count.toFloat() / total.toFloat() else 0f
                    val col = gradeColor(g)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Grade $g", style = monoStyle(11, FontWeight.Bold, col), modifier = Modifier.width(58.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = col,
                            trackColor = BgSurface2
                        )
                        Text(count.toString(), style = monoStyle(11, FontWeight.Bold, TextPrimary), modifier = Modifier.width(26.dp))
                    }
                }
            }
        }

        // SECTION 2: OUTCOME (EXPLICITLY SEPARATE)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(14.dp))
                .border(1.dp, LineStrong, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "2. DISTRIBUSI OUTCOME (TERPISAH)",
                style = monoStyle(11, FontWeight.Bold, TextSecondary)
            )
            Text(
                "Outcome dicatat untuk observasi dan tidak mengubah nilai proses.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatPair("WIN", stats.outcome.winCount.toString(), UpGreen)
                StatPair("LOSS", stats.outcome.lossCount.toString(), DownRed)
                StatPair("SKIPPED", stats.outcome.skippedCount.toString(), TextSecondary)
                StatPair("Total R", TimeUtils.formatSignedR(stats.outcome.totalRealizedR), AmberPrimary)
            }
        }

        // Breakdowns
        BreakdownCard("Breakdown per Strategi", stats.process.strategyBreakdown)
        BreakdownCard("Breakdown per Simbol", stats.process.symbolBreakdown)
        BreakdownCard("Breakdown per Arah", stats.process.directionBreakdown)

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StatPair(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = TextPrimary
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = monoStyle(14, FontWeight.Bold, valueColor))
    }
}

@Composable
private fun BreakdownCard(
    title: String,
    items: List<CategoryBreakdown>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgSurface1, RoundedCornerShape(14.dp))
            .border(1.dp, LineSubtle, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (items.isEmpty()) {
            Text("Belum ada data.", style = MaterialTheme.typography.bodyMedium)
        } else {
            items.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BgSurface2, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(row.label, style = monoStyle(12, FontWeight.Bold, TextPrimary))
                        Text("${row.count} sesi", style = MaterialTheme.typography.labelSmall)
                    }
                    Box(
                        modifier = Modifier
                            .background(gradeColor(row.avgGrade).copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "Avg ${TimeUtils.formatDouble(row.avgScore, 1)} (${row.avgGrade})",
                            style = monoStyle(11, FontWeight.Bold, gradeColor(row.avgGrade))
                        )
                    }
                }
            }
        }
    }
}
