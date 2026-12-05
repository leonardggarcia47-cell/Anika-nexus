package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SolidityContractEntity
import com.example.domain.AnikaConstants
import com.example.domain.BaseDevWorkspaceEngine
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.ParsedAbiFunction
import com.example.domain.SolidityAnalysisReport
import com.example.domain.TestnetDeploymentPlan
import com.example.network.ContractInspectionResult
import com.example.network.NetworkStatusSnapshot
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp

data class BaseDevWorkspaceUiState(
    val activeNetwork: BaseNetworkEnvironment = BaseNetworkEnvironment.BASE_SEPOLIA,
    val isRefreshingNetwork: Boolean = false,
    val networkStatus: NetworkStatusSnapshot? = null,
    val networkError: String? = null,
    val contractAddressInput: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
    val isInspectingContract: Boolean = false,
    val contractInspection: ContractInspectionResult? = null,
    val inspectionError: String? = null,
    val readCallTargetAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
    val readCallFunctionSig: String = "owner()",
    val readCallArgsCsv: String = "",
    val isRunningReadCall: Boolean = false,
    val readCallResultHex: String? = null,
    val readCallError: String? = null,
    val editorContractName: String = BaseDevWorkspaceEngine.TEMPLATES.first().name,
    val editorSourceCode: String = BaseDevWorkspaceEngine.TEMPLATES.first().sourceCode,
    val editorAbiJson: String = BaseDevWorkspaceEngine.TEMPLATES.first().abiJson,
    val bytecodeHexInput: String = AnikaConstants.FACTORY_INITCODE_BYTECODE,
    val analysisReport: SolidityAnalysisReport = BaseDevWorkspaceEngine.analyzeSoliditySource(
        BaseDevWorkspaceEngine.TEMPLATES.first().sourceCode
    ),
    val parsedAbiFunctions: List<ParsedAbiFunction> = BaseDevWorkspaceEngine.parseAbiJson(
        BaseDevWorkspaceEngine.TEMPLATES.first().abiJson
    ).getOrDefault(emptyList()),
    val abiParseError: String? = null,
    val isEstimatingDeploy: Boolean = false,
    val deploymentPlan: TestnetDeploymentPlan? = null,
    val deploymentError: String? = null
)

@Composable
fun BaseDevWorkspaceScreen(
    uiState: AnikaUiState,
    devState: BaseDevWorkspaceUiState,
    savedContracts: List<SolidityContractEntity>,
    onSelectNetwork: (BaseNetworkEnvironment) -> Unit,
    onRefreshNetworkStatus: () -> Unit,
    onInspectContractAddressChanged: (String) -> Unit,
    onInspectContract: () -> Unit,
    onReadCallChanged: (target: String, sig: String, args: String) -> Unit,
    onRunReadOnlyCall: () -> Unit,
    onLoadTemplate: (String) -> Unit,
    onEditorChanged: (name: String, source: String, abi: String) -> Unit,
    onSaveContractDraft: () -> Unit,
    onLoadSavedContract: (SolidityContractEntity) -> Unit,
    onDeleteSavedContract: (Long) -> Unit,
    onBytecodeChanged: (String) -> Unit,
    onPrepareDeploymentPlan: (humanApproved: Boolean) -> Unit,
    onExecuteApprovedDeployment: () -> Unit,
    onOpenWalletScreen: () -> Unit,
    onOpenVerifierScreen: () -> Unit,
    onOpenWeb3Tools: () -> Unit,
    onOpenChainSync: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Network & Inspect", "Solidity Editor", "ABI Manager", "Deploy & Tx History")

    LaunchedEffect(devState.activeNetwork) {
        if (devState.networkStatus == null && !devState.isRefreshingNetwork) {
            onRefreshNetworkStatus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("base_dev_workspace_screen")
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("base_dev_subtab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> NetworkAndInspectTab(
                devState = devState,
                onSelectNetwork = onSelectNetwork,
                onRefreshNetworkStatus = onRefreshNetworkStatus,
                onInspectContractAddressChanged = onInspectContractAddressChanged,
                onInspectContract = onInspectContract,
                onReadCallChanged = onReadCallChanged,
                onRunReadOnlyCall = onRunReadOnlyCall,
                onOpenWalletScreen = onOpenWalletScreen,
                onOpenVerifierScreen = onOpenVerifierScreen,
                onOpenWeb3Tools = onOpenWeb3Tools,
                onOpenChainSync = onOpenChainSync
            )
            1 -> SolidityEditorTab(
                devState = devState,
                savedContracts = savedContracts,
                onLoadTemplate = onLoadTemplate,
                onEditorChanged = onEditorChanged,
                onSaveContractDraft = onSaveContractDraft,
                onLoadSavedContract = onLoadSavedContract,
                onDeleteSavedContract = onDeleteSavedContract
            )
            2 -> AbiManagerTab(
                devState = devState,
                onUseFunctionInInspector = { fn ->
                    onReadCallChanged(devState.readCallTargetAddress, fn.signature, "")
                    selectedTab = 0
                }
            )
            3 -> DeployAndHistoryTab(
                uiState = uiState,
                devState = devState,
                onBytecodeChanged = onBytecodeChanged,
                onPrepareDeploymentPlan = onPrepareDeploymentPlan,
                onExecuteApprovedDeployment = onExecuteApprovedDeployment,
                onOpenVerifierScreen = onOpenVerifierScreen
            )
        }
    }
}

