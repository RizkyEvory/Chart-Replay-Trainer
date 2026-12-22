package com.maditrade.replay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.maditrade.replay.data.db.SessionEntity
import com.maditrade.replay.data.db.SessionWithDetails
import com.maditrade.replay.ui.components.GradeBadge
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

@Composable
fun HistoryScreen(
    sessions: List<SessionEntity>,
    selectedDetails: SessionWithDetails?,
    onSelectSession: (Long) -> Unit,
    onDismissDetails: () -> Unit,
    onDeleteSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgObsidian)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Riwayat Sesi Replay", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Semua skor disimpan permanen apa adanya (tidak menyembunyikan skor rendah).",
            style = MaterialTheme.typography.bodyMedium
        )

        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgSurface1, RoundedCornerShape(14.dp))
                    .border(1.dp, LineSubtle, RoundedCornerShape(14.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_flag),
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text("Belum ada sesi selesai", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Kunci rencana trade di tab Replay lalu Play Forward atau Skip untuk mencatat riwayat.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sessions, key = { it.id }) { s ->
                    val outcomeCol = when (s.outcome) {
                        "WIN" -> UpGreen
                        "LOSS" -> DownRed
                        else -> TextSecondary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BgSurface1)
                            .border(1.dp, LineSubtle, RoundedCornerShape(12.dp))
                            .clickable { onSelectSession(s.id) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(s.symbol, style = monoStyle(14, FontWeight.Bold, TextPrimary))
                                Text(s.tf.uppercase(), style = monoStyle(10, color = AmberPrimary))
                                Text("• Bar #${s.commitIndex + 1}", style = monoStyle(10, color = TextSecondary))
                            }
                            Text(
                                TimeUtils.formatWibDateTime(s.finishedAt),
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                "Outcome: ${s.outcome} (${TimeUtils.formatSignedR(s.realizedR)})",
                                style = monoStyle(10, FontWeight.SemiBold, outcomeCol)
                            )
                        }
                        GradeBadge(grade = s.grade, score = s.totalScore, compact = false)
                    }
                }
            }
        }
    }

    if (selectedDetails != null) {
        Dialog(onDismissRequest = onDismissDetails) {
            val s = selectedDetails.session
            val d = selectedDetails.decision
            val sc = selectedDetails.scores
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgSurface1, RoundedCornerShape(16.dp))
                    .border(1.dp, LineStrong, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${s.symbol} · ${s.tf.uppercase()}", style = monoStyle(16, FontWeight.Bold, AmberPrimary))
                    IconButton(onClick = onDismissDetails) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Tutup",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Commit Bar #${s.commitIndex + 1}", style = MaterialTheme.typography.bodyMedium)
                        Text("Outcome: ${s.outcome} (${TimeUtils.formatSignedR(s.realizedR)})", style = monoStyle(12, FontWeight.Bold, TextPrimary))
                    }
                    GradeBadge(grade = s.grade, score = s.totalScore)
                }
                if (d != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BgSurface2, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text("Arah: ${d.direction} · Lot: ${TimeUtils.formatDouble(d.lotSize, 2)}", style = monoStyle(11, FontWeight.Bold, TextPrimary))
                        Text("Entry: ${TimeUtils.formatDouble(d.entry, 2)} | SL: ${TimeUtils.formatDouble(d.sl, 2)} | TP: ${TimeUtils.formatDouble(d.tp, 2)}", style = monoStyle(11, color = TextSecondary))
                        Text("R:R: ${TimeUtils.formatDouble(d.rrRatio, 2)} | Risiko: ${TimeUtils.formatDouble(d.riskPct, 2)}%", style = monoStyle(11, color = AmberPrimary))
                    }
                }
                if (sc != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ScoreMiniRow("Setup Quality", sc.setup, 30)
                        ScoreMiniRow("Entry Quality", sc.entry, 20)
                        ScoreMiniRow("SL Quality", sc.sl, 20)
                        ScoreMiniRow("TP Quality", sc.tp, 15)
                        ScoreMiniRow("Risk Sizing", sc.risk, 10)
                        ScoreMiniRow("Bias Alignment", sc.bias, 5)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        "Hapus Sesi",
                        style = MaterialTheme.typography.labelLarge.copy(color = DownRed, fontSize = 12.sp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onDeleteSession(s.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreMiniRow(label: String, value: Int, maxVal: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgSurface2, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp))
        Text("$value/$maxVal", style = monoStyle(12, FontWeight.Bold, TextPrimary))
    }
}
