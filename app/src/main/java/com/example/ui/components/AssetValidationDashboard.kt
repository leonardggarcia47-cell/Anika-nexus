package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AssetEntity
import com.example.domain.AnikaConstants
import com.example.domain.AssetPreFlightValidator
import com.example.domain.AssetValidationItem
import com.example.domain.AssetValidationScanner
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PendingAmber
import java.util.Locale

private enum class ValidationFilter(val label: String) {
    ALL("All"),
    WARNINGS("Warnings"),
    VERIFIED("Verified")
}

/**
 * Advisory dashboard inspecting every registered [AssetEntity] for recommended
 * token valuation metadata (`tokenSymbol`, `tokenSupply`, `tokenUnitPriceUSD`).
 *
 * Operates strictly in **informational / advisory mode**: displays warnings,
 * missing-field indicators, data-quality scores, and recommended corrections,
 * while keeping Base Mainnet (chain 8453) wallet transactions under user control.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssetValidationDashboard(
    assets: List<AssetEntity>,
    onFixAssetValuation: (assetId: Long, tokenSymbol: String, tokenSupply: Double, tokenUnitPriceUsd: Double) -> Unit,
    onAnchorAsset: (AssetEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var scanNonce by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf(ValidationFilter.ALL) }
    var editingAsset by remember { mutableStateOf<AssetEntity?>(null) }

    val report = remember(assets, scanNonce) {
        AssetValidationScanner.scanAll(assets)
    }

    val visibleItems = remember(report.items, filter) {
        when (filter) {
            ValidationFilter.ALL -> report.items
            ValidationFilter.WARNINGS -> report.items.filter { !it.isMetadataComplete }
            ValidationFilter.VERIFIED -> report.items.filter { it.isMetadataComplete }
        }
    }

    TerminalCard(
        modifier = modifier.fillMaxWidth().testTag("asset_validation_dashboard"),
        highlightBorder = report.hasWarnings
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (report.hasWarnings) Icons.Filled.WarningAmber else Icons.Filled.VerifiedUser,
                    contentDescription = if (report.hasWarnings) "Advisory metadata warnings detected" else "All asset metadata verified",
                    tint = if (report.hasWarnings) PendingAmber else ConfirmedEmerald,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "ASSET VALIDATION DASHBOARD",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispLabel,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Advisory Mode · Base 8453 (Non-Blocking)",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightSilver
                    )
                }
            }
            StatusPill(
                label = when {
                    report.totalAssets == 0 -> "NO ASSETS"
                    report.hasWarnings -> "${report.warningCount} WARN"
                    else -> "ALL VERIFIED"
                },
                tone = when {
                    report.totalAssets == 0 -> StatusTone.NEUTRAL
                    report.hasWarnings -> StatusTone.WARNING
                    else -> StatusTone.SUCCESS
                }
            )
        }

        Spacer(Modifier.height(10.dp))

        // Data-quality distribution bar drawn via Canvas using DrawScope size
        ValidationQualityBarCanvas(
            verifiedCount = report.verifiedCount,
            warningCount = report.warningCount,
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = "SCANNED",
                value = "${report.totalAssets}",
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "VERIFIED",
                value = "${report.verifiedCount}",
                valueColor = ConfirmedEmerald,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "WARNINGS",
                value = "${report.warningCount}",
                valueColor = if (report.warningCount > 0) PendingAmber else BrightSilver,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "QUALITY",
                value = "${report.dataQualityPercent}%",
                valueColor = if (report.hasWarnings) PendingAmber else ElectricVolt,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(8.dp))

        // Per-field metadata diagnostics strip
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetadataFieldCounterBadge(
                fieldName = AssetValidationScanner.FIELD_TOKEN_SYMBOL,
                warningCount = report.missingTokenSymbolCount
            )
            MetadataFieldCounterBadge(
                fieldName = AssetValidationScanner.FIELD_TOKEN_SUPPLY,
                warningCount = report.missingTokenSupplyCount
            )
            MetadataFieldCounterBadge(
                fieldName = AssetValidationScanner.FIELD_TOKEN_UNIT_PRICE_USD,
                warningCount = report.missingTokenUnitPriceUsdCount
            )
        }

        if (report.hasWarnings) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = PendingAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().testTag("validation_advisory_warning_banner")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "Advisory validation notice",
                        tint = PendingAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Advisory: ${report.warningCount} asset(s) have incomplete tokenSymbol, tokenSupply, or tokenUnitPriceUSD metadata. " +
                            "Base Mainnet transactions remain unlocked — your wallet signature and on-chain contract rules govern execution." +
                            if (report.anchoredWithWarningsCount > 0) " (${report.anchoredWithWarningsCount} anchored asset(s) have optional metadata warnings.)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrispLabel
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                ValidationFilter.entries.forEach { mode ->
                    val count = when (mode) {
                        ValidationFilter.ALL -> report.totalAssets
                        ValidationFilter.WARNINGS -> report.warningCount
                        ValidationFilter.VERIFIED -> report.verifiedCount
                    }
                    FilterChip(
                        selected = filter == mode,
                        onClick = { filter = mode },
                        label = { Text("${mode.label} ($count)") },
                        modifier = Modifier.testTag("validation_filter_${mode.name.lowercase(Locale.US)}")
                    )
                }
            }
            OutlinedButton(
                onClick = { scanNonce++ },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_rescan_assets")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Rescan registered assets",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Scan")
            }
        }

        if (report.totalAssets == 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Register an asset or load presets to inspect tokenSymbol, tokenSupply, and tokenUnitPriceUSD quality scores.",
                style = MaterialTheme.typography.bodySmall,
                color = BrightSilver
            )
        } else if (visibleItems.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (filter == ValidationFilter.WARNINGS) {
                    "Zero metadata warnings — all registered assets have complete token valuation fields."
                } else {
                    "No fully verified assets yet. Use Update to complete recommended metadata, or proceed directly with your wallet."
                },
                style = MaterialTheme.typography.bodySmall,
                color = BrightSilver
            )
        } else {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = HairlineBorder)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleItems.forEach { item ->
                    AssetValidationRow(
                        item = item,
                        onEdit = { editingAsset = item.asset },
                        onAnchor = { onAnchorAsset(item.asset) }
                    )
                }
            }
        }
    }

    editingAsset?.let { target ->
        FixAssetValuationDialog(
            asset = target,
            onDismiss = { editingAsset = null },
            onSave = { sym, sup, price ->
                onFixAssetValuation(target.id, sym, sup, price)
                editingAsset = null
                scanNonce++
            }
        )
    }
}

@Composable
private fun MetadataFieldCounterBadge(fieldName: String, warningCount: Int) {
    val ok = warningCount == 0
    val accent = if (ok) ConfirmedEmerald else PendingAmber
    Surface(
        shape = MaterialTheme.shapes.small,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.48f))
    ) {
        Text(
            text = if (ok) "$fieldName: OK" else "$fieldName: $warningCount warn",
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetValidationRow(
    item: AssetValidationItem,
    onEdit: () -> Unit,
    onAnchor: () -> Unit
) {
    val asset = item.asset
    Surface(
        shape = MaterialTheme.shapes.small,
        color = ConsoleSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isMetadataComplete) HairlineBorder else PendingAmber.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("validation_row_${asset.id}")
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = asset.title.ifBlank { "Untitled Asset #${asset.id}" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispLabel,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Quality score: ${item.dataQualityScorePercent}%" +
                            if (asset.isAnchored) " · Anchored on Base 8453" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightSilver
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    label = item.status.label,
                    tone = if (item.isMetadataComplete) StatusTone.SUCCESS else StatusTone.WARNING
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FieldCheckChip(
                    "tokenSymbol",
                    item.tokenSymbolValid,
                    asset.tokenSymbol.ifBlank { "UNSET" }
                )
                FieldCheckChip(
                    "tokenSupply",
                    item.tokenSupplyValid,
                    if (asset.tokenSupply.isFinite() && asset.tokenSupply > 0.0) {
                        String.format(Locale.US, "%,.0f", asset.tokenSupply)
                    } else if (asset.tokenSupply == 0.0) "0 (UNSET)" else "NON-ABI"
                )
                FieldCheckChip(
                    "tokenUnitPriceUSD",
                    item.tokenUnitPriceUsdValid,
                    if (asset.tokenUnitPriceUsd.isFinite() && asset.tokenUnitPriceUsd > 0.0) {
                        formatUsd(asset.tokenUnitPriceUsd)
                    } else if (asset.tokenUnitPriceUsd == 0.0) "$0 (UNSET)" else "NON-ABI"
                )
            }

            if (!item.isMetadataComplete) {
                Text(
                    text = "Advisory: ${item.warnings.joinToString(" ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PendingAmber
                )
                if (item.recommendations.isNotEmpty()) {
                    Text(
                        text = "Recommended: ${item.recommendations.first()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightSilver
                    )
                }
            }
            if (!item.abiInvariantsSatisfied && item.abiInvariantError != null) {
                Text(
                    text = "Contract ABI note: ${item.abiInvariantError}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertCrimson
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(if (item.isMetadataComplete) "btn_edit_asset_${asset.id}" else "btn_fix_asset_${asset.id}")
                ) {
                    if (!item.isMetadataComplete) {
                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Update")
                    } else {
                        Text("Edit")
                    }
                }
                OutlinedButton(
                    onClick = onAnchor,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_dashboard_anchor_${asset.id}")
                ) {
                    Icon(
                        imageVector = if (item.isMetadataComplete) Icons.Filled.CheckCircle else Icons.Filled.RocketLaunch,
                        contentDescription = "Prepare Base Mainnet transaction for ${asset.title}",
                        modifier = Modifier.size(16.dp),
                        tint = if (item.isMetadataComplete) ConfirmedEmerald else PendingAmber
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            asset.isAnchored -> "Anchored (Re-Publish)"
                            !item.isMetadataComplete -> "Anchor on Base (Warn)"
                            else -> "Anchor on Base 8453"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldCheckChip(name: String, isComplete: Boolean, preview: String) {
    val color = if (isComplete) ConfirmedEmerald else PendingAmber
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = ObsidianVoid,
        border = BorderStroke(1.dp, color.copy(alpha = 0.48f))
    ) {
        Text(
            text = "${if (isComplete) "✓" else "⚠"} $name: $preview",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ValidationQualityBarCanvas(
    verifiedCount: Int,
    warningCount: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val total = verifiedCount + warningCount
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = HairlineBorder,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = radius
        )
        if (total <= 0) return@Canvas
        val validWidth = size.width * (verifiedCount.toFloat() / total.toFloat())
        if (warningCount > 0) {
            drawRoundRect(
                color = PendingAmber,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = radius
            )
        }
        if (validWidth > 0f) {
            drawRoundRect(
                color = ConfirmedEmerald,
                topLeft = Offset.Zero,
                size = Size(validWidth, size.height),
                cornerRadius = radius
            )
        }
    }
}

/**
 * Transparent Base Mainnet transaction review & explicit authorization dialog.
 * Surfaces contract details, gas limit reference, and non-blocking advisory warnings
 * with optional user acknowledgment before preparing or signing with the wallet.
 */