@Composable
private fun NetworkAndInspectTab(
    devState: BaseDevWorkspaceUiState,
    onSelectNetwork: (BaseNetworkEnvironment) -> Unit,
    onRefreshNetworkStatus: () -> Unit,
    onInspectContractAddressChanged: (String) -> Unit,
    onInspectContract: () -> Unit,
    onReadCallChanged: (target: String, sig: String, args: String) -> Unit,
    onRunReadOnlyCall: () -> Unit,
    onOpenWalletScreen: () -> Unit,
    onOpenVerifierScreen: () -> Unit,
    onOpenWeb3Tools: () -> Unit,
    onOpenChainSync: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "BASE BLOCKCHAIN DEV WORKSPACE",
                subtitle = "Isolated module · Default: Base Sepolia (84532) · Production: Base Mainnet (8453)",
                trailing = {
                    StatusPill(
                        label = devState.activeNetwork.shortLabel.uppercase(),
                        tone = if (devState.activeNetwork.isTestnet) StatusTone.VOLT else StatusTone.WARNING
                    )
                }
            )
        }

        // Security Warning Card
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Zero private keys stored in cloud",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NON-CUSTODIAL SECURITY ISOLATION",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Zero wallet private keys in Firestore or frontend state. Explicit human approval is enforced prior to any state-changing testnet or mainnet transaction.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onOpenWalletScreen, modifier = Modifier.testTag("btn_basedev_open_wallet")) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Open Base Wallet", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Base Wallet")
                    }
                    OutlinedButton(onClick = onOpenVerifierScreen, modifier = Modifier.testTag("btn_basedev_open_verifier")) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Open Receipt Verifier", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verifier")
                    }
                    OutlinedButton(onClick = onOpenWeb3Tools, modifier = Modifier.testTag("btn_basedev_open_web3")) {
                        Icon(Icons.Filled.Build, contentDescription = "Open Web3 Tools", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Web3 Tools")
                    }
                    OutlinedButton(onClick = onOpenChainSync, modifier = Modifier.testTag("btn_basedev_open_sync")) {
                        Icon(Icons.Filled.Sync, contentDescription = "Open Chain State Sync", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chain Sync")
                    }
                }
            }
        }

        // Network Switcher & Live Telemetry
        item {
            TerminalCard {
                Text(
                    text = "ACTIVE BASE NETWORK",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BaseNetworkEnvironment.entries.forEach { net ->
                        FilterChip(
                            selected = devState.activeNetwork == net,
                            onClick = { onSelectNetwork(net) },
                            label = {
                                Text(if (net.isTestnet) "Sepolia (${net.chainId})" else "Mainnet (${net.chainId})")
                            },
                            modifier = Modifier.testTag("chip_network_${net.chainId}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                val net = devState.activeNetwork
                Text(
                    text = "${net.networkName} · RPC: ${net.primaryRpcUrl}\nExplorer: ${net.explorerBaseUrl}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val snap = devState.networkStatus
                if (snap != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(
                            label = "CHAIN ID",
                            value = (snap.reportedChainId ?: snap.expectedChainId).toString(),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "BLOCK",
                            value = "#${snap.blockNumber}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "GAS GWEI",
                            value = snap.gasPriceGwei.toPlainString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (!devState.networkError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = devState.networkError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRefreshNetworkStatus,
                    enabled = !devState.isRefreshingNetwork,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_refresh_base_network")
                ) {
                    if (devState.isRefreshingNetwork) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("QUERYING ${net.shortLabel.uppercase()}...")
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh network RPC telemetry", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("REFRESH ${net.shortLabel.uppercase()} RPC")
                    }
                }
            }
        }

        // Read-Only Contract Inspector
        item {
            TerminalCard {
                Text(
                    text = "READ-ONLY CONTRACT INSPECTOR (eth_getCode)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = devState.contractAddressInput,
                    onValueChange = onInspectContractAddressChanged,
                    label = { Text("Contract Address (0x...)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_inspect_contract_addr")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onInspectContract,
                    enabled = !devState.isInspectingContract,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_inspect_contract_code")
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Inspect contract bytecode", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (devState.isInspectingContract) "INSPECTING..." else "INSPECT BYTECODE ON ${devState.activeNetwork.shortLabel.uppercase()}")
                }
                val insp = devState.contractInspection
                if (insp != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(label = "DEPLOYED", value = if (insp.isDeployed) "YES" else "EOA/NONE", modifier = Modifier.weight(1f))
                        MetricTile(label = "BYTECODE", value = "${insp.bytecodeBytes} B", modifier = Modifier.weight(1f))
                        MetricTile(label = "BALANCE", value = "${insp.ethBalance} ETH", modifier = Modifier.weight(1f))
                    }
                }
                if (!devState.inspectionError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(devState.inspectionError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Read-Only eth_call Evaluator
        item {
            TerminalCard {
                Text(
                    text = "READ-ONLY CALL (eth_call)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = devState.readCallTargetAddress,
                    onValueChange = { onReadCallChanged(it, devState.readCallFunctionSig, devState.readCallArgsCsv) },
                    label = { Text("Target Contract (0x...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = devState.readCallFunctionSig,
                    onValueChange = { onReadCallChanged(devState.readCallTargetAddress, it, devState.readCallArgsCsv) },
                    label = { Text("Function Signature (e.g. name(), balanceOf(address))") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = devState.readCallArgsCsv,
                    onValueChange = { onReadCallChanged(devState.readCallTargetAddress, devState.readCallFunctionSig, it) },
                    label = { Text("Comma-separated Arguments (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onRunReadOnlyCall,
                    enabled = !devState.isRunningReadCall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_run_read_eth_call")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Execute read-only eth_call", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (devState.isRunningReadCall) "CALLING..." else "RUN READ-ONLY eth_call")
                }
                if (!devState.readCallResultHex.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Result Hex:\n${devState.readCallResultHex}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (!devState.readCallError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(devState.readCallError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun SolidityEditorTab(
    devState: BaseDevWorkspaceUiState,
    savedContracts: List<SolidityContractEntity>,
    onLoadTemplate: (String) -> Unit,
    onEditorChanged: (name: String, source: String, abi: String) -> Unit,
    onSaveContractDraft: () -> Unit,
    onLoadSavedContract: (SolidityContractEntity) -> Unit,
    onDeleteSavedContract: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard {
                Text(
                    text = "SOLIDITY CONTRACT WORKSPACE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BaseDevWorkspaceEngine.TEMPLATES.forEach { tpl ->
                        FilterChip(
                            selected = devState.editorContractName == tpl.name,
                            onClick = { onLoadTemplate(tpl.id) },
                            label = { Text(tpl.name) },
                            modifier = Modifier.testTag("chip_sol_template_${tpl.id}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = devState.editorContractName,
                    onValueChange = { onEditorChanged(it, devState.editorSourceCode, devState.editorAbiJson) },
                    label = { Text("Contract Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_solidity_contract_name")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = devState.editorSourceCode,
                    onValueChange = { onEditorChanged(devState.editorContractName, it, devState.editorAbiJson) },
                    label = { Text("Solidity Source (.sol)") },
                    minLines = 8,
                    maxLines = 16,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_solidity_source")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onSaveContractDraft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_save_solidity_draft")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Save Solidity contract draft", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SAVE DRAFT TO ROOM WORKSPACE")
                }
            }
        }

        // Static Analyzer Card
        item {
            val rpt = devState.analysisReport
            TerminalCard(highlightBorder = rpt.securityWarnings.isEmpty() && rpt.isReadyForCompilation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STATIC SOLIDITY ANALYZER",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        label = if (rpt.isReadyForCompilation) "SYNTAX OK" else "CHECK SOURCE",
                        tone = if (rpt.isReadyForCompilation) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(label = "CONTRACTS", value = rpt.contractNames.size.toString(), modifier = Modifier.weight(1f))
                    MetricTile(label = "FUNCTIONS", value = rpt.functionNames.size.toString(), modifier = Modifier.weight(1f))
                    MetricTile(label = "LINES", value = rpt.lineCount.toString(), modifier = Modifier.weight(1f))
                }
                if (rpt.securityWarnings.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "No static warnings", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text("Zero static security warnings (${rpt.pragmaDirective ?: "pragma verified"}).", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                    rpt.securityWarnings.forEach { warn ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = "Security advisory", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        if (savedContracts.isNotEmpty()) {
            item {
                Text(
                    text = "SAVED CONTRACT DRAFTS (${savedContracts.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(savedContracts, key = { it.id }) { doc ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(doc.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Chain ${doc.networkChainId} · Updated ${formatTimestamp(doc.updatedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { onLoadSavedContract(doc) }) {
                            Text("Load")
                        }
                        IconButton(onClick = { onDeleteSavedContract(doc.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete saved contract", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AbiManagerTab(
    devState: BaseDevWorkspaceUiState,
    onUseFunctionInInspector: (ParsedAbiFunction) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TerminalCard {
                Text(
                    text = "ABI MANAGEMENT & SELECTOR DECODER",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Parses JSON ABI definitions and computes Keccak-256 4-byte selectors for ${devState.editorContractName}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!devState.abiParseError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(devState.abiParseError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        items(devState.parsedAbiFunctions, key = { "${it.signature}_${it.selectorHex}" }) { fn ->
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fn.signature, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Selector: ${fn.selectorHex} · ${fn.stateMutability}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Inputs: ${fn.inputsSummary} -> Returns: ${fn.outputsSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (fn.isReadOnly) {
                        OutlinedButton(onClick = { onUseFunctionInInspector(fn) }) {
                            Text("Inspect")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeployAndHistoryTab(
    uiState: AnikaUiState,
    devState: BaseDevWorkspaceUiState,
    onBytecodeChanged: (String) -> Unit,
    onPrepareDeploymentPlan: (humanApproved: Boolean) -> Unit,
    onExecuteApprovedDeployment: () -> Unit,
    onOpenVerifierScreen: () -> Unit
) {
    var humanApprovedChecked by rememberSaveable { mutableStateOf(false) }
    var showApprovalDialog by remember { mutableStateOf(false) }

    if (showApprovalDialog) {
        AlertDialog(
            onDismissRequest = { showApprovalDialog = false },
            title = { Text("Confirm ${devState.activeNetwork.networkName} Deployment") },
            text = {
                Text(
                    "Explicit operator approval is required. Confirm deploying ${devState.editorContractName} to Chain ${devState.activeNetwork.chainId} (${devState.activeNetwork.shortLabel}). Private keys are never persisted in Firestore."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showApprovalDialog = false
                        onExecuteApprovedDeployment()
                    },
                    modifier = Modifier.testTag("btn_confirm_deploy_dialog")
                ) {
                    Text("Approve & Sign")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApprovalDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Text(
                    text = "TESTNET DEPLOYMENT WORKFLOW (${devState.activeNetwork.shortLabel.uppercase()})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = devState.bytecodeHexInput,
                    onValueChange = onBytecodeChanged,
                    label = { Text("Compiled EVM Bytecode (0x...)") },
                    minLines = 3,
                    maxLines = 5,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_deploy_bytecode_hex")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = humanApprovedChecked,
                        onCheckedChange = { humanApprovedChecked = it },
                        modifier = Modifier.testTag("checkbox_human_deploy_approval")
                    )
                    Text(
                        text = "I explicitly approve preparing this ${devState.activeNetwork.shortLabel} transaction (no auto-execution).",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onPrepareDeploymentPlan(humanApprovedChecked) },
                    enabled = !devState.isEstimatingDeploy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_prepare_deploy_plan")
                ) {
                    Text(if (devState.isEstimatingDeploy) "ESTIMATING GAS..." else "ESTIMATE GAS & PREPARE DEPLOY PLAN")
                }

                if (!devState.deploymentError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(devState.deploymentError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                val plan = devState.deploymentPlan
                if (plan != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Plan Ready: ${plan.contractName} · ${plan.bytecodeBytes} bytes · Est. Gas ${plan.estimatedGas} (${plan.estimatedCostEth} ETH)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = plan.safetyNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { showApprovalDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_open_deploy_approval_dialog")
                    ) {
                        Text("REVIEW & APPROVE DEPLOYMENT")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TRANSACTION HISTORY (${uiState.transactions.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = onOpenVerifierScreen) {
                    Text("Receipt Verifier")
                }
            }
        }

        if (uiState.transactions.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No tracked Base transactions yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(uiState.transactions.take(15), key = { it.id }) { tx ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Chain ${tx.chainId} · ${tx.txHash.take(16)}...",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = FontFamily.Monospace
                        )
                        StatusPill(
                            label = tx.status,
                            tone = when (tx.status) {
                                "CONFIRMED" -> StatusTone.SUCCESS
                                "PENDING" -> StatusTone.WARNING
                                else -> StatusTone.ERROR
                            }
                        )
                    }
                    if (tx.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(tx.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
