package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Token
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AnikaConstants
import com.example.domain.BaseTokenCatalog
import com.example.domain.UnitAndChecksumTool
import com.example.domain.Web3Unit
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun Web3ToolkitScreen(
    uiState: AnikaUiState,
    onNavigateBack: () -> Unit,
    onEncodeAbiOnly: (signature: String, argsCsv: String) -> Unit,
    onRunAbiEthCall: (
        contractAddress: String,
        signature: String,
        argsCsv: String,
        rawHexOverride: String,
        useRawHex: Boolean,
        returnTypeHint: String
    ) -> Unit,
    onInspectErc20: (contractAddress: String, holderAddress: String) -> Unit,
    onFetchLatestBlock: () -> Unit,
    onSignCustomMessageEip191: (message: String) -> Unit,
    onRecoverEip191Signer: (message: String, signatureHex: String, expectedAddress: String) -> Unit
) {
    val context = LocalContext.current
    val toolsState = uiState.chain.web3Tools
    var selectedToolTab by rememberSaveable { mutableIntStateOf(0) }

    val toolTabs = listOf(
        "ABI & eth_call",
        "ERC-20",
        "Units & Hash",
        "EIP-191 Sign",
        "Block & Gas"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("web3_tools_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_web3_tools_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.web3_tools_back_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.web3_tools_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.web3_tools_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(label = "WEB3J", tone = StatusTone.VOLT)
        }

        ScrollableTabRow(
            selectedTabIndex = selectedToolTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedToolTab]),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        ) {
            toolTabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedToolTab == idx,
                    onClick = { selectedToolTab = idx },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("web3_tool_tab_$idx"),
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedToolTab) {
                0 -> item {
                    AbiEncoderAndEthCallToolCard(
                        context = context,
                        defaultWallet = uiState.chain.activeWalletAddress,
                        toolsState = toolsState,
                        onEncodeOnly = onEncodeAbiOnly,
                        onRunEthCall = onRunAbiEthCall
                    )
                }
                1 -> item {
                    Erc20InspectorToolCard(
                        context = context,
                        defaultHolder = uiState.chain.activeWalletAddress,
                        toolsState = toolsState,
                        onInspect = onInspectErc20
                    )
                }
                2 -> item {
                    UnitsHashAndChecksumToolCard(context = context)
                }
                3 -> item {
                    Eip191SignerAndRecoverToolCard(
                        context = context,
                        defaultWallet = uiState.chain.activeWalletAddress,
                        hasLoadedSigner = uiState.chain.nativeWalletSession.hasPrivateKey,
                        toolsState = toolsState,
                        onSignMessage = onSignCustomMessageEip191,
                        onRecoverSigner = onRecoverEip191Signer
                    )
                }
                4 -> item {
                    BaseBlockAndGasExplorerCard(
                        context = context,
                        toolsState = toolsState,
                        onFetchBlock = onFetchLatestBlock
                    )
                }
            }
        }
    }
}

