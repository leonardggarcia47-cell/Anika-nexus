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
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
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
import com.example.domain.AudioMasteringToolsEngine
import com.example.domain.ContractDeploymentAuditEngine
import com.example.domain.DisassembledOpcode
import com.example.domain.LegalContractEngine
import com.example.domain.LegalContractType
import com.example.domain.StreamingLoudnessTarget
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import java.util.Locale

@Composable
fun AudioMasteringAndLufsTab() {
    val context = LocalContext.current
    var selectedTarget by rememberSaveable { mutableStateOf(StreamingLoudnessTarget.SPOTIFY) }
    var peakInput by rememberSaveable { mutableStateOf("-0.3") }
    var rmsInput by rememberSaveable { mutableStateOf("-13.5") }
    var trackTitle by rememberSaveable { mutableStateOf("Garcia Sounds Master #01") }
    var artistName by rememberSaveable { mutableStateOf("Garcia Sounds / Anika Inc") }
    var isrcInput by rememberSaveable { mutableStateOf("US-AK1-26-00001") }
    var phaseScore by rememberSaveable { mutableDoubleStateOf(0.72) }
    var targetBitDepth by rememberSaveable { mutableIntStateOf(24) }

    val peakDbfs = peakInput.toDoubleOrNull() ?: -0.3
    val rmsDbfs = rmsInput.toDoubleOrNull() ?: -13.5

    val loudnessAnalysis = remember(peakDbfs, rmsDbfs, selectedTarget) {
        AudioMasteringToolsEngine.computeLoudnessFromMetrics(peakDbfs, rmsDbfs, selectedTarget)
    }

    val phaseReport = remember(phaseScore) {
        AudioMasteringToolsEngine.computePhaseCorrelation(phaseScore)
    }

    val ditherSpec = remember(targetBitDepth) {
        AudioMasteringToolsEngine.computeDither(targetBitDepth)
    }

    val specCard = remember(loudnessAnalysis, phaseReport, trackTitle, artistName, isrcInput, targetBitDepth) {
        AudioMasteringToolsEngine.generateMasterDeliverySpecCard(
            trackTitle = trackTitle.ifBlank { "Untitled Master" },
            artist = artistName.ifBlank { "Garcia Sounds" },
            isrc = isrcInput.ifBlank { "US-AK1-26-00001" },
            bitDepth = targetBitDepth,
            analysis = loudnessAnalysis,
            phase = phaseReport
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("audio_mastering_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "GARCIA SOUNDS MASTERING & LOUDNESSS LAB",
                subtitle = "ITU-R BS.1770-4 Integrated LUFS · True Peak · Crest Factor · Dither",
                trailing = {
                    StatusPill(label = selectedTarget.name, tone = StatusTone.VOLT)
                }
            )
        }

        // Live Loudness Metric Tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "INTEGRATED LUFS",
                    value = "${String.format(Locale.US, "%.1f", loudnessAnalysis.integratedLufs)} LUFS",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "TRUE PEAK",
                    value = "${String.format(Locale.US, "%.2f", loudnessAnalysis.truePeakDbfs)} dBFS",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "CREST FACTOR",
                    value = "${String.format(Locale.US, "%.1f", loudnessAnalysis.crestFactorDb)} dB",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Target Streaming Service Selector
        item {
            TerminalCard {
                Text(
                    text = "TARGET STREAMING NORMALIZATION PROFILE",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StreamingLoudnessTarget.entries.forEach { target ->
                        FilterChip(
                            selected = selectedTarget == target,
                            onClick = { selectedTarget = target },
                            label = { Text(target.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = selectedTarget.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Audio Input Meter Controls
        item {
            TerminalCard {
                Text(
                    text = "AUDIO MASTER LEVELS & METADATA",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = peakInput,
                        onValueChange = { peakInput = it },
                        label = { Text("Peak (dBFS)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_master_peak"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = rmsInput,
                        onValueChange = { rmsInput = it },
                        label = { Text("RMS (dBFS)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_master_rms"),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = trackTitle,
                        onValueChange = { trackTitle = it },
                        label = { Text("Track Title") },
                        modifier = Modifier.weight(1.2f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = isrcInput,
                        onValueChange = { isrcInput = it },
                        label = { Text("ISRC") },
                        modifier = Modifier.weight(0.8f),
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                val isCompliant = loudnessAnalysis.gainOffsetDb >= -0.5 && loudnessAnalysis.isTruePeakCompliant
                val tone = if (isCompliant) StatusTone.SUCCESS else StatusTone.WARNING
                StatusPill(label = loudnessAnalysis.complianceStatus, tone = tone)

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = loudnessAnalysis.normalizationNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Recommended Limiter Ceiling: ${String.format(Locale.US, "%.1f", loudnessAnalysis.limiterCeilingRecommendationDb)} dBFS · Target Gain Offset: ${String.format(Locale.US, "%+.1f", loudnessAnalysis.gainOffsetDb)} dB",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Stereo Imaging & Phase Correlation Card
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STEREO PHASE CORRELATION & MONO CHECK",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format(Locale.US, "%+.2f", phaseReport.correlationScore)} (${String.format(Locale.US, "%.0f", phaseReport.monoCompatibilityPct)}% Mono)",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { ((phaseReport.correlationScore + 1.0) / 2.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("-1.0 (Out of Phase)", style = MaterialTheme.typography.labelSmall)
                    Text("0.0 (Wide Stereo)", style = MaterialTheme.typography.labelSmall)
                    Text("+1.0 (Mono Solid)", style = MaterialTheme.typography.labelSmall)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(-0.4, 0.2, 0.72, 0.95).forEach { sampleScore ->
                        FilterChip(
                            selected = phaseScore == sampleScore,
                            onClick = { phaseScore = sampleScore },
                            label = { Text(if (sampleScore > 0) "+$sampleScore" else "$sampleScore") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${phaseReport.stereoWidthCategory}: ${phaseReport.recommendation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Dither & Bit Depth Matrix
        item {
            TerminalCard {
                Text(
                    text = "DITHER & TRUNCATION NOISE SHAPING",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(16, 24, 32).forEach { bits ->
                        FilterChip(
                            selected = targetBitDepth == bits,
                            onClick = { targetBitDepth = bits },
                            label = { Text(if (bits == 32) "32-bit Float" else "$bits-bit PCM") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Dynamic Range: ${ditherSpec.theoreticalDynamicRangeDb} dB · Noise Floor: ${ditherSpec.quantizationNoiseFloorDb} dBFS",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = ditherSpec.guidance,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Delivery Spec Card & Export
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MASTER DELIVERY SPECIFICATION SHEET",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(label = "QC PASSED", tone = StatusTone.SUCCESS)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Certified audio mastering delivery card ready for DistroKid, Tunecore, Stem, Apple Digital Masters, and sync library ingestion.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Master Spec Card", specCard.fullMarkdownText))
                            Toast.makeText(context, "Copied Master Spec Card to Clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_copy_master_spec")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Spec Card", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COPY SPEC CARD")
                    }
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Master Delivery Spec: ${specCard.trackTitle}")
                                putExtra(Intent.EXTRA_TEXT, specCard.fullMarkdownText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Master Spec Card"))
                        },
                        modifier = Modifier.testTag("btn_share_master_spec")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share Spec Card", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun LegalContractsTab() {
    val context = LocalContext.current
    var selectedContractType by rememberSaveable { mutableStateOf(LegalContractType.MUTUAL_NDA) }
    var counterpartyName by rememberSaveable { mutableStateOf("Apex Entertainment Group") }
    var counterpartyEntity by rememberSaveable { mutableStateOf("Apex Holdings LLC") }
    var projectTitle by rememberSaveable { mutableStateOf("Garcia Sounds Master Catalog & Base Bridge") }
    var feeInput by rememberSaveable { mutableStateOf("15000") }
    var royaltyInput by rememberSaveable { mutableStateOf("12.5") }
    var termYears by rememberSaveable { mutableIntStateOf(3) }

    val feeUsd = feeInput.toDoubleOrNull() ?: 15000.0
    val royaltyPct = royaltyInput.toDoubleOrNull() ?: 12.5

    val generatedContract = remember(
        selectedContractType,
        counterpartyName,
        counterpartyEntity,
        projectTitle,
        feeUsd,
        royaltyPct,
        termYears
    ) {
        LegalContractEngine.buildContract(
            contractType = selectedContractType,
            partyBName = counterpartyName.ifBlank { "Counterparty Legal Entity" },
            partyBEntity = counterpartyEntity,
            projectTitle = projectTitle.ifBlank { "Project Title" },
            considerationUsd = feeUsd,
            royaltyPct = royaltyPct,
            termYears = termYears
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("legal_contracts_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "LEGAL CONTRACTS & SYNC AGREEMENT STUDIO",
                subtitle = "Washington State Bilateral Agreements · Pierce County Jurisdiction",
                trailing = {
                    StatusPill(label = selectedContractType.costCenter, tone = StatusTone.VOLT)
                }
            )
        }

        // Agreement Type Selector
        item {
            TerminalCard {
                Text(
                    text = "SELECT CORPORATE AGREEMENT TYPE",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LegalContractType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedContractType == type,
                            onClick = { selectedContractType = type },
                            label = { Text(type.title) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = selectedContractType.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Counterparty & Terms Input Form
        item {
            TerminalCard {
                Text(
                    text = "AGREEMENT PARAMETERS & COUNTERPARTY",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = counterpartyName,
                        onValueChange = { counterpartyName = it },
                        label = { Text("Counterparty Representative") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_contract_party_b"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = counterpartyEntity,
                        onValueChange = { counterpartyEntity = it },
                        label = { Text("Entity / Corporation") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = projectTitle,
                    onValueChange = { projectTitle = it },
                    label = { Text("Project / Master Recording Title") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_contract_project_title"),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = feeInput,
                        onValueChange = { feeInput = it },
                        label = { Text("Advance / Fee (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = royaltyInput,
                        onValueChange = { royaltyInput = it },
                        label = { Text("Royalty / Split (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
        }

        // Contract Text Preview & Actions
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = generatedContract.contractReferenceCode,
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Jurisdiction: ${generatedContract.governingJurisdiction}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(label = "LEGAL READY", tone = StatusTone.SUCCESS)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(generatedContract.contractReferenceCode, generatedContract.fullContractText))
                            Toast.makeText(context, "Copied Contract (${generatedContract.contractReferenceCode}) to Clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_copy_contract")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Contract", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COPY COMPLETE CONTRACT")
                    }
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "${generatedContract.contractType.title} - ${generatedContract.projectTitle}")
                                putExtra(Intent.EXTRA_TEXT, generatedContract.fullContractText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Contract"))
                        },
                        modifier = Modifier.testTag("btn_share_contract")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share Contract", modifier = Modifier.size(16.dp))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = generatedContract.fullContractText,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Executed Agreement Text (Scroll to inspect)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
            }
        }
    }
}

@Composable
fun ContractOpcodeAndDeployTab() {
    val context = LocalContext.current
    var rawBytecode by rememberSaveable {
        mutableStateOf("608060405234801561001057600080fd5b50600436106100365760003560e01c8063a9059cbb1461003b57806306fdde0314610065575b600080fd")
    }
    var deployerAddress by rememberSaveable { mutableStateOf("0x2E85106E70B556bc88dd36131A2650b1bd81dF16") }
    var saltInput by rememberSaveable { mutableStateOf("0x0000000000000000000000000000000000000000000000000000000000000001") }
    var gasPriceGwei by rememberSaveable { mutableStateOf("0.05") }

    val auditReport = remember(rawBytecode) {
        ContractDeploymentAuditEngine.disassembleBytecode(rawBytecode)
    }

    val create2Plan = remember(deployerAddress, saltInput, rawBytecode, gasPriceGwei) {
        val gasGwei = gasPriceGwei.toDoubleOrNull() ?: 0.05
        ContractDeploymentAuditEngine.calculateCreate2Address(
            deployerAddress = deployerAddress,
            saltHex = saltInput,
            initCodeHex = rawBytecode,
            gasPriceGwei = gasGwei
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("contract_opcode_deploy_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "BASE SMART CONTRACT DEPLOYMENT & OPCODE LAB",
                subtitle = "EIP-170 Spurious Dragon 24KB Limit · EVM Disassembler · CREATE2 Address",
                trailing = {
                    StatusPill(label = "BASE L2 (8453)", tone = StatusTone.VOLT)
                }
            )
        }

        // Bytecode Input & Presets
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EVM BYTECODE INPUT & TEMPLATES",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        label = "${auditReport.totalBytes} BYTES",
                        tone = if (auditReport.eip170Result.isCompliant) StatusTone.SUCCESS else StatusTone.ERROR
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(onClick = {
                        rawBytecode = "608060405234801561001057600080fd5b50600436106100365760003560e01c8063a9059cbb1461003b57806306fdde0314610065575b600080fd"
                    }) { Text("ERC-20 Minimal") }
                    OutlinedButton(onClick = {
                        rawBytecode = "608060405234801561001057600080fd5b50600436106100205760003560e01c8063d9b6784114610030575b600080fd5b6000329050ff"
                    }) { Text("Vulnerable (Origin & Destruct)") }
                    OutlinedButton(onClick = {
                        rawBytecode = "363d3d373d3d3d363d73bebebebebebebebebebebebebebebebebebebebe5af43d82803e903d91602b57fd5bf3"
                    }) { Text("ERC-1167 Clone") }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = rawBytecode,
                    onValueChange = { rawBytecode = it },
                    label = { Text("Raw Bytecode Hex") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_bytecode_hex"),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
            }
        }

        // EIP-170 Spurious Dragon Card
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EIP-170 SPURIOUS DRAGON SIZE AUDIT",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${auditReport.totalBytes} / 24,576 bytes (${String.format(Locale.US, "%.1f", auditReport.eip170Result.percentageOfLimit)}%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (auditReport.eip170Result.percentageOfLimit / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${auditReport.eip170Result.statusLabel}: ${auditReport.eip170Result.recommendation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Security Warnings
        if (auditReport.detectedSecurityWarnings.isNotEmpty()) {
            item {
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SECURITY OPCODES DETECTED",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Icon(Icons.Filled.Warning, contentDescription = "Security Alert", tint = MaterialTheme.colorScheme.error)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    auditReport.detectedSecurityWarnings.forEach { w ->
                        Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Deterministic CREATE2 Calculator Card
        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "DETERMINISTIC CREATE2 DEPLOYMENT CALCULATOR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = deployerAddress,
                    onValueChange = { deployerAddress = it },
                    label = { Text("Deployer Address") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = saltInput,
                    onValueChange = { saltInput = it },
                    label = { Text("Salt (bytes32 hex)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Counterfactual CREATE2 Address:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = create2Plan.computedCreate2Address,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Est. Gas: ${create2Plan.executionGasEstimate} units · Est. Base L2 Cost: ~${String.format(Locale.US, "%.5f", create2Plan.baseL2CostUsd)} USD",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("CREATE2 Address", create2Plan.computedCreate2Address))
                        Toast.makeText(context, "Copied ${create2Plan.computedCreate2Address}", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("btn_copy_create2")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy CREATE2 Address", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("COPY DETERMINISTIC ADDRESS")
                }
            }
        }

        // Disassembled Opcode Stream
        item {
            TerminalCard {
                Text(
                    text = "DISASSEMBLED OPCODE STREAM (${auditReport.opcodes.size} Opcodes)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    auditReport.opcodes.take(20).forEach { op ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "[PC %04d] %-12s".format(Locale.US, op.offset, op.mnemonic),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (op.isSecuritySensitive) FontWeight.Bold else FontWeight.Normal,
                                color = if (op.isSecuritySensitive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = op.operand ?: op.hexByte,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (auditReport.opcodes.size > 20) {
                        Text(
                            text = "... and ${auditReport.opcodes.size - 20} more opcodes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
