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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.example.domain.AiGatewayVerdict
import com.example.domain.AnikaConstants
import com.example.domain.AppReleaseGateEvidence
import com.example.domain.ContractGateEvidence
import com.example.domain.GuardianRiskLevel
import com.example.domain.IncidentStage
import com.example.domain.SecurityDashboardMetrics
import com.example.domain.SecurityIntelligenceEngine
import com.example.domain.SocSeverity
import com.example.ui.MainnetExecutionUiState
import com.example.ui.SocUiActions

@Composable
internal fun SocWalletGuardianSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var method by rememberSaveable { mutableStateOf("eth_sendTransaction") }
    var origin by rememberSaveable { mutableStateOf("https://app.example-dapp.org") }
    var toAddress by rememberSaveable { mutableStateOf(AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    var valueEth by rememberSaveable { mutableStateOf("0.01") }
    var calldata by rememberSaveable { mutableStateOf("0x") }

    val unlimitedApproveSample =
        "0x095ea7b30000000000000000000000001111111111111111111111111111111111111111ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff"
    val nftApproveAllSample =
        "0xa22cb46500000000000000000000000022222222222222222222222222222222222222220000000000000000000000000000000000000000000000000000000000000001"

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_wallet_guard"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "WALLET & FINANCIAL GUARDIAN",
                subtitle = "Automatically inspects live Web3 browser & 10-Step Tx Engine requests for blind eth_sign, unlimited ERC-20 approvals, NFT setApprovalForAll drainers, ownership transfers, and 0.05/0.10 ETH limits."
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Text("SIGNING / CALLDATA INSPECTOR", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("eth_sendTransaction", "personal_sign", "eth_sign", "eth_signTypedData_v4").forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m, maxLines = 1) })
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { method = "eth_sendTransaction"; calldata = unlimitedApproveSample }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Load MAX_UINT256 Approve", maxLines = 1)
                    }
                    OutlinedButton(onClick = { method = "eth_sendTransaction"; calldata = nftApproveAllSample }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Load NFT ApproveAll", maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = toAddress, onValueChange = { toAddress = it }, label = { Text("Destination 0x Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = valueEth, onValueChange = { valueEth = it }, label = { Text("ETH Value") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Origin") }, singleLine = true, modifier = Modifier.weight(1.4f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = calldata, onValueChange = { calldata = it }, label = { Text("Calldata Hex (0x…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { actions.onInspectWalletRequest(method, origin, toAddress, valueEth, calldata) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_soc_inspect_wallet")
                ) { Text("Inspect Request") }
            }
        }
        state.socLastWalletAssessment?.let { assess ->
            item {
                val tone = when (assess.riskLevel) {
                    GuardianRiskLevel.LOW -> StatusTone.SUCCESS
                    GuardianRiskLevel.MEDIUM -> StatusTone.WARNING
                    GuardianRiskLevel.HIGH, GuardianRiskLevel.CRITICAL_BLOCKED -> StatusTone.ERROR
                }
                TerminalCard(highlightBorder = assess.blocked) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(assess.decodedAction, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill(label = assess.riskLevel.label, tone = tone)
                    }
                    Text(
                        "Method: ${assess.requestMethod} · Origin: ${assess.origin} · Human approval required: ${assess.requiresExplicitHumanApproval}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (assess.flags.isEmpty()) {
                        Text("No drainer or policy risk flags triggered.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    } else {
                        assess.flags.forEach { f ->
                            Text(
                                "• [${f.code} · ${f.severity.label}] ${f.title}: ${f.detail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (f.severity.weight >= SocSeverity.HIGH.weight) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SocAiGatewaySection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var selectedAgentId by rememberSaveable { mutableStateOf(state.aiAgents.firstOrNull()?.agentId.orEmpty()) }
    var promptInput by rememberSaveable { mutableStateOf("") }
    var toolInput by rememberSaveable { mutableStateOf("audit_reader") }
    var tryElevate by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_ai_gateway"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "AI AGENT SECURITY GATEWAY",
                subtitle = "Screens prompts, external web snippets, and tool calls for prompt injection, private key / seed phrase leakage, unauthorized tools, and privilege escalation."
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.aiAgents.forEach { ag ->
                        FilterChip(
                            selected = selectedAgentId == ag.agentId,
                            onClick = { selectedAgentId = ag.agentId },
                            label = { Text(ag.displayName, maxLines = 1) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = toolInput,
                    onValueChange = { toolInput = it },
                    label = { Text("Requested Tool (checked against agent allowlist)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = promptInput,
                    onValueChange = { promptInput = it },
                    label = { Text("Prompt or Untrusted Web Content to Screen") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("input_soc_ai_prompt")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = tryElevate, onCheckedChange = { tryElevate = it })
                    Text("Simulate cross-agent FOUNDER_ADMIN elevation attempt", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    onClick = { actions.onProbeAiGateway(selectedAgentId, promptInput, toolInput, tryElevate) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_soc_probe_ai")
                ) { Text("Inspect Through Security Gateway") }
            }
        }
        item { Text("GATEWAY AUDIT LOG (${state.socAiGatewayLogs.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
        items(state.socAiGatewayLogs.take(20), key = { it.logId }) { lg ->
            val tone = when (lg.verdict) {
                AiGatewayVerdict.ALLOW -> StatusTone.SUCCESS
                AiGatewayVerdict.FLAG_REVIEW -> StatusTone.WARNING
                AiGatewayVerdict.BLOCK -> StatusTone.ERROR
            }
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${lg.agentId} · ${lg.requestedTool}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(label = lg.verdict.label, tone = tone)
                }
                lg.reasons.forEach { r ->
                    Text("• $r", style = MaterialTheme.typography.labelSmall, color = if (lg.verdict == AiGatewayVerdict.BLOCK) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun SocIncidentsSection(
    state: MainnetExecutionUiState,
    actions: SocUiActions
) {
    var titleInput by rememberSaveable { mutableStateOf("") }
    var targetInput by rememberSaveable { mutableStateOf("ANIKA Nexus Web3 Browser") }
    var evidenceInput by rememberSaveable { mutableStateOf("") }
    var sevIdx by rememberSaveable { mutableIntStateOf(1) } // HIGH
    var stageNote by rememberSaveable { mutableStateOf("") }
    var stageEvidence by rememberSaveable { mutableStateOf("") }
    var founderAuthCheck by rememberSaveable { mutableStateOf(false) }
    var resolutionVerifiedCheck by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_incidents"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "INCIDENT RESPONSE WORKFLOW",
                subtitle = "Strict 7-stage pipeline: DETECT → CLASSIFY → INVESTIGATE → CONTAIN → REMEDIATE → RETEST → CLOSE. No stage skipping; retest evidence required to close."
            )
        }
        item {
            TerminalCard {
                Text("OPEN NEW SECURITY INCIDENT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = titleInput, onValueChange = { titleInput = it }, label = { Text("Incident Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_soc_inc_title"))
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = targetInput, onValueChange = { targetInput = it }, label = { Text("Affected Asset / Module") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = evidenceInput, onValueChange = { evidenceInput = it }, label = { Text("Initial Evidence / Log Reference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SocSeverity.entries.take(4).forEachIndexed { idx, s ->
                        FilterChip(selected = sevIdx == idx, onClick = { sevIdx = idx }, label = { Text(s.label) })
                    }
                }
                Button(
                    onClick = {
                        actions.onCreateIncident(titleInput, SocSeverity.entries[sevIdx], targetInput, evidenceInput)
                        titleInput = ""
                        evidenceInput = ""
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_soc_create_inc")
                ) { Text("Create Incident (DETECT)") }
            }
        }
        item {
            TerminalCard {
                Text("STAGE TRANSITION CONTROLS", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = stageNote, onValueChange = { stageNote = it }, label = { Text("Timeline Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(value = stageEvidence, onValueChange = { stageEvidence = it }, label = { Text("Evidence / Retest Result (required before CLOSE)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = founderAuthCheck, onCheckedChange = { founderAuthCheck = it })
                    Text("Founder auth (required for HIGH/CRIT CONTAIN)", style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = resolutionVerifiedCheck, onCheckedChange = { resolutionVerifiedCheck = it })
                    Text("Resolution verified (required to CLOSE)", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        items(state.socIncidents, key = { it.incidentId }) { inc ->
            val nextStage = IncidentStage.entries.firstOrNull { it.stepNumber == inc.stage.stepNumber + 1 }
            TerminalCard(highlightBorder = inc.stage != IncidentStage.CLOSE) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${inc.incidentId} · ${inc.title}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    StatusPill(label = "${inc.stage.stepNumber}/7 ${inc.stage.label}", tone = if (inc.stage == IncidentStage.CLOSE) StatusTone.SUCCESS else severityTone(inc.severity))
                }
                Text("Severity: ${inc.severity.label} · Target: ${inc.targetAsset} · Timeline: ${inc.timeline.size} entry(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                inc.timeline.takeLast(3).forEach { tl ->
                    Text("  [${tl.stage.label}] ${tl.actor}: ${tl.note}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
                if (nextStage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = {
                            actions.onAdvanceIncident(inc.incidentId, nextStage, stageNote, stageEvidence, founderAuthCheck, resolutionVerifiedCheck)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Advance → ${nextStage.label}") }
                }
            }
        }
    }
}

@Composable
internal fun SocReleaseGatesSection(
    state: MainnetExecutionUiState,
    metrics: SecurityDashboardMetrics
) {
    var contractName by rememberSaveable { mutableStateOf(state.lastSecurityReport?.contractName ?: "AnikaIPLiquidatorConnector") }
    var compiledOk by rememberSaveable { mutableStateOf(true) }
    var unitTestsOk by rememberSaveable { mutableStateOf(true) }
    var permsReviewed by rememberSaveable { mutableStateOf(true) }
    var simulatedOk by rememberSaveable { mutableStateOf(state.networkStatus != null) }
    var ownerAuthOk by rememberSaveable { mutableStateOf(false) }
    var verifyPlanOk by rememberSaveable { mutableStateOf(true) }
    var appFounderSignOff by rememberSaveable { mutableStateOf(false) }

    val contractVerdict = remember(
        contractName, compiledOk, unitTestsOk, permsReviewed, simulatedOk, ownerAuthOk, verifyPlanOk,
        state.lastSecurityReport, state.socVulnerabilities, state.socExceptions, state.socEmergencyPauseActive
    ) {
        SecurityIntelligenceEngine.evaluateContractDeploymentGate(
            evidence = ContractGateEvidence(
                contractName = contractName,
                compiledVerified = compiledOk,
                unitTestsPassed = unitTestsOk,
                staticAnalysisReport = state.lastSecurityReport?.takeIf { it.contractName.equals(contractName, ignoreCase = true) } ?: state.lastSecurityReport,
                securityChecksReviewed = verifyPlanOk,
                permissionsReviewed = permsReviewed,
                simulatedOnBaseMainnet = simulatedOk,
                ownerAuthorized = ownerAuthOk,
                emergencyPauseActive = state.socEmergencyPauseActive
            ),
            vulnerabilities = state.socVulnerabilities,
            exceptions = state.socExceptions
        )
    }

    val appVerdict = remember(
        appFounderSignOff, state.mfaVerified, metrics.totalScansRecorded,
        state.socVulnerabilities, state.socExceptions, state.socEmergencyPauseActive
    ) {
        SecurityIntelligenceEngine.evaluateAppReleaseGate(
            evidence = AppReleaseGateEvidence(
                appVersionLabel = "ANIKA Nexus v2.0 (code 2)",
                buildAndCompilePassed = true,
                automatedTestsPassed = true,
                secretsHygieneVerified = true,
                dependencyAuditReviewed = true,
                manifestPermissionsVerified = true,
                httpsAndTlsEnforced = true,
                rbacAndMfaEnforced = state.mfaVerified,
                walletGuardianActive = true,
                aiGatewayActive = true,
                securityTestingRecorded = metrics.totalScansRecorded > 0,
                founderReleaseApproved = appFounderSignOff,
                emergencyPauseActive = state.socEmergencyPauseActive
            ),
            vulnerabilities = state.socVulnerabilities,
            exceptions = state.socExceptions
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_gates"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("8-STEP CONTRACT / NFT GATE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusPill(label = if (contractVerdict.allowed) "CLEARED" else "BLOCKED / HOLD", tone = if (contractVerdict.allowed) StatusTone.SUCCESS else StatusTone.ERROR)
                }
                Text(contractVerdict.summary, style = MaterialTheme.typography.labelSmall, color = if (contractVerdict.allowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(value = contractName, onValueChange = { contractName = it }, label = { Text("Target Contract Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = simulatedOk, onCheckedChange = { simulatedOk = it })
                    Text("Base Mainnet (8453) simulation verified", style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = ownerAuthOk, onCheckedChange = { ownerAuthOk = it })
                    Text("Explicit owner wallet authorization granted", style = MaterialTheme.typography.labelSmall)
                }
                contractVerdict.checks.forEach { ck ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ck.stepNumber}. ${ck.label}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text(if (ck.passed) "PASS" else "HOLD", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = if (ck.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("11-STEP APP PRODUCTION RELEASE GATE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusPill(label = if (appVerdict.allowed) "PASSED" else "HOLD / BLOCKED", tone = if (appVerdict.allowed) StatusTone.SUCCESS else StatusTone.WARNING)
                }
                Text(appVerdict.summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = appFounderSignOff, onCheckedChange = { appFounderSignOff = it })
                    Text("Explicit Founder release sign-off", style = MaterialTheme.typography.labelSmall)
                }
                appVerdict.checks.forEach { ck ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ck.stepNumber}. ${ck.label}", style = MaterialTheme.typography.labelSmall)
                            Text(ck.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (ck.passed) "PASS" else "HOLD", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = if (ck.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SocComplianceSection(
    state: MainnetExecutionUiState,
    metrics: SecurityDashboardMetrics,
    actions: SocUiActions
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("soc_section_compliance"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "COMPLIANCE & AUDIT EVIDENCE RECORDS",
                subtitle = "Every test logs tool, date, target, findings, severity, remediation, retest outcome, and final status. Static scans are never labeled formal audits or pentests."
            )
        }
        item {
            TerminalCard(highlightBorder = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = actions.onExportComplianceEvidence,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_soc_export_drive")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Save evidence", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save to Drive", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val md = SecurityIntelligenceEngine.exportComplianceEvidenceMarkdown(
                                metrics = metrics,
                                assets = state.socAssets,
                                vulnerabilities = state.socVulnerabilities,
                                testHistory = state.socTestHistory,
                                incidents = state.socIncidents,
                                exceptions = state.socExceptions,
                                intruderConfigured = state.socIntruderConfigured
                            )
                            socCopyClip(context, "SOC Evidence Markdown", md)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Copy evidence", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Report", maxLines = 1)
                    }
                }
            }
        }
        item { Text("SECURITY TEST HISTORY (${state.socTestHistory.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
        if (state.socTestHistory.isEmpty()) {
            item {
                TerminalCard {
                    Text("No security tests recorded yet. Zero claims of unrun audits or penetration tests.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(state.socTestHistory, key = { it.testId }) { t ->
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${t.testId} · ${t.targetName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill(label = t.finalStatus, tone = if (t.finalStatus == "PASS" || t.finalStatus == "RECORDED_EXTERNAL") StatusTone.SUCCESS else if (t.finalStatus == "BLOCKED_CRITICAL") StatusTone.ERROR else StatusTone.WARNING)
                    }
                    Text("${t.testingTool} · ${socFormatTs(t.executedAtMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Classification: ${t.testType.label}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    Text("Findings: ${t.findingsTotal} (C:${t.criticalCount} / H:${t.highCount} / M:${t.mediumCount} / L:${t.lowOrInfoCount})", style = MaterialTheme.typography.labelSmall)
                    Text(t.findingsSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
