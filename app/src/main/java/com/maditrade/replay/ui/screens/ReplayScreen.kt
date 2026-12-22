package com.maditrade.replay.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.maditrade.replay.domain.StrategyId
import com.maditrade.replay.domain.SymbolCatalog
import com.maditrade.replay.domain.TradeDirection
import com.maditrade.replay.engine.replay.ReplayPhase
import com.maditrade.replay.ui.ReplayUiState
import com.maditrade.replay.ui.ReplayViewModel
import com.maditrade.replay.ui.chart.ReplayCandleChart
import com.maditrade.replay.ui.components.ChecklistFeedbackCard
import com.maditrade.replay.ui.components.GradeBadge
import com.maditrade.replay.ui.components.LockBadge
import com.maditrade.replay.ui.components.ReplayBar
import com.maditrade.replay.ui.components.StrategyPill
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
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReplayScreen(
    state: ReplayUiState,
    defaultBalance: Double,
    viewModel: ReplayViewModel,
    onOpenSymbolPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val isLocked = state.committedDecision != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Header: Symbol + Timeframe + Lock Badge + Grade Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(12.dp))
                .border(1.dp, LineSubtle, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenSymbolPicker)
                    .padding(end = 8.dp)
                    .testTag("symbol_picker_trigger")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        state.symbolSpec.symbol,
                        style = monoStyle(16, FontWeight.Bold, TextPrimary)
                    )
                    Box(
                        modifier = Modifier
                            .background(AmberDim, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(state.timeframe.uppercase(), style = monoStyle(10, FontWeight.Bold, AmberPrimary))
                    }
                    LockBadge(locked = isLocked)
                }
                val lastClose = state.visibleCandles.lastOrNull()?.close
                val atrStr = if (state.atrAtCurrent > 0.0) TimeUtils.formatPrice(state.atrAtCurrent, state.symbolSpec.decimals) else "-"
                Text(
                    text = "${if (lastClose != null) TimeUtils.formatPrice(lastClose, state.symbolSpec.decimals) else "-"} · ATR $atrStr · ${state.activeBias.label}",
                    style = monoStyle(10, color = TextSecondary)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.gradeResult != null) {
                    GradeBadge(
                        grade = state.gradeResult.components.grade,
                        score = state.gradeResult.components.total,
                        compact = true
                    )
                }
                IconButton(
                    onClick = { viewModel.loadSession(state.symbolSpec.symbol, state.timeframe, forceRefresh = true) },
                    modifier = Modifier.testTag("btn_refresh_data")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = "Muat Ulang Data",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Data source transparency strip
        if (state.dataSourceLabel.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Sumber: ${state.dataSourceLabel}",
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    "Sisa tersembunyi: ${state.remainingHiddenBars} bar",
                    style = monoStyle(10, color = TextSecondary)
                )
            }
        }

        // Status / Error Banner
        val bannerText = state.errorMessage ?: state.statusBanner
        if (bannerText != null) {
            val isErr = state.errorMessage != null
            val col = if (isErr) DownRed else AmberPrimary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(col.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                    .border(1.dp, col.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    bannerText,
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontSize = 12.sp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { viewModel.clearBanner() }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Tutup pesan",
                        tint = col,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Pure Compose Canvas Chart
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(330.dp)
        ) {
            ReplayCandleChart(
                visibleCandles = state.visibleCandles,
                remainingHiddenBars = state.remainingHiddenBars,
                timeframe = state.timeframe,
                decimals = state.symbolSpec.decimals,
                showVolume = state.showVolume,
                committedDecision = state.committedDecision,
                draftEntry = if (isLocked) null else state.draft.entry,
                draftSl = if (isLocked) null else state.draft.sl,
                draftTp = if (isLocked) null else state.draft.tp,
                draftDirection = state.draft.direction,
                enabledOverlays = state.enabledOverlays,
                strategySignals = state.strategySignals,
                modifier = Modifier.fillMaxSize()
            )
            if (state.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BgObsidian.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AmberPrimary, modifier = Modifier.size(32.dp))
                }
            }
        }

        // 7 Strategy Overlay Toggle Pills (strictly revealed candles only)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StrategyId.entries.forEach { strat ->
                val triggered = state.strategySignals.any { it.strategy == strat && it.triggered }
                StrategyPill(
                    label = strat.shortName,
                    active = strat in state.enabledOverlays,
                    triggered = triggered,
                    onClick = { viewModel.toggleOverlay(strat) }
                )
            }
        }

        // Replay Timeline Controls
        ReplayBar(
            phase = state.phase,
            currentBar = (state.currentIndex + 1).coerceAtLeast(0),
            totalBars = state.totalBars,
            isLocked = isLocked,
            onPrevBar = { viewModel.stepPrevBar() },
            onNextBar = { viewModel.stepNextBar() },
            onPlayPause = { viewModel.togglePlayForward() },
            onSkip = { viewModel.skipToOutcome() },
            onReset = { viewModel.resetSession() }
        )

        // Primary Action Buttons
        if (!isLocked) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.stepNextBar() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_step_next_primary"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LineStrong)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_next),
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Next Bar", color = TextPrimary)
                }
                Button(
                    onClick = { viewModel.setDecisionEditorOpen(true) },
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("btn_open_plan"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = BgObsidian
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_target),
                        contentDescription = null,
                        tint = BgObsidian,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Gambar Rencana", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.phase != ReplayPhase.FINISHED) {
                    Button(
                        onClick = { viewModel.togglePlayForward() },
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .testTag("btn_play_forward_primary"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = UpGreen,
                            contentColor = BgObsidian
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        val iconRes = if (state.phase == ReplayPhase.PLAYING) R.drawable.ic_pause else R.drawable.ic_play
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = BgObsidian,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.phase == ReplayPhase.PLAYING) "Pause" else "Play Forward",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.skipToOutcome() },
                        modifier = Modifier
                            .weight(0.8f)
                            .height(48.dp)
                            .testTag("btn_skip_primary"),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, LineStrong)
                    ) {
                        Text("Skip", color = TextPrimary)
                    }
                } else {
                    Button(
                        onClick = { viewModel.resetSession() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_new_session"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberPrimary,
                            contentColor = BgObsidian
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_reset),
                            contentDescription = null,
                            tint = BgObsidian,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Sesi Baru", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val json = viewModel.buildCurrentSessionExportJson() ?: return@OutlinedButton
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_SUBJECT, "Replay Session ${state.symbolSpec.symbol}")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(share, "Export Sesi JSON"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_export_session_json"),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON", color = AmberPrimary)
                    }
                }
            }
        }

        // Post-Commit Checklist Feedback Card (always visible & honest once committed)
        state.gradeResult?.let { grade ->
            ChecklistFeedbackCard(
                gradeResult = grade,
                outcome = state.outcomeResult
            )
        }

        Spacer(Modifier.height(16.dp))
    }

    // Trade Decision Bottom Sheet (Locked after commit)
    if (state.showDecisionEditor && !isLocked) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setDecisionEditorOpen(false) },
            sheetState = sheetState,
            containerColor = BgSurface1
        ) {
            DecisionEditorContent(
                state = state,
                defaultBalance = defaultBalance,
                viewModel = viewModel
            )
        }
    }
}

