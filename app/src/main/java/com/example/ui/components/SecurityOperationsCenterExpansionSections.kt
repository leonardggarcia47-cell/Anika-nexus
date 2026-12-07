package com.example.ui.components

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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.domain.AnikaConstants
import com.example.domain.EvidenceKind
import com.example.domain.NexusRole
import com.example.domain.RemediationApprovalStatus
import com.example.domain.SmartContractFactoryEngine
import com.example.domain.VulnerabilityStatus
import com.example.ui.MainnetExecutionUiState
import com.example.ui.SocUiActions

/**
 * Security Intelligence Expansion 2.0 sub-sections wired directly inside the existing
 * unified Security Operations Center (`SecurityOperationsCenterTab.kt`).
 *
 * Sections:
 * 1. `SocThreatIntelSection` — OSV.dev v1 Maven batch, CISA KEV catalog, Base Mainnet 8453 `eth_getLogs` monitor
 * 2. `SocNftSecuritySection` — 7-dimension ERC-20/721/1155 NFT Factory Security auditor
 * 3. `SocMuseRemediationSection` — Automated Security Suite, Muse diff patches + Founder+MFA gate, auto-retest
 * 4. `SocEvidenceRepositorySection` — Filterable SHA-256-linked immutable evidence ledger
 * 5. `SocMarketplaceSection` — Authenticated multi-tenant Security API Marketplace client
 */
