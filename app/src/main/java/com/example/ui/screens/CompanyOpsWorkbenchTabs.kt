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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.CompanyOpsToolsEngine
import com.example.domain.IncidentSeverity
import com.example.domain.SplitAgreementEngine
import com.example.domain.SplitTier
import com.example.domain.SyncExclusivity
import com.example.domain.SyncTermDuration
import com.example.domain.SyncTerritory
import com.example.domain.SyncUsageTier
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatUsd
import java.util.Locale

@Composable
fun IsrcAndReleaseTab(
    localWavExportsCount: Int
) {
    val context = LocalContext.current
    var trackTitle by rememberSaveable { mutableStateOf("Garcia Sounds — Night Signal") }
    var artistName by rememberSaveable { mutableStateOf("Leonard G. Garcia") }
    var isrcInput by rememberSaveable { mutableStateOf("US-ANK-26-00001") }
    var sequenceInput by rememberSaveable { mutableStateOf("1") }
    var barcodePayloadInput by rememberSaveable { mutableStateOf("03600029145") }
    var upcFullInput by rememberSaveable { mutableStateOf("036000291452") }

    var gateAudioVerified by rememberSaveable { mutableStateOf(localWavExportsCount > 0) }
    var gateSplitAgreed by rememberSaveable { mutableStateOf(true) }
    var gateCoverArt by rememberSaveable { mutableStateOf(false) }
    var gateExplicitReviewed by rememberSaveable { mutableStateOf(true) }

    val isrcStatus = remember(isrcInput) { CompanyOpsToolsEngine.validateIsrc(isrcInput) }
    val generatedBarcode = remember(barcodePayloadInput) {
        CompanyOpsToolsEngine.computeGs1CheckDigit(barcodePayloadInput)
    }
    val upcVerification = remember(upcFullInput) {
        CompanyOpsToolsEngine.verifyGs1Barcode(upcFullInput)
    }
    val readiness = remember(
        trackTitle, artistName, isrcInput, upcFullInput,
        gateAudioVerified, gateSplitAgreed, gateCoverArt, gateExplicitReviewed
    ) {
        CompanyOpsToolsEngine.evaluateReleaseReadiness(
            trackTitle = trackTitle,
            artistName = artistName,
            isrcInput = isrcInput,
            upcOrEanInput = upcFullInput,
            audioMasterVerified = gateAudioVerified,
            splitSheetAgreed = gateSplitAgreed,
            coverArtReady = gateCoverArt,
            explicitTagReviewed = gateExplicitReviewed
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_isrc_release_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "GARCIA SOUNDS ISRC & RELEASE KIT",
                subtitle = "ISO 3901 ISRC generator, GS1 UPC-A/EAN-13 check digit & DDEX readiness",
                trailing = {
                    StatusPill(
                        label = "${readiness.readinessPct}% READY",
                        tone = if (readiness.isDistributionReady) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
            )
        }

        // ISRC Generator & Validator
        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Album, contentDescription = "ISRC toolkit", tint = MaterialTheme.colorScheme.primary)
                    Text("1. ISO 3901 ISRC GENERATOR & VALIDATOR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = isrcInput,
                    onValueChange = { isrcInput = it },
                    label = { Text("ISRC (CC-XXX-YY-NNNNN)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_isrc_code")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = sequenceInput,
                        onValueChange = { sequenceInput = it },
                        label = { Text("Seq #") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    Button(
                        onClick = {
                            val seq = (sequenceInput.toIntOrNull() ?: 1).coerceIn(1, 99_999)
                            CompanyOpsToolsEngine.generateIsrc("US", "ANK", "26", seq).onSuccess { res ->
                                isrcInput = res.formattedCode
                                sequenceInput = (seq + 1).toString()
                            }
                        },
                        modifier = Modifier.weight(1.4f).testTag("btn_generate_next_isrc")
                    ) {
                        Text("NEXT US-ANK-26 CODE")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = isrcStatus.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isrcStatus.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
        }

        // GS1 UPC-A / EAN-13 Check Digit
        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.QrCode2, contentDescription = "Barcode tool", tint = MaterialTheme.colorScheme.primary)
                    Text("2. GS1 UPC-A / EAN-13 CHECK DIGIT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = barcodePayloadInput,
                        onValueChange = { barcodePayloadInput = it },
                        label = { Text("11 or 12 Base Digits") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("input_gs1_payload")
                    )
                    OutlinedButton(
                        onClick = {
                            generatedBarcode.onSuccess { res -> upcFullInput = res.completeBarcode }
                        },
                        enabled = generatedBarcode.isSuccess,
                        modifier = Modifier.weight(1f).testTag("btn_apply_gs1_check")
                    ) {
                        Text("Use Check")
                    }
                }
                generatedBarcode.onSuccess { res ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${res.formatLabel}: Complete = ${res.completeBarcode}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = upcFullInput,
                    onValueChange = { upcFullInput = it },
                    label = { Text("Full 12/13-Digit Release Barcode") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_gs1_full")
                )
                val vRes = upcVerification.getOrNull()
                val vErr = upcVerification.exceptionOrNull()
                if (vRes != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = vRes.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (vRes.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                } else if (vErr != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(vErr.message.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Release Clearance Gates & Manifest Export
        item {
            TerminalCard {
                Text("3. DDEX RELEASE READINESS & MANIFEST", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = trackTitle,
                    onValueChange = { trackTitle = it },
                    label = { Text("Track / Release Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = artistName,
                    onValueChange = { artistName = it },
                    label = { Text("Primary Artist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { readiness.readinessPct / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                ChecklistToggleRow("PCM WAV Master >= 44.1 kHz inspected", gateAudioVerified) { gateAudioVerified = it }
                ChecklistToggleRow("Anika / Garcia Sounds split sheet agreed", gateSplitAgreed) { gateSplitAgreed = it }
                ChecklistToggleRow("3000x3000px RGB cover artwork prepared", gateCoverArt) { gateCoverArt = it }
                ChecklistToggleRow("Explicit / Clean advisory metadata reviewed", gateExplicitReviewed) { gateExplicitReviewed = it }

                if (readiness.pendingBlockers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pending: ${readiness.pendingBlockers.joinToString(" · ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { copyTextToClipboard(context, "DDEX Release Manifest", readiness.manifestJson) },
                        modifier = Modifier.weight(1f).testTag("btn_copy_release_manifest")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy DDEX manifest", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy JSON")
                    }
                    OutlinedButton(
                        onClick = { sharePlainText(context, "Garcia Sounds Release Manifest", readiness.manifestJson) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share DDEX manifest", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

@Composable
fun SyncLicensingQuoteTab() {
    val context = LocalContext.current
    var licenseeName by rememberSaveable { mutableStateOf("Cascadia Interactive Studios") }
    var productionTitle by rememberSaveable { mutableStateOf("Launch Trailer & App Theme") }
    var trackTitle by rememberSaveable { mutableStateOf("Garcia Sounds — Sovereign Pulse") }
    var selectedUsage by rememberSaveable { mutableStateOf(SyncUsageTier.CREATOR_SOCIAL) }
    var selectedTerritory by rememberSaveable { mutableStateOf(SyncTerritory.GLOBAL_DIGITAL) }
    var selectedTerm by rememberSaveable { mutableStateOf(SyncTermDuration.YEAR_1) }
    var selectedExclusivity by rememberSaveable { mutableStateOf(SyncExclusivity.NON_EXCLUSIVE) }
    var controlledSharePct by rememberSaveable { mutableDoubleStateOf(100.0) }
    var selectedSplitIndex by rememberSaveable { mutableStateOf(0) }

    val splitTier: SplitTier = SplitAgreementEngine.ALL_TIERS.getOrElse(selectedSplitIndex) {
        SplitAgreementEngine.TIER_GOOGLE_NEXUS
    }

    val quoteResult = remember(
        licenseeName, productionTitle, trackTitle,
        selectedUsage, selectedTerritory, selectedTerm,
        selectedExclusivity, controlledSharePct, splitTier
    ) {
        CompanyOpsToolsEngine.calculateSyncLicenseQuote(
            licenseeName = licenseeName,
            productionTitle = productionTitle,
            trackOrIpTitle = trackTitle,
            usageTier = selectedUsage,
            territory = selectedTerritory,
            term = selectedTerm,
            exclusivity = selectedExclusivity,
            controlledSharePct = controlledSharePct,
            splitTier = splitTier
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_sync_quote_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "COMMERCIAL SYNC LICENSE QUOTE BUILDER",
                subtitle = "Master + Publishing licensing calculator & internal settlement memo",
                trailing = { StatusPill(label = "ONE-STOP M+P", tone = StatusTone.VOLT) }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.RequestQuote, contentDescription = "Sync quote", tint = MaterialTheme.colorScheme.primary)
                    Text("DEAL PARAMETERS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = licenseeName,
                    onValueChange = { licenseeName = it },
                    label = { Text("Licensee / Brand") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_sync_licensee")
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = productionTitle,
                    onValueChange = { productionTitle = it },
                    label = { Text("Production / Campaign") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = trackTitle,
                    onValueChange = { trackTitle = it },
                    label = { Text("Track / IP Asset") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text("Usage Tier:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SyncUsageTier.entries.forEach { tier ->
                        FilterChip(
                            selected = selectedUsage == tier,
                            onClick = { selectedUsage = tier },
                            label = { Text(tier.label) },
                            modifier = Modifier.testTag("chip_sync_usage_${tier.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Territory & Term:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SyncTerritory.entries.forEach { terr ->
                        FilterChip(
                            selected = selectedTerritory == terr,
                            onClick = { selectedTerritory = terr },
                            label = { Text(terr.label) },
                            modifier = Modifier.testTag("chip_sync_terr_${terr.name.lowercase()}")
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SyncTermDuration.entries.forEach { term ->
                        FilterChip(
                            selected = selectedTerm == term,
                            onClick = { selectedTerm = term },
                            label = { Text(term.label) },
                            modifier = Modifier.testTag("chip_sync_term_${term.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Exclusivity & Controlled Share:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SyncExclusivity.entries.forEach { ex ->
                        FilterChip(
                            selected = selectedExclusivity == ex,
                            onClick = { selectedExclusivity = ex },
                            label = { Text(ex.label) }
                        )
                    }
                    listOf(100.0, 50.0).forEach { share ->
                        FilterChip(
                            selected = controlledSharePct == share,
                            onClick = { controlledSharePct = share },
                            label = { Text("${share.toInt()}% Share") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Internal Split Tier:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplitAgreementEngine.ALL_TIERS.forEachIndexed { idx, tier ->
                        FilterChip(
                            selected = selectedSplitIndex == idx,
                            onClick = { selectedSplitIndex = idx },
                            label = { Text(tier.shortLabel) }
                        )
                    }
                }
            }
        }

        quoteResult.onSuccess { q ->
            item {
                TerminalCard {
                    Text("QUOTED COMMERCIAL BREAKDOWN", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(label = "ALL-IN QUOTE", value = formatUsd(q.payableAllInUsd), modifier = Modifier.weight(1f))
                        MetricTile(label = "MASTER (50%)", value = formatUsd(q.masterFeeUsd), modifier = Modifier.weight(1f))
                        MetricTile(label = "PUB (50%)", value = formatUsd(q.publishingFeeUsd), modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(label = "LEONARD", value = formatUsd(q.leonardShareUsd), modifier = Modifier.weight(1f))
                        MetricTile(label = "ANIKA INC", value = formatUsd(q.anikaShareUsd), modifier = Modifier.weight(1f))
                        MetricTile(label = "GOOGLE RES", value = formatUsd(q.platformReserveUsd), modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = q.dealMemoText,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { copyTextToClipboard(context, "Sync Quote Memo", q.dealMemoText) },
                            modifier = Modifier.weight(1f).testTag("btn_copy_sync_memo")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy sync memo", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Memo")
                        }
                        OutlinedButton(
                            onClick = { sharePlainText(context, "Sync License Quote — ${q.trackOrIpTitle}", q.dealMemoText) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share sync memo", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OpsRunbookAndSlaTab(
    uiState: AnikaUiState,
    activeNetwork: BaseNetworkEnvironment,
    rpcLatencyMs: Long?
) {
    val context = LocalContext.current
    var slaTargetPct by rememberSaveable { mutableDoubleStateOf(99.9) }
    var selectedSeverity by rememberSaveable { mutableStateOf(IncidentSeverity.SEV2) }
    var subsystemInput by rememberSaveable { mutableStateOf("Base Sepolia RPC / Cloud Bridge") }
    var summaryInput by rememberSaveable { mutableStateOf("") }
    var rootCauseInput by rememberSaveable { mutableStateOf("") }
    var mitigationInput by rememberSaveable { mutableStateOf("1. Re-run Base RPC health ping.\n2. Confirm App Check & Auth session.") }

    val slaReport = remember(slaTargetPct, uiState.totalRpcRequests, uiState.gatewayTimeouts) {
        CompanyOpsToolsEngine.calculateSlaErrorBudget(
            targetAvailabilityPct = slaTargetPct,
            windowDays = 30,
            totalRequestsObserved = uiState.totalRpcRequests,
            failedRequestsObserved = uiState.gatewayTimeouts
        ).getOrNull()
    }

    val appCheckReady = !uiState.chain.googleBackendTools.appCheckTokenPreview.isNullOrBlank()
    val markdownReport = remember(
        selectedSeverity, subsystemInput, summaryInput, rootCauseInput,
        mitigationInput, activeNetwork, rpcLatencyMs, uiState.gatewayTimeouts,
        uiState.chain.firebaseUser, appCheckReady
    ) {
        CompanyOpsToolsEngine.buildIncidentPostmortemMarkdown(
            severity = selectedSeverity,
            subsystem = subsystemInput,
            summary = summaryInput,
            rootCause = rootCauseInput,
            mitigationSteps = mitigationInput,
            activeNetwork = activeNetwork,
            rpcLatencyMs = rpcLatencyMs,
            rpcFailures = uiState.gatewayTimeouts,
            isFirebaseSignedIn = uiState.chain.firebaseUser != null,
            appCheckReady = appCheckReady
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_ops_runbook_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "ANIKA OPS RUNBOOK & SLA BUDGET",
                subtitle = "30-day reliability error budget & engineering incident report builder",
                trailing = {
                    StatusPill(
                        label = if (slaReport?.withinBudget != false) "IN BUDGET" else "BREACH RISK",
                        tone = if (slaReport?.withinBudget != false) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Engineering, contentDescription = "SLA calculator", tint = MaterialTheme.colorScheme.primary)
                    Text("1. 30-DAY SLA ERROR BUDGET", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(99.0, 99.9, 99.95, 99.99).forEach { target ->
                        FilterChip(
                            selected = slaTargetPct == target,
                            onClick = { slaTargetPct = target },
                            label = { Text("$target%") },
                            modifier = Modifier.testTag("chip_sla_${target.toString().replace('.', '_')}")
                        )
                    }
                }
                if (slaReport != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "MAX DOWNTIME",
                            value = String.format(Locale.US, "%.1f min", slaReport.allowedDowntimeMinutes),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "OBSERVED SLA",
                            value = String.format(Locale.US, "%.2f%%", slaReport.observedAvailabilityPct),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "RPC ERRORS",
                            value = "${slaReport.failedRequestsObserved}/${slaReport.totalRequestsObserved}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Description, contentDescription = "Incident report", tint = MaterialTheme.colorScheme.primary)
                    Text("2. INCIDENT RUNBOOK & ESCALATION REPORT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IncidentSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = selectedSeverity == sev,
                            onClick = { selectedSeverity = sev },
                            label = { Text("${sev.code} (${sev.responseTarget})") },
                            modifier = Modifier.testTag("chip_sev_${sev.code.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = subsystemInput,
                    onValueChange = { subsystemInput = it },
                    label = { Text("Affected Subsystem") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_ops_subsystem")
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = summaryInput,
                    onValueChange = { summaryInput = it },
                    label = { Text("Incident Summary") },
                    placeholder = { Text("Describe impact observed on XT2513V / backend") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = rootCauseInput,
                    onValueChange = { rootCauseInput = it },
                    label = { Text("Root Cause Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = mitigationInput,
                    onValueChange = { mitigationInput = it },
                    label = { Text("Mitigation & Next Steps") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { copyTextToClipboard(context, "ANIKA Incident Report", markdownReport) },
                        modifier = Modifier.weight(1f).testTag("btn_copy_incident_report")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy incident report", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Markdown")
                    }
                    OutlinedButton(
                        onClick = { sharePlainText(context, "ANIKA Incident Report (${selectedSeverity.code})", markdownReport) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share incident report", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (checked) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = if (checked) "Completed" else "Pending",
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

private fun sharePlainText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}
