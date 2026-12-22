package com.maditrade.replay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.maditrade.replay.domain.ChecklistItem
import com.maditrade.replay.domain.GradeResult
import com.maditrade.replay.domain.OutcomeResult
import com.maditrade.replay.domain.OutcomeType
import com.maditrade.replay.engine.replay.ReplayPhase
import com.maditrade.replay.ui.theme.AmberDim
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

fun gradeColor(grade: String): Color = when (grade) {
    "A" -> UpGreen
    "B" -> Color(0xFF4DA3FF)
    "C" -> AmberPrimary
    else -> DownRed
}

@Composable
fun GradeBadge(
    grade: String,
    score: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val col = gradeColor(grade)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 6.dp else 10.dp))
            .background(col.copy(alpha = 0.14f))
            .border(1.dp, col.copy(alpha = 0.7f), RoundedCornerShape(if (compact) 6.dp else 10.dp))
            .padding(
                horizontal = if (compact) 8.dp else 14.dp,
                vertical = if (compact) 4.dp else 8.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        if (compact) {
            Text("$grade · $score", style = monoStyle(11, FontWeight.Bold, col))
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(grade, style = monoStyle(24, FontWeight.Bold, col))
                Text("$score/100", style = monoStyle(11, FontWeight.SemiBold, TextPrimary))
            }
        }
    }
}

@Composable
fun LockBadge(
    locked: Boolean,
    modifier: Modifier = Modifier
) {
    val col = if (locked) AmberPrimary else TextSecondary
    val iconRes = if (locked) R.drawable.ic_lock else R.drawable.ic_lock_open
    val label = if (locked) "LOCKED" else "DRAFT"
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (locked) AmberDim else BgSurface2)
            .border(1.dp, if (locked) AmberPrimary.copy(alpha = 0.6f) else LineSubtle, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = col,
            modifier = Modifier.size(13.dp)
        )
        Text(label, style = monoStyle(10, FontWeight.Bold, col))
    }
}

@Composable
fun ReplayBar(
    phase: ReplayPhase,
    currentBar: Int,
    totalBars: Int,
    isLocked: Boolean,
    onPrevBar: () -> Unit,
    onNextBar: () -> Unit,
    onPlayPause: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (totalBars > 0) (currentBar.toFloat() / totalBars.toFloat()).coerceIn(0f, 1f) else 0f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BgSurface1, RoundedCornerShape(12.dp))
            .border(1.dp, LineSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Bar $currentBar / $totalBars",
                style = monoStyle(11, FontWeight.SemiBold, AmberPrimary)
            )
            Text(
                text = when (phase) {
                    ReplayPhase.IDLE -> "IDLE"
                    ReplayPhase.RUNNING -> "REPLAYING"
                    ReplayPhase.DECIDED -> "DIKUNCI"
                    ReplayPhase.PLAYING -> "PLAYING ▶"
                    ReplayPhase.FINISHED -> "SELESAI"
                },
                style = monoStyle(10, FontWeight.Bold, TextSecondary)
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = AmberPrimary,
            trackColor = BgSurface2
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPrevBar,
                enabled = !isLocked && currentBar > 15,
                modifier = Modifier.testTag("btn_prev_bar")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_previous),
                    contentDescription = "Bar Sebelumnya",
                    tint = if (!isLocked && currentBar > 15) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = onNextBar,
                enabled = currentBar < totalBars && phase != ReplayPhase.FINISHED,
                modifier = Modifier.testTag("btn_next_bar")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_next),
                    contentDescription = "Next Bar",
                    tint = if (currentBar < totalBars && phase != ReplayPhase.FINISHED) AmberPrimary else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = onPlayPause,
                enabled = isLocked && phase != ReplayPhase.FINISHED,
                modifier = Modifier.testTag("btn_play_forward")
            ) {
                val iconRes = if (phase == ReplayPhase.PLAYING) R.drawable.ic_pause else R.drawable.ic_play
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = if (phase == ReplayPhase.PLAYING) "Pause" else "Play Forward",
                    tint = if (isLocked && phase != ReplayPhase.FINISHED) UpGreen else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = onSkip,
                enabled = isLocked && phase != ReplayPhase.FINISHED,
                modifier = Modifier.testTag("btn_skip_outcome")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_forward),
                    contentDescription = "Skip ke Hasil",
                    tint = if (isLocked && phase != ReplayPhase.FINISHED) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = onReset,
                modifier = Modifier.testTag("btn_reset_session")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_reset),
                    contentDescription = "Reset Sesi",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ChecklistFeedbackCard(
    gradeResult: GradeResult,
    outcome: OutcomeResult?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BgSurface1, RoundedCornerShape(14.dp))
            .border(1.dp, LineStrong, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Evaluasi Checklist (Rule-Based)", style = MaterialTheme.typography.titleMedium)
                Text(
                    gradeResult.components.gradeSubtitle,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            GradeBadge(grade = gradeResult.components.grade, score = gradeResult.components.total)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            gradeResult.checklist.forEach { item ->
                ChecklistRow(item)
            }
        }

        // Explicitly separated outcome box
        if (outcome != null) {
            val outColor = when (outcome.type) {
                OutcomeType.WIN -> UpGreen
                OutcomeType.LOSS -> DownRed
                OutcomeType.SKIPPED -> TextSecondary
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(outColor.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                    .border(1.dp, outColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "OUTCOME (TERPISAH DARI SKOR): ${outcome.type.label}",
                        style = monoStyle(10, FontWeight.Bold, outColor)
                    )
                    Text(
                        TimeUtils.formatSignedR(outcome.realizedR),
                        style = monoStyle(12, FontWeight.Bold, outColor)
                    )
                }
                Text(
                    outcome.reason,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Skor proses tidak berubah oleh hasil menang/kalah.",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                )
            }
        }
    }
}