@Composable
internal fun SocThreatIntelSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var watchAddress by rememberSaveable { mutableStateOf(AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    val osvStatus = state.socFeedStatuses["OSV.dev v1"]
    val kevStatus = state.socFeedStatuses["CISA KEV"]
    val baseStatus = state.socFeedStatuses["Base 8453 Events"]

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("soc_section_threat_intel"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "LIVE THREAT INTELLIGENCE & BASE 8453 MONITOR",
                subtitle = "Real HTTPS feeds (OSV.dev v1, CISA KEV) and Base Mainnet eth_getLogs event decoder. Zero fabricated CVEs or events.",
                trailing = {
                    StatusPill(
                        label = "${state.socThreatAdvisories.size} ADV · ${state.socChainEventAlerts.size} EV",
                        tone = if (state.socThreatAdvisories.isEmpty() && state.socChainEventAlerts.isEmpty()) StatusTone.NEUTRAL else StatusTone.VOLT
                    )
                }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CloudSync, contentDescription = "Live Threat Feeds", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AUTHORITATIVE VULNERABILITY FEEDS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = actions.onSyncOsvFeed,
                        enabled = !state.socBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_soc_sync_osv")
                    ) { Text("Sync OSV.dev", maxLines = 1) }
                    OutlinedButton(
                        onClick = actions.onSyncCisaKevFeed,
                        enabled = !state.socBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_soc_sync_kev")
                    ) { Text("Sync CISA KEV", maxLines = 1) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "OSV.dev: ${osvStatus?.let { "${it.status} (${socFormatTs(it.syncedAtMillis)}) — ${it.detail}" } ?: "Not synced yet (11 pinned Maven deps ready)"}\n" +
                        "CISA KEV: ${kevStatus?.let { "${it.status} (${socFormatTs(it.syncedAtMillis)}) — ${it.detail}" } ?: "Not synced yet"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            TerminalCard {
                Text("BASE MAINNET (8453) CONTRACT EVENT WATCHER", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Watches OwnershipTransferred, Approval (flags MAX_UINT256), ApprovalForAll, RoleGranted, Upgraded, and Paused across recent blocks.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = watchAddress,
                    onValueChange = { watchAddress = it },
                    label = { Text("Base Mainnet Contract Address (0x…)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_soc_watch_contract")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = { actions.onPollBaseContractEvents(watchAddress) },
                    enabled = !state.socBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_soc_poll_base_events")
                ) { Text("Poll Base 8453 eth_getLogs (2,000 blocks)") }
                baseStatus?.let { st ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "${st.status} (${socFormatTs(st.syncedAtMillis)}): ${st.detail}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.socChainEventAlerts.isNotEmpty()) {
            item {
                Text(
                    "ON-CHAIN CONTRACT ALERTS (${state.socChainEventAlerts.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(state.socChainEventAlerts.take(25), key = { it.alertId }) { ev ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(ev.eventName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusPill(label = ev.severity.label, tone = severityTone(ev.severity))
                    }
                    Text(
                        "Block #${ev.blockNumber} · ${ev.txHash.take(16)}… · ${ev.detail}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                "PERSISTED THREAT ADVISORIES (${state.socThreatAdvisories.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (state.socThreatAdvisories.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        "No live vulnerability advisories stored yet. Tap 'Sync OSV.dev' or 'Sync CISA KEV' to query authoritative public feeds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.socThreatAdvisories.take(40), key = { "${it.sourceFeed}_${it.advisoryId}_${it.affectedPackage}" }) { adv ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${adv.advisoryId} (${adv.sourceFeed})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            label = if (adv.knownExploited) "KEV · ${adv.severity.label}" else adv.severity.label,
                            tone = severityTone(adv.severity)
                        )
                    }
                    Text(
                        "${adv.affectedPackage} @ ${adv.affectedVersion} · ${adv.publishedOrModified}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        adv.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun SocNftSecuritySection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    val templates = remember { SmartContractFactoryEngine.TEMPLATES }
    var selectedIdx by rememberSaveable { mutableIntStateOf(0) }
    val activeTpl = templates.getOrElse(selectedIdx) { templates.first() }
    var contractName by rememberSaveable(selectedIdx) { mutableStateOf(activeTpl.name) }
    var standardHint by rememberSaveable(selectedIdx) { mutableStateOf(activeTpl.type.standard) }
    var soliditySource by rememberSaveable(selectedIdx) { mutableStateOf(activeTpl.soliditySource) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("soc_section_nft_guard"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "NFT & TOKEN FACTORY SECURITY GUARD",
                subtitle = "7-dimension automated inspection enforced inside Smart Contract Factory staging. Blocks deployment on unresolved CRITICAL findings.",
                trailing = {
                    val rep = state.socLastNftReport
                    StatusPill(
                        label = when {
                            rep == null -> "READY"
                            rep.passedProductionGate -> "GATE PASS"
                            else -> "GATE BLOCKED"
                        },
                        tone = when {
                            rep == null -> StatusTone.NEUTRAL
                            rep.passedProductionGate -> StatusTone.SUCCESS
                            else -> StatusTone.ERROR
                        }
                    )
                }
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                templates.forEachIndexed { idx, tpl ->
                    FilterChip(
                        selected = selectedIdx == idx,
                        onClick = { selectedIdx = idx },
                        label = { Text(tpl.name, maxLines = 1) },
                        modifier = Modifier.testTag("chip_nft_tpl_$idx")
                    )
                }
            }
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.GppGood, contentDescription = "NFT Guard", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("7-DIMENSION CONTRACT INSPECTOR", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = contractName,
                        onValueChange = { contractName = it },
                        label = { Text("Contract Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = standardHint,
                        onValueChange = { standardHint = it },
                        label = { Text("Standard") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = soliditySource,
                    onValueChange = { soliditySource = it },
                    label = { Text("Solidity Source") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_nft_guard_source")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { actions.onInspectNftContract(contractName, standardHint, soliditySource) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_soc_inspect_nft")
                ) { Text("Run 7-Dimension NFT Security Audit") }
            }
        }

        state.socLastNftReport?.let { rep ->
            item {
                TerminalCard(highlightBorder = !rep.passedProductionGate) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${rep.contractName} (${rep.detectedStandard})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            label = if (rep.passedProductionGate) "PASSED" else "BLOCKED",
                            tone = if (rep.passedProductionGate) StatusTone.SUCCESS else StatusTone.ERROR
                        )
                    }
                    Text(
                        "Crit: ${rep.criticalCount} · High: ${rep.highCount} · Med: ${rep.mediumCount} · SHA ${rep.sourceSha256.take(14)}…",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (rep.blockingReasons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        rep.blockingReasons.forEach { reason ->
                            Text("• BLOCK: $reason", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(6.dp))
                    rep.dimensions.forEach { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.dimension, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(d.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            StatusPill(
                                label = if (d.passed) "PASS" else d.severity.label,
                                tone = if (d.passed) StatusTone.SUCCESS else severityTone(d.severity)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SocMuseRemediationSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    val context = LocalContext.current
    val openVulns = remember(state.socVulnerabilities) {
        state.socVulnerabilities.filter { it.status != VulnerabilityStatus.RESOLVED }
    }
    var selectedVulnId by rememberSaveable { mutableStateOf("") }
    val activeVulnId = selectedVulnId.takeIf { id -> openVulns.any { it.vulnId == id } }
        ?: openVulns.firstOrNull()?.vulnId.orEmpty()
    var optionalSource by rememberSaveable { mutableStateOf("") }
    var retestArtifact by rememberSaveable { mutableStateOf("") }

    val canApprove = state.activeRole == NexusRole.FOUNDER_ADMIN && state.mfaVerified

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("soc_section_muse_fix"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "AUTOMATED SUITE & MUSE REMEDIATION",
                subtitle = "Muse investigates alerts, proposes diff patches + regression tests, and runs isolated re-scans. Founder Admin + MFA approval is strictly required.",
                trailing = {
                    StatusPill(
                        label = if (canApprove) "FOUNDER + MFA" else "APPROVAL LOCKED",
                        tone = if (canApprove) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Text("1. AUTOMATED FULL-STACK SECURITY TEST SUITE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Scans all ${SmartContractFactoryEngine.TEMPLATES.size} Solidity templates, 7-dimension NFT checks, 11 pinned Maven dependencies, API TLS posture, and MFA session state.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = actions.onRunAutomatedSecuritySuite,
                    enabled = !state.socBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_soc_run_auto_suite")
                ) { Text("Run Full Automated Security Suite") }
            }
        }

        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = "Muse Fix", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("2. GENERATE MUSE PATCH OR AUTO-RETEST", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (openVulns.isEmpty()) {
                    Text(
                        "No unresolved vulnerabilities right now. Run a scan or the automated suite to populate findings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        openVulns.take(12).forEach { v ->
                            FilterChip(
                                selected = activeVulnId == v.vulnId,
                                onClick = { selectedVulnId = v.vulnId },
                                label = { Text("${v.severity.label}: ${v.title.take(22)}", maxLines = 1) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = optionalSource,
                        onValueChange = { optionalSource = it },
                        label = { Text("Optional Solidity Source for Isolated Re-Scan") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { actions.onGenerateMuseRemediation(activeVulnId, optionalSource) },
                        enabled = activeVulnId.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_soc_generate_patch")
                    ) { Text("Investigate & Generate Muse Patch Proposal") }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = retestArtifact,
                        onValueChange = { retestArtifact = it },
                        label = { Text("Updated Artifact (patched Solidity / HTTPS URL / headers) to Retest") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_soc_retest_artifact")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { actions.onRetestVulnerability(activeVulnId, retestArtifact) },
                        enabled = activeVulnId.isNotBlank() && retestArtifact.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_soc_retest_vuln")
                    ) { Text("Verify Fix via Automatic Retest") }
                }
            }
        }

        item {
            Text(
                "MUSE REMEDIATION PROPOSALS (${state.socRemediationProposals.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(state.socRemediationProposals.take(20), key = { it.proposalId }) { p ->
            val tone = when (p.status) {
                RemediationApprovalStatus.APPROVED_FOR_APPLY -> StatusTone.SUCCESS
                RemediationApprovalStatus.REJECTED, RemediationApprovalStatus.ISOLATED_TEST_FAILED -> StatusTone.ERROR
                else -> StatusTone.WARNING
            }
            TerminalCard(highlightBorder = p.status == RemediationApprovalStatus.AWAITING_FOUNDER_APPROVAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${p.proposalId} · ${p.ruleCode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusPill(label = p.status.label, tone = tone)
                }
                Text(
                    "Vuln: ${p.vulnerabilityId} · Module: ${p.affectedModule}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace
                )
                Text(p.rootCauseInvestigation, style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    p.proposedPatchDiff,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Isolated Test: ${p.isolatedTestOutput}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (p.isolatedTestExecuted && !p.isolatedTestPassed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                p.approvedBy?.let { by ->
                    Text(
                        "Reviewed by $by (${p.approvedAtMillis?.let(::socFormatTs) ?: "—"})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { socCopyClip(context, "patch diff", "${p.proposedPatchDiff}\n\n${p.regressionTestSnippet}") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy patch", modifier = Modifier.size(16.dp))
                    }
                    if (p.status != RemediationApprovalStatus.APPROVED_FOR_APPLY && p.status != RemediationApprovalStatus.REJECTED) {
                        Button(
                            onClick = { actions.onReviewMuseRemediation(p.proposalId, true) },
                            enabled = canApprove && (!p.isolatedTestExecuted || p.isolatedTestPassed),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_approve_rem_${p.proposalId}")
                        ) { Text("Approve (Founder)", maxLines = 1) }
                        OutlinedButton(
                            onClick = { actions.onReviewMuseRemediation(p.proposalId, false) },
                            enabled = canApprove,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(0.75f)
                                .heightIn(min = 48.dp)
                        ) { Text("Reject", maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SocEvidenceRepositorySection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var selectedKindIdx by rememberSaveable { mutableIntStateOf(0) }
    val kinds = remember { listOf<EvidenceKind?>(null) + EvidenceKind.entries }
    val activeKind = kinds.getOrNull(selectedKindIdx)
    val filtered = remember(state.socEvidenceRepository, activeKind) {
        if (activeKind == null) state.socEvidenceRepository
        else state.socEvidenceRepository.filter { it.kind == activeKind }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("soc_section_evidence"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "SECURITY EVIDENCE REPOSITORY",
                subtitle = "SHA-256 content-hashed records tying scans, patches, approvals, retests, and Base Mainnet tx receipts to builds, contracts, NFTs, and IP assets.",
                trailing = {
                    StatusPill(label = "${state.socEvidenceRepository.size} RECORDS", tone = StatusTone.VOLT)
                }
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                kinds.forEachIndexed { idx, kind ->
                    FilterChip(
                        selected = selectedKindIdx == idx,
                        onClick = { selectedKindIdx = idx },
                        label = { Text(kind?.label ?: "All", maxLines = 1) }
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = actions.onExportComplianceEvidence,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_soc_export_evidence_repo")
            ) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = "Export Evidence", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export Sealed v2 DB + Evidence to Encrypted Drive")
            }
        }

        if (filtered.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        "No security evidence records match this filter yet. Run the Automated Security Suite, NFT audit, Muse patch review, or confirm a Base Mainnet receipt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filtered.take(50), key = { it.evidenceId }) { ev ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${ev.evidenceId} · ${ev.linkedEntityName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(label = ev.kind.label, tone = StatusTone.VOLT)
                    }
                    Text(
                        "${ev.linkedEntityType.label} · ${ev.actor} · ${socFormatTs(ev.timestampMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(ev.summary, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "SHA-256: ${ev.contentSha256.take(24)}…" + (ev.relatedTxHash?.let { " · tx ${it.take(14)}…" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun SocMarketplaceSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var baseUrlInput by rememberSaveable(state.socMarketplaceBaseUrl) { mutableStateOf(state.socMarketplaceBaseUrl) }
    // Security: API key stays strictly in transient composition memory (never rememberSaveable).
    var apiKeyInput by remember { mutableStateOf("") }
    var testContractName by rememberSaveable { mutableStateOf("AnikaIPCatalog") }
    var testSolidity by rememberSaveable {
        mutableStateOf(SmartContractFactoryEngine.TEMPLATES.first().soliditySource)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("soc_section_marketplace"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "SECURITY API MARKETPLACE",
                subtitle = "Authenticated multi-tenant backend (/backend/security_api_marketplace/server.py) for third-party Base developers. HTTPS-only; private hosts blocked.",
                trailing = {
                    StatusPill(
                        label = if (state.socMarketplaceKeyConfigured) "KEY SEALED" else "UNCONFIGURED",
                        tone = if (state.socMarketplaceKeyConfigured) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
            )
        }

        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Hub, contentDescription = "API Marketplace", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("METERED ENDPOINT PRICING (USD CENTS)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "• Smart Contract Check (/v1/assessments/smart-contract): 25¢\n" +
                        "• 7-Dim NFT Check (/v1/assessments/nft-contract): 35¢\n" +
                        "• Dependency Check (/v1/assessments/dependencies): 15¢\n" +
                        "• API Security Check (/v1/assessments/api-security): 30¢\n" +
                        "• Monitor Registration (/v1/monitors): 10¢\n" +
                        "Billing emits UNPAID_STATEMENT invoices from live SQLite records (no payment gateway connected yet).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            TerminalCard {
                Text("CONNECTION & TENANT API KEY (KEYSTORE AES-256-GCM)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = baseUrlInput,
                    onValueChange = { baseUrlInput = it },
                    label = { Text("Deployed HTTPS Endpoint (e.g. https://security-api.yourdomain.com)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_marketplace_url")
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Tenant X-API-Key (anika_sec_… — never saved in backups)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_marketplace_key")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            actions.onSaveMarketplaceConfig(baseUrlInput, apiKeyInput)
                            apiKeyInput = ""
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_marketplace_save")
                    ) { Text("Save & Seal", maxLines = 1) }
                    OutlinedButton(
                        onClick = actions.onClearMarketplaceKey,
                        enabled = state.socMarketplaceKeyConfigured,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) { Text("Clear Key", maxLines = 1) }
                }
            }
        }

        item {
            TerminalCard {
                Text("REMOTE ASSESSMENT & LIVE USAGE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = testContractName,
                    onValueChange = { testContractName = it },
                    label = { Text("Contract Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = testSolidity,
                    onValueChange = { testSolidity = it },
                    label = { Text("Solidity Payload") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { actions.onMarketplaceRunContractCheck(testContractName, testSolidity) },
                        enabled = state.socMarketplaceKeyConfigured && state.socMarketplaceBaseUrl.isNotBlank() && !state.socBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) { Text("Submit Check", maxLines = 1) }
                    OutlinedButton(
                        onClick = actions.onMarketplaceFetchUsage,
                        enabled = state.socMarketplaceKeyConfigured && state.socMarketplaceBaseUrl.isNotBlank() && !state.socBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) { Text("Fetch Usage", maxLines = 1) }
                }
                state.socMarketplaceUsage?.let { u ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Tenant ${u.tenantId} (${u.planTier}) · Requests: ${u.totalRequests} · Billable: ${u.totalBillableCents}¢ · Rate Window Left: ${u.currentWindowRemaining}/${u.rateLimitPerMinute}/min",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
                state.socLastMarketplaceResult?.let { r ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Last Job ${r.jobId}: ${r.status} · Crit=${r.criticalCount} High=${r.highCount} Med=${r.mediumCount} (${r.unitCostCents}¢)\n${r.summary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
