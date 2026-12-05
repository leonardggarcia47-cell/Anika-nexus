package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.domain.AnikaOperationalToolsEngine
import com.example.domain.SplitAgreementEngine
import com.example.domain.SplitTier
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatUsd

@Composable
fun AnikaToolsScreen(
    uiState: AnikaUiState,
    onNavigateBack: () -> Unit,
    onGenerateIpProofFromText: (label: String, text: String) -> Unit,
    onGenerateIpProofFromUri: (uri: Uri) -> Unit,
    onInspectContractBytecode: (address: String) -> Unit,
    onRunBatchBaseAudit: (rawBatchText: String) -> Unit
) {
    val context = LocalContext.current
    val opsState = uiState.chain.opsTools
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val tabs = listOf(
        "Settlement",
        "IP File Proof",
        "Bytecode & URI",
        "Batch Audit"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("anika_tools_screen")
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
                    .testTag("btn_anika_tools_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.anika_tools_back_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.anika_tools_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.anika_tools_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(label = "TOOLS", tone = StatusTone.VOLT)
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 12.dp,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("anika_tool_tab_$idx"),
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
            when (selectedTab) {
                0 -> item {
                    RoyaltySettlementToolCard(
                        context = context,
                        initialTier = uiState.chain.selectedSplitTier
                    )
                }
                1 -> item {
                    IpFileProofToolCard(
                        context = context,
                        opsState = opsState,
                        onGenerateFromText = onGenerateIpProofFromText,
                        onGenerateFromUri = onGenerateIpProofFromUri
                    )
                }
                2 -> item {
                    BytecodeAndEip681InspectorCard(
                        context = context,
                        opsState = opsState,
                        onInspectBytecode = onInspectContractBytecode
                    )
                }
                3 -> item {
                    BatchBaseAuditToolCard(
                        opsState = opsState,
                        defaultWallet = uiState.chain.activeWalletAddress,
                        onRunBatchAudit = onRunBatchBaseAudit
                    )
                }
            }
        }
    }
}

