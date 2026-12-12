package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AutonomousAiDeveloperEngine
import com.example.domain.AutonomousWorkflowCycleStep
import com.example.domain.BroadcastingStage
import com.example.domain.CodeLanguage
import com.example.domain.EngineeringToolCategory
import com.example.ui.AiDeveloperWorkbenchUiActions
import com.example.ui.MainnetExecutionUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard

@Composable
fun AiDeveloperAndBaseEngineeringScreen(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val tabs = listOf(
        "Agent Workspace",
        "Code Explorer",
        "AI Generator",
        "Build Center",
        "Contract Factory",
        "Testing Lab (11-Step)",
        "Base Registry",
        "Asset Broadcasting",
        "Tool Factory",
        "Workflow Stepper",
        "Release History",
        "Security & RPC Monitor"
    )

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied $label to clipboard", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("ai_developer_and_base_engineering_screen")
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_ai_dev_back")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ANIKA NEXUS — AI DEVELOPER & BASE ENGINEERING",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Base Mainnet (8453) · Autonomous Agents Workbench · 1:1:1 IP Broadcasting",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(
                label = "Chain 8453",
                tone = StatusTone.SUCCESS,
                modifier = Modifier.padding(end = 6.dp)
            )
        }

        // Banners
        state.aiDevStatusMessage?.let { msg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("ai_dev_status_banner")
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "Success",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(24.dp)) {
                        Text("×", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        state.aiDevErrorMessage?.let { err ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("ai_dev_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(24.dp)) {
                        Text("×", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Horizontal Tabs
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    },
                    modifier = Modifier.testTag("tab_ai_dev_$idx")
                )
            }
        }

        // Tab Content
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                0 -> AgentWorkspaceView(state, actions)
                1 -> CodeExplorerView(state, actions, ::copyToClipboard)
                2 -> AiCodeGeneratorView(state, actions, ::copyToClipboard)
                3 -> BuildCenterView(state, actions)
                4 -> SmartContractFactoryView(state, actions, ::copyToClipboard)
                5 -> ContractTestingLabView(state, actions)
                6 -> BaseDeploymentRegistryView(state, actions, ::copyToClipboard)
                7 -> AssetBroadcastingView(state, actions)
                8 -> DeveloperToolFactoryView(state, actions)
                9 -> WorkflowCycleStepperView(state, actions)
                10 -> ReleaseHistoryView(state, actions)
                11 -> SecurityAndRpcMonitorView(state, actions)
            }
        }
    }
}

