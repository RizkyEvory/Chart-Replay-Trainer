package com.maditrade.replay.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.maditrade.replay.data.prefs.AppPrefs
import com.maditrade.replay.ui.ReplayViewModel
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
fun SettingsScreen(
    prefs: AppPrefs,
    hasTwelveDataKey: Boolean,
    viewModel: ReplayViewModel,
    onCsvImported: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var balanceText by remember(prefs.defaultBalance) { mutableStateOf(TimeUtils.formatDouble(prefs.defaultBalance, 0)) }
    var riskText by remember(prefs.defaultRiskPct) { mutableStateOf(TimeUtils.formatDouble(prefs.defaultRiskPct, 2)) }
    var tdKeyInput by remember { mutableStateOf("") }
    var customSymbolName by remember { mutableStateOf("CUSTOM_PAIR") }
    var customTf by remember { mutableStateOf("1h") }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCsv(customSymbolName, customTf, context, uri)
            onCsvImported()
        }
    }

    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AmberPrimary,
        unfocusedBorderColor = LineStrong,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = AmberPrimary,
        unfocusedLabelColor = TextSecondary
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Setelan & Tentang", style = MaterialTheme.typography.headlineMedium)

        // Risk & Chart Settings
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(14.dp))
                .border(1.dp, LineSubtle, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Manajemen Risiko Default", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("Saldo Latihan") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = riskText,
                    onValueChange = { riskText = it },
                    label = { Text("Risiko %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.weight(0.7f)
                )
            }
            Button(
                onClick = {
                    TimeUtils.safeParseDouble(balanceText)?.let { viewModel.updateDefaultBalance(it) }
                    TimeUtils.safeParseDouble(riskText)?.let { viewModel.updateDefaultRiskPct(it) }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_save_risk_prefs"),
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = BgObsidian),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Simpan Default Risiko", fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tampilkan bar volume di chart", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = prefs.showVolume,
                    onCheckedChange = { viewModel.toggleVolume(it) },
                    colors = SwitchDefaults.colors(checkedThumbColor = BgObsidian, checkedTrackColor = AmberPrimary)
                )
            }
        }

        // Custom CSV Import (Zero-permission SAF Document Picker)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(14.dp))
                .border(1.dp, LineSubtle, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Import CSV Historis Custom", style = MaterialTheme.typography.titleMedium)
            Text(
                "Format wajib header: t, o, h, l, c (v opsional). Minimal 20 baris candle.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customSymbolName,
                    onValueChange = { customSymbolName = it.uppercase() },
                    label = { Text("Nama Simbol") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customTf,
                    onValueChange = { customTf = it.lowercase() },
                    label = { Text("TF") },
                    singleLine = true,
                    colors = tfColors,
                    modifier = Modifier.width(80.dp)
                )
            }
            OutlinedButton(
                onClick = { csvPickerLauncher.launch(arrayOf("text/*", "application/octet-stream")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_import_csv"),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.6f))
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_save),
                    contentDescription = null,
                    tint = AmberPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Pilih File CSV", color = AmberPrimary)
            }
        }

        // Twelve Data API Key (Android Keystore AES/GCM)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(14.dp))
                .border(1.dp, LineSubtle, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Twelve Data Key (Forex/XAU)", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (hasTwelveDataKey) "TERENKRIPSI" else "KOSONG",
                    style = monoStyle(9, FontWeight.Bold, if (hasTwelveDataKey) UpGreen else TextSecondary)
                )
            }
            OutlinedTextField(
                value = tdKeyInput,
                onValueChange = { tdKeyInput = it },
                label = { Text("API Key Basic (disimpan di Android Keystore)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                colors = tfColors,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    viewModel.saveTwelveDataKey(tdKeyInput)
                    tdKeyInput = ""
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_save_td_key"),
                colors = ButtonDefaults.buttonColors(containerColor = BgSurface2, contentColor = AmberPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Simpan ke Keystore")
            }
        }

        // Mandatory Honesty & About Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgSurface1, RoundedCornerShape(14.dp))
                .border(1.dp, AmberPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_info),
                    contentDescription = null,
                    tint = AmberPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text("Tentang & Kejujuran Sistem", style = MaterialTheme.typography.titleMedium)
            }
            listOf(
                R.string.honesty_line_1,
                R.string.honesty_line_2,
                R.string.honesty_line_3,
                R.string.honesty_line_4,
                R.string.honesty_line_5
            ).forEach { id ->
                Text(
                    "• ${stringResource(id)}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontSize = 12.sp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Tidak ada analitik, iklan, atau pelacak. Semua data historis & riwayat tersimpan lokal di perangkat (allowBackup=false, HTTPS-only).",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}