@Composable
private fun DecisionEditorContent(
    state: ReplayUiState,
    defaultBalance: Double,
    viewModel: ReplayViewModel
) {
    val d = state.draft
    val entryVal = d.entry
    val slVal = d.sl
    val tpVal = d.tp
    val lotVal = d.lotSize
    val rrPreview = if (entryVal != null && slVal != null && tpVal != null && abs(entryVal - slVal) > 0.0) {
        abs(tpVal - entryVal) / abs(entryVal - slVal)
    } else 0.0
    val riskMoney = if (entryVal != null && slVal != null && lotVal != null) {
        abs(entryVal - slVal) * state.symbolSpec.contractSize * lotVal
    } else 0.0
    val riskPct = if (defaultBalance > 0.0) (riskMoney / defaultBalance) * 100.0 else 0.0

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AmberPrimary,
        unfocusedBorderColor = LineStrong,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = AmberPrimary,
        unfocusedLabelColor = TextSecondary,
        cursorColor = AmberPrimary
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Rencana Trade (Bar #${state.currentIndex + 1})", style = MaterialTheme.typography.titleLarge)
            LockBadge(locked = false)
        }

        Text(
            "Begitu ditekan Commit Decision, harga & arah DIKUNCI permanen (anti-hindsight).",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
        )

        // Direction selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TradeDirection.entries.forEach { dir ->
                val active = d.direction == dir
                val col = if (dir == TradeDirection.LONG) UpGreen else DownRed
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) col.copy(alpha = 0.2f) else BgSurface2)
                        .border(1.5.dp, if (active) col else LineSubtle, RoundedCornerShape(10.dp))
                        .clickable { viewModel.updateDraftDirection(dir) }
                        .testTag("btn_dir_${dir.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        dir.label,
                        style = monoStyle(13, FontWeight.Bold, if (active) col else TextSecondary)
                    )
                }
            }
        }

        // Price fields
        OutlinedTextField(
            value = d.entryText,
            onValueChange = { viewModel.updateDraftField(entryText = it) },
            label = { Text("Entry Price (${state.symbolSpec.symbol})") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            colors = textFieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_entry")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = d.slText,
                onValueChange = { viewModel.updateDraftField(slText = it) },
                label = { Text("Stop Loss (SL)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = textFieldColors,
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_sl")
            )
            OutlinedTextField(
                value = d.tpText,
                onValueChange = { viewModel.updateDraftField(tpText = it) },
                label = { Text("Take Profit (TP)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = textFieldColors,
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_tp")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = d.lotText,
                onValueChange = { viewModel.updateDraftField(lotText = it) },
                label = { Text("Lot Size") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = textFieldColors,
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_lot")
            )
            OutlinedButton(
                onClick = { viewModel.applySuggestedLot() },
                modifier = Modifier
                    .height(52.dp)
                    .testTag("btn_auto_lot"),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.6f))
            ) {
                Text("Hitung Lot", color = AmberPrimary, fontSize = 12.sp)
            }
        }

        // Limit order checkbox
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.updateDraftField(allowLimitOrder = !d.allowLimitOrder) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = d.allowLimitOrder,
                onCheckedChange = { viewModel.updateDraftField(allowLimitOrder = it) },
                colors = CheckboxDefaults.colors(checkedColor = AmberPrimary, checkmarkColor = BgObsidian)
            )
            Text(
                "Izinkan level limit dari 5 bar terakhir (tanpa lookahead)",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
            )
        }

        // Live preview metrics
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface2, RoundedCornerShape(8.dp))
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("R:R Preview", style = MaterialTheme.typography.labelSmall)
                Text("1 : ${TimeUtils.formatDouble(rrPreview, 2)}", style = monoStyle(13, FontWeight.Bold, AmberPrimary))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Risiko Saldo", style = MaterialTheme.typography.labelSmall)
                Text(
                    "${TimeUtils.formatDouble(riskPct, 2)}% (saldo ${TimeUtils.formatDouble(defaultBalance, 0)})",
                    style = monoStyle(12, FontWeight.Bold, if (riskPct <= 1.0) UpGreen else if (riskPct <= 2.0) AmberPrimary else DownRed)
                )
            }
        }

        if (state.validationError != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DownRed.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                    .border(1.dp, DownRed.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = "Validasi gagal",
                    tint = DownRed,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    state.validationError,
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontSize = 12.sp)
                )
            }
        }

        Button(
            onClick = { viewModel.commitDecision() },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("btn_commit_decision"),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmberPrimary,
                contentColor = BgObsidian
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = null,
                tint = BgObsidian,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Commit Decision & Kunci", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SymbolPickerDialog(
    selectedSymbol: String,
    selectedTimeframe: String,
    cachedCustomSymbols: List<String>,
    onSelect: (symbol: String, timeframe: String) -> Unit,
    onDismiss: () -> Unit
) {
    val allItems = SymbolCatalog.defaultSymbols + cachedCustomSymbols
        .filter { custom -> SymbolCatalog.defaultSymbols.none { it.symbol.equals(custom, ignoreCase = true) } }
        .map { SymbolCatalog.findSpec(it) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(16.dp))
                .border(1.dp, LineStrong, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pilih Simbol & Timeframe", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Tutup",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Timeframe pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SymbolCatalog.supportedTimeframes.forEach { tf ->
                    val active = tf == selectedTimeframe
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) AmberDim else BgSurface2)
                            .border(1.dp, if (active) AmberPrimary else LineSubtle, RoundedCornerShape(8.dp))
                            .clickable { onSelect(selectedSymbol, tf) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tf.uppercase(), style = monoStyle(11, FontWeight.Bold, if (active) AmberPrimary else TextPrimary))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                allItems.forEach { spec ->
                    val active = spec.symbol.equals(selectedSymbol, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) AmberDim else BgSurface2)
                            .border(1.dp, if (active) AmberPrimary else LineSubtle, RoundedCornerShape(8.dp))
                            .clickable {
                                onSelect(spec.symbol, selectedTimeframe)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(spec.symbol, style = monoStyle(13, FontWeight.Bold, if (active) AmberPrimary else TextPrimary))
                            Text(spec.displayName, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp))
                        }
                        Text(
                            spec.assetClass.label,
                            style = monoStyle(10, color = TextSecondary)
                        )
                    }
                }
            }
        }
    }
}
