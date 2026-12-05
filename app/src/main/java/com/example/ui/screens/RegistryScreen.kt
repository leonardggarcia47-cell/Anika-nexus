package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.domain.AssetLedgerCsvExporter
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AssetEntity
import com.example.domain.AssetDigestUtils
import com.example.domain.AssetPreFlightValidator
import com.example.domain.AssetValidationScanner
import com.example.domain.IpAppraisalReport
import com.example.ui.AnikaUiState
import com.example.ui.components.AssetValidationDashboard
import com.example.ui.components.AssetValuationTrendChart
import com.example.ui.components.FixAssetValuationDialog
import com.example.ui.components.IpAppraiserCard
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatUsd

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistryScreen(
    uiState: AnikaUiState,
    onRegisterAsset: (
        title: String,
        category: String,
        valuationUsd: Double,
        tokenSymbol: String,
        tokenSupply: Double,
        tokenUnitPriceUsd: Double,
        publishToContract: Boolean
    ) -> Unit,
    onLoadPresets: () -> Unit,
    onDeleteAsset: (Long) -> Unit,
    onAnchorAssetViaHash: (AssetEntity, String) -> Unit,
    onPublishAssetToContract: (AssetEntity) -> Unit,
    onUpdateAssetValuation: (Long, String, Double, Double) -> Unit = { _, _, _, _ -> },
    onDismissPreflightMessages: () -> Unit,
    onCapitalizeAppraisedAsset: (IpAppraisalReport) -> Unit,
    onAskGeminiAppraisalRationale: (IpAppraisalReport) -> Unit,
    onRefreshWallet: () -> Unit
) {
    val context = LocalContext.current
    var showRegisterSheet by remember { mutableStateOf(false) }
    var anchorTargetAsset by remember { mutableStateOf<AssetEntity?>(null) }
    var fixTargetAsset by remember { mutableStateOf<AssetEntity?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showRegisterSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("register_asset_fab")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Register tokenized asset"
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                TerminalCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GUA ASSET CAPITALIZATION",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = formatUsd(uiState.projection.totalCapitalizedUsd),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusPill(
                        label = "${uiState.projection.anchoredAssetsCount}/${uiState.projection.totalAssetsCount} ANCHORED",
                        tone = if (uiState.projection.anchoredAssetsCount > 0) StatusTone.SUCCESS else StatusTone.WARNING
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(
                            label = "TOKENIZED VALUE",
                            value = formatUsd(uiState.projection.totalTokenValueUsd),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "12M PROJ (+4%/MO)",
                            value = formatUsd(uiState.projection.twelveMonthCompoundedUsd),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(
                            label = "LEONARD 50% SPLIT",
                            value = formatUsd(uiState.projection.leonardAnnualSplitUsd),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "ANIKA 50% SPLIT",
                            value = formatUsd(uiState.projection.anikaAnnualSplitUsd),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val csvExportLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.CreateDocument("text/csv")
                    ) { uri ->
                        if (uri != null) {
                            try {
                                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                                    val csvText = AssetLedgerCsvExporter.buildCsv(uiState.assets)
                                    outputStream.write(csvText.toByteArray(Charsets.UTF_8))
                                }
                                Toast.makeText(context, "Asset ledger exported to CSV successfully", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "Export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { csvExportLauncher.launch("anika_nexus_asset_ledger.csv") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_asset_ledger_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("EXPORT ASSET LEDGER CSV")
                    }
                }
            }

            item {
                AssetValidationDashboard(
                    assets = uiState.assets,
                    onFixAssetValuation = onUpdateAssetValuation,
                    onAnchorValidAsset = { validAsset ->
                        if (AssetValidationScanner.checkAnchorEligibility(validAsset).isSuccess) {
                            onPublishAssetToContract(validAsset)
                        }
                    }
                )
            }

            item {
                AssetValuationTrendChart(assets = uiState.assets)
            }

            if (uiState.chain.assetPreflightError != null || uiState.chain.assetContractStatus != null) {
                item {
                    TerminalCard(
                        modifier = Modifier.testTag("contract_publish_status_card"),
                        highlightBorder = uiState.chain.assetPreflightError != null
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
                                    imageVector = if (uiState.chain.assetPreflightError != null) {
                                        Icons.Filled.ErrorOutline
                                    } else {
                                        Icons.Filled.RocketLaunch
                                    },
                                    contentDescription = stringResource(R.string.preflight_validation_title),
                                    tint = if (uiState.chain.assetPreflightError != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.preflight_validation_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (uiState.chain.assetPreflightError != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                            IconButton(onClick = onDismissPreflightMessages) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss pre-flight banner"
                                )
                            }
                        }
                        if (uiState.chain.assetPreflightError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            StatusPill(label = "PRE-FLIGHT BLOCKED", tone = StatusTone.ERROR)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uiState.chain.assetPreflightError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (uiState.chain.assetContractStatus != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            StatusPill(label = "PRE-FLIGHT PASSED", tone = StatusTone.SUCCESS)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = uiState.chain.assetContractStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        uiState.chain.pendingEip681ContractUri?.let { uri ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("sign_asset_eip681_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RocketLaunch,
                                    contentDescription = "Sign asset registration in wallet"
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign & Publish in Coinbase Wallet (Base 8453)")
                            }
                        }
                    }
                }
            }

            item {
                BaseMainnetRpcAssetListCard(
                    uiState = uiState,
                    onRefreshWallet = onRefreshWallet
                )
            }

            item {
                IpAppraiserCard(
                    activeSplitTier = uiState.chain.selectedSplitTier,
                    onCapitalizeToVault = onCapitalizeAppraisedAsset,
                    onAskGeminiAppraisalRationale = onAskGeminiAppraisalRationale,
                    isAskingGemini = uiState.chain.isAppraisingWithGemini,
                    geminiRationale = uiState.chain.geminiAppraisalRationale
                )
            }

            item {
                SectionHeader(
                    title = "Capitalized Asset Ledger",
                    subtitle = "Mandatory token valuation + SHA-256 manifest digest",
                    trailing = {
                        OutlinedButton(
                            onClick = onLoadPresets,
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("load_presets_button")
                        ) {
                            Text("Load 5 Presets")
                        }
                    }
                )
            }

            if (uiState.assets.isEmpty()) {
                item {
                    TerminalCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = "No assets registered",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No assets registered yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap + to register a tokenized asset with supply and unit price, or load the 5 Founder Sovereign presets.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(uiState.assets, key = { it.id }) { asset ->
                    AssetItemCard(
                        asset = asset,
                        isPublishingContract = uiState.chain.isPublishingAssetContract,
                        onAttachReceipt = { anchorTargetAsset = asset },
                        onPublishContract = { onPublishAssetToContract(asset) },
                        onFixSchema = { fixTargetAsset = asset },
                        onDelete = { onDeleteAsset(asset.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(76.dp)) }
        }
    }

    if (showRegisterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRegisterSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AssetRegistrationSheetContent(
                onDismiss = { showRegisterSheet = false },
                onSubmit = { title, cat, valUsd, sym, sup, unit, publishToContract ->
                    onRegisterAsset(title, cat, valUsd, sym, sup, unit, publishToContract)
                    showRegisterSheet = false
                }
            )
        }
    }

    anchorTargetAsset?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { anchorTargetAsset = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AttachAnchorReceiptSheet(
                asset = target,
                onDismiss = { anchorTargetAsset = null },
                onConfirmHash = { hash ->
                    onAnchorAssetViaHash(target, hash)
                    anchorTargetAsset = null
                }
            )
        }
    }

    fixTargetAsset?.let { broken ->
        FixAssetValuationDialog(
            asset = broken,
            onDismiss = { fixTargetAsset = null },
            onSave = { sym, sup, price ->
                onUpdateAssetValuation(broken.id, sym, sup, price)
                fixTargetAsset = null
            }
        )
    }
}

@Composable
private fun AssetItemCard(
    asset: AssetEntity,
    isPublishingContract: Boolean,
    onAttachReceipt: () -> Unit,
    onPublishContract: () -> Unit,
    onFixSchema: () -> Unit,
    onDelete: () -> Unit
) {
    val validation = remember(asset) { AssetValidationScanner.scanAsset(asset) }
    val schemaValid = validation.canAnchorToBaseMainnet

    TerminalCard(
        modifier = Modifier.testTag("asset_item_card_${asset.id}"),
        highlightBorder = asset.isAnchored || !schemaValid
    ) {
        Text(
            text = asset.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${asset.category} · ${asset.tokenSymbol.ifBlank { "MISSING SYMBOL" }}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (validation.tokenSymbolValid) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = when {
                    !schemaValid -> "SCHEMA BLOCKED"
                    asset.isAnchored -> "ANCHORED 8453"
                    else -> "PENDING ANCHOR"
                },
                tone = when {
                    !schemaValid -> StatusTone.ERROR
                    asset.isAnchored -> StatusTone.SUCCESS
                    else -> StatusTone.WARNING
                }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricTile("VALUATION", formatUsd(asset.valuationUsd), Modifier.weight(1f))
            MetricTile(
                "TOKEN SUPPLY",
                if (validation.tokenSupplyValid) {
                    "${String.format(java.util.Locale.US, "%,.0f", asset.tokenSupply)} ${asset.tokenSymbol}"
                } else {
                    "MISSING / INVALID"
                },
                Modifier.weight(1f),
                valueColor = if (validation.tokenSupplyValid) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricTile(
                "UNIT PRICE",
                if (validation.tokenUnitPriceUsdValid) formatUsd(asset.tokenUnitPriceUsd) else "MISSING / INVALID",
                Modifier.weight(1f),
                valueColor = if (validation.tokenUnitPriceUsdValid) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
            MetricTile("TOKEN VALUE", formatUsd(asset.tokenValueUsd), Modifier.weight(1f))
        }
        if (!schemaValid) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Base Mainnet anchoring blocked — fix: ${validation.missingOrInvalidFields.joinToString(", ")}.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "SHA-256: ${asset.sha256Digest.take(24)}...",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (asset.isAnchored && asset.anchorTxHash != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Block #${asset.receiptBlock ?: "?"} · Tx ${asset.anchorTxHash.take(20)}...",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = if (schemaValid) onPublishContract else onFixSchema,
            enabled = if (schemaValid) !isPublishingContract else true,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (schemaValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                contentColor = if (schemaValid) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onError
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("publish_asset_contract_button_${asset.id}")
        ) {
            Icon(
                imageVector = if (schemaValid) Icons.Filled.RocketLaunch else Icons.Filled.ErrorOutline,
                contentDescription = if (schemaValid) "Publish ${asset.title} to smart contract" else "Fix missing schema fields for ${asset.title}",
                modifier = Modifier.padding(end = 6.dp)
            )
            Text(
                when {
                    !schemaValid -> "Anchor Blocked · Fix Required Fields"
                    isPublishingContract -> "VALIDATING & PUBLISHING..."
                    else -> "Pre-Flight & Publish to Contract"
                }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onAttachReceipt,
                enabled = schemaValid,
                modifier = Modifier
                    .heightIn(min = 50.dp)
                    .testTag("verify_anchor_button_${asset.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = "Verify Base receipt for ${asset.title}",
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text(
                    when {
                        !schemaValid -> "Anchor Blocked"
                        asset.isAnchored -> "Re-Verify Tx"
                        else -> "Verify Base Receipt"
                    }
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_asset_button_${asset.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete ${asset.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AssetRegistrationSheetContent(
    onDismiss: () -> Unit,
    onSubmit: (String, String, Double, String, Double, Double, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Intellectual Property") }
    var valuationText by remember { mutableStateOf("") }
    var tokenSymbol by remember { mutableStateOf("") }
    var tokenSupplyText by remember { mutableStateOf("") }
    var tokenUnitPriceText by remember { mutableStateOf("") }
    var preflightErrorMsg by remember { mutableStateOf<String?>(null) }

    val supply = tokenSupplyText.toDoubleOrNull() ?: 0.0
    val unitPrice = tokenUnitPriceText.toDoubleOrNull() ?: 0.0
    val computedTokenValue = supply * unitPrice
    val valUsd = valuationText.toDoubleOrNull() ?: computedTokenValue
    val livePreflight = AssetPreFlightValidator.validateRaw(
        title = title,
        tokenSymbol = tokenSymbol,
        tokenSupplyRaw = tokenSupplyText,
        tokenUnitPriceUsdRaw = tokenUnitPriceText,
        requireTitle = true
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Register Tokenized Asset",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            StatusPill(
                label = if (livePreflight.isValid) "PRE-FLIGHT OK" else "FIELDS REQUIRED",
                tone = if (livePreflight.isValid) StatusTone.SUCCESS else StatusTone.WARNING
            )
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it; preflightErrorMsg = null },
            label = { Text("Asset Title") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("asset_title_input")
        )
        OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("asset_category_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = tokenSymbol,
                onValueChange = { tokenSymbol = it.uppercase(); preflightErrorMsg = null },
                label = { Text("tokenSymbol *") },
                singleLine = true,
                isError = preflightErrorMsg != null && "tokenSymbol" in livePreflight.missingOrInvalidFields,
                modifier = Modifier
                    .weight(1f)
                    .testTag("token_symbol_input")
            )
            OutlinedTextField(
                value = tokenSupplyText,
                onValueChange = { tokenSupplyText = it; preflightErrorMsg = null },
                label = { Text("tokenSupply *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = preflightErrorMsg != null && "tokenSupply" in livePreflight.missingOrInvalidFields,
                modifier = Modifier
                    .weight(1f)
                    .testTag("token_supply_input")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = tokenUnitPriceText,
                onValueChange = { tokenUnitPriceText = it; preflightErrorMsg = null },
                label = { Text("tokenUnitPriceUSD *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = preflightErrorMsg != null && "tokenUnitPriceUSD" in livePreflight.missingOrInvalidFields,
                modifier = Modifier
                    .weight(1f)
                    .testTag("token_unit_price_input")
            )
            OutlinedTextField(
                value = valuationText,
                onValueChange = { valuationText = it; preflightErrorMsg = null },
                label = { Text("Valuation USD") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("asset_valuation_input")
            )
        }
        Text(
            text = "Token Value: ${formatUsd(computedTokenValue)} · Digest: ${
                AssetDigestUtils.computeAssetDigest(
                    title.ifBlank { "asset" },
                    tokenSymbol.ifBlank { "SYM" },
                    supply,
                    unitPrice,
                    valUsd
                ).take(20)
            }...",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        if (preflightErrorMsg != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preflight_validation_error"),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
            ) {
                Text(
                    text = preflightErrorMsg!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(0.8f)
                    .heightIn(min = 52.dp)
            ) {
                Text("Cancel")
            }
            OutlinedButton(
                onClick = {
                    val check = AssetPreFlightValidator.validateRaw(
                        title = title,
                        tokenSymbol = tokenSymbol,
                        tokenSupplyRaw = tokenSupplyText,
                        tokenUnitPriceUsdRaw = tokenUnitPriceText,
                        requireTitle = true
                    )
                    if (!check.isValid) {
                        preflightErrorMsg = check.summaryMessage
                    } else if (valUsd <= 0.0) {
                        preflightErrorMsg = "Pre-flight blocked: Valuation USD must be > 0."
                    } else {
                        onSubmit(title, category, valUsd, tokenSymbol, supply, unitPrice, false)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("submit_asset_button")
            ) {
                Text("Save Local")
            }
            Button(
                onClick = {
                    val check = AssetPreFlightValidator.validateRaw(
                        title = title,
                        tokenSymbol = tokenSymbol,
                        tokenSupplyRaw = tokenSupplyText,
                        tokenUnitPriceUsdRaw = tokenUnitPriceText,
                        requireTitle = true
                    )
                    if (!check.isValid) {
                        preflightErrorMsg = check.summaryMessage
                    } else if (valUsd <= 0.0) {
                        preflightErrorMsg = "Pre-flight blocked: Valuation USD must be > 0."
                    } else {
                        onSubmit(title, category, valUsd, tokenSymbol, supply, unitPrice, true)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1.2f)
                    .heightIn(min = 52.dp)
                    .testTag("submit_and_publish_asset_button")
            ) {
                Text("Publish Contract")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun AttachAnchorReceiptSheet(
    asset: AssetEntity,
    onDismiss: () -> Unit,
    onConfirmHash: (String) -> Unit
) {
    var txHashInput by remember { mutableStateOf("") }
    val eligibility = remember(asset) { AssetValidationScanner.scanAsset(asset) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Verify Base Receipt for ${asset.tokenSymbol.ifBlank { asset.title }}",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!eligibility.canAnchorToBaseMainnet) {
            Text(
                text = eligibility.summaryMessage
                    ?: "Base Mainnet anchoring is blocked until tokenSymbol, tokenSupply, and tokenUnitPriceUSD are valid.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            Text(
                text = "Paste a Base Mainnet transaction hash (0x + 64 hex) to capture it in Room and poll eth_getTransactionReceipt. Assets mark Anchored after a confirmed 0x1 receipt.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedTextField(
            value = txHashInput,
            onValueChange = { txHashInput = it },
            label = { Text("Base Tx Hash (0x...)") },
            singleLine = true,
            enabled = eligibility.canAnchorToBaseMainnet,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("anchor_tx_hash_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = { onConfirmHash(txHashInput) },
                enabled = eligibility.canAnchorToBaseMainnet,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("confirm_anchor_hash_button")
            ) {
                Text(if (eligibility.canAnchorToBaseMainnet) "Capture & Poll" else "Blocked")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun BaseMainnetRpcAssetListCard(
    uiState: AnikaUiState,
    onRefreshWallet: () -> Unit
) {
    val chain = uiState.chain
    val snap = chain.walletSnapshot

    TerminalCard(highlightBorder = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "BASE MAINNET RPC ASSETS (Web3j)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Chain ID: 8453 · Multi-Endpoint RPC",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onRefreshWallet,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("refresh_rpc_assets_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh RPC Assets"
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Refresh")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (chain.isRefreshingWallet) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text("Querying Base Mainnet via Web3j...", style = MaterialTheme.typography.bodyMedium)
            }
        } else if (snap != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(label = "ETH", tone = StatusTone.VOLT)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ether (Base Mainnet)",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Wei: ${snap.weiBalance}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${snap.ethBalance.toPlainString()} ETH",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Block #${snap.latestBlockNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (uiState.assets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Tokenized Asset Registry (${uiState.assets.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                uiState.assets.take(3).forEach { asset ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(label = asset.tokenSymbol, tone = StatusTone.SUCCESS)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = asset.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Supply: ${asset.tokenSupply} · Unit: $${asset.tokenUnitPriceUsd}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatUsd(asset.valuationUsd),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        } else {
            Text(
                text = "Wallet snapshot not available. Tap Refresh to query Web3j RPC.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