@Composable
private fun ChecklistRow(item: ChecklistItem) {
    val iconRes = if (item.passed) R.drawable.ic_check else R.drawable.ic_close
    val col = if (item.passed) UpGreen else DownRed
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgSurface2, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = if (item.passed) "Lulus" else "Kurang",
            tint = col,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(item.label, style = MaterialTheme.typography.labelLarge)
                Text(
                    "${item.score}/${item.maxScore}",
                    style = monoStyle(12, FontWeight.Bold, if (item.passed) UpGreen else AmberPrimary)
                )
            }
            Text(
                item.detail,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
            )
        }
    }
}

@Composable
fun HonestyDisclaimerDialog(
    onAccept: () -> Unit
) {
    Dialog(onDismissRequest = {}) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = BgSurface1,
            border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_warning),
                        contentDescription = "Peringatan Risiko",
                        tint = AmberPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        "Pemberitahuan Kejujuran",
                        style = MaterialTheme.typography.titleLarge.copy(color = AmberPrimary)
                    )
                }

                listOf(
                    R.string.honesty_line_1,
                    R.string.honesty_line_2,
                    R.string.honesty_line_3,
                    R.string.honesty_line_4,
                    R.string.honesty_line_5
                ).forEach { resId ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", color = AmberPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(resId),
                            style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAccept,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("btn_accept_disclaimer"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = BgObsidian
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(R.string.btn_understand), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StrategyPill(
    label: String,
    active: Boolean,
    triggered: Boolean,
    onClick: () -> Unit
) {
    val bg = when {
        active && triggered -> AmberDim
        active -> BgSurface2
        else -> BgObsidian
    }
    val border = when {
        active && triggered -> AmberPrimary
        active -> LineStrong
        else -> LineSubtle
    }
    val textCol = when {
        active && triggered -> AmberPrimary
        active -> TextPrimary
        else -> TextSecondary
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (triggered) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(UpGreen, RoundedCornerShape(3.dp))
                )
            }
            Text(label, style = monoStyle(10, FontWeight.Bold, textCol))
        }
    }
}