@Composable
fun BaseTransactionAuthorizationDialog(
    asset: AssetEntity,
    onDismiss: () -> Unit,
    onEditMetadata: () -> Unit,
    onAuthorizeProceed: () -> Unit
) {
    val inspection = remember(asset) { AssetValidationScanner.scanAsset(asset) }
    var acknowledgedWarnings by remember(asset.id) { mutableStateOf(inspection.isMetadataComplete) }
    val canAuthorize = inspection.abiInvariantsSatisfied &&
        (inspection.isMetadataComplete || acknowledgedWarnings)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Review Base Mainnet Transaction",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = asset.title.ifBlank { "Asset #${asset.id}" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CrispLabel
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = ConsoleSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Network: Base Mainnet (Chain ${AnikaConstants.BASE_CHAIN_ID})", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                        Text("Function: registerCapitalizedAsset(string,uint256,uint256,bytes32)", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                        Text(
                            "Contract: ${AnikaConstants.GARCIA_CONTRACT_ADDRESS.take(14)}...${AnikaConstants.GARCIA_CONTRACT_ADDRESS.takeLast(8)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightSilver
                        )
                        Text("Value: 0 ETH · Gas limit cap: 300,000 units", style = MaterialTheme.typography.labelSmall, color = BrightSilver)
                        Text(
                            "Encoded: symbol='${asset.tokenSymbol.trim().uppercase(Locale.US)}', supply=${asset.tokenSupply}, unitPriceUsd=${asset.tokenUnitPriceUsd}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispLabel
                        )
                    }
                }

                if (!inspection.abiInvariantsSatisfied && inspection.abiInvariantError != null) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = AlertCrimson.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Solidity ABI requirement: ${inspection.abiInvariantError} Use Update Metadata to supply a finite value >= 0.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AlertCrimson,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else if (!inspection.isMetadataComplete) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = PendingAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Advisory Metadata Warnings (${inspection.dataQualityScorePercent}% quality)",
                                style = MaterialTheme.typography.labelMedium,
                                color = PendingAmber,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = inspection.warnings.joinToString(" "),
                                style = MaterialTheme.typography.bodySmall,
                                color = CrispLabel
                            )
                            Text(
                                text = "Missing metadata does not block Base Mainnet. Your wallet signature authorizes execution, and on-chain contract rules apply.",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrightSilver
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = acknowledgedWarnings,
                            onCheckedChange = { acknowledgedWarnings = it },
                            modifier = Modifier.testTag("acknowledge_metadata_warnings_checkbox")
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "I acknowledge the metadata warning(s) and authorize preparing this Base transaction.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrispLabel
                        )
                    }
                } else {
                    Text(
                        text = "Metadata complete (100% quality). Requires your wallet signature to execute on Base Mainnet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ConfirmedEmerald
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAuthorizeProceed,
                enabled = canAuthorize,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                modifier = Modifier.testTag("confirm_authorize_base_tx_button")
            ) {
                Text("Authorize & Prepare", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!inspection.isMetadataComplete || !inspection.abiInvariantsSatisfied) {
                    TextButton(onClick = onEditMetadata) { Text("Update Metadata") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun FixAssetValuationDialog(
    asset: AssetEntity,
    onDismiss: () -> Unit,
    onSave: (tokenSymbol: String, tokenSupply: Double, tokenUnitPriceUsd: Double) -> Unit
) {
    var symbol by remember(asset.id) { mutableStateOf(asset.tokenSymbol.trim()) }
    var supplyText by remember(asset.id) {
        mutableStateOf(if (asset.tokenSupply.isFinite() && asset.tokenSupply > 0.0) asset.tokenSupply.toString() else "")
    }
    var priceText by remember(asset.id) {
        mutableStateOf(if (asset.tokenUnitPriceUsd.isFinite() && asset.tokenUnitPriceUsd > 0.0) asset.tokenUnitPriceUsd.toString() else "")
    }

    val live = AssetPreFlightValidator.validateRaw(
        title = asset.title,
        tokenSymbol = symbol,
        tokenSupplyRaw = supplyText,
        tokenUnitPriceUsdRaw = priceText,
        requireTitle = false
    )

    val parsedSupply = if (supplyText.trim().isEmpty()) 0.0 else supplyText.trim().toDoubleOrNull()
    val parsedPrice = if (priceText.trim().isEmpty()) 0.0 else priceText.trim().toDoubleOrNull()
    val numbersSafeForStorage = parsedSupply != null && parsedSupply.isFinite() && parsedSupply >= 0.0 &&
        parsedPrice != null && parsedPrice.isFinite() && parsedPrice >= 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Update Token Metadata",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${asset.title.ifBlank { "Asset #${asset.id}" }} · Quality: ${live.dataQualityScorePercent}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrightSilver
                )
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it.uppercase(Locale.US) },
                    label = { Text("tokenSymbol (recommended)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("fix_input_token_symbol")
                )
                OutlinedTextField(
                    value = supplyText,
                    onValueChange = { supplyText = it },
                    label = { Text("tokenSupply (recommended)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = parsedSupply == null || !parsedSupply.isFinite() || parsedSupply < 0.0,
                    modifier = Modifier.fillMaxWidth().testTag("fix_input_token_supply")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("tokenUnitPriceUSD (recommended)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = parsedPrice == null || !parsedPrice.isFinite() || parsedPrice < 0.0,
                    modifier = Modifier.fillMaxWidth().testTag("fix_input_token_price")
                )
                if (!numbersSafeForStorage) {
                    Text(
                        text = "Enter valid finite numbers >= 0 for tokenSupply and tokenUnitPriceUSD (or leave blank for 0).",
                        style = MaterialTheme.typography.labelSmall,
                        color = AlertCrimson
                    )
                } else if (!live.isValid) {
                    Text(
                        text = "Advisory: ${live.warnings.joinToString(" ")} Partial updates can still be saved.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PendingAmber
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!numbersSafeForStorage) return@Button
                    onSave(symbol.trim().uppercase(Locale.US), parsedSupply ?: 0.0, parsedPrice ?: 0.0)
                },
                enabled = numbersSafeForStorage,
                modifier = Modifier.testTag("fix_save_valuation_button")
            ) {
                Text("Save Metadata")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