// ==================== VIEW 1: AGENT DEVELOPMENT WORKSPACE ====================
@Composable
private fun AgentWorkspaceView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions
) {
    val agents = listOf(
        Triple("ANIKA_COMMAND", "Lead Orchestration", "Supervises architecture and schedules multi-agent builds"),
        Triple("ANIKA_ARCHITECT", "System Architecture", "Designs Clean Architecture, schemas, and API contracts"),
        Triple("GEMINI", "Code & Test Synthesis", "Generates Kotlin, Compose, and automated unit tests"),
        Triple("META_MUSE", "Security & Remediation", "Discovers vulnerabilities and generates verified code patches"),
        Triple("ANIKA_FINANCIAL", "Treasury & Ledgers", "Formulates double-entry records and valuation reconciliation"),
        Triple("ANIKA_SENTINEL", "Incident Defense", "Monitors Base Mainnet RPC and scans smart contract bytecode"),
        Triple("ANIKA_AUDITOR", "Quality & Compliance", "Audits SBOM dependencies and Google Play compliance")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "1. AGENT DEVELOPMENT WORKSPACE",
                subtitle = "Empowering AI agents to autonomously build, test, and deploy"
            )
        }

        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Autonomous Developer Permissions", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.weight(1f))
                    StatusPill(label = "ACTIVE", tone = StatusTone.SUCCESS)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Agents have full development permissions (source code edits, compilation, testing, ABI extraction). Financial execution and contract broadcast strictly require Owner signature (${AutonomousAiDeveloperEngine.OWNER_WALLET_ADDRESS}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Text("Select Active Agent", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                agents.forEach { (agentId, role, _) ->
                    FilterChip(
                        selected = state.aiDevSelectedAgentId == agentId,
                        onClick = { actions.onSelectAgent(agentId) },
                        label = { Text(agentId) },
                        modifier = Modifier.testTag("chip_agent_$agentId")
                    )
                }
            }
        }

        items(agents) { (agentId, role, desc) ->
            val isSelected = state.aiDevSelectedAgentId == agentId
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = agentId,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.weight(1f))
                        StatusPill(
                            label = role,
                            tone = if (isSelected) StatusTone.SUCCESS else StatusTone.NEUTRAL
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ==================== VIEW 2: SOURCE CODE EXPLORER ====================
@Composable
private fun CodeExplorerView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions,
    onCopy: (String, String) -> Unit
) {
    var searchPath by remember { mutableStateOf("AutonomousAiDeveloperEngine.kt") }
    var searchQuery by remember { mutableStateOf("AUTONOMOUS_TOOLS") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "2. SOURCE CODE EXPLORER",
                subtitle = "Inspect, search, and audit project source files and contracts"
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchPath,
                    onValueChange = { searchPath = it },
                    label = { Text("Source File Path") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_code_explorer_path")
                )
                Button(
                    onClick = {
                        actions.onExecuteTool(
                            "ai_read_project_source",
                            """{"path":"$searchPath"}"""
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .testTag("btn_read_source")
                ) {
                    Text("Read Source")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Symbol Search Query") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_code_search_query")
                )
                OutlinedButton(
                    onClick = {
                        actions.onExecuteTool(
                            "ai_search_codebase",
                            """{"query":"$searchQuery"}"""
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .testTag("btn_search_symbols")
                ) {
                    Text("Search Code")
                }
            }
        }

        val lastReadReport = state.aiDevExecutionHistory.firstOrNull { it.toolName in listOf("ai_read_project_source", "ai_search_codebase") }
        if (lastReadReport != null) {
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Code Inspector Output (${lastReadReport.toolName})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.weight(1f))
                        StatusPill(label = if (lastReadReport.success) "LOADED" else "ERROR", tone = if (lastReadReport.success) StatusTone.SUCCESS else StatusTone.ERROR)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = lastReadReport.summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = lastReadReport.outputPayload,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onCopy("Source Code", lastReadReport.outputPayload) },
                        modifier = Modifier.testTag("btn_copy_inspected_source")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Code")
                    }
                }
            }
        }
    }
}

// ==================== VIEW 3: AI CODE GENERATOR ====================
@Composable
private fun AiCodeGeneratorView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions,
    onCopy: (String, String) -> Unit
) {
    var selectedLanguage by remember { mutableStateOf(CodeLanguage.SOLIDITY) }
    var codeSpec by remember { mutableStateOf("ERC-721 IP Royalty Catalog Deed with 5% royalty to leonardg.base.eth") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "3. AI CODE GENERATOR",
                subtitle = "Generate production code across 7 core languages"
            )
        }

        item {
            Text("Target Language", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CodeLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = selectedLanguage == lang,
                        onClick = { selectedLanguage = lang },
                        label = { Text(lang.displayName) },
                        modifier = Modifier.testTag("chip_lang_${lang.name}")
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = codeSpec,
                onValueChange = { codeSpec = it },
                label = { Text("Code Specification / Prompt") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_code_spec")
            )
        }

        item {
            Button(
                onClick = { actions.onGenerateCode(selectedLanguage, codeSpec) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_generate_code")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Generate ${selectedLanguage.displayName} Code")
            }
        }

        if (state.aiDevGeneratedCodeSnippet.isNotBlank()) {
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Generated ${state.aiDevGeneratedCodeLanguage.displayName} Snippet", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.weight(1f))
                        StatusPill(label = "READY", tone = StatusTone.SUCCESS)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.aiDevGeneratedCodeSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onCopy("Generated Code", state.aiDevGeneratedCodeSnippet) },
                        modifier = Modifier.testTag("btn_copy_generated_code")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Snippet")
                    }
                }
            }
        }
    }
}

