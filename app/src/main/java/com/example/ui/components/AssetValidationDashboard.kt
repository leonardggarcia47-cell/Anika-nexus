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
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
    BLOCKED("Blocked"),
    VALID("Valid")
}

/**
 * Interactive dashboard scanning every registered [AssetEntity] for required
 * token valuation schema fields (`tokenSymbol`, `tokenSupply`, `tokenUnitPriceUSD`).
 *
 * Visually surfaces missing/invalid fields, provides an inline repair dialog that persists
 * corrected values back to Room, and gates Base Mainnet (chain 8453) anchoring actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssetValidationDashboard(
    assets: List<AssetEntity>,
    onFixAssetValuation: (assetId: Long, tokenSymbol: String, tokenSupply: Double, tokenUnitPriceUsd: Double) -> Unit,
    onAnchorValidAsset: (AssetEntity) -> Unit,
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
            ValidationFilter.BLOCKED -> report.items.filter { !it.canAnchorToBaseMainnet }
            ValidationFilter.VALID -> report.items.filter { it.canAnchorToBaseMainnet }
        }
    }

    TerminalCard(
        modifier = modifier.fillMaxWidth().testTag("asset_validation_dashboard"),
        highlightBorder = report.hasBlockingIssues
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
                    imageVector = if (report.hasBlockingIssues) Icons.Filled.GppBad else Icons.Filled.VerifiedUser,
                    contentDescription = if (report.hasBlockingIssues) "Schema validation issues detected" else "All assets pass schema validation",
                    tint = if (report.hasBlockingIssues) AlertCrimson else ConfirmedEmerald,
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
                        text = "Base Mainnet (8453) Schema Gate",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightSilver
                    )
                }
            }
            StatusPill(
                label = when {
                    report.totalAssets == 0 -> "NO ASSETS"
                    report.hasBlockingIssues -> "${report.invalidCount} BLOCKED"
                    else -> "ANCHOR READY"
                },
                tone = when {
                    report.totalAssets == 0 -> StatusTone.NEUTRAL
                    report.hasBlockingIssues -> StatusTone.ERROR
                    else -> StatusTone.SUCCESS
                }
            )
        }

        Spacer(Modifier.height(10.dp))

        // Compliance progress bar drawn via Canvas using DrawScope size
        ValidationComplianceBarCanvas(
            validCount = report.validCount,
            invalidCount = report.invalidCount,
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
                label = "COMPLIANT",
                value = "${report.validCount}",
                valueColor = ConfirmedEmerald,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "BLOCKED",
                value = "${report.invalidCount}",
                valueColor = if (report.invalidCount > 0) AlertCrimson else BrightSilver,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "SCORE",
                value = "${report.compliancePercent}%",
                valueColor = if (report.hasBlockingIssues) PendingAmber else ElectricVolt,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(8.dp))

        // Per-field schema diagnostics strip
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SchemaFieldCounterBadge(
                fieldName = AssetValidationScanner.FIELD_TOKEN_SYMBOL,
                errorCount = report.missingTokenSymbolCount
            )
            SchemaFieldCounterBadge(
                fieldName = AssetValidationScanner.FIELD_TOKEN_SUPPLY,
                errorCount = report.missingTokenSupplyCount
            )
            SchemaFieldCounterBadge(
                fieldName = AssetValidationScanner.FIELD_TOKEN_UNIT_PRICE_USD,
                errorCount = report.missingTokenUnitPriceUsdCount
            )
        }

        if (report.hasBlockingIssues) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.small,
                color = AlertCrimson.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth().testTag("validation_anchor_blocked_banner")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Anchoring locked",
                        tint = AlertCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Base Mainnet anchoring is disabled for ${report.invalidCount} asset(s) missing valid tokenSymbol, tokenSupply, or tokenUnitPriceUSD." +
                            if (report.anchoredInvalidCount > 0) " (${report.anchoredInvalidCount} legacy anchored asset(s) need repair.)" else "",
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
                        ValidationFilter.BLOCKED -> report.invalidCount
                        ValidationFilter.VALID -> report.validCount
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
                text = "Register an asset or load presets to inspect tokenSymbol, tokenSupply, and tokenUnitPriceUSD compliance.",
                style = MaterialTheme.typography.bodySmall,
                color = BrightSilver
            )
        } else if (visibleItems.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (filter == ValidationFilter.BLOCKED) {
                    "Zero blocked assets — all registered assets pass Base Mainnet schema checks."
                } else {
                    "No valid assets yet. Use Fix Fields on blocked assets to complete required token valuation data."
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
                        onFix = { editingAsset = item.asset },
                        onAnchor = { onAnchorValidAsset(item.asset) }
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
private fun SchemaFieldCounterBadge(fieldName: String, errorCount: Int) {
    val ok = errorCount == 0
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (ok) ConfirmedEmerald.copy(alpha = 0.12f) else AlertCrimson.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, if (ok) ConfirmedEmerald.copy(alpha = 0.4f) else AlertCrimson.copy(alpha = 0.55f))
    ) {
        Text(
            text = if (ok) "$fieldName: OK" else "$fieldName: $errorCount err",
            style = MaterialTheme.typography.labelSmall,
            color = if (ok) ConfirmedEmerald else AlertCrimson,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetValidationRow(
    item: AssetValidationItem,
    onFix: () -> Unit,
    onAnchor: () -> Unit
) {
    val asset = item.asset
    Surface(
        shape = MaterialTheme.shapes.small,
        color = ConsoleSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.canAnchorToBaseMainnet) HairlineBorder else AlertCrimson.copy(alpha = 0.65f)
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
                Text(
                    text = asset.title.ifBlank { "Untitled Asset #${asset.id}" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrispLabel,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    label = item.status.label,
                    tone = if (item.canAnchorToBaseMainnet) StatusTone.SUCCESS else StatusTone.ERROR
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FieldCheckChip("tokenSymbol", item.tokenSymbolValid, asset.tokenSymbol.ifBlank { "MISSING" })
                FieldCheckChip(
                    "tokenSupply",
                    item.tokenSupplyValid,
                    if (asset.tokenSupply.isFinite() && asset.tokenSupply > 0.0) {
                        String.format(Locale.US, "%,.0f", asset.tokenSupply)
                    } else "INVALID"
                )
                FieldCheckChip(
                    "tokenUnitPriceUSD",
                    item.tokenUnitPriceUsdValid,
                    if (asset.tokenUnitPriceUsd.isFinite() && asset.tokenUnitPriceUsd > 0.0) {
                        formatUsd(asset.tokenUnitPriceUsd)
                    } else "INVALID"
                )
            }

            if (!item.canAnchorToBaseMainnet) {
                Text(
                    text = item.errors.joinToString(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = AlertCrimson
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!item.canAnchorToBaseMainnet) {
                    Button(
                        onClick = onFix,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricVolt, contentColor = ObsidianVoid),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_fix_asset_${asset.id}")
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fix Fields", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_dashboard_anchor_${asset.id}")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Anchor blocked", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Blocked")
                    }
                } else {
                    OutlinedButton(
                        onClick = onFix,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_edit_asset_${asset.id}")
                    ) {
                        Text("Edit")
                    }
                    OutlinedButton(
                        onClick = onAnchor,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_dashboard_anchor_${asset.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = ConfirmedEmerald)
                        Spacer(Modifier.width(6.dp))
                        Text(if (asset.isAnchored) "Anchored (Re-Publish)" else "Anchor on Base 8453")
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldCheckChip(name: String, isValid: Boolean, preview: String) {
    val color = if (isValid) ConfirmedEmerald else AlertCrimson
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = ObsidianVoid,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = "${if (isValid) "✓" else "✕"} $name: $preview",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun ValidationComplianceBarCanvas(
    validCount: Int,
    invalidCount: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val total = validCount + invalidCount
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = HairlineBorder,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = radius
        )
        if (total <= 0) return@Canvas
        val validWidth = size.width * (validCount.toFloat() / total.toFloat())
        if (invalidCount > 0) {
            drawRoundRect(
                color = AlertCrimson,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Fix Token Valuation Fields",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = asset.title.ifBlank { "Asset #${asset.id}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = BrightSilver
                )
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it.uppercase(Locale.US) },
                    label = { Text("tokenSymbol *") },
                    singleLine = true,
                    isError = "tokenSymbol" in live.missingOrInvalidFields,
                    modifier = Modifier.fillMaxWidth().testTag("fix_input_token_symbol")
                )
                OutlinedTextField(
                    value = supplyText,
                    onValueChange = { supplyText = it },
                    label = { Text("tokenSupply *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = "tokenSupply" in live.missingOrInvalidFields,
                    modifier = Modifier.fillMaxWidth().testTag("fix_input_token_supply")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("tokenUnitPriceUSD *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = "tokenUnitPriceUSD" in live.missingOrInvalidFields,
                    modifier = Modifier.fillMaxWidth().testTag("fix_input_token_price")
                )
                if (!live.isValid) {
                    Text(
                        text = live.errors.joinToString(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = AlertCrimson
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val s = supplyText.trim().toDoubleOrNull() ?: return@Button
                    val p = priceText.trim().toDoubleOrNull() ?: return@Button
                    onSave(symbol.trim().uppercase(Locale.US), s, p)
                },
                enabled = live.isValid,
                modifier = Modifier.testTag("fix_save_valuation_button")
            ) {
                Text("Save & Unblock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
