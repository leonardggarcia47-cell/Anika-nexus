package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.IfsAuthScheme
import com.example.domain.IfsConnectorEngine
import com.example.domain.IfsWorkflowTemplate
import com.example.domain.UniversalAgentNetwork6Engine
import com.example.domain.UniversalAgentNetworkEngine
import com.example.ui.IfsConnectorUiActions
import com.example.ui.MainnetExecutionUiState
import com.example.util.DriveDocumentCategory

@Composable
fun IfsConnectorTab(
    state: MainnetExecutionUiState,
    actions: IfsConnectorUiActions,
    onOpenPortfolioTab: () -> Unit,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit
) {
    val context = LocalContext.current
    var section by rememberSaveable { mutableIntStateOf(0) }
    val sections = listOf("Overview", "Sandbox API & MCP", "Portfolio Bridge", "Workflows", "Auth Config")

    val cfg = state.ifsAuthConfig
    val liveLabel = cfg.liveStatusLabel()
    val a2aMember = remember { UniversalAgentNetworkEngine.getAgent(IfsConnectorEngine.AGENT_ID_A2A) }
    val nexus6Member = remember {
        UniversalAgentNetwork6Engine.getAllAgents().firstOrNull { it.agentId == IfsConnectorEngine.AGENT_ID_NEXUS6 }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tab_content_ifs_connector"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = stringResource(R.string.ifs_connector_title),
                subtitle = stringResource(R.string.ifs_connector_subtitle)
            )
        }

        // Permanent Honest Live Status + Simulation Mode Indicator
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = liveLabel.uppercase(),
                        tone = StatusTone.WARNING,
                        modifier = Modifier.weight(1f, fill = false).testTag("pill_ifs_live_status")
                    )
                    StatusPill(
                        label = "DEV SANDBOX",
                        tone = StatusTone.VOLT
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Provider-independent adapter (${IfsConnectorEngine.CONNECTOR_VERSION}). No IFS subscription, live credentials, or external authorization is assumed. All test endpoints run locally in clearly marked simulation mode until authorized credentials are activated.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("MAPPED", state.ifsAssetMappings.size.toString(), modifier = Modifier.weight(1f))
                    MetricTile("TEST RUNS", state.ifsEndpointLogs.size.toString(), modifier = Modifier.weight(1f))
                    MetricTile("WORKFLOWS", state.ifsWorkflowRuns.size.toString(), modifier = Modifier.weight(1f))
                    MetricTile("MCP TOOLS", IfsConnectorEngine.MCP_EXPOSED_TOOLS.size.toString(), modifier = Modifier.weight(1f), valueColor = MaterialTheme.colorScheme.primary)
                }
            }
        }

        state.ifsStatusMessage?.let { msg ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss IFS status")
                        }
                    }
                }
            }
        }
        state.ifsErrorMessage?.let { err ->
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss IFS error")
                        }
                    }
                }
            }
        }

        // Section Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sections.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = section == idx,
                        onClick = { section = idx },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_ifs_section_$idx")
                    )
                }
            }
        }

        when (section) {
            0 -> {
                item {
                    TerminalCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("UNIVERSAL AGENT NETWORK REGISTRATION", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "A2A/1.0 Member: ${a2aMember?.agentId ?: "—"} · Status: ${a2aMember?.status ?: "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Capabilities: ${a2aMember?.capabilities?.joinToString(", ").orEmpty()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Nexus 6.0 Agent: ${nexus6Member?.agentId ?: "—"} · Protocol: ${nexus6Member?.connectorType?.protocolName ?: "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Wallet Tier: ${nexus6Member?.walletTier?.label ?: "—"} (non-signing by default) · Endpoint: ${cfg.tenantBaseUrl.ifBlank { "Awaiting IFS credentials" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    TerminalCard {
                        Text("PROVIDER-INDEPENDENT ARCHITECTURE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "• Interface: EnterpriseErpConnectorAdapter (swap IFS Cloud, SAP, NetSuite, or custom ERP without rewriting Universal Asset Portfolio).\n" +
                                "• API Layer: OData v4 / REST projection adapter (Equipment, Work Orders, Custody Transfers, Separated Valuations).\n" +
                                "• MCP Layer: JSON-RPC 2.0 adapter exposing 5 tools to Gemini, Meta Muse, and authorized external agents.\n" +
                                "• Security: Android Keystore AES-256-GCM; future OAuth2 client secret isolated in ifs_client_secret.enc; live activation gated by Founder Admin + MFA.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { section = 1 },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Run Sandbox Tests") }
                            OutlinedButton(
                                onClick = actions.onCheckLiveActivationGate,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_ifs_check_live_gate")
                            ) { Text("Check Live Gate") }
                        }
                    }
                }
            }

            1 -> {
                item {
                    TerminalCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("SIMULATED TEST ENDPOINTS (DEV)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("Local sandbox only · zero external calls", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = actions.onRunAllSimulatedTests,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_ifs_run_all_sandbox")
                            ) { Text("Run All") }
                        }
                    }
                }
                items(IfsConnectorEngine.SIMULATED_ENDPOINTS, key = { it.id }) { ep ->
                    TerminalCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill("${ep.method} · ${ep.protocol}", StatusTone.VOLT)
                            StatusPill("SIMULATED", StatusTone.WARNING)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(ep.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(ep.path, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(ep.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { actions.onTestSimulatedEndpoint(ep.id) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_ifs_test_${ep.id}")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test in Dev Sandbox")
                        }
                    }
                }
                item {
                    McpInteractiveSandboxCard(actions = actions)
                }
                if (state.ifsEndpointLogs.isNotEmpty()) {
                    item {
                        Text("RECENT SIMULATED RESPONSES (${state.ifsEndpointLogs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    items(state.ifsEndpointLogs.take(6), key = { it.callId + "_" + it.timestampMillis }) { log ->
                        TerminalCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${log.method} · HTTP ${log.httpStatus} · ${log.latencyMs}ms", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(formatTimestamp(log.timestampMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(log.banner, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = log.responseJson.take(900),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("IFS Sandbox Response", log.responseJson))
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy")
                                }
                                OutlinedButton(
                                    onClick = { onSaveReportToDrive("${log.callId}_${log.endpointId}.json", DriveDocumentCategory.TX_EXPORT, log.responseJson) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Drive")
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    TerminalCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("UNIVERSAL ASSET PORTFOLIO BRIDGE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("${state.portfolioAssets.size} portfolio asset(s) · ${state.ifsAssetMappings.size} mapped to IFS schema", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (state.portfolioAssets.isNotEmpty()) {
                                Button(
                                    onClick = actions.onSyncAllPortfolioAssets,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_ifs_sync_all_assets")
                                ) {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Sync All")
                                }
                            }
                        }
                    }
                }
                if (state.portfolioAssets.isEmpty()) {
                    item {
                        TerminalCard {
                            Text("No assets in Universal Asset Portfolio yet.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Register a giant-clam pearl, physical asset, or import an IP record in the Asset Portfolio tab, then map it to a canonical IFS Equipment Object here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = onOpenPortfolioTab, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Open Asset Portfolio")
                            }
                        }
                    }
                } else {
                    items(state.portfolioAssets, key = { it.digitalIdentityId }) { asset ->
                        val existing = state.ifsAssetMappings.firstOrNull { it.digitalIdentityId == asset.digitalIdentityId }
                        TerminalCard(highlightBorder = existing != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(asset.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${asset.digitalIdentityId} · Serial ${asset.identitySpec.serialNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    label = existing?.syncStatus?.label ?: "UNMAPPED",
                                    tone = if (existing != null) StatusTone.VOLT else StatusTone.NEUTRAL
                                )
                            }
                            if (existing != null) {
                                Spacer(Modifier.height(6.dp))
                                Text("IFS Object ID: ${existing.ifsObjectId} · SHA-256: ${existing.payloadSha256.take(16)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Owner-Decl*: ${existing.ownerDeclaredValuationUsd?.let { formatUsd(it) } ?: "—"} · Appraised: ${existing.independentAppraisalUsd?.let { formatUsd(it) } ?: "Unappraised"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { actions.onSyncPortfolioAsset(asset.digitalIdentityId) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) { Text(if (existing != null) "Re-Sync (Sandbox)" else "Map & Sync (Sandbox)") }
                                if (existing != null) {
                                    OutlinedButton(
                                        onClick = { onSaveReportToDrive("${existing.ifsObjectId}_mapping.json", DriveDocumentCategory.IP_DOCUMENT, existing.payloadJson) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Export") }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    WorkflowOrchestrationSection(state = state, actions = actions)
                }
            }

            4 -> {
                item {
                    IfsFutureAuthConfigCard(state = state, actions = actions)
                }
            }
        }
    }
}

@Composable
private fun McpInteractiveSandboxCard(actions: IfsConnectorUiActions) {
    var selectedTool by rememberSaveable { mutableStateOf("ifs.equipment.list") }
    TerminalCard {
        Text("MCP JSON-RPC 2.0 TOOL CALL (SANDBOX)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IfsConnectorEngine.MCP_EXPOSED_TOOLS.forEach { t ->
                val name = t["name"].orEmpty()
                FilterChip(
                    selected = selectedTool == name,
                    onClick = { selectedTool = name },
                    label = { Text(name.removePrefix("ifs.")) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { actions.onDispatchMcpSandbox("ping", emptyMap()) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("MCP ping") }
            Button(
                onClick = { actions.onDispatchMcpSandbox("tools/call", mapOf("name" to selectedTool)) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_ifs_mcp_call")
            ) { Text("Invoke MCP") }
        }
    }
}

@Composable
private fun WorkflowOrchestrationSection(
    state: MainnetExecutionUiState,
    actions: IfsConnectorUiActions
) {
    var selectedAssetId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TerminalCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ENTERPRISE WORKFLOW ORCHESTRATION", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Text("Select an optional portfolio asset to bind, or run a dry-run in dev sandbox.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = selectedAssetId == null,
                    onClick = { selectedAssetId = null },
                    label = { Text("Dry-Run (Unbound)") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                state.portfolioAssets.forEach { a ->
                    FilterChip(
                        selected = selectedAssetId == a.digitalIdentityId,
                        onClick = { selectedAssetId = a.digitalIdentityId },
                        label = { Text(a.identitySpec.serialNumber) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        IfsWorkflowTemplate.entries.forEach { wf ->
            TerminalCard {
                StatusPill("${wf.code} · ${wf.stepTitles.size} STEPS · SANDBOX", StatusTone.VOLT)
                Spacer(Modifier.height(6.dp))
                Text(wf.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(wf.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { actions.onRunWorkflow(wf, selectedAssetId) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_ifs_wf_${wf.code}")
                ) { Text("Run Workflow in Dev Sandbox") }
            }
        }

        if (state.ifsWorkflowRuns.isNotEmpty()) {
            Text("RECENT WORKFLOW RUNS (${state.ifsWorkflowRuns.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            state.ifsWorkflowRuns.take(5).forEach { run ->
                TerminalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${run.templateCode} · ${run.runId}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        StatusPill("SIMULATED", StatusTone.WARNING)
                    }
                    Text("Target: ${run.targetAssetTitle} (${run.targetDigitalIdentityId})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    run.steps.forEach { step ->
                        Text("${step.stepIndex}. [${step.status}] ${step.title}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        Text("   ${step.detail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Chain SHA-256: ${run.chainDigestSha256.take(24)}… · Live: ${run.liveConnectivityStatus}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun IfsFutureAuthConfigCard(
    state: MainnetExecutionUiState,
    actions: IfsConnectorUiActions
) {
    val cfg = state.ifsAuthConfig
    var providerName by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.providerDisplayName) }
    var tenantUrl by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.tenantBaseUrl) }
    var tokenUrl by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.tokenEndpointUrl) }
    var clientId by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.clientId) }
    var scope by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.oauthScope) }
    var envTag by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.environmentTag) }
    var scheme by rememberSaveable(cfg.updatedAtMillis) { mutableStateOf(cfg.authScheme.name) }
    var rawSecret by rememberSaveable { mutableStateOf("") }

    TerminalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("AUTHENTICATION CONFIG (FUTURE ACTIVATION)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        StatusPill(
            label = if (cfg.isCompleteForFutureActivation()) "STAGED · AWAITING LIVE ACTIVATION" else "AWAITING IFS CREDENTIALS",
            tone = StatusTone.WARNING
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Optional: leave blank until you obtain an authorized IFS Cloud subscription. Client secrets are sealed in Android Keystore (ifs_client_secret.enc) and never written into snapshots.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IfsAuthScheme.entries.forEach { s ->
                FilterChip(
                    selected = scheme == s.name,
                    onClick = { scheme = s.name },
                    label = { Text(s.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = providerName, onValueChange = { providerName = it }, label = { Text("Provider Display Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = tenantUrl, onValueChange = { tenantUrl = it }, label = { Text("Tenant Base URL (HTTPS only)") }, placeholder = { Text("https://your-tenant.ifs.cloud") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_ifs_tenant_url"))
            OutlinedTextField(value = tokenUrl, onValueChange = { tokenUrl = it }, label = { Text("OAuth2 / OIDC Token URL (HTTPS only)") }, placeholder = { Text("https://your-tenant.ifs.cloud/auth/realms/.../token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = clientId, onValueChange = { clientId = it }, label = { Text("OAuth2 Client ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = scope, onValueChange = { scope = it }, label = { Text("Scope") }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = envTag, onValueChange = { envTag = it }, label = { Text("Environment") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(
                value = rawSecret,
                onValueChange = { rawSecret = it },
                label = { Text(if (cfg.hasSealedClientSecret) "Client Secret (sealed in Keystore — enter to rotate)" else "Client Secret / Token (min 12 chars, optional)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val chosen = runCatching { IfsAuthScheme.valueOf(scheme) }.getOrDefault(IfsAuthScheme.OAUTH2_CLIENT_CREDENTIALS)
                    actions.onSaveAuthConfig(providerName, tenantUrl, tokenUrl, clientId, scope, envTag, chosen, rawSecret)
                    rawSecret = ""
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_ifs_save_auth")
            ) { Text("Save Config") }
            if (cfg.hasSealedClientSecret) {
                OutlinedButton(
                    onClick = actions.onClearClientSecret,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear Secret")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = actions.onCheckLiveActivationGate,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text("Verify Live Activation Readiness") }
    }
}
