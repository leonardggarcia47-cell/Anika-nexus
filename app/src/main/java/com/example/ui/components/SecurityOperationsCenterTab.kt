package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AiGatewayVerdict
import com.example.domain.BlueTeamActionType
import com.example.domain.SecurityFindingSeverity
import com.example.domain.SecurityIntelligenceEngine
import com.example.domain.SmartContractFactoryEngine
import com.example.domain.SocAssetType
import com.example.domain.SocSeverity
import com.example.domain.VulnerabilityStatus
import com.example.network.IntruderSecurityAdapter
import com.example.ui.MainnetExecutionUiState
import com.example.ui.SocUiActions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ANIKA Nexus Security Intelligence & Autonomous Defense Center (SOC).
 * Covers all 10 unified security views with strictly factual persisted metrics
 * (never fabricated scores or fake penetration test claims).
 */
@Composable
fun SecurityOperationsCenterTab(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    val subSections = listOf(
        "Overview",
        "Threat Intel",
        "NFT Guard",
        "Muse Fix",
        "Evidence",
        "API Market",
        "Vulnerabilities",
        "Red / Blue Team",
        "Intruder",
        "Contract Lab",
        "Wallet Guard",
        "AI Gateway",
        "Incidents",
        "Release Gates",
        "Compliance"
    )
    var activeSub by rememberSaveable { mutableIntStateOf(0) }

    val metrics = remember(
        state.socAssets,
        state.socVulnerabilities,
        state.socTestHistory,
        state.socIncidents,
        state.socExceptions,
        state.socBlueTeamEvents,
        state.socWalletGuardianAlertCount,
        state.socAiGatewayLogs,
        state.socEmergencyPauseActive
    ) {
        SecurityIntelligenceEngine.computeSecurityDashboardMetrics(
            assets = state.socAssets,
            vulnerabilities = state.socVulnerabilities,
            testHistory = state.socTestHistory,
            incidents = state.socIncidents,
            exceptions = state.socExceptions,
            blueTeamEvents = state.socBlueTeamEvents,
            walletGuardianAlertCount = state.socWalletGuardianAlertCount,
            aiGatewayBlockedCount = state.socAiGatewayLogs.count { it.verdict == AiGatewayVerdict.BLOCK },
            emergencyPauseActive = state.socEmergencyPauseActive
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tab_content_security_soc")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            subSections.forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeSub == idx,
                    onClick = { activeSub = idx },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("chip_soc_sub_$idx")
                )
            }
        }

        if (state.socEmergencyPauseActive) {
            TerminalCard(
                highlightBorder = true,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Warning, contentDescription = "Emergency Pause", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "EMERGENCY PAUSE ACTIVE — Signing & contract staging halted.",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedButton(
                        onClick = { actions.onToggleEmergencyPause(false) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_soc_resume_banner")
                    ) { Text("Resume") }
                }
            }
        }

        state.socStatusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
        }
        state.socErrorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
        }

        when (activeSub) {
            0 -> SocOverviewSection(state, metrics, actions, onJumpSub = { activeSub = it })
            1 -> SocThreatIntelSection(state, actions)
            2 -> SocNftSecuritySection(state, actions)
            3 -> SocMuseRemediationSection(state, actions)
            4 -> SocEvidenceRepositorySection(state, actions)
            5 -> SocMarketplaceSection(state, actions)
            6 -> SocVulnerabilitiesSection(state, actions)
            7 -> SocRedBlueTeamSection(state, actions)
            8 -> SocIntruderSection(state, actions)
            9 -> SocContractSecurityLabSection(state, actions)
            10 -> SocWalletGuardianSection(state, actions)
            11 -> SocAiGatewaySection(state, actions)
            12 -> SocIncidentsSection(state, actions)
            13 -> SocReleaseGatesSection(state, metrics)
            14 -> SocComplianceSection(state, metrics, actions)
        }
    }
}