@Composable
private fun AbiEncoderAndEthCallToolCard(
    context: Context,
    defaultWallet: String,
    toolsState: com.example.ui.Web3ToolsUiState,
    onEncodeOnly: (signature: String, argsCsv: String) -> Unit,
    onRunEthCall: (
        contractAddress: String,
        signature: String,
        argsCsv: String,
        rawHexOverride: String,
        useRawHex: Boolean,
        returnTypeHint: String
    ) -> Unit
) {
    var contractInput by rememberSaveable {
        mutableStateOf(BaseTokenCatalog.PRESETS.first().contractAddress)
    }
    var signatureInput by rememberSaveable { mutableStateOf("balanceOf(address)") }
    var argsInput by rememberSaveable(defaultWallet) { mutableStateOf(defaultWallet) }
    var rawHexInput by rememberSaveable { mutableStateOf("0x") }
    var useRawHex by rememberSaveable { mutableStateOf(false) }
    var returnHint by rememberSaveable { mutableStateOf("uint256") }

    TerminalCard(highlightBorder = true) {
        SectionHeader(
            title = "ABI CALLDATA & ETH_CALL SIMULATOR",
            subtitle = "Encode Solidity ABI calls and execute live read-only eth_call + eth_estimateGas on Base 8453",
            trailing = {
                Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = signatureInput == "balanceOf(address)" && !useRawHex,
                onClick = {
                    useRawHex = false
                    contractInput = BaseTokenCatalog.PRESETS.first().contractAddress
                    signatureInput = "balanceOf(address)"
                    argsInput = defaultWallet
                    returnHint = "uint256"
                },
                label = { Text("USDC balanceOf") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = signatureInput == "totalSupply()" && !useRawHex,
                onClick = {
                    useRawHex = false
                    signatureInput = "totalSupply()"
                    argsInput = ""
                    returnHint = "uint256"
                },
                label = { Text("totalSupply()") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = signatureInput == "symbol()" && !useRawHex,
                onClick = {
                    useRawHex = false
                    signatureInput = "symbol()"
                    argsInput = ""
                    returnHint = "string"
                },
                label = { Text("symbol()") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = contractInput.equals(AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS, ignoreCase = true),
                onClick = {
                    useRawHex = false
                    contractInput = AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS
                    signatureInput = "getNonce(address,uint192)"
                    argsInput = "$defaultWallet,0"
                    returnHint = "uint256"
                },
                label = { Text("EntryPoint getNonce") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = contractInput,
            onValueChange = { contractInput = it },
            label = { Text("Target Base Contract Address (0x...)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("web3_abi_contract_input")
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = useRawHex,
                onCheckedChange = { useRawHex = it },
                modifier = Modifier.testTag("web3_abi_raw_toggle")
            )
            Text(
                text = "Send raw hex calldata instead of function signature",
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (!useRawHex) {
            OutlinedTextField(
                value = signatureInput,
                onValueChange = { signatureInput = it },
                label = { Text("Function Signature (e.g. balanceOf(address))") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web3_abi_signature_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = argsInput,
                onValueChange = { argsInput = it },
                label = { Text("Comma-Separated Arguments") },
                placeholder = { Text("0x..., 1000") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web3_abi_args_input")
            )
        } else {
            OutlinedTextField(
                value = rawHexInput,
                onValueChange = { rawHexInput = it },
                label = { Text("Raw Calldata Hex (0x...)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web3_abi_raw_hex_input")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Decode as:", style = MaterialTheme.typography.labelSmall)
            listOf("auto", "uint256", "string", "address", "bool").forEach { hint ->
                FilterChip(
                    selected = returnHint == hint,
                    onClick = { returnHint = hint },
                    label = { Text(hint) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onEncodeOnly(signatureInput, argsInput) },
                enabled = !useRawHex,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_encode_abi_only")
            ) {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("ENCODE ABI")
            }

            Button(
                onClick = {
                    onRunEthCall(
                        contractInput,
                        signatureInput,
                        argsInput,
                        rawHexInput,
                        useRawHex,
                        returnHint
                    )
                },
                enabled = !toolsState.isRunningEthCall,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_execute_eth_call")
            ) {
                if (toolsState.isRunningEthCall) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("RUN ETH_CALL", fontWeight = FontWeight.Bold)
            }
        }

        toolsState.encodedPayload?.let { payload ->
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "4-Byte Selector: ${payload.selectorHex} (${payload.signature})",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { copyToClipboard(context, "ABI Calldata", payload.calldataHex) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy calldata",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Text(
                text = payload.calldataHex,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        toolsState.ethCallDecoded?.let { decoded ->
            Spacer(modifier = Modifier.height(12.dp))
            TerminalCard {
                Text(
                    text = "LIVE BASE 8453 ETH_CALL RESULT",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Decoded: $decoded",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                toolsState.ethCallGasEstimate?.let { gas ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Estimated Gas: $gas units",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                toolsState.ethCallRawHex?.let { raw ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Raw Return Hex: $raw",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                toolsState.ethCallEndpoint?.let { rpc ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "RPC Endpoint: $rpc",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        toolsState.ethCallError?.let { err ->
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("web3_abi_error_text")
            )
        }
    }
}

@Composable
private fun Erc20InspectorToolCard(
    context: Context,
    defaultHolder: String,
    toolsState: com.example.ui.Web3ToolsUiState,
    onInspect: (contractAddress: String, holderAddress: String) -> Unit
) {
    var tokenContractInput by rememberSaveable {
        mutableStateOf(BaseTokenCatalog.PRESETS.first().contractAddress)
    }
    var holderInput by rememberSaveable(defaultHolder) { mutableStateOf(defaultWalletOrFounder(defaultHolder)) }

    TerminalCard(highlightBorder = true) {
        SectionHeader(
            title = "ERC-20 LIVE TOKEN INSPECTOR",
            subtitle = "Read name, symbol, decimals, totalSupply, and holder balance directly from Base Mainnet",
            trailing = {
                Icon(
                    imageVector = Icons.Filled.Token,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BaseTokenCatalog.PRESETS.take(3).forEach { preset ->
                FilterChip(
                    selected = tokenContractInput.equals(preset.contractAddress, ignoreCase = true),
                    onClick = { tokenContractInput = preset.contractAddress },
                    label = { Text("${preset.symbol} (Base)") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = tokenContractInput,
            onValueChange = { tokenContractInput = it },
            label = { Text("ERC-20 Token Contract Address") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("web3_erc20_contract_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = holderInput,
            onValueChange = { holderInput = it },
            label = { Text("Holder Wallet Address") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("web3_erc20_holder_input")
        )

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = { onInspect(tokenContractInput, holderInput) },
            enabled = !toolsState.isInspectingErc20,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("btn_inspect_erc20")
        ) {
            if (toolsState.isInspectingErc20) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("QUERYING BASE 8453...")
            } else {
                Text("INSPECT TOKEN ON BASE 8453", fontWeight = FontWeight.Bold)
            }
        }

        toolsState.erc20Snapshot?.let { snap ->
            Spacer(modifier = Modifier.height(14.dp))
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${snap.name} (${snap.symbol})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusPill(label = "${snap.decimals} DEC", tone = StatusTone.VOLT)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        label = "Holder Balance",
                        value = "${snap.formattedHolderBalance} ${snap.symbol}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Total Supply",
                        value = snap.formattedTotalSupply,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "RPC: ${snap.endpointUsed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            copyToClipboard(
                                context,
                                "ERC-20 Balance",
                                "${snap.name} (${snap.symbol}) balance for ${snap.holderAddress}: ${snap.formattedHolderBalance}"
                            )
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy token report",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        toolsState.erc20Error?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun UnitsHashAndChecksumToolCard(context: Context) {
    var amountInput by rememberSaveable { mutableStateOf("0.05") }
    var sourceUnit by rememberSaveable { mutableStateOf(Web3Unit.ETH) }
    val unitConversion = remember(amountInput, sourceUnit) {
        UnitAndChecksumTool.convertUnits(amountInput, sourceUnit)
    }

    var hashInput by rememberSaveable { mutableStateOf("transfer(address,uint256)") }
    val keccakHash = remember(hashInput) { UnitAndChecksumTool.keccak256Text(hashInput) }
    val fourByteSelector = remember(keccakHash) { "0x" + keccakHash.removePrefix("0x").take(8) }

    var addressInput by rememberSaveable { mutableStateOf(AnikaConstants.FOUNDER_WALLET_ADDRESS.lowercase()) }
    val checksumRes = remember(addressInput) { UnitAndChecksumTool.toEip55Checksum(addressInput) }
    val isExactEip55 = remember(addressInput) { UnitAndChecksumTool.isValidEip55Checksum(addressInput) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TerminalCard(highlightBorder = true) {
            SectionHeader(
                title = "WEI / GWEI / ETH CONVERTER",
                subtitle = "Exact BigDecimal EVM unit conversion",
                trailing = {
                    Icon(Icons.Filled.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = amountInput,
                onValueChange = { amountInput = it },
                label = { Text("Numeric Amount") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web3_unit_amount_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Web3Unit.entries.forEach { unit ->
                    FilterChip(
                        selected = sourceUnit == unit,
                        onClick = { sourceUnit = unit },
                        label = { Text(unit.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            unitConversion.fold(
                onSuccess = { conv ->
                    Text(
                        text = "ETH: ${conv.eth}\nGwei: ${conv.gwei}\nWei: ${conv.wei}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                onFailure = { err ->
                    Text(
                        text = err.message ?: "Invalid amount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            )
        }

        TerminalCard {
            SectionHeader(
                title = "KECCAK-256 & 4-BYTE SELECTOR",
                subtitle = "Compute Ethereum Keccak-256 hashes & Solidity ABI function selectors"
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = hashInput,
                onValueChange = { hashInput = it },
                label = { Text("UTF-8 Text or Solidity Signature") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web3_keccak_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "4-Byte Selector: $fourByteSelector",
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Keccak-256: $keccakHash",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { copyToClipboard(context, "Keccak-256 Hash", keccakHash) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy Keccak-256",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        TerminalCard {
            SectionHeader(
                title = "EIP-55 CHECKSUM VALIDATOR",
                subtitle = "Validate mixed-case checksum or normalize any EVM address"
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = addressInput,
                onValueChange = { addressInput = it },
                label = { Text("EVM Address (0x...)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web3_eip55_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            checksumRes.fold(
                onSuccess = { checksummed ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(
                                label = if (isExactEip55) "EIP-55 CHECKSUM VALID" else "NON-CHECKSUMMED CASE",
                                tone = if (isExactEip55) StatusTone.SUCCESS else StatusTone.WARNING
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Canonical EIP-55: $checksummed",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { copyToClipboard(context, "EIP-55 Address", checksummed) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy EIP-55 address",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                onFailure = { err ->
                    Text(
                        text = err.message ?: "Invalid EVM address",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            )
        }
    }
}

@Composable
private fun Eip191SignerAndRecoverToolCard(
    context: Context,
    defaultWallet: String,
    hasLoadedSigner: Boolean,
    toolsState: com.example.ui.Web3ToolsUiState,
    onSignMessage: (message: String) -> Unit,
    onRecoverSigner: (message: String, signatureHex: String, expectedAddress: String) -> Unit
) {
    var messageInput by rememberSaveable {
        mutableStateOf("Anika Nexus Authorization: Garcia Holdings LLC · Base Mainnet 8453")
    }
    var signatureInput by rememberSaveable(toolsState.eip191ToolResult?.signatureHex) {
        mutableStateOf(toolsState.eip191ToolResult?.signatureHex.orEmpty())
    }
    var expectedAddressInput by rememberSaveable(defaultWallet) { mutableStateOf(defaultWallet) }

    TerminalCard(highlightBorder = true) {
        SectionHeader(
            title = "EIP-191 SIGNER & ECRECOVER",
            subtitle = "Sign personal_sign payloads or cryptographically recover the signer address from any 65-byte signature",
            trailing = {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        StatusPill(
            label = if (hasLoadedSigner) "LOCAL KEY SIGNER LOADED" else "READ-ONLY / ECRECOVER READY",
            tone = if (hasLoadedSigner) StatusTone.SUCCESS else StatusTone.NEUTRAL
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = messageInput,
            onValueChange = { messageInput = it },
            label = { Text("Plaintext Message to Sign / Verify") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("web3_eip191_message_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = signatureInput,
            onValueChange = { signatureInput = it },
            label = { Text("65-Byte EIP-191 Signature (0x...)") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("web3_eip191_sig_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = expectedAddressInput,
            onValueChange = { expectedAddressInput = it },
            label = { Text("Expected Signer Address (Optional Match Check)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("web3_eip191_expected_input")
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onSignMessage(messageInput) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_eip191_sign_message")
            ) {
                Text("SIGN WITH WALLET", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { onRecoverSigner(messageInput, signatureInput, expectedAddressInput) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_eip191_recover_signer")
            ) {
                Text("RECOVER SIGNER")
            }
        }

        toolsState.eip191ToolResult?.let { res ->
            Spacer(modifier = Modifier.height(12.dp))
            TerminalCard {
                Text(
                    text = "RECOVERED EIP-55 SIGNER",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = res.signerAddress,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                res.matchesExpected?.let { matches ->
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPill(
                        label = if (matches) "MATCHES EXPECTED ADDRESS" else "DOES NOT MATCH EXPECTED",
                        tone = if (matches) StatusTone.SUCCESS else StatusTone.ERROR
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sig: ${res.signatureHex.take(24)}...${res.signatureHex.takeLast(10)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { copyToClipboard(context, "EIP-191 Signature", res.signatureHex) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy EIP-191 signature",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        toolsState.eip191ToolError?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun BaseBlockAndGasExplorerCard(
    context: Context,
    toolsState: com.example.ui.Web3ToolsUiState,
    onFetchBlock: () -> Unit
) {
    TerminalCard(highlightBorder = true) {
        SectionHeader(
            title = "BASE L2 BLOCK & GAS EXPLORER",
            subtitle = "Fetch live Base Mainnet (8453) latest block header, baseFeePerGas, and sequencer tx count",
            trailing = {
                Icon(Icons.Filled.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onFetchBlock,
            enabled = !toolsState.isFetchingBlock,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("btn_fetch_latest_base_block")
        ) {
            if (toolsState.isFetchingBlock) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("FETCH LATEST BASE BLOCK & GAS", fontWeight = FontWeight.Bold)
        }

        toolsState.latestBlockSummary?.let { blk ->
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Latest Block",
                    value = "#${blk.blockNumber}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Live Gas Price",
                    value = "${blk.liveGasPriceGwei.stripTrailingZeros().toPlainString()} Gwei",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Base Fee",
                    value = blk.baseFeeGwei?.let { "${it.stripTrailingZeros().toPlainString()} Gwei" } ?: "N/A",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Transactions",
                    value = "${blk.transactionCount} txs",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            val timeFormatted = SimpleDateFormat("MMM dd HH:mm:ss z", Locale.US)
                .format(Date(blk.timestampSeconds * 1000L))
            val gasUtilPct = if (blk.gasLimit > 0) (blk.gasUsed.toDouble() / blk.gasLimit * 100.0) else 0.0
            Text(
                text = "Block Time: $timeFormatted\nGas Used: ${blk.gasUsed} / ${blk.gasLimit} (${String.format(Locale.US, "%.1f", gasUtilPct)}%)\nHash: ${blk.blockHash}\nRPC: ${blk.endpointUsed}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = { copyToClipboard(context, "Base Block Hash", blk.blockHash) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("COPY BLOCK HASH")
            }
        }

        toolsState.blockError?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

private fun defaultWalletOrFounder(addr: String): String =
    addr.trim().ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
}