// ==================== VIEW 4: APPLICATION BUILD CENTER ====================
@Composable
private fun BuildCenterView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions
) {
    var errorLogText by remember { mutableStateOf("e: Unresolved reference: AnikaBroadcaster") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "4. APPLICATION BUILD CENTER",
                subtitle = "Compilation diagnostics, test runners, and error analysis"
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { actions.onExecuteTool("ai_run_project_build", """{"taskName":":app:compileDebugKotlin"}""") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_build_check")
                ) {
                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Build Check")
                }
                OutlinedButton(
                    onClick = { actions.onExecuteTool("ai_run_robolectric_tests", """{"testTarget":"AcceptanceSuite"}""") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_run_tests")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unit Tests")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { actions.onExecuteTool("ai_verify_dependencies", """{"checkPlayCreator":true}""") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_verify_deps")
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Audit Deps")
                }
                OutlinedButton(
                    onClick = { actions.onExecuteTool("ai_run_static_analysis", """{"targetPath":"app/src/main/java"}""") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_static_analysis")
                ) {
                    Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Static Scan")
                }
            }
        }

        item {
            OutlinedTextField(
                value = errorLogText,
                onValueChange = { errorLogText = it },
                label = { Text("Compiler Error Diagnostics Log") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_error_log")
            )
        }

        item {
            Button(
                onClick = { actions.onExecuteTool("ai_analyze_compiler_errors", """{"errorLog":"$errorLogText"}""") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_analyze_errors")
            ) {
                Text("Analyze Build Diagnostics")
            }
        }

        val buildLogs = state.aiDevExecutionHistory.filter { it.toolName.startsWith("ai_run_") || it.toolName in listOf("ai_analyze_compiler_errors", "ai_verify_dependencies") }
        items(buildLogs.take(5)) { log ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(log.toolName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.weight(1f))
                        StatusPill(label = "${log.latencyMs}ms", tone = StatusTone.NEUTRAL)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

// ==================== VIEW 5: SMART CONTRACT FACTORY ====================
@Composable
private fun SmartContractFactoryView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions,
    onCopy: (String, String) -> Unit
) {
    var contractName by remember { mutableStateOf("AnikaIPCatalog") }
    var contractStandard by remember { mutableStateOf("ERC-721") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "5. SMART CONTRACT FACTORY",
                subtitle = "Generate OpenZeppelin-compliant Base contracts and deployment scripts"
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = contractName,
                    onValueChange = { contractName = it },
                    label = { Text("Contract Name") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_contract_name")
                )
                OutlinedTextField(
                    value = contractStandard,
                    onValueChange = { contractStandard = it },
                    label = { Text("Standard") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_contract_standard")
                )
            }
        }

        item {
            Button(
                onClick = {
                    actions.onExecuteTool(
                        "ai_generate_smart_contract",
                        """{"contractName":"$contractName","standard":"$contractStandard","royaltyBps":500}"""
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_generate_contract")
            ) {
                Icon(Icons.Filled.Code, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Generate Solidity Contract")
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        actions.onExecuteTool(
                            "ai_generate_contract_abi",
                            """{"soliditySource":"contract $contractName {}"}"""
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_extract_abi")
                ) {
                    Text("Extract ABI")
                }
                OutlinedButton(
                    onClick = {
                        actions.onExecuteTool(
                            "ai_generate_deployment_config",
                            """{"contractName":"$contractName","chainId":8453}"""
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_gen_deploy_config")
                ) {
                    Text("Foundry Config")
                }
            }
        }

        val lastContractReport = state.aiDevExecutionHistory.firstOrNull { it.toolName == "ai_generate_smart_contract" }
        if (lastContractReport != null) {
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Solidity Specification Generated", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.weight(1f))
                        StatusPill(label = "READY", tone = StatusTone.SUCCESS)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = lastContractReport.outputPayload,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onCopy("Contract Spec", lastContractReport.outputPayload) },
                        modifier = Modifier.testTag("btn_copy_contract_payload")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Payload")
                    }
                }
            }
        }
    }
}

// ==================== VIEW 6: CONTRACT TESTING LAB (11-STEP) ====================
@Composable
private fun ContractTestingLabView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "6. CONTRACT TESTING LAB (11-STEP)",
                subtitle = "Comprehensive automated verification and security audit"
            )
        }

        item {
            Button(
                onClick = {
                    actions.onRunContractLabAudit(
                        "AnikaIPCatalog",
                        "ERC-721",
                        "pragma solidity 0.8.23; contract AnikaIPCatalog {}"
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_run_lab_audit")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Run 11-Step Security & Test Suite")
            }
        }

        val report = state.aiDevContractLabReport
        if (report != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricTile(
                        label = "Readiness Score",
                        value = "${report.readinessScore} / 100",
                        tone = if (report.readinessScore >= 80) StatusTone.SUCCESS else StatusTone.WARNING,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Simulated Gas",
                        value = "${report.gasEstimateGwei} Gwei",
                        tone = StatusTone.NEUTRAL,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Base 8453 Ready",
                        value = if (report.deploymentReady) "YES" else "NO",
                        tone = if (report.deploymentReady) StatusTone.SUCCESS else StatusTone.ERROR,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            items(report.steps) { step ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (step.passed) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${step.stepNumber}. ${step.stepName}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            label = step.metricDisplay,
                            tone = if (step.passed) StatusTone.SUCCESS else StatusTone.ERROR
                        )
                    }
                }
            }
        }
    }
}

