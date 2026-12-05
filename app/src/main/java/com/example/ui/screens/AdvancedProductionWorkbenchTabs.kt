package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AudioCodecType
import com.example.domain.AudioTranscoderToolsEngine
import com.example.domain.BaseGasForecasterEngine
import com.example.domain.MasterQcAuditEngine
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import java.util.Locale

@Composable
fun MasterQcGateTab() {
    val context = LocalContext.current
    var title by rememberSaveable { mutableStateOf("Pacific Horizon (Radio Master)") }
    var isrc by rememberSaveable { mutableStateOf("US-AK1-26-00088") }
    var sampleRate by rememberSaveable { mutableIntStateOf(48000) }
    var bitDepth by rememberSaveable { mutableIntStateOf(24) }

    var peakInput by rememberSaveable { mutableStateOf("-0.3") }
    var truePeakInput by rememberSaveable { mutableStateOf("-1.05") }
    var rmsInput by rememberSaveable { mutableStateOf("-13.2") }
    var dcOffsetInput by rememberSaveable { mutableStateOf("0.008") }
    var subPhaseInput by rememberSaveable { mutableStateOf("0.94") }
    var leadInInput by rememberSaveable { mutableStateOf("220") }
    var leadOutInput by rememberSaveable { mutableStateOf("950") }

    val peakDbfs = peakInput.toDoubleOrNull() ?: -0.3
    val truePeakDbfs = truePeakInput.toDoubleOrNull() ?: -1.05
    val rmsDbfs = rmsInput.toDoubleOrNull() ?: -13.2
    val dcOffsetPct = dcOffsetInput.toDoubleOrNull() ?: 0.008
    val subPhase = subPhaseInput.toDoubleOrNull() ?: 0.94
    val leadInMs = leadInInput.toIntOrNull() ?: 220
    val leadOutMs = leadOutInput.toIntOrNull() ?: 950

    val qcCertificate = remember(
        title, isrc, sampleRate, bitDepth, peakDbfs, truePeakDbfs, rmsDbfs, dcOffsetPct, subPhase, leadInMs, leadOutMs
    ) {
        val lufs = rmsDbfs - 0.691
        MasterQcAuditEngine.performQcAudit(
            releaseTitle = title.ifBlank { "Untitled" },
            isrc = isrc.ifBlank { "US-AK1-26-00001" },
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            peakDbfs = peakDbfs,
            truePeakDbfs = truePeakDbfs,
            integratedLufs = lufs,
            rmsDbfs = rmsDbfs,
            dcOffsetPct = dcOffsetPct,
            sub120HzPhaseScore = subPhase,
            leadInSilenceMs = leadInMs,
            leadOutSilenceMs = leadOutMs
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("master_qc_gate_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "GARCIA SOUNDS MASTER QC GATE",
                subtitle = "Automated 7-Point Quality Control & DSP Release Certification",
                trailing = {
                    StatusPill(
                        label = if (qcCertificate.overallPassed) "QC PASSED" else "QC FAILED",
                        tone = if (qcCertificate.overallPassed) StatusTone.SUCCESS else StatusTone.ERROR
                    )
                }
            )
        }

        // Release Metadata Card
        item {
            TerminalCard {
                Text(
                    text = "RELEASE TRACK IDENTIFIERS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Release Title") },
                        modifier = Modifier.weight(1.2f).testTag("input_qc_title"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = isrc,
                        onValueChange = { isrc = it },
                        label = { Text("ISRC Code") },
                        modifier = Modifier.weight(0.8f).testTag("input_qc_isrc"),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        peakInput = "-0.3"
                        truePeakInput = "-1.05"
                        rmsInput = "-13.5"
                        dcOffsetInput = "0.005"
                        subPhaseInput = "0.95"
                        leadInInput = "200"
                        leadOutInput = "1000"
                        bitDepth = 24
                    }) { Text("Preset: Perfect Master") }

                    OutlinedButton(onClick = {
                        truePeakInput = "0.45"
                        dcOffsetInput = "0.120"
                        subPhaseInput = "0.40"
                    }) { Text("Preset: Critical Failures") }
                }
            }
        }

        // Acoustic Measurements Input Form
        item {
            TerminalCard {
                Text(
                    text = "ACOUSTIC MEASUREMENTS & BOUNDARIES",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = truePeakInput,
                        onValueChange = { truePeakInput = it },
                        label = { Text("True Peak (dBFS)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dcOffsetInput,
                        onValueChange = { dcOffsetInput = it },
                        label = { Text("DC Offset (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = subPhaseInput,
                        onValueChange = { subPhaseInput = it },
                        label = { Text("Sub-Bass Phase") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = leadInInput,
                        onValueChange = { leadInInput = it },
                        label = { Text("Lead-In Silence (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = leadOutInput,
                        onValueChange = { leadOutInput = it },
                        label = { Text("Lead-Out Tail (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
        }

        // 7 QC Check Item Cards
        item {
            TerminalCard(highlightBorder = qcCertificate.overallPassed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "QC CRITERIA SCORECARD (${qcCertificate.passedCount} / ${qcCertificate.totalCount})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = qcCertificate.verificationHash,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    qcCertificate.checks.forEach { check ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (check.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = if (check.passed) "Check Passed" else "Check Failed",
                                tint = if (check.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = check.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${check.measuredValue} (Req: ${check.targetThreshold})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Text(
                                    text = check.diagnosis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("QC Certificate", qcCertificate.formattedReport))
                            Toast.makeText(context, "Copied QC Certificate to Clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).testTag("btn_copy_qc_cert")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Certificate", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COPY QC CERTIFICATE")
                    }
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Master QC Certificate: ${qcCertificate.releaseTitle}")
                                putExtra(Intent.EXTRA_TEXT, qcCertificate.formattedReport)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share QC Certificate"))
                        },
                        modifier = Modifier.testTag("btn_share_qc_cert")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share Certificate", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun FormatAndTranscodeTab() {
    val context = LocalContext.current
    var durationSecInput by rememberSaveable { mutableStateOf("214") }
    var selectedSourceRate by rememberSaveable { mutableIntStateOf(96000) }
    var selectedTargetRate by rememberSaveable { mutableIntStateOf(44100) }

    val durationSeconds = durationSecInput.toDoubleOrNull() ?: 214.0

    val storageEstimates = remember(durationSeconds) {
        AudioTranscoderToolsEngine.calculateStorageAcrossCodecs(durationSeconds)
    }

    val resamplingSpec = remember(selectedSourceRate, selectedTargetRate) {
        AudioTranscoderToolsEngine.designResamplingFilter(selectedSourceRate, selectedTargetRate)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("format_transcode_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "MULTI-FORMAT TRANSCODER & RESAMPLING LAB",
                subtitle = "Lossless FLAC/ALAC Modeling · Nyquist Anti-Aliasing Filters · MediaCodec",
                trailing = {
                    StatusPill(label = "DSP CODECS", tone = StatusTone.VOLT)
                }
            )
        }

        // Duration Input & Reference Card
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AUDIO TRACK RUNTIME",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${(durationSeconds / 60).toInt()}m ${(durationSeconds % 60).toInt()}s",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = durationSecInput,
                    onValueChange = { durationSecInput = it },
                    label = { Text("Track Length (Total Seconds)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("input_transcode_duration"),
                    singleLine = true
                )
            }
        }

        // Codec Storage Comparison Matrix
        item {
            TerminalCard {
                Text(
                    text = "STORAGE & BITRATE MATRIX ACROSS CODECS",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    storageEstimates.forEach { est ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.2f)) {
                                Text(
                                    text = est.codec.formatName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = est.codec.recommendedUsage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(0.8f)) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", est.fileSizeMb)} MB",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${est.calculatedBitrateKbps} kbps (${String.format(Locale.US, "%.0f", est.compressionRatioPct)}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sample Rate Converter (SRC) & Nyquist Filter Design
        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "RESAMPLING & NYQUIST ANTI-ALIASING FILTER DESIGN",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Source Rate", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(96000, 48000).forEach { r ->
                                FilterChip(
                                    selected = selectedSourceRate == r,
                                    onClick = { selectedSourceRate = r },
                                    label = { Text("${r / 1000}k") }
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Target Rate", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(44100, 48000).forEach { r ->
                                FilterChip(
                                    selected = selectedTargetRate == r,
                                    onClick = { selectedTargetRate = r },
                                    label = { Text(if (r == 44100) "44.1k" else "48k") }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Nyquist Cutoff: ${resamplingSpec.nyquistCutoffHz} Hz · Passband Edge: ${resamplingSpec.passbandEdgeHz} Hz · Stopband Attenuation: -${resamplingSpec.stopbandAttenuationDb} dB",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Estimated FIR Taps: ${resamplingSpec.estimatedFirTaps} taps · Filter Topology: ${resamplingSpec.recommendedPhaseType}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = resamplingSpec.sonicCharacteristics,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun BaseGasAndL1DataTab() {
    val context = LocalContext.current
    var currentBaseFeeInput by rememberSaveable { mutableStateOf("0.015") }
    var selectedUtilization by rememberSaveable { mutableDoubleStateOf(100.0) }
    var ethUsdInput by rememberSaveable { mutableStateOf("3200") }

    val baseFeeGwei = currentBaseFeeInput.toDoubleOrNull() ?: 0.015
    val ethUsd = ethUsdInput.toDoubleOrNull() ?: 3200.0

    val progression = remember(baseFeeGwei, selectedUtilization) {
        BaseGasForecasterEngine.forecastBaseFeeProgression(baseFeeGwei, selectedUtilization)
    }

    val costProfiles = remember(baseFeeGwei, ethUsd) {
        BaseGasForecasterEngine.computeTransactionCosts(baseFeeGwei, 0.005, ethUsd)
    }

    val multiChain = remember(ethUsd) {
        BaseGasForecasterEngine.getMultiChainComparisons(ethUsd)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("base_gas_forecaster_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "BASE L2 GAS & EIP-1559 FORECASTER",
                subtitle = "OP Stack L1 Data Blob Costs · 12.5% Per-Block Elasticity Engine",
                trailing = {
                    StatusPill(label = "CHAIN 8453", tone = StatusTone.VOLT)
                }
            )
        }

        // Live Parameters Form
        item {
            TerminalCard {
                Text(
                    text = "NETWORK CONGESTION & SIMULATION",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentBaseFeeInput,
                        onValueChange = { currentBaseFeeInput = it },
                        label = { Text("Base Fee (Gwei)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("input_base_fee_gwei"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = ethUsdInput,
                        onValueChange = { ethUsdInput = it },
                        label = { Text("ETH / USD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Simulated Block Utilization Target:", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(100.0, 75.0, 50.0, 20.0).forEach { u ->
                        FilterChip(
                            selected = selectedUtilization == u,
                            onClick = { selectedUtilization = u },
                            label = { Text(if (u == 50.0) "50% (Equilibrium)" else "${u.toInt()}%") }
                        )
                    }
                }
            }
        }

        // EIP-1559 Step-by-Step Progression Card
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "10-BLOCK EIP-1559 FORECAST (12.5% MAX STEP)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val endFee = progression.lastOrNull()?.calculatedBaseFeeGwei ?: baseFeeGwei
                    Text(
                        text = "${String.format(Locale.US, "%.4f", endFee)} Gwei",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    progression.forEach { step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Block +${step.blockOffset} (${step.gasUsedPct.toInt()}% full)",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.5f", step.calculatedBaseFeeGwei)} Gwei (${String.format(Locale.US, "%+.1f", step.pctChangeFromOrigin)}%)",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (step.pctChangeFromOrigin > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Real Operation Cost Breakdown on Base L2
        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "TRANSACTION COST PROFILES ON BASE L2",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    costProfiles.forEach { cp ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.2f)) {
                                Text(cp.operationName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${cp.gasUnits} Gas · Saves ~${String.format(Locale.US, "%.0f", cp.l1SavingsRatioVsMainnet)}x vs L1", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(0.8f)) {
                                Text(
                                    text = "$${String.format(Locale.US, "%.4f", cp.totalCostUsd)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "L1 Data: $${String.format(Locale.US, "%.4f", cp.l1DataCostUsd)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }

        // Multi-Chain Cost Comparison
        item {
            TerminalCard {
                Text(
                    text = "CROSS-CHAIN ERC-20 TRANSFER COMPARISON",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    multiChain.forEach { mc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(mc.networkName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "$${String.format(Locale.US, "%.4f", mc.typicalErc20TransferUsd)} (${mc.avgGasPriceGwei} Gwei)",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = if (mc.isL2Rollup) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