@Composable
private fun RoyaltySettlementToolCard(
    context: Context,
    initialTier: SplitTier
) {
    var grossInput by rememberSaveable { mutableStateOf("1000.00") }
    var feePctInput by rememberSaveable { mutableStateOf("0") }
    var selectedTierId by rememberSaveable(initialTier.id) { mutableStateOf(initialTier.id) }

    val activeTier = SplitAgreementEngine.ALL_TIERS.find { it.id == selectedTierId }
        ?: SplitAgreementEngine.TIER_GOOGLE_NEXUS

    val result = remember(grossInput, feePctInput, activeTier) {
        val gross = grossInput.toDoubleOrNull()
        val fee = feePctInput.toDoubleOrNull() ?: 0.0
        if (gross == null) {
            Result.failure(IllegalArgumentException("Enter a valid USD gross revenue amount."))
        } else {
            AnikaOperationalToolsEngine.calculateRoyaltySettlement(gross, fee, activeTier)
        }
    }

    TerminalCard(highlightBorder = true) {
        SectionHeader(
            title = "ROYALTY WATERFALL SETTLEMENT",
            subtitle = "Calculate distributor deductions, partner payouts, and generate Cash App / PayPal / Venmo links",
            trailing = {
                Icon(Icons.Filled.AttachMoney, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SplitAgreementEngine.ALL_TIERS.forEach { tier ->
                FilterChip(
                    selected = selectedTierId == tier.id,
                    onClick = { selectedTierId = tier.id },
                    label = { Text(tier.shortLabel) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = grossInput,
                onValueChange = { grossInput = it },
                label = { Text("Gross Revenue (USD)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1.4f)
                    .testTag("tools_settlement_gross_input")
            )
            OutlinedTextField(
                value = feePctInput,
                onValueChange = { feePctInput = it },
                label = { Text("Dist. Fee %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("tools_settlement_fee_input")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        result.fold(
            onSuccess = { out ->
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Net Pool",
                            value = formatUsd(out.netDistributableUsd),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Leonard (${AnikaConstants.PAYMENT_TAG})",
                            value = formatUsd(out.leonardPayoutUsd),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Anika Inc.",
                            value = formatUsd(out.anikaPayoutUsd),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Google Platform",
                            value = formatUsd(out.googlePlatformPayoutUsd),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(out.cashAppPayUrl)))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_settlement_cashapp")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cash App")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(out.paypalPayUrl)))
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("PayPal")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(out.venmoPayUrl)))
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Venmo")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { copyToOpsClipboard(context, "Settlement Statement", out.statementSummary) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COPY SETTLEMENT STATEMENT")
                    }
                }
            },
            onFailure = { err ->
                Text(
                    text = err.message ?: "Invalid settlement values",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        )
    }
}

@Composable
private fun IpFileProofToolCard(
    context: Context,
    opsState: com.example.ui.OperationalToolsUiState,
    onGenerateFromText: (label: String, text: String) -> Unit,
    onGenerateFromUri: (uri: Uri) -> Unit
) {
    var docLabelInput by rememberSaveable { mutableStateOf("Anika Master Rights Agreement (ISRC ${AnikaConstants.ISRC_CODE})") }
    var docTextInput by rememberSaveable {
        mutableStateOf("44-Track Suno Catalog · Garcia Holdings LLC · ${AnikaConstants.PAYMENT_TAG} · Base Mainnet ${AnikaConstants.GARCIA_CONTRACT_ADDRESS}")
    }

    // Zero-permission Android document picker (Google Play compliant)
    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onGenerateFromUri(uri)
        }
    }

    TerminalCard(highlightBorder = true) {
        SectionHeader(
            title = "SHA-256 IP PROOF & FILE FINGERPRINT",
            subtitle = "Generate SHA-256, SHA-512, and Keccak-256 cryptographic proof certificates from any document or audio master",
            trailing = {
                Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { docPickerLauncher.launch(arrayOf("*/*")) },
            enabled = !opsState.isHashingFile,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("btn_pick_file_for_ip_proof")
        ) {
            if (opsState.isHashingFile) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("HASHING FILE...")
            } else {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("PICK FILE / AUDIO MASTER FOR PROOF", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = docLabelInput,
            onValueChange = { docLabelInput = it },
            label = { Text("IP Artifact Label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = docTextInput,
            onValueChange = { docTextInput = it },
            label = { Text("Or Hash Contract / Lyrics / Metadata Text") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_ip_proof_text_input")
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = { onGenerateFromText(docLabelInput, docTextInput) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("btn_generate_text_ip_proof")
        ) {
            Text("GENERATE TEXT PROOF CERTIFICATE")
        }

        opsState.ipProofCertificate?.let { cert ->
            Spacer(modifier = Modifier.height(12.dp))
            TerminalCard {
                Text(
                    text = "IP PROOF: ${cert.sourceLabel} (${cert.byteSize} bytes)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SHA-256: ${cert.sha256Hex}\nKeccak-256: ${cert.keccak256Hex}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { copyToOpsClipboard(context, "IP Proof JSON", cert.certificateJson) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("COPY JSON PROOF CERTIFICATE")
                }
            }
        }

        opsState.ipProofError?.let { err ->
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
private fun BytecodeAndEip681InspectorCard(
    context: Context,
    opsState: com.example.ui.OperationalToolsUiState,
    onInspectBytecode: (address: String) -> Unit
) {
    var contractAddrInput by rememberSaveable { mutableStateOf(AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    var eip681Input by rememberSaveable {
        mutableStateOf(
            "ethereum:${AnikaConstants.GARCIA_CONTRACT_ADDRESS}@8453?value=0&data=${AnikaConstants.PROTOCOL_BROADCAST_CALLDATA}"
        )
    }
    val parsedUri = remember(eip681Input) {
        AnikaOperationalToolsEngine.parseEip681OrDeepLinkUri(eip681Input)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TerminalCard(highlightBorder = true) {
            SectionHeader(
                title = "EVM BYTECODE SECURITY SCANNER",
                subtitle = "Inspect deployed Base Mainnet bytecode size, EIP-1967 proxy slots, DELEGATECALL & CREATE2 opcodes",
                trailing = {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
                    selected = contractAddrInput.equals(AnikaConstants.GARCIA_CONTRACT_ADDRESS, ignoreCase = true),
                    onClick = { contractAddrInput = AnikaConstants.GARCIA_CONTRACT_ADDRESS },
                    label = { Text("Garcia Contract") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = contractAddrInput.equals(AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS, ignoreCase = true),
                    onClick = { contractAddrInput = AnikaConstants.ENTRYPOINT_CONTRACT_ADDRESS },
                    label = { Text("EntryPoint v0.6.0") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = contractAddrInput,
                onValueChange = { contractAddrInput = it },
                label = { Text("Base Contract Address (0x...)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_bytecode_address_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { onInspectBytecode(contractAddrInput) },
                enabled = !opsState.isAnalyzingBytecode,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_scan_bytecode")
            ) {
                if (opsState.isAnalyzingBytecode) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SCANNING BYTECODE...")
                } else {
                    Text("SCAN BASE CONTRACT BYTECODE", fontWeight = FontWeight.Bold)
                }
            }

            opsState.bytecodeReport?.let { rep ->
                Spacer(modifier = Modifier.height(12.dp))
                TerminalCard {
                    StatusPill(
                        label = if (rep.isContract) "${rep.byteLength} BYTES DEPLOYED" else "EOA / EMPTY",
                        tone = if (rep.isContract) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Code Hash: ${rep.bytecodeHash}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    rep.summaryFlags.forEach { flag ->
                        Text(
                            text = "• $flag",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            opsState.bytecodeError?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        TerminalCard {
            SectionHeader(
                title = "EIP-681 PAYMENT URI DECODER",
                subtitle = "Parse and verify ethereum: payment/contract URIs before wallet signing"
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = eip681Input,
                onValueChange = { eip681Input = it },
                label = { Text("EIP-681 URI (ethereum:0x...@8453?...)") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tools_eip681_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusPill(
                label = if (parsedUri.isValid) "VALID EIP-681 URI" else "INVALID URI",
                tone = if (parsedUri.isValid) StatusTone.SUCCESS else StatusTone.ERROR
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = buildString {
                    appendLine(parsedUri.validationNote)
                    if (parsedUri.targetAddress.isNotBlank()) appendLine("Target: ${parsedUri.targetAddress}")
                    appendLine("Chain ID: ${parsedUri.chainId}")
                    parsedUri.valueEth?.let { appendLine("Value: $it ETH (${parsedUri.valueWei} Wei)") }
                    parsedUri.functionSelector?.let { appendLine("4-Byte Selector: $it") }
                    parsedUri.calldataHex?.let { append("Calldata: $it") }
                },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (parsedUri.isValid) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { copyToOpsClipboard(context, "Parsed EIP-681 Target", parsedUri.targetAddress) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("COPY TARGET ADDRESS")
                }
            }
        }
    }
}

@Composable
private fun BatchBaseAuditToolCard(
    opsState: com.example.ui.OperationalToolsUiState,
    defaultWallet: String,
    onRunBatchAudit: (rawBatchText: String) -> Unit
) {
    var batchInput by rememberSaveable(defaultWallet) {
        mutableStateOf(
            listOf(
                defaultWallet.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS },
                AnikaConstants.GARCIA_CONTRACT_ADDRESS,
                AnikaConstants.PROTOCOL_REF_TX_HASH
            ).joinToString("\n")
        )
    }

    TerminalCard(highlightBorder = true) {
        SectionHeader(
            title = "BATCH BASE 8453 AUDITOR",
            subtitle = "Audit multiple EVM wallets, contracts, and Base tx hashes in a single pass",
            trailing = {
                Icon(Icons.Filled.Checklist, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = batchInput,
            onValueChange = { batchInput = it },
            label = { Text("Addresses & Tx Hashes (one per line or comma-separated)") },
            minLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tools_batch_audit_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = { onRunBatchAudit(batchInput) },
            enabled = !opsState.isRunningBatchAudit,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("btn_run_batch_audit")
        ) {
            if (opsState.isRunningBatchAudit) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("AUDITING BASE MAINNET...")
            } else {
                Text("RUN BATCH BASE AUDIT", fontWeight = FontWeight.Bold)
            }
        }

        opsState.batchAuditError?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (opsState.batchAuditItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            opsState.batchAuditItems.forEach { item ->
                TerminalCard(modifier = Modifier.padding(bottom = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            label = item.kind,
                            tone = if (item.isValidFormat) StatusTone.SUCCESS else StatusTone.ERROR
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.normalizedId,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.statusDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun copyToOpsClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
}
