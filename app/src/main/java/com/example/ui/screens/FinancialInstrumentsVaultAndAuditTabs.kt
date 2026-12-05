package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.domain.AnikaConstants
import com.example.domain.BaseSettlementContracts
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.InstrumentLifecycleState
import com.example.domain.UniversalVaultType
import com.example.domain.WithdrawalDestinationType
import com.example.ui.FinancialInstrumentsUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PendingAmber
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalVaultsAndWithdrawalsTab(
    state: FinancialInstrumentsUiState,
    onRecordDeposit: (UniversalVaultType, String, String, String, String) -> Unit,
    onSimulateWithdrawal: (String, UniversalVaultType, WithdrawalDestinationType, UniversalVaultType?, String, String, String, String, Boolean) -> Unit,
    onSubmitWithdrawal: (String, UniversalVaultType, WithdrawalDestinationType, UniversalVaultType?, String, String, String, String, String, Boolean) -> Unit,
    onDecideWithdrawal: (String, Boolean, String, String) -> Unit,
    onConfirmReceipt: (String, String, Long) -> Unit
) {
    // Deposit form state
    var depositVaultName by rememberSaveable { mutableStateOf(UniversalVaultType.SETTLEMENT_VAULT.name) }
    var depositBucket by rememberSaveable { mutableStateOf("AVAILABLE") }
    var depositAmount by rememberSaveable { mutableStateOf("") }
    var depositReceipt by rememberSaveable { mutableStateOf("") }
    var depositMemo by rememberSaveable { mutableStateOf("") }

    // Withdrawal form state
    var operatorId by rememberSaveable { mutableStateOf("Leonard Garcia") }
    var srcVaultName by rememberSaveable { mutableStateOf(UniversalVaultType.SETTLEMENT_VAULT.name) }
    var destTypeName by rememberSaveable { mutableStateOf(WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER.name) }
    var destVaultName by rememberSaveable { mutableStateOf(UniversalVaultType.DIGITAL_ASSET_VAULT.name) }
    var destAddress by rememberSaveable { mutableStateOf("") }
    var withdrawAmount by rememberSaveable { mutableStateOf("") }
    var linkedInstId by rememberSaveable { mutableStateOf("") }
    var useTestnet by rememberSaveable { mutableStateOf(true) }
    var nonce by rememberSaveable { mutableStateOf("WDR-${UUID.randomUUID().toString().take(8).uppercase()}") }

    val depositVault = UniversalVaultType.fromString(depositVaultName)
    val srcVault = UniversalVaultType.fromString(srcVaultName)
    val destType = WithdrawalDestinationType.fromString(destTypeName)
    val destVault = if (destType == WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER) {
        UniversalVaultType.fromString(destVaultName)
    } else null
    val liquidVaults = listOf(UniversalVaultType.SETTLEMENT_VAULT, UniversalVaultType.DIGITAL_ASSET_VAULT)

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_vaults_withdrawals"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NineBucketAccountingBar(snapshot = state.balances)
        }
        item {
            SectionHeader(
                title = "UNIVERSAL VAULT NETWORK",
                subtitle = "4 segregated vaults · zero-balance defaults · no fabricated funds"
            )
            Spacer(modifier = Modifier.height(6.dp))
            VaultNetworkTopologyGrid(
                vaults = state.vaults,
                activeInstrumentCount = state.balances.activeInstrumentCount
            )
        }
        item {
            TerminalCard {
                Text("RECORD VERIFIED LIQUID DEPOSIT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Operator-recorded with mandatory receipt reference (live bank ACH/wire rail is PLANNED).",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispLabel
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    liquidVaults.forEach { v ->
                        FilterChip(
                            selected = depositVault == v,
                            onClick = { depositVaultName = v.name },
                            label = { Text(v.displayName) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_dep_vault_${v.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("AVAILABLE", "PENDING", "RESTRICTED").forEach { b ->
                        FilterChip(
                            selected = depositBucket == b,
                            onClick = { depositBucket = b },
                            label = { Text(b) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_dep_bucket_${b.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = depositAmount,
                        onValueChange = { depositAmount = it },
                        label = { Text("Amount ($) *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_dep_amount")
                    )
                    OutlinedTextField(
                        value = depositReceipt,
                        onValueChange = { depositReceipt = it },
                        label = { Text("Receipt / Tx Ref *") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f).testTag("input_dep_receipt")
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = depositMemo,
                    onValueChange = { depositMemo = it },
                    label = { Text("Memo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_dep_memo")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    enabled = !state.isBusy,
                    onClick = { onRecordDeposit(depositVault, depositBucket, depositAmount, depositReceipt, depositMemo) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_record_deposit")
                ) {
                    Icon(Icons.Filled.Savings, contentDescription = "Record verified deposit", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Post Verified Deposit")
                }
            }
        }
        item {
            TerminalCard(highlightBorder = state.lastPreflight?.eligible == true) {
                Text("8-GATE WITHDRAWAL & TRANSFER ENGINE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Reserves available -> pending atomically. External Base payouts generate 0xa9059cbb calldata & stay unconfirmed until receipt tx hash.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispLabel
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = operatorId,
                    onValueChange = { operatorId = it },
                    label = { Text("Operator Identity *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_wdr_operator")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("Source Vault", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    UniversalVaultType.entries.forEach { v ->
                        FilterChip(
                            selected = srcVault == v,
                            onClick = { srcVaultName = v.name },
                            label = { Text(v.displayName) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_wdr_src_${v.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text("Destination Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WithdrawalDestinationType.entries.forEach { dt ->
                        FilterChip(
                            selected = destType == dt,
                            onClick = { destTypeName = dt.name },
                            label = { Text(dt.label) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_wdr_dest_${dt.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (destType == WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        liquidVaults.forEach { v ->
                            FilterChip(
                                selected = destVaultName == v.name,
                                onClick = { destVaultName = v.name },
                                label = { Text("To: ${v.displayName}") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("chip_wdr_tovault_${v.name.lowercase()}")
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = destAddress,
                        onValueChange = { destAddress = it },
                        label = { Text(if (destType.requiresEvmAddress) "Base EVM Address (0x + 40 hex) *" else "Beneficiary Reference *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_wdr_dest_addr")
                    )
                    if (destType == WithdrawalDestinationType.BASE_USDC_EXTERNAL) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = useTestnet,
                                onClick = { useTestnet = true },
                                label = { Text("Base Sepolia (84532)") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("chip_wdr_sepolia")
                            )
                            FilterChip(
                                selected = !useTestnet,
                                onClick = { useTestnet = false },
                                label = { Text("Base Mainnet (8453)") },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("chip_wdr_mainnet")
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = withdrawAmount,
                        onValueChange = { withdrawAmount = it },
                        label = { Text("Amount ($) *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_wdr_amount")
                    )
                    OutlinedTextField(
                        value = linkedInstId,
                        onValueChange = { linkedInstId = it },
                        label = { Text("Linked Inst ID (opt)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_wdr_inst_id")
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = nonce,
                        onValueChange = { nonce = it },
                        label = { Text("Unique Replay Nonce *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("input_wdr_nonce")
                    )
                    IconButton(
                        onClick = { nonce = "WDR-${UUID.randomUUID().toString().take(8).uppercase()}" },
                        modifier = Modifier.size(48.dp).testTag("btn_regen_nonce")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Generate new replay nonce")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            onSimulateWithdrawal(operatorId, srcVault, destType, destVault, destAddress, withdrawAmount, nonce, linkedInstId, useTestnet)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_simulate_withdrawal")
                    ) { Text("Simulate 8 Gates") }
                    Button(
                        enabled = !state.isBusy,
                        onClick = {
                            val asset = when (destType) {
                                WithdrawalDestinationType.BASE_USDC_EXTERNAL -> "USDC"
                                WithdrawalDestinationType.BASE_ETH_EXTERNAL -> "ETH"
                                else -> if (srcVault == UniversalVaultType.DIGITAL_ASSET_VAULT) "USDC" else "USD"
                            }
                            onSubmitWithdrawal(operatorId, srcVault, destType, destVault, destAddress, asset, withdrawAmount, nonce, linkedInstId, useTestnet)
                            nonce = "WDR-${UUID.randomUUID().toString().take(8).uppercase()}"
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_submit_withdrawal")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Reserve withdrawal", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reserve & Queue")
                    }
                }
                state.lastPreflight?.let { pf ->
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = HairlineBorder)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = pf.simulationSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (pf.eligible) ConfirmedEmerald else AlertCrimson,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    pf.gates.forEach { g ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (g.passed) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                contentDescription = if (g.passed) "Gate passed" else "Gate blocked",
                                tint = if (g.passed) ConfirmedEmerald else AlertCrimson,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "G${g.gateNumber} ${g.name}: ${g.detail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispLabel
                            )
                        }
                    }
                }
            }
        }
        item {
            Text(
                text = "WITHDRAWAL APPROVAL & CONFIRMATION QUEUE (${state.withdrawals.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(state.withdrawals, key = { it.withdrawalId }) { req ->
            WithdrawalRequestCard(
                request = req,
                onDecide = { approve, approver, rationale -> onDecideWithdrawal(req.withdrawalId, approve, approver, rationale) },
                onConfirmReceipt = { ref ->
                    val chainId = if (useTestnet) BaseSettlementContracts.BASE_SEPOLIA_CHAIN_ID else BaseSettlementContracts.BASE_MAINNET_CHAIN_ID
                    onConfirmReceipt(req.withdrawalId, ref, chainId)
                }
            )
        }
        item {
            Text(
                text = "RECENT VAULT LEDGER POSTINGS (${state.postings.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(state.postings.take(20), key = { it.id }) { p ->
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${p.vaultType} · ${p.postingType}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${if (p.deltaCents >= 0) "+" else ""}${FinancialInstrumentEngine.formatUsdFromCents(p.deltaCents)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = if (p.deltaCents >= 0) ConfirmedEmerald else PendingAmber
                    )
                }
                Text("${p.balanceBucket} -> ${FinancialInstrumentEngine.formatUsdFromCents(p.resultingBalanceCents)} · ${p.memo}", style = MaterialTheme.typography.labelSmall, color = CrispLabel)
            }
        }
    }
}

@Composable
fun SettlementAndAuditTab(
    state: FinancialInstrumentsUiState,
    onRecordPayment: (String, String, String, UniversalVaultType?) -> Unit,
    onEscalateException: (String, InstrumentLifecycleState, String, String) -> Unit,
    onAttachBaseAnchor: (String, Long, String, String, String) -> Unit,
    onVerifyAuditChain: () -> Unit,
    onOpenBridgeJson: () -> Unit,
    onOpenExecutiveReport: () -> Unit
) {
    val selected = state.selectedInstrument
    var payAmount by rememberSaveable { mutableStateOf("") }
    var payReceipt by rememberSaveable { mutableStateOf("") }
    var creditVaultName by rememberSaveable { mutableStateOf(UniversalVaultType.SETTLEMENT_VAULT.name) }
    var disputeNote by rememberSaveable { mutableStateOf("") }
    var operatorName by rememberSaveable { mutableStateOf("Leonard Garcia") }
    var anchorContract by rememberSaveable { mutableStateOf(AnikaConstants.GARCIA_CONTRACT_ADDRESS) }
    var anchorTokenId by rememberSaveable { mutableStateOf("") }
    var anchorTxHash by rememberSaveable { mutableStateOf("") }
    var anchorTestnet by rememberSaveable { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("tab_settlement_audit"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "SERVICING, BASE ANCHOR & AUDIT",
                subtitle = "Actual/365 integer-cent servicing · SHA-256 hash-chained audit trail"
            )
        }
        if (selected != null) {
            item {
                val schedule = remember(selected) {
                    FinancialInstrumentEngine.calculateServicing(
                        principalCents = selected.principalCents,
                        paidPrincipalCents = selected.paidPrincipalCents,
                        interestRateBps = selected.interestRateBps,
                        issueDateMs = selected.issueDateMs,
                        maturityDateMs = selected.maturityDateMs
                    )
                }
                TerminalCard(highlightBorder = true) {
                    Text("SERVICING · ${selected.instrumentId} (${selected.title})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile("REMAINING", FinancialInstrumentEngine.formatUsdFromCents(schedule.remainingPrincipalCents), Modifier.weight(1f))
                        MetricTile("ACCRUED INT.", FinancialInstrumentEngine.formatUsdFromCents(schedule.accruedInterestCents), Modifier.weight(1f))
                        MetricTile("PAYOFF", FinancialInstrumentEngine.formatUsdFromCents(schedule.totalPayoffCents), Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Elapsed: ${schedule.daysElapsed}d · To maturity: ${schedule.daysToMaturity}d · Daily int: ${FinancialInstrumentEngine.formatUsdFromCents(schedule.dailyInterestCents)}${if (schedule.isPastDue) " · PAST DUE" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (schedule.isPastDue) AlertCrimson else CrispLabel,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = payAmount,
                            onValueChange = { payAmount = it },
                            label = { Text("Payment ($) *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("input_pay_amount")
                        )
                        OutlinedTextField(
                            value = payReceipt,
                            onValueChange = { payReceipt = it },
                            label = { Text("Receipt Ref *") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f).testTag("input_pay_receipt")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SETTLEMENT_VAULT" to "Settlement Vault", "DIGITAL_ASSET_VAULT" to "Digital Vault", "NONE" to "No Vault Credit").forEach { (key, label) ->
                            FilterChip(
                                selected = creditVaultName == key,
                                onClick = { creditVaultName = key },
                                label = { Text(label) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("chip_pay_credit_${key.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        enabled = !state.isBusy,
                        onClick = {
                            val targetVault = if (creditVaultName == "NONE") null else UniversalVaultType.fromString(creditVaultName)
                            onRecordPayment(selected.instrumentId, payAmount, payReceipt, targetVault)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_record_payment")
                    ) { Text("Record Verified Payment") }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = HairlineBorder)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Exception Escalation (creates CRITICAL muse_tasks entry)", style = MaterialTheme.typography.labelMedium, color = AlertCrimson, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = disputeNote,
                        onValueChange = { disputeNote = it },
                        label = { Text("Dispute / default reason (min 5 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_dispute_reason")
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onEscalateException(selected.instrumentId, InstrumentLifecycleState.DISPUTED, operatorName, disputeNote) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PendingAmber),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_mark_disputed")
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = "Mark disputed", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Dispute")
                        }
                        OutlinedButton(
                            onClick = { onEscalateException(selected.instrumentId, InstrumentLifecycleState.DEFAULTED, operatorName, disputeNote) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCrimson),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_mark_defaulted")
                        ) { Text("Default") }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = HairlineBorder)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Attach Base L2 On-Chain Record (Token ≠ Negotiable Instrument)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = anchorTestnet,
                            onClick = { anchorTestnet = true },
                            label = { Text("Sepolia 84532") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = !anchorTestnet,
                            onClick = { anchorTestnet = false },
                            label = { Text("Mainnet 8453") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    OutlinedTextField(
                        value = anchorContract,
                        onValueChange = { anchorContract = it },
                        label = { Text("Base Contract Address (0x…)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_anchor_contract")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = anchorTokenId,
                            onValueChange = { anchorTokenId = it },
                            label = { Text("Token ID (opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f).testTag("input_anchor_token")
                        )
                        OutlinedTextField(
                            value = anchorTxHash,
                            onValueChange = { anchorTxHash = it },
                            label = { Text("Tx Hash (opt 0x…)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f).testTag("input_anchor_tx")
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        enabled = !state.isBusy,
                        onClick = {
                            val cid = if (anchorTestnet) BaseSettlementContracts.BASE_SEPOLIA_CHAIN_ID else BaseSettlementContracts.BASE_MAINNET_CHAIN_ID
                            onAttachBaseAnchor(selected.instrumentId, cid, anchorContract, anchorTokenId, anchorTxHash)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_attach_base_anchor")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = "Link Base contract anchor", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Link Base Record")
                    }
                }
            }
        }
        item {
            TerminalCard {
                Text("BASE REFERENCES & CROSS-APP BRIDGE", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Primary Contract: ${AnikaConstants.GARCIA_CONTRACT_ADDRESS}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CrispLabel)
                Text("Mainnet USDC: ${BaseSettlementContracts.BASE_MAINNET_USDC}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CrispLabel)
                Text("Sepolia USDC: ${BaseSettlementContracts.BASE_SEPOLIA_USDC}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CrispLabel)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenBridgeJson,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_bridge_json")
                    ) {
                        Icon(Icons.Filled.Code, contentDescription = "Export cross-app bridge JSON", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("App 1/2 JSON")
                    }
                    OutlinedButton(
                        onClick = onOpenExecutiveReport,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_exec_report")
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = "Export executive report", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exec Dossier")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onVerifyAuditChain,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_verify_audit_chain")
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = "Verify SHA-256 audit chain", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when (state.auditChainVerified) {
                            true -> "Audit Chain Verified (${state.auditChainCount} entries)"
                            false -> "Audit Chain Mismatch Detected!"
                            null -> "Verify SHA-256 Audit Chain"
                        }
                    )
                }
            }
        }
        item {
            TerminalCard {
                Text("HONEST IMPLEMENTATION STATUS MATRIX", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                state.statusMatrix.forEach { item ->
                    val tone = when (item.status) {
                        "TESTED" -> StatusTone.SUCCESS
                        "IMPLEMENTED" -> StatusTone.VOLT
                        "SIMULATED" -> StatusTone.WARNING
                        else -> StatusTone.NEUTRAL
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${item.area} · ${item.capability}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(label = item.status, tone = tone)
                    }
                    Text(item.evidence, style = MaterialTheme.typography.labelSmall, color = CrispLabel)
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
        item {
            Text(
                text = "HASH-CHAINED AUDIT TRAIL (${state.auditLogs.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(state.auditLogs.take(25), key = { it.id }) { log ->
            TerminalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${log.action} · ${log.entityId}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(formatTimestamp(log.timestampMs), style = MaterialTheme.typography.labelSmall, color = CrispLabel)
                }
                Text(log.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                Text("SHA-256: ${log.auditDigest.take(20)}…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CrispLabel)
            }
        }
    }
}