@Composable
private fun SocOverviewSection(
    state: MainnetExecutionUiState,
    metrics: com.example.domain.SecurityDashboardMetrics,
    actions: SocUiActions,
    onJumpSub: (Int) -> Unit
) {
    var newAssetName by rememberSaveable { mutableStateOf("") }
    var newAssetIdentifier by rememberSaveable { mutableStateOf("") }
    var newAssetTypeIdx by rememberSaveable { mutableIntStateOf(0) }
    var newAssetEnv by rememberSaveable { mutableStateOf("APPROVED_TEST") }
    var newAssetAuthorized by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_overview"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "SECURITY OPERATIONS CENTER (SOC)",
                subtitle = "Factual counts strictly from persisted Keystore AES-256-GCM records. Zero fabricated security scores.",
                trailing = {
                    val tone = when (metrics.deploymentReadinessStatus) {
                        "READY_FOR_GATE_REVIEW" -> StatusTone.SUCCESS
                        "NO_SCANS_YET" -> StatusTone.WARNING
                        else -> StatusTone.ERROR
                    }
                    StatusPill(label = metrics.deploymentReadinessStatus, tone = tone)
                }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("ASSETS", metrics.monitoredAssetsTotal.toString(), modifier = Modifier.weight(1f))
                MetricTile("OPEN CRIT", metrics.criticalOpen.toString(), modifier = Modifier.weight(1f))
                MetricTile("OPEN HIGH", metrics.highOpen.toString(), modifier = Modifier.weight(1f))
                MetricTile("RESOLVED", metrics.resolvedVulnerabilities.toString(), modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricTile("SCANS", metrics.totalScansRecorded.toString(), modifier = Modifier.weight(1f))
                MetricTile("INCIDENTS", metrics.activeIncidents.toString(), modifier = Modifier.weight(1f))
                MetricTile("WG ALERTS", metrics.walletGuardianAlerts.toString(), modifier = Modifier.weight(1f))
                MetricTile("AI BLOCKS", metrics.aiGatewayBlocks.toString(), modifier = Modifier.weight(1f))
            }
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = "Posture", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("LIVE DEFENSE POSTURE & EMERGENCY STOP", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        label = if (state.socIntruderConfigured) "INTRUDER KEY SET" else "MANUAL IMPORT",
                        tone = if (state.socIntruderConfigured) StatusTone.SUCCESS else StatusTone.VOLT
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Active Role: ${state.activeRole.label} · MFA: ${if (state.mfaVerified) "VERIFIED" else "OFF"}\n" +
                        "Last Scan: ${metrics.lastScanTool ?: "None recorded yet"} ${metrics.lastScanTimestampMillis?.let { "(${socFormatTs(it)})" } ?: ""}\n" +
                        "Last Retest: ${state.socLastRetestAtMillis?.let(::socFormatTs) ?: "None recorded yet"} · Evidence Records: ${state.socEvidenceRepository.size}\n" +
                        "Remediation Progress: ${metrics.resolvedVulnerabilities} resolved / ${metrics.totalOpenVulnerabilities + metrics.resolvedVulnerabilities} total · ${state.socRemediationProposals.size} Muse proposal(s)\n" +
                        "External Pentests Recorded: ${metrics.externalPentestsRecorded} · Active Exceptions: ${metrics.activeExceptions} (Expired: ${metrics.expiredExceptions})\n" +
                        "Store: ${if (state.socDbLoadedFromKeystore) "Loaded from Keystore AES-256-GCM (v2)" else "Fresh Keystore-backed session"} · Policy: 0.05 ETH/tx · 0.10 ETH/24h",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val osv = state.socFeedStatuses["OSV.dev v1"]?.status ?: "UNCHECKED"
                    val kev = state.socFeedStatuses["CISA KEV"]?.status ?: "UNCHECKED"
                    val base = state.socFeedStatuses["Base 8453 Events"]?.status ?: "UNCHECKED"
                    val intr = state.socIntruderAuthCheck?.status ?: if (state.socIntruderConfigured) "KEY SET" else "UNCONFIGURED"
                    val mkt = if (state.socMarketplaceKeyConfigured && state.socMarketplaceBaseUrl.isNotBlank()) "CONFIGURED" else "UNCONFIGURED"
                    StatusPill("OSV: $osv", if (osv == "CONNECTED_OK") StatusTone.SUCCESS else if (osv == "ERROR") StatusTone.ERROR else StatusTone.NEUTRAL)
                    StatusPill("KEV: $kev", if (kev == "CONNECTED_OK") StatusTone.SUCCESS else if (kev == "ERROR") StatusTone.ERROR else StatusTone.NEUTRAL)
                    StatusPill("BASE 8453: $base", if (base == "CONNECTED_OK") StatusTone.SUCCESS else if (base == "ERROR") StatusTone.ERROR else StatusTone.NEUTRAL)
                    StatusPill("INTRUDER: $intr", if (intr == "AUTHENTICATED") StatusTone.SUCCESS else StatusTone.WARNING)
                    StatusPill("API MKT: $mkt", if (mkt == "CONFIGURED") StatusTone.SUCCESS else StatusTone.NEUTRAL)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { actions.onToggleEmergencyPause(!state.socEmergencyPauseActive) },
                        colors = if (!state.socEmergencyPauseActive) {
                            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        } else ButtonDefaults.buttonColors(),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_soc_emergency_pause")
                    ) {
                        Icon(Icons.Filled.PauseCircle, contentDescription = "Emergency pause", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.socEmergencyPauseActive) "Lift Pause" else "Emergency Pause", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onJumpSub(13) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Release Gates", maxLines = 1) }
                }
            }
        }

        item {
            TerminalCard {
                Text("REGISTER MONITORED ANIKA ASSET", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = newAssetName,
                    onValueChange = { newAssetName = it },
                    label = { Text("Asset Name (e.g. Anika Staging API)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_soc_asset_name")
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = newAssetIdentifier,
                    onValueChange = { newAssetIdentifier = it },
                    label = { Text("HTTPS URL, 0x Address, or internal:// ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_soc_asset_id")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SocAssetType.entries.forEachIndexed { i, t ->
                        FilterChip(
                            selected = newAssetTypeIdx == i,
                            onClick = { newAssetTypeIdx = i },
                            label = { Text(t.label, maxLines = 1) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = newAssetAuthorized, onCheckedChange = { newAssetAuthorized = it })
                    Text("Authorize for scoped non-destructive Red Team checks (ANIKA-owned only)", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = {
                        actions.onRegisterAsset(
                            newAssetName,
                            SocAssetType.entries[newAssetTypeIdx],
                            newAssetIdentifier,
                            newAssetEnv,
                            newAssetAuthorized
                        )
                        newAssetName = ""
                        newAssetIdentifier = ""
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_soc_register_asset")
                ) { Text("Add to Monitored Inventory") }
            }
        }

        item {
            Text("MONITORED ASSET INVENTORY (${state.socAssets.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        items(state.socAssets, key = { it.assetId }) { asset ->
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(asset.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${asset.type.label} · ${asset.environment} · ${asset.identifier.take(36)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = if (asset.authorizedForRedTeam) "RT AUTH" else "PROTECTED",
                        tone = if (asset.authorizedForRedTeam) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { actions.onToggleAssetRedTeamAuth(asset.assetId, !asset.authorizedForRedTeam) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text(if (asset.authorizedForRedTeam) "Revoke RT Scope" else "Authorize RT", maxLines = 1) }
                    OutlinedButton(
                        onClick = { actions.onRunRedTeamScan(asset.assetId, "") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Run Check", maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun SocVulnerabilitiesSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var selectedVulnId by rememberSaveable { mutableStateOf("") }
    var retestNote by rememberSaveable { mutableStateOf("") }
    var exceptionRationale by rememberSaveable { mutableStateOf("") }
    var exceptionDays by rememberSaveable { mutableStateOf("14") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_vulns"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "VULNERABILITY MANAGEMENT & EXCEPTIONS",
                subtitle = "Unresolved CRITICAL findings automatically block smart contract & app release gates unless covered by a non-expired Founder-approved exception."
            )
        }
        if (state.socVulnerabilities.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        "No vulnerabilities recorded yet. Run an authorized Red Team check, Solidity static scan, or import a real Intruder report.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.socVulnerabilities, key = { it.vulnId }) { v ->
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${v.vulnId} · ${v.title}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2)
                        StatusPill(label = v.severity.label, tone = severityTone(v.severity))
                    }
                    Text(
                        "Asset: ${v.assetName} · Status: ${v.status.label} · Source: ${v.sourceTool}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (v.description.isNotBlank()) {
                        Text(v.description, style = MaterialTheme.typography.bodySmall)
                    }
                    if (v.remediationPlan.isNotBlank()) {
                        Text("Remediation: ${v.remediationPlan}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (v.retestResult.isNotBlank()) {
                        Text("Retest: ${v.retestResult}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { actions.onUpdateVulnerability(v.vulnId, VulnerabilityStatus.IN_REMEDIATION, "", "") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Fix WIP", maxLines = 1) }
                        OutlinedButton(
                            onClick = { actions.onUpdateVulnerability(v.vulnId, VulnerabilityStatus.RESOLVED, "", retestNote.ifBlank { "Verified fixed on retest" }) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Resolve", maxLines = 1) }
                        OutlinedButton(
                            onClick = { selectedVulnId = v.vulnId },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Exception", maxLines = 1) }
                    }
                }
            }
        }

        item {
            TerminalCard(highlightBorder = selectedVulnId.isNotBlank()) {
                Text("FOUNDER-APPROVED SECURITY EXCEPTION (TIME-BOUNDED)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Requires FOUNDER_ADMIN + MFA. Expired exceptions automatically re-block deployment gates.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = selectedVulnId,
                    onValueChange = { selectedVulnId = it },
                    label = { Text("Vulnerability ID (e.g. RT-SEC1-…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = exceptionRationale,
                    onValueChange = { exceptionRationale = it },
                    label = { Text("Written Risk Rationale (min 10 chars)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = exceptionDays,
                        onValueChange = { exceptionDays = it },
                        label = { Text("Days (1-90)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.5f)
                    )
                    Button(
                        onClick = {
                            val days = exceptionDays.trim().toIntOrNull() ?: 14
                            actions.onApproveException(selectedVulnId, exceptionRationale, days)
                            exceptionRationale = ""
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_soc_approve_exception")
                    ) { Text("Approve Exception") }
                }
            }
        }
    }
}

@Composable
private fun SocRedBlueTeamSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var selectedAssetId by rememberSaveable { mutableStateOf(state.socAssets.firstOrNull()?.assetId.orEmpty()) }
    var sampleConfig by rememberSaveable { mutableStateOf("") }
    var eventCat by rememberSaveable { mutableStateOf("AUTH") }
    var eventSummary by rememberSaveable { mutableStateOf("") }
    var explicitFounderConfirm by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_red_blue"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Text("AUTONOMOUS RED TEAM (STRICTLY AUTHORIZED SCOPE)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Non-destructive checks only on explicitly allowlisted ANIKA-owned assets. Unauthorized external hosts and uncontrolled production exploitation are blocked.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.socAssets.forEach { a ->
                        FilterChip(
                            selected = selectedAssetId == a.assetId,
                            onClick = { selectedAssetId = a.assetId },
                            label = { Text("${a.name.take(18)}${if (a.authorizedForRedTeam) " ✓" else " 🔒"}", maxLines = 1) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = sampleConfig,
                    onValueChange = { sampleConfig = it },
                    label = { Text("Optional Config / HTTP Headers to Scan for Exposed Secrets or CORS") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("input_soc_redteam_snippet")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { actions.onRunRedTeamScan(selectedAssetId, sampleConfig) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_soc_run_redteam")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Run Red Team Check", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Run Scoped Red Team Check")
                }
            }
        }

        item {
            TerminalCard {
                Text("BLUE TEAM DEFENSE ENGINE & HUMAN-GATED CONTAINMENT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Correlates auth, API, wallet, and admin events. Disruptive actions (account suspension, contract pause, shutdown) REQUIRE explicit Founder + MFA approval unless emergency auto-contain policy is enabled.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("AUTH", "API", "WALLET", "ADMIN").forEach { cat ->
                        FilterChip(selected = eventCat == cat, onClick = { eventCat = cat }, label = { Text(cat) })
                    }
                }
                OutlinedTextField(
                    value = eventSummary,
                    onValueChange = { eventSummary = it },
                    label = { Text("Log Security Event Summary") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        if (eventSummary.isNotBlank()) {
                            actions.onLogBlueTeamEvent(eventCat, SocSeverity.HIGH, "Operator Console", eventSummary)
                            eventSummary = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Ingest Event & Run Correlation") }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = explicitFounderConfirm, onCheckedChange = { explicitFounderConfirm = it })
                    Text("Explicit Founder authorization for disruptive containment", style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = state.socApprovedEmergencyPolicy, onCheckedChange = { actions.onToggleAutoContainPolicy(it) })
                    Text("Pre-approved Emergency Auto-Contain Policy (Founder + MFA)", style = MaterialTheme.typography.labelSmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { actions.onTestDisruptiveAction(BlueTeamActionType.SUSPEND_ACCOUNT, explicitFounderConfirm) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Suspend", maxLines = 1) }
                    OutlinedButton(
                        onClick = { actions.onTestDisruptiveAction(BlueTeamActionType.PAUSE_CONTRACT_OPS, explicitFounderConfirm) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Pause Ops", maxLines = 1) }
                    OutlinedButton(
                        onClick = { actions.onTestDisruptiveAction(BlueTeamActionType.SHUTDOWN_INFRASTRUCTURE, explicitFounderConfirm) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Shutdown", maxLines = 1) }
                }
            }
        }

        if (state.socBlueTeamAlerts.isNotEmpty()) {
            item { Text("ACTIVE CORRELATION ALERTS (${state.socBlueTeamAlerts.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
            items(state.socBlueTeamAlerts, key = { it.alertId }) { alert ->
                TerminalCard(highlightBorder = true) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(alert.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill(label = alert.severity.label, tone = severityTone(alert.severity))
                    }
                    Text(alert.recommendedRemediation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Suggested: ${alert.suggestedAction.label}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
            }
        }

        item { Text("RECENT BLUE TEAM EVENTS (${state.socBlueTeamEvents.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
        items(state.socBlueTeamEvents.take(15), key = { it.eventId }) { ev ->
            TerminalCard {
                Text("[${ev.severity.label}] ${ev.category} · ${ev.source}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(ev.summary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SocIntruderSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var apiKeyInput by remember { mutableStateOf("") } // Never saved to Bundle (remember, not rememberSaveable!)
    var targetAddrInput by rememberSaveable { mutableStateOf("") }
    var scanIdInput by rememberSaveable { mutableStateOf("") }
    var manualTargetName by rememberSaveable { mutableStateOf("anika.inc") }
    var manualIsCsv by rememberSaveable { mutableStateOf(false) }
    var manualIsHumanPentest by rememberSaveable { mutableStateOf(false) }
    var manualReportRef by rememberSaveable { mutableStateOf("") }
    var manualPayload by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_intruder"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "INTRUDER EXTERNAL TESTING PROVIDER",
                subtitle = "Pinned HTTPS REST API v1 (${IntruderSecurityAdapter.OFFICIAL_BASE_URL}). Never fabricates scan results or claims unverified pentests.",
                trailing = {
                    StatusPill(
                        label = if (state.socIntruderConfigured) "API KEY SEALED" else "UNCONFIGURED",
                        tone = if (state.socIntruderConfigured) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
            )
        }
        item {
            TerminalCard {
                Text(
                    IntruderSecurityAdapter.PENTEST_SERVICE_NOTE,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            TerminalCard(highlightBorder = true) {
                Text("1. OPTIONAL INTRUDER API v1 CREDENTIAL (KEYSTORE AES-256-GCM)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Intruder Bearer Token (never logged or exported)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_intruder_token")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            actions.onSaveIntruderApiKey(apiKeyInput)
                            apiKeyInput = ""
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_intruder_save_key")
                    ) { Text("Seal Token", maxLines = 1) }
                    OutlinedButton(
                        onClick = actions.onClearIntruderApiKey,
                        enabled = state.socIntruderConfigured,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Clear Token", maxLines = 1) }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = targetAddrInput,
                    onValueChange = { targetAddrInput = it },
                    label = { Text("Approved ANIKA Target Domain / IP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = actions.onIntruderListTargets,
                        enabled = state.socIntruderConfigured && !state.socBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Targets", maxLines = 1) }
                    OutlinedButton(
                        onClick = { actions.onIntruderRegisterTarget(targetAddrInput) },
                        enabled = state.socIntruderConfigured && !state.socBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Add", maxLines = 1) }
                    OutlinedButton(
                        onClick = { actions.onIntruderStartScan(targetAddrInput) },
                        enabled = state.socIntruderConfigured && !state.socBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Scan", maxLines = 1) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = scanIdInput,
                        onValueChange = { scanIdInput = it },
                        label = { Text("Scan ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { actions.onIntruderCheckScan(scanIdInput) },
                        enabled = state.socIntruderConfigured && !state.socBusy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Status") }
                    Button(
                        onClick = actions.onIntruderFetchIssues,
                        enabled = state.socIntruderConfigured && !state.socBusy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Sync Issues") }
                }
                state.socIntruderLastScan?.let { sc ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Last Scan: ${sc.scanId} · ${sc.status} (${sc.targetAddresses.joinToString(", ")})", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(6.dp))
                var snoozeIssueId by rememberSaveable { mutableStateOf("") }
                var snoozeOccId by rememberSaveable { mutableStateOf("") }
                var snoozeReason by rememberSaveable { mutableStateOf("ACCEPT_RISK") }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = actions.onIntruderValidateAuth,
                        enabled = !state.socBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_intruder_validate_auth")
                    ) { Text("Verify Auth", maxLines = 1) }
                    OutlinedButton(
                        onClick = actions.onIntruderListScans,
                        enabled = state.socIntruderConfigured && !state.socBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("List Scans", maxLines = 1) }
                    OutlinedButton(
                        onClick = { actions.onIntruderCancelScan(scanIdInput) },
                        enabled = state.socIntruderConfigured && scanIdInput.isNotBlank() && !state.socBusy,
                        modifier = Modifier.weight(0.9f).heightIn(min = 48.dp)
                    ) { Text("Cancel", maxLines = 1) }
                }
                state.socIntruderAuthCheck?.let { auth ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Auth (/v1/licenses/): ${auth.status} · HTTP ${auth.httpCode ?: "—"} · ${auth.detail}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (auth.authenticated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
                if (state.socIntruderScans.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Recent Scans (${state.socIntruderScans.size}): " +
                            state.socIntruderScans.take(3).joinToString(" | ") { "${it.scanId}:${it.status}" },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = snoozeIssueId,
                        onValueChange = { snoozeIssueId = it },
                        label = { Text("Issue ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = snoozeOccId,
                        onValueChange = { snoozeOccId = it },
                        label = { Text("Occurrence") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { actions.onIntruderSnoozeOccurrence(snoozeIssueId, snoozeOccId, snoozeReason) },
                        enabled = state.socIntruderConfigured && snoozeIssueId.isNotBlank() && snoozeOccId.isNotBlank() && !state.socBusy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Snooze") }
                }
            }
        }
        item {
            TerminalCard {
                Text("2. MANUAL REPORT IMPORT (JSON / CSV)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Paste exported Intruder /v1/issues/ JSON or CSV (severity,title,target,remediation) when API access is not enabled.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !manualIsCsv, onClick = { manualIsCsv = false }, label = { Text("JSON") })
                    FilterChip(selected = manualIsCsv, onClick = { manualIsCsv = true }, label = { Text("CSV") })
                }
                OutlinedTextField(
                    value = manualTargetName,
                    onValueChange = { manualTargetName = it },
                    label = { Text("Tested Application / Host") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = manualIsHumanPentest, onCheckedChange = { manualIsHumanPentest = it })
                    Text("External human penetration test (requires provider report ID)", style = MaterialTheme.typography.labelSmall)
                }
                if (manualIsHumanPentest) {
                    OutlinedTextField(
                        value = manualReportRef,
                        onValueChange = { manualReportRef = it },
                        label = { Text("External Provider Report ID / Reference") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                OutlinedTextField(
                    value = manualPayload,
                    onValueChange = { manualPayload = it },
                    label = { Text(if (manualIsCsv) "CSV: severity,title,target,remediation" else "JSON: {\"issues\": [{\"severity\":\"high\",\"title\":\"...\"}]}") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("input_intruder_manual_report")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        actions.onImportManualIntruderReport(manualPayload, manualIsCsv, manualTargetName, manualIsHumanPentest, manualReportRef)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_intruder_import_manual")
                ) { Text("Import Real Findings into SOC DB") }
            }
        }
    }
}

@Composable
private fun SocContractSecurityLabSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    val context = LocalContext.current
    var selectedTplIdx by rememberSaveable { mutableIntStateOf(0) }
    var customName by rememberSaveable { mutableStateOf(SmartContractFactoryEngine.TEMPLATES.first().name) }
    var customSource by rememberSaveable { mutableStateOf(SmartContractFactoryEngine.TEMPLATES.first().soliditySource) }
    val cliCommands = remember(customName) { SmartContractFactoryEngine.buildSecurityLabCliCommands(customName) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_contract_lab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "SMART CONTRACT SECURITY LAB (SOL-001..014)",
                subtitle = "Checks reentrancy, tx.origin, delegatecall, ecrecover replay, unchecked math, unprotected mint/withdraw/transferOwnership, and upgradeable initialize(). Not a formal external audit."
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmartContractFactoryEngine.TEMPLATES.forEachIndexed { idx, tpl ->
                        FilterChip(
                            selected = selectedTplIdx == idx,
                            onClick = {
                                selectedTplIdx = idx
                                customName = tpl.name
                                customSource = tpl.soliditySource
                            },
                            label = { Text(tpl.name.removePrefix("Anika"), maxLines = 1) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Contract Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = customSource,
                    onValueChange = { customSource = it },
                    label = { Text("Solidity Source to Scan") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().testTag("input_soc_solidity_source")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { actions.onAnalyzeContractSource(customName, customSource) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_soc_scan_solidity")
                ) {
                    Icon(Icons.Filled.Security, contentDescription = "Run static analysis", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Run Static Analysis & Log Record")
                }
            }
        }
        state.lastSecurityReport?.let { rep ->
            item {
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("LAST SCAN: ${rep.contractName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusPill(
                            label = if (rep.passedDeploymentGate) "PASS (0 HIGH)" else "BLOCKED (${rep.highCount} HIGH)",
                            tone = if (rep.passedDeploymentGate) StatusTone.SUCCESS else StatusTone.ERROR
                        )
                    }
                    Text("SHA-256: ${rep.sourceSha256.take(22)}… · MED: ${rep.mediumCount} · Total: ${rep.findings.size}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(4.dp))
                    rep.findings.forEach { f ->
                        val color = when (f.severity) {
                            SecurityFindingSeverity.HIGH -> MaterialTheme.colorScheme.error
                            SecurityFindingSeverity.MEDIUM -> MaterialTheme.colorScheme.tertiary
                            SecurityFindingSeverity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text("• [${f.ruleId} · ${f.severity.name}] ${f.detail}", style = MaterialTheme.typography.labelSmall, color = color)
                    }
                }
            }
        }
        item {
            TerminalCard {
                Text("SLITHER / FOUNDRY / OPENZEPPELIN CLI COMMANDS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                cliCommands.forEach { (label, cmd) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text(cmd, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(
                            onClick = { socCopyClip(context, label, cmd) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy command", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

internal fun severityTone(sev: SocSeverity): StatusTone = when (sev) {
    SocSeverity.CRITICAL, SocSeverity.HIGH -> StatusTone.ERROR
    SocSeverity.MEDIUM -> StatusTone.WARNING
    SocSeverity.LOW -> StatusTone.VOLT
    SocSeverity.INFO -> StatusTone.NEUTRAL
}

internal fun socFormatTs(millis: Long): String = runCatching {
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))
}.getOrDefault("—")

internal fun socCopyClip(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}