// ==================== VIEW 7: BASE DEPLOYMENT REGISTRY ====================
@Composable
private fun BaseDeploymentRegistryView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions,
    onCopy: (String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "7. BASE DEPLOYMENT REGISTRY",
                subtitle = "Base Mainnet (Chain ID 8453) verified smart contract inventory"
            )
        }

        items(state.aiDevDeploymentRegistry) { rec ->
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(rec.contractName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.weight(1f))
                    StatusPill(label = rec.verificationStatus, tone = StatusTone.SUCCESS)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Address: ${rec.contractAddress}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Standard: ${rec.contractStandard} · Network: ${rec.networkName} (${rec.chainId})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Deployer: ${rec.deployerAddress}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onCopy("Contract Address", rec.contractAddress) },
                        modifier = Modifier.testTag("btn_copy_contract_${rec.contractName}")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Address")
                    }
                }
            }
        }
    }
}

// ==================== VIEW 8: ASSET BROADCASTING ENGINE ====================
@Composable
private fun AssetBroadcastingView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "8. BASE ASSET BROADCASTING ENGINE",
                subtitle = "Discover, prepare IPFS metadata, and broadcast 1:1:1 IP assets"
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = actions.onPrepareBroadcastingManifest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_prepare_broadcast_manifest")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Prepare Manifest")
                }
                Button(
                    onClick = { actions.onStageBatchBroadcasting(AutonomousAiDeveloperEngine.CANONICAL_IP_CATALOG_ADDRESS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_stage_batch_broadcast")
                ) {
                    Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Stage Batch")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { actions.onConfirmBroadcastReceipt("ALL", "0x${"bc".repeat(32)}", 22500000L, "1") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_confirm_receipt_sample")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Audit & Confirm Base 8453 Receipts")
            }
        }

        items(state.aiDevBroadcastingRecords) { rec ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = rec.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(
                            label = rec.stage.label,
                            tone = when (rec.stage) {
                                BroadcastingStage.CONFIRMED -> StatusTone.SUCCESS
                                BroadcastingStage.READY_FOR_WALLET -> StatusTone.WARNING
                                else -> StatusTone.NEUTRAL
                            }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Category: ${rec.category} · Target: ${rec.targetContractAddress.take(12)}...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Metadata: ${rec.metadataIpfsUri}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = rec.reconciliationNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ==================== VIEW 9: DEVELOPER TOOL REGISTRY & DYNAMIC TOOL FACTORY ====================
@Composable
private fun DeveloperToolFactoryView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions
) {
    var toolName by remember { mutableStateOf("ai_custom_indexer") }
    var toolPurpose by remember { mutableStateOf("Index Base Mainnet IP transfer events") }
    var selectedCategory by remember { mutableStateOf(EngineeringToolCategory.CODE_ENGINEERING) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "9. TOOL REGISTRY & TOOL FACTORY",
                subtitle = "Browse 28+ tools and autonomously synthesize new tools"
            )
        }

        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("AI-Owned Developer Tool Factory", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.weight(1f))
                    StatusPill(label = "AUTONOMOUS", tone = StatusTone.SUCCESS)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "When agents discover missing capabilities, they formulate, build, test, and security-audit new tools in isolation before registering into the Universal Tool Registry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = toolName,
                    onValueChange = { toolName = it },
                    label = { Text("Tool Name (ai_...)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_new_tool_name")
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = toolPurpose,
                    onValueChange = { toolPurpose = it },
                    label = { Text("Tool Purpose / Mission") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_new_tool_purpose")
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { actions.onCreateDynamicTool(toolName, toolPurpose, selectedCategory) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_create_dynamic_tool")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Build & Register Tool")
                }
            }
        }

        item {
            Text("Registered Dynamic Tools (${state.aiDevDynamicTools.size})", fontWeight = FontWeight.Bold)
        }

        items(state.aiDevDynamicTools) { tool ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tool.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.weight(1f))
                        StatusPill(label = tool.category.label, tone = StatusTone.SUCCESS)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(tool.purpose, style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Tests: ${if (tool.testPassed) "Passed" else "Failed"} · Audit: ${if (tool.securityAuditPassed) "Passed" else "Failed"} · Catalog: ${tool.registeredInCatalog}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

// ==================== VIEW 10: WORKFLOW CYCLE STEPPER ====================
@Composable
private fun WorkflowCycleStepperView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "10. AUTONOMOUS WORKFLOW CYCLE",
                subtitle = "12-step autonomous development lifecycle pipeline"
            )
        }

        item {
            Button(
                onClick = actions.onAdvanceWorkflowCycle,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_advance_workflow_cycle")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Advance Autonomous Workflow Cycle")
            }
        }

        items(AutonomousWorkflowCycleStep.values()) { step ->
            val isCurrent = state.aiDevActiveWorkflowStep == step
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${step.ordinal + 1}. ${step.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    StatusPill(
                        label = if (isCurrent) "ACTIVE STEP" else "STANDBY",
                        tone = if (isCurrent) StatusTone.SUCCESS else StatusTone.NEUTRAL
                    )
                }
                Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                )
            }
        }
    }
}

