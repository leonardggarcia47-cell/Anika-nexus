package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CdpContractKind
import com.example.domain.CdpDeploymentStatus
import com.example.domain.CdpTargetNetwork
import com.example.domain.CoinbaseContractFactoryEngine
import com.example.ui.CoinbaseFactoryUiActions
import com.example.ui.MainnetExecutionUiState
import com.example.util.DriveDocumentCategory

@Composable
fun CdpSecurityLabPanel(
    state: MainnetExecutionUiState,
    draftName: String,
    draftKind: CdpContractKind,
    draftSource: String,
    royaltyBps: Int,
    actions: CoinbaseFactoryUiActions
) {
    val lab = state.cdpLastSecurityLab
    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("G. CONTRACT SECURITY LABORATORY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text("Runs compilation check, 7 automated unit-test gates, static analysis (reentrancy & access control), ABI generation, and deterministic CREATE2 address prediction.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { actions.onRunSecurityLab(draftName, draftKind, draftSource, royaltyBps) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_cdp_run_lab")
        ) { Text("Run Full Security Lab Suite") }

        if (lab != null) {
            Spacer(Modifier.height(10.dp))
            StatusPill(
                label = if (lab.passedAllGates) "ALL GATES PASSED" else "SECURITY GATE BLOCKED",
                tone = if (lab.passedAllGates) StatusTone.SUCCESS else StatusTone.ERROR
            )
            Spacer(Modifier.height(6.dp))
            Text("Pragma: ${lab.pragmaVersion} · High: ${lab.securityReport.highCount} · Medium: ${lab.securityReport.mediumCount}", style = MaterialTheme.typography.labelSmall)
            Text("CREATE2 Predicted: ${lab.predictedCreate2Address}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            Text("InitCode SHA-256: ${lab.initCodeSha256.take(26)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text("Automated Unit Tests:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            lab.unitTests.forEach { t ->
                Text(
                    text = "${if (t.passed) "PASS" else "FAIL"} · ${t.name} (${t.detail})",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (t.passed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                )
            }
            Spacer(Modifier.height(6.dp))
            Text("Permissions & Ownership:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            lab.permissionsSummary.forEach { p ->
                Text("• $p", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (lab.securityReport.findings.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Static Analysis Findings:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                lab.securityReport.findings.forEach { f ->
                    Text("[${f.severity.name}] ${f.ruleId}: ${f.detail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("ABI Preview:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(lab.abiPreviewJson.take(500), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CdpBaseExplorerPanel(
    state: MainnetExecutionUiState,
    draftNetwork: CdpTargetNetwork,
    actions: CoinbaseFactoryUiActions
) {
    TerminalCard {
        Text("H. BASE EXPLORER & SIMULATED CDP RPC", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text("Explorer: ${draftNetwork.explorerBaseUrl} (Chain ID ${draftNetwork.chainId})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.networkStatus?.let { net ->
            Text("Live Base 8453 Block: #${net.blockNumber} · Gas: ${net.gasPriceGwei} gwei", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("pm_getPaymasterStubData", "pm_getPaymasterData", "eth_estimateUserOperationGas", "eth_sendUserOperation").forEach { method ->
                OutlinedButton(
                    onClick = { actions.onSimulateCdpRpc(method, draftNetwork) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Simulate $method (${draftNetwork.shortLabel})") }
            }
        }
        if (state.cdpRpcLogs.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            state.cdpRpcLogs.take(4).forEach { log ->
                Text("${log.rpcMethod} · ${log.network.shortLabel} [SIMULATED]", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(log.responseJson.take(450), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
fun CdpContractRegistryPanel(
    state: MainnetExecutionUiState,
    actions: CoinbaseFactoryUiActions,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit
) {
    var txHashInput by rememberSaveable { mutableStateOf("") }
    var deployedAddrInput by rememberSaveable { mutableStateOf("") }
    var baseScanGuidInput by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TerminalCard {
            Text("I. CONTRACT REGISTRY (${state.cdpDeployments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Deployments are NEVER marked confirmed until a real 66-char tx hash and 42-char deployed address are verified.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.cdpDeployments.isEmpty()) {
            TerminalCard {
                Text("No contracts staged or confirmed yet. Use workspaces A–D to generate, test, and stage a deployment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            state.cdpDeployments.forEach { d ->
                val tone = when (d.status) {
                    CdpDeploymentStatus.VERIFIED_BASESCAN, CdpDeploymentStatus.DEPLOYED_CONFIRMED -> StatusTone.SUCCESS
                    CdpDeploymentStatus.SIMULATED_USEROP -> StatusTone.VOLT
                    CdpDeploymentStatus.ROLLED_BACK -> StatusTone.ERROR
                    else -> StatusTone.WARNING
                }
                TerminalCard(highlightBorder = d.baseScanVerified) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${d.contractName} (${d.contractSymbol}) v${d.version}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill(d.status.label.uppercase(), tone)
                    }
                    Text("${d.deploymentId} · ${d.network.shortLabel} · ${d.contractKind.standard}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Address: ${d.deployedAddress ?: "${d.predictedAddress} (predicted CREATE2)"}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                    Text("User Gas: ${formatUsd(d.userGasExpenseUsd)} · Sponsor Gas: ${formatUsd(d.sponsorGasExpenseUsd)}", style = MaterialTheme.typography.labelSmall)
                    d.linkedDigitalIdentityId?.let { id ->
                        Text("Linked 1:1:1 Portfolio Asset: $id (${d.linkedSerialNumber ?: "—"})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    if (d.upgradeTimelockUnlockAtMillis != null) {
                        Text("Upgrade Timelock Unlocks: ${formatTimestamp(d.upgradeTimelockUnlockAtMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(6.dp))
                    if (d.status != CdpDeploymentStatus.ROLLED_BACK && d.deployedAddress == null) {
                        OutlinedTextField(value = txHashInput, onValueChange = { txHashInput = it }, label = { Text("Confirm Real Tx Hash (0x+64 hex)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(value = deployedAddrInput, onValueChange = { deployedAddrInput = it }, label = { Text("Confirm Deployed Address (0x+40 hex)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { actions.onConfirmReceipt(d.deploymentId, txHashInput, deployedAddrInput) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("Confirm Real On-Chain Receipt") }
                    } else if (d.deployedAddress != null && !d.baseScanVerified && d.status != CdpDeploymentStatus.ROLLED_BACK) {
                        OutlinedTextField(value = baseScanGuidInput, onValueChange = { baseScanGuidInput = it }, label = { Text("BaseScan Verification GUID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { actions.onVerifyBaseScan(d.deploymentId, baseScanGuidInput) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("Record BaseScan Verification") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onSaveReportToDrive("${d.contractName}_${d.deploymentId}.sol", DriveDocumentCategory.CONTRACT_ABI, d.sourceCode) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save .sol")
                        }
                        OutlinedButton(
                            onClick = { actions.onQueueUpgradeTimelock(d.deploymentId, 48L) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("48h Timelock") }
                        if (d.status != CdpDeploymentStatus.ROLLED_BACK) {
                            OutlinedButton(
                                onClick = { actions.onRollbackDeployment(d.deploymentId, "Operator rollback") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Rollback") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CdpDeploymentHistoryPanel(state: MainnetExecutionUiState) {
    val valid = remember(state.cdpAuditChain) { CoinbaseContractFactoryEngine.verifyAuditChain(state.cdpAuditChain) }
    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("J. DEPLOYMENT AUDIT TRAIL", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            StatusPill(if (valid) "SHA-256 OK" else "TAMPERED", if (valid) StatusTone.SUCCESS else StatusTone.ERROR)
        }
        Spacer(Modifier.height(8.dp))
        if (state.cdpAuditChain.isEmpty()) {
            Text("No deployment audit events recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            state.cdpAuditChain.asReversed().take(20).forEach { e ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${e.action}${if (e.simulated) " [SIM]" else ""}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(formatTimestamp(e.timestampMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(e.detail, style = MaterialTheme.typography.bodySmall)
                Text("${e.entryHash.take(20)}… ← ${e.previousHash.take(12)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
fun CdpTreasuryAndRoyaltyPanel(
    state: MainnetExecutionUiState,
    onGenerateTreasury: () -> Unit,
    onGenerateRoyalty: () -> Unit,
    onGenerateVault: () -> Unit
) {
    val cfg = state.cdpFactoryConfig
    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("K. TREASURY & ROYALTY MANAGER", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("BUDGET", formatUsd(cfg.sponsorshipBudgetUsd), modifier = Modifier.weight(1f))
            MetricTile("SPENT", formatUsd(cfg.spentBySponsorUsd), modifier = Modifier.weight(1f))
            MetricTile("REMAINING", formatUsd(cfg.remainingCreditsUsd), modifier = Modifier.weight(1f), valueColor = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(6.dp))
        Text("Base Mainnet safety caps enforced: 0.05 ETH per tx · 0.10 ETH rolling 24h · EIP-2981 royalty max 25% (2500 bps).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = onGenerateTreasury, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Generate Policy-Capped Treasury Contract")
            }
            OutlinedButton(onClick = onGenerateRoyalty, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Generate Pull-Payment Royalty Splitter")
            }
            OutlinedButton(onClick = onGenerateVault, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Generate Staking & Liquidity Vault")
            }
        }
    }
}

@Composable
fun CdpAiAssistantPanel(
    state: MainnetExecutionUiState,
    draftName: String,
    draftKind: CdpContractKind,
    actions: CoinbaseFactoryUiActions
) {
    var prompt by rememberSaveable {
        mutableStateOf("Review $draftName (${draftKind.standard}) for ERC-4337 Paymaster compatibility, reentrancy risks, and EIP-2981 royalty security on Base Mainnet (8453).")
    }
    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("L. AI CONTRACT DEVELOPMENT ASSISTANT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text("Advisory only — AI agents can NEVER independently deploy contracts, transfer ownership, or withdraw treasury funds.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Ask Gemini about Solidity, Paymaster, or security") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("input_cdp_ai_prompt")
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { actions.onAskAiAssistant(prompt) },
            enabled = !state.cdpAiBusy && prompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_cdp_ai_ask")
        ) {
            if (state.cdpAiBusy) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Analyzing with Gemini…")
            } else {
                Text("Ask Gemini Contract Assistant")
            }
        }
        if (state.cdpAiResponse.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text(state.cdpAiResponse, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
