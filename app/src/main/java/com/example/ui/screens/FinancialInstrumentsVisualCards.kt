package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Token
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FinancialInstrumentEntity
import com.example.data.local.UniversalVaultAccountEntity
import com.example.data.local.WithdrawalRequestEntity
import com.example.domain.FinancialInstrumentEngine
import com.example.domain.InstrumentFamily
import com.example.domain.InstrumentLifecycleState
import com.example.domain.InstrumentMarketDivision
import com.example.domain.LegalClassification
import com.example.domain.NineBucketBalanceSnapshot
import com.example.domain.UniversalVaultType
import com.example.domain.WithdrawalDestinationType
import com.example.domain.WithdrawalStatus
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PendingAmber
import kotlin.math.max

/**
 * Custom Compose Canvas proportional bar visualizing the strict boundary between
 * withdrawable liquid funds and non-cash balances (pending, restricted, collateral, face value, paper IP).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NineBucketAccountingBar(
    snapshot: NineBucketBalanceSnapshot,
    modifier: Modifier = Modifier
) {
    val segments = remember(snapshot) {
        listOf(
            Triple("Withdrawable", max(0L, snapshot.withdrawableBalanceCents), ConfirmedEmerald),
            Triple("Pending/Restr.", max(0L, snapshot.pendingBalanceCents + snapshot.restrictedBalanceCents), PendingAmber),
            Triple("Collateral", max(0L, snapshot.pledgedCollateralCents), AlertCrimson),
            Triple("Face Value", max(0L, snapshot.instrumentFaceValueCents), ElectricVolt),
            Triple("Paper IP", max(0L, snapshot.paperAssetValuationCents), BrightSilver)
        )
    }
    val totalCents = segments.sumOf { it.second }
    val trackColor = MaterialTheme.colorScheme.secondaryContainer

    TerminalCard(
        modifier = modifier.testTag("nine_bucket_accounting_bar"),
        highlightBorder = snapshot.withdrawableBalanceCents > 0L
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "9-BUCKET SEGREGATED LEDGER",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            StatusPill(
                label = if (snapshot.reconciliationBalanced) "RECONCILED" else "CHECK LEDGER",
                tone = if (snapshot.reconciliationBalanced) StatusTone.SUCCESS else StatusTone.ERROR
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
        ) {
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            drawRoundRect(color = trackColor, size = size, cornerRadius = radius)
            if (totalCents > 0L) {
                var xOffset = 0f
                val gap = 2.dp.toPx()
                val active = segments.filter { it.second > 0L }
                val usableWidth = (size.width - gap * max(0, active.size - 1)).coerceAtLeast(0f)
                active.forEachIndexed { idx, (_, cents, color) ->
                    val fraction = cents.toFloat() / totalCents.toFloat()
                    val segW = if (idx == active.lastIndex) {
                        (size.width - xOffset).coerceAtLeast(0f)
                    } else {
                        (usableWidth * fraction).coerceAtLeast(3.dp.toPx())
                    }
                    drawRect(
                        color = color,
                        topLeft = Offset(xOffset, 0f),
                        size = Size(segW.coerceAtMost(size.width - xOffset), size.height)
                    )
                    xOffset += segW + gap
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            segments.forEach { (label, cents, color) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(8.dp)) {
                        drawCircle(color = color)
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "$label: ${FinancialInstrumentEngine.formatUsdFromCents(cents)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = HairlineBorder)
        Spacer(modifier = Modifier.height(8.dp))
        val rows = listOf(
            "1. Actual Liquid Funds" to snapshot.actualLiquidFundsCents,
            "2. Available Balance (Withdrawable)" to snapshot.availableBalanceCents,
            "3. Pending Balance (Reserved)" to snapshot.pendingBalanceCents,
            "4. Restricted Balance (Held)" to snapshot.restrictedBalanceCents,
            "5. Pledged Collateral (Non-Cash)" to snapshot.pledgedCollateralCents,
            "6. Instrument Face Value (Non-Cash)" to snapshot.instrumentFaceValueCents,
            "7. Outstanding Obligations" to snapshot.outstandingObligationsCents,
            "8. Realized Operating Cash (Finance Ledger)" to snapshot.realizedOperatingCashCents,
            "9. Paper IP Valuations (Registry)" to snapshot.paperAssetValuationCents
        )
        rows.forEachIndexed { idx, (label, cents) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (idx == 1) ConfirmedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (idx == 1) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = FinancialInstrumentEngine.formatUsdFromCents(cents),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (idx == 1) ConfirmedEmerald else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (idx == 1) FontWeight.Bold else FontWeight.Medium,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Rule: Instrument face value, locked collateral, pending/restricted holds, and paper IP appraisals never convert into withdrawable cash.",
            style = MaterialTheme.typography.labelSmall,
            color = PendingAmber
        )
    }
}

@Composable
fun VaultNetworkTopologyGrid(
    vaults: List<UniversalVaultAccountEntity>,
    activeInstrumentCount: Int,
    modifier: Modifier = Modifier
) {
    val ordered = remember(vaults) {
        UniversalVaultType.entries.map { type ->
            val entity = vaults.firstOrNull { it.vaultType == type.name }
                ?: UniversalVaultAccountEntity(type.name, type.displayName, if (type == UniversalVaultType.DIGITAL_ASSET_VAULT) "USDC" else "USD")
            type to entity
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vault_network_topology_grid"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ordered.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { (type, entity) ->
                    VaultTile(
                        type = type,
                        entity = entity,
                        activeInstrumentCount = activeInstrumentCount,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultTile(
    type: UniversalVaultType,
    entity: UniversalVaultAccountEntity,
    activeInstrumentCount: Int,
    modifier: Modifier = Modifier
) {
    val icon: ImageVector = when (type) {
        UniversalVaultType.INSTRUMENT_VAULT -> Icons.Filled.Description
        UniversalVaultType.COLLATERAL_VAULT -> Icons.Filled.Lock
        UniversalVaultType.SETTLEMENT_VAULT -> Icons.Filled.AccountBalance
        UniversalVaultType.DIGITAL_ASSET_VAULT -> Icons.Filled.Token
    }
    val accent: Color = if (type.holdsLiquidWithdrawableFunds) ConfirmedEmerald else PendingAmber
    Surface(
        modifier = modifier.testTag("vault_tile_${type.name.lowercase()}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (type.holdsLiquidWithdrawableFunds) ConfirmedEmerald.copy(alpha = 0.55f) else HairlineBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = type.displayName,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = type.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (type.holdsLiquidWithdrawableFunds) "LIQUID · ${entity.currency}" else "NON-CASH CUSTODY",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(6.dp))
            val headlineValue = when (type) {
                UniversalVaultType.INSTRUMENT_VAULT -> "$activeInstrumentCount Active"
                UniversalVaultType.COLLATERAL_VAULT -> FinancialInstrumentEngine.formatUsdFromCents(entity.lockedCollateralCents)
                UniversalVaultType.SETTLEMENT_VAULT, UniversalVaultType.DIGITAL_ASSET_VAULT ->
                    FinancialInstrumentEngine.formatUsdFromCents(entity.availableCents)
            }
            Text(
                text = headlineValue,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (type.holdsLiquidWithdrawableFunds) {
                Text(
                    text = "Pend: ${FinancialInstrumentEngine.formatUsdFromCents(entity.pendingCents)} · Restr: ${FinancialInstrumentEngine.formatUsdFromCents(entity.restrictedCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = type.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispLabel,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InstrumentRegistryCard(
    instrument: FinancialInstrumentEntity,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onQuickAdvance: (InstrumentLifecycleState) -> Unit,
    onRequestGeminiReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember(instrument.instrumentId) { mutableStateOf(isSelected) }
    val division = InstrumentMarketDivision.fromString(instrument.marketDivision)
    val family = InstrumentFamily.fromString(instrument.instrumentFamily)
    val state = InstrumentLifecycleState.fromString(instrument.lifecycleState)
    val classification = LegalClassification.fromString(instrument.legalClassification)
    val remaining = max(0L, instrument.principalCents - instrument.paidPrincipalCents)

    val stateTone = when (state) {
        InstrumentLifecycleState.ISSUED, InstrumentLifecycleState.SETTLED, InstrumentLifecycleState.DISCHARGED -> StatusTone.SUCCESS
        InstrumentLifecycleState.VALIDATED, InstrumentLifecycleState.REGISTERED, InstrumentLifecycleState.IN_VAULT,
        InstrumentLifecycleState.TRANSFERRED, InstrumentLifecycleState.SERVICING -> StatusTone.VOLT
        InstrumentLifecycleState.DISPUTED, InstrumentLifecycleState.DEFAULTED, InstrumentLifecycleState.CANCELLED -> StatusTone.ERROR
        else -> StatusTone.WARNING
    }

    TerminalCard(
        modifier = modifier
            .clickable {
                onSelect()
                expanded = !expanded
            }
            .testTag("instrument_card_${instrument.instrumentId}"),
        highlightBorder = isSelected
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = instrument.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${instrument.instrumentId} · ${family.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace
                )
            }
            IconButton(
                onClick = {
                    onSelect()
                    expanded = !expanded
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_expand_${instrument.instrumentId}")
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse instrument details" else "Expand instrument details"
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                label = division.shortBadge,
                tone = if (division == InstrumentMarketDivision.ANIKA_PROPRIETARY) StatusTone.VOLT else StatusTone.NEUTRAL
            )
            StatusPill(label = state.label, tone = stateTone)
            StatusPill(
                label = classification.label,
                tone = if (classification.isNegotiableCandidate) StatusTone.SUCCESS else StatusTone.WARNING
            )
            if (instrument.isCollateralPledged) {
                StatusPill(label = "COLLATERAL LOCKED", tone = StatusTone.ERROR)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricTile(
                label = "PRINCIPAL",
                value = "${FinancialInstrumentEngine.formatUsdFromCents(instrument.principalCents)} ${instrument.currency}",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "REMAINING",
                value = FinancialInstrumentEngine.formatUsdFromCents(remaining),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "APR",
                value = "${"%.2f".format(instrument.interestRateBps / 100.0)}%",
                modifier = Modifier.weight(0.7f)
            )
        }
        if (expanded) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = HairlineBorder)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Issuer: ${instrument.issuerName} · Payee: ${instrument.payeeName} · Holder: ${instrument.currentHolderName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (instrument.draweeName.isNotBlank()) {
                Text(
                    text = "Drawee: ${instrument.draweeName} (${if (instrument.acceptedAtMs != null) "Accepted" else "Pending acceptance"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Maturity: ${formatTimestamp(instrument.maturityDateMs)} · Doc SHA-256: ${instrument.documentHash.take(14)}…",
                style = MaterialTheme.typography.labelSmall,
                color = CrispLabel,
                fontFamily = FontFamily.Monospace
            )
            if (instrument.baseContractAddress.isNotBlank()) {
                Text(
                    text = "Base Chain ${instrument.baseChainId}: ${instrument.baseContractAddress.take(12)}… (token ≠ negotiable instrument)",
                    style = MaterialTheme.typography.labelSmall,
                    color = PendingAmber,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (instrument.disputeReason.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, contentDescription = "Dispute warning", tint = AlertCrimson, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Exception: ${instrument.disputeReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertCrimson
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (state) {
                    InstrumentLifecycleState.DRAFT -> {
                        Button(
                            onClick = { onQuickAdvance(InstrumentLifecycleState.VALIDATED) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_validate_${instrument.instrumentId}")
                        ) { Text("Validate") }
                    }
                    InstrumentLifecycleState.VALIDATED -> {
                        Button(
                            onClick = { onQuickAdvance(InstrumentLifecycleState.REGISTERED) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_register_${instrument.instrumentId}")
                        ) { Text("Register") }
                    }
                    InstrumentLifecycleState.REGISTERED -> {
                        Button(
                            onClick = { onQuickAdvance(InstrumentLifecycleState.ISSUED) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_issue_${instrument.instrumentId}")
                        ) { Text("Issue") }
                    }
                    InstrumentLifecycleState.ISSUED, InstrumentLifecycleState.TRANSFERRED -> {
                        OutlinedButton(
                            onClick = { onQuickAdvance(InstrumentLifecycleState.IN_VAULT) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_custody_${instrument.instrumentId}")
                        ) { Text("Deposit to Vault") }
                    }
                    else -> Unit
                }
                if (state != InstrumentLifecycleState.DISCHARGED && state != InstrumentLifecycleState.CANCELLED) {
                    OutlinedButton(
                        onClick = { onQuickAdvance(InstrumentLifecycleState.DISCHARGED) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("btn_discharge_${instrument.instrumentId}")
                    ) { Text("Discharge") }
                }
                OutlinedButton(
                    onClick = onRequestGeminiReview,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_ai_review_${instrument.instrumentId}")
                ) { Text("AI Legal Checklist") }
            }
        }
    }
}

@Composable
fun WithdrawalRequestCard(
    request: WithdrawalRequestEntity,
    onDecide: (approve: Boolean, approver: String, rationale: String) -> Unit,
    onConfirmReceipt: (txHashOrReceipt: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val status = WithdrawalStatus.fromString(request.status)
    val destType = WithdrawalDestinationType.fromString(request.destinationType)
    var approver by remember(request.withdrawalId) { mutableStateOf("") }
    var rationale by remember(request.withdrawalId) { mutableStateOf("") }
    var receiptInput by remember(request.withdrawalId) { mutableStateOf("") }

    val tone = when (status) {
        WithdrawalStatus.CONFIRMED -> StatusTone.SUCCESS
        WithdrawalStatus.PENDING_APPROVAL, WithdrawalStatus.AWAITING_ONCHAIN_CONFIRMATION -> StatusTone.WARNING
        WithdrawalStatus.REJECTED, WithdrawalStatus.FAILED_ROLLED_BACK -> StatusTone.ERROR
        else -> StatusTone.NEUTRAL
    }

    TerminalCard(modifier = modifier.testTag("withdrawal_card_${request.withdrawalId}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Payments, contentDescription = "Withdrawal request", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "${FinancialInstrumentEngine.formatUsdFromCents(request.amountCents)} ${request.assetSymbol}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${request.withdrawalId} · ${destType.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispLabel
                    )
                }
            }
            StatusPill(label = status.label, tone = tone)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "From: ${request.sourceVaultType} -> ${request.destinationAddress}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Gates: ${request.gatesPassedCount}/${request.gatesTotalCount} · Nonce: ${request.idempotencyKey} · By: ${request.requestedBy}",
            style = MaterialTheme.typography.labelSmall,
            color = CrispLabel,
            fontFamily = FontFamily.Monospace
        )
        if (request.simulatedCalldataHex.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "USDC calldata: ${request.simulatedCalldataHex.take(26)}…",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = ElectricVolt,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(request.simulatedCalldataHex)) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_copy_calldata_${request.withdrawalId}")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy ERC-20 calldata", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        if (request.externalTxHash.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = "Confirmed receipt", tint = ConfirmedEmerald, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Receipt / Tx: ${request.externalTxHash}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ConfirmedEmerald,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (status == WithdrawalStatus.PENDING_APPROVAL) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = approver,
                onValueChange = { approver = it },
                label = { Text("Approver name (min 3 chars)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_approver_${request.withdrawalId}")
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = rationale,
                onValueChange = { rationale = it },
                label = { Text("Authorization / rejection rationale (min 8 chars)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_rationale_${request.withdrawalId}")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onDecide(true, approver, rationale) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_approve_${request.withdrawalId}")
                ) {
                    Text(if (destType == WithdrawalDestinationType.INTERNAL_VAULT_TRANSFER) "Approve & Move" else "Approve")
                }
                OutlinedButton(
                    onClick = { onDecide(false, approver, rationale) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCrimson),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_reject_${request.withdrawalId}")
                ) {
                    Text("Reject & Refund")
                }
            }
        } else if (status == WithdrawalStatus.AWAITING_ONCHAIN_CONFIRMATION) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = receiptInput,
                onValueChange = { receiptInput = it },
                label = { Text(if (destType.requiresEvmAddress) "Confirmed Base tx hash (0x + 64 hex)" else "Verified settlement receipt ref") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_receipt_${request.withdrawalId}")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onConfirmReceipt(receiptInput) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_confirm_receipt_${request.withdrawalId}")
            ) {
                Text("Confirm Verified Settlement Receipt")
            }
        }
    }
}