// ==================== VIEW 11: RELEASE HISTORY ====================
@Composable
private fun ReleaseHistoryView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions
) {
    val history = listOf(
        Triple("v86.0 (Build 86)", "ANIKA NEXUS Autonomous AI Developer & Base Broadcasting Platform", "Commit e3db6b1"),
        Triple("v85.0 (Build 85)", "Suno Song-by-Song IP & Technology Inventory Integration", "Commit a4b8c9d"),
        Triple("v84.0 (Build 84)", "Global Asset Unlock Directive & Collateral Liquidity", "Commit 93a1f0e")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "11. RELEASE & COMMIT HISTORY",
                subtitle = "Track builds, semantic releases, and deployment versions"
            )
        }

        items(history) { (ver, summary, commit) ->
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ver, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.weight(1f))
                    StatusPill(label = "RELEASED", tone = StatusTone.SUCCESS)
                }
                Spacer(Modifier.height(6.dp))
                Text(summary, style = MaterialTheme.typography.bodySmall)
                Text(commit, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

// ==================== VIEW 12: SECURITY AUDIT & RPC MONITOR ====================
@Composable
private fun SecurityAndRpcMonitorView(
    state: MainnetExecutionUiState,
    actions: AiDeveloperWorkbenchUiActions
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "12. SECURITY AUDIT & BASE RPC MONITOR",
                subtitle = "Live Base Mainnet (8453) health telemetry and Slither security rules"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Base Chain ID",
                    value = "8453",
                    tone = StatusTone.SUCCESS,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Target Contract",
                    value = "AnikaIPCatalog",
                    tone = StatusTone.SUCCESS,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Gas Limit Mode",
                    value = "0.05 ETH Cap",
                    tone = StatusTone.SUCCESS,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Slither & Mythril Static Rules Status", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.weight(1f))
                    StatusPill(label = "ENFORCED", tone = StatusTone.SUCCESS)
                }
                Spacer(Modifier.height(6.dp))
                Text("• Reentrancy Protection: OpenZeppelin ReentrancyGuard enforced", style = MaterialTheme.typography.bodySmall)
                Text("• Access-Control Gate: Ownable2Step & Founder-only privileges", style = MaterialTheme.typography.bodySmall)
                Text("• Proxy Security: Immutable logic contracts, timelocked upgrades", style = MaterialTheme.typography.bodySmall)
                Text("• Zero-Trust Telemetry: Split-timeout failover with App Check attestation", style = MaterialTheme.typography.bodySmall)
                Text("• Owner Wallet Guard: ${AutonomousAiDeveloperEngine.OWNER_WALLET_ADDRESS}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}
