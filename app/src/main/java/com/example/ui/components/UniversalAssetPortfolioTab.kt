package com.example.ui.components

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AssetEntity
import com.example.domain.NftLinkStatus
import com.example.domain.PhysicalAssetForgeEngine
import com.example.domain.PortfolioAssetClass
import com.example.domain.SpecimenVerificationStatus
import com.example.domain.UniversalPortfolioAsset
import com.example.ui.AssetPortfolioUiActions
import com.example.ui.MainnetExecutionUiState
import com.example.ui.SunoIpTechUiActions
import com.example.util.DriveDocumentCategory
import java.util.Locale

@Composable
fun UniversalAssetPortfolioTab(
    state: MainnetExecutionUiState,
    roomAssets: List<AssetEntity>,
    defaultOwnerWallet: String,
    actions: AssetPortfolioUiActions,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit,
    sunoIpActions: SunoIpTechUiActions = SunoIpTechUiActions()
) {
    var portfolioSectionMode by rememberSaveable { mutableStateOf("FORGE") } // "FORGE" | "SUNO_IP"
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedClassFilter by rememberSaveable { mutableStateOf("ALL") }
    var selectedNftFilter by rememberSaveable { mutableStateOf("ALL") }
    var showLegalNotice by rememberSaveable { mutableStateOf(false) }
    var showRoomBridge by rememberSaveable { mutableStateOf(true) }

    var showRegisterDialog by rememberSaveable { mutableStateOf(false) }
    var registerInitialClass by rememberSaveable { mutableStateOf(PortfolioAssetClass.GIANT_CLAM_PEARL.name) }
    var editingAssetId by rememberSaveable { mutableStateOf<String?>(null) }
    var inspectingAssetId by rememberSaveable { mutableStateOf<String?>(null) }

    val portfolioAssets = state.portfolioAssets
    val summary = remember(portfolioAssets) {
        PhysicalAssetForgeEngine.computePortfolioSummary(portfolioAssets)
    }

    val filteredAssets = remember(portfolioAssets, searchQuery, selectedClassFilter, selectedNftFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        portfolioAssets.filter { asset ->
            val classOk = selectedClassFilter == "ALL" || asset.assetClass.name == selectedClassFilter
            val nftOk = selectedNftFilter == "ALL" || asset.nftLink.status.name == selectedNftFilter
            val queryOk = q.isEmpty() ||
                asset.title.lowercase(Locale.US).contains(q) ||
                asset.digitalIdentityId.lowercase(Locale.US).contains(q) ||
                asset.identitySpec.serialNumber.lowercase(Locale.US).contains(q) ||
                asset.ownerName.lowercase(Locale.US).contains(q) ||
                asset.identitySpec.speciesOrMaterial.lowercase(Locale.US).contains(q)
            classOk && nftOk && queryOk
        }
    }

    val linkedRoomIds = remember(portfolioAssets) {
        portfolioAssets.mapNotNull { it.linkedRoomAssetId }.toSet()
    }
    val unimportedRoomAssets = remember(roomAssets, linkedRoomIds) {
        roomAssets.filter { it.id !in linkedRoomIds }
    }

    val inspectingAsset = remember(portfolioAssets, inspectingAssetId) {
        portfolioAssets.firstOrNull { it.digitalIdentityId == inspectingAssetId }
    }
    val editingAsset = remember(portfolioAssets, editingAssetId) {
        portfolioAssets.firstOrNull { it.digitalIdentityId == editingAssetId }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tab_content_asset_portfolio"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = stringResource(R.string.asset_portfolio_title),
                subtitle = stringResource(R.string.asset_portfolio_subtitle),
                trailing = {
                    Button(
                        onClick = {
                            registerInitialClass = PortfolioAssetClass.GIANT_CLAM_PEARL.name
                            showRegisterDialog = true
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_portfolio_register_asset")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Register")
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = portfolioSectionMode == "FORGE",
                    onClick = { portfolioSectionMode = "FORGE" },
                    label = { Text("1:1:1 Physical & Forge Assets (${portfolioAssets.size})") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("chip_portfolio_mode_forge")
                )
                FilterChip(
                    selected = portfolioSectionMode == "SUNO_IP",
                    onClick = { portfolioSectionMode = "SUNO_IP" },
                    label = { Text("Suno Song IP & Tech (${state.sunoSongIpRecords.size})") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("chip_portfolio_mode_suno_ip")
                )
            }
        }

        if (portfolioSectionMode == "SUNO_IP") {
            item {
                SunoSongIpAndTechSectionHost(
                    songs = state.sunoSongIpRecords,
                    technologies = state.sunoTechRecords,
                    importRuns = state.sunoImportRuns,
                    integrityReport = state.sunoIntegrityReport,
                    isLiveFetching = state.sunoLiveFetchBusy,
                    statusMessage = state.sunoInventoryStatusMessage,
                    errorMessage = state.sunoInventoryErrorMessage,
                    actions = sunoIpActions,
                    onSaveReportToDrive = onSaveReportToDrive
                )
            }
        } else {

        // Feedback banners
        state.portfolioStatusMessage?.let { msg ->
            item {
                TerminalCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = actions.onClearMessages,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss status message")
                        }
                    }
                }
            }
        }
        state.portfolioErrorMessage?.let { err ->
            item {
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = actions.onClearMessages,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss error message")
                        }
                    }
                }
            }
        }

        // KPI Summary Strip + Strict Valuation Separation
        item {
            TerminalCard(highlightBorder = summary.totalAssets > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(label = "1:1:1 OCEAN ASSET FORGE", tone = StatusTone.VOLT)
                    StatusPill(
                        label = if (state.portfolioLoadedFromKeystore) "KEYSTORE AES-256" else "LOCAL SEALED",
                        tone = StatusTone.SUCCESS
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("PORTFOLIO", summary.totalAssets.toString(), modifier = Modifier.weight(1f))
                    MetricTile("PEARLS", summary.giantClamPearlCount.toString(), modifier = Modifier.weight(1f))
                    MetricTile("PHYSICAL", (summary.physicalCount + summary.collectibleCount + summary.researchSpecimenCount).toString(), modifier = Modifier.weight(1f))
                    MetricTile("1:1 NFTs", (summary.mintedVerifiedCount + summary.transferredCount).toString(), modifier = Modifier.weight(1f), valueColor = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "OWNER-DECLARED* (${summary.ownerDeclaredCount})",
                        value = formatUsd(summary.totalOwnerDeclaredUsd),
                        modifier = Modifier.weight(1f),
                        valueColor = MaterialTheme.colorScheme.onSurface
                    )
                    MetricTile(
                        label = "IND. APPRAISED (${summary.independentAppraisalCount})",
                        value = formatUsd(summary.totalIndependentAppraisalUsd),
                        modifier = Modifier.weight(1f),
                        valueColor = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "*Owner-declared figures are self-reported and kept strictly separate from independent appraisals or gemological estimates.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = actions.onExportValuationReport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_export_valuation_report")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export Comprehensive Valuation Report (JSON & CSV)")
                }
            }
        }

        // Expandable Legal Distinction Notice
        item {
            TerminalCard(
                modifier = Modifier
                    .clickable { showLegalNotice = !showLegalNotice }
                    .testTag("card_portfolio_legal_notice")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Filled.Gavel,
                            contentDescription = "Legal notice",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "1:1:1 Legal Ownership & NFT Distinction",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = if (showLegalNotice) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showLegalNotice) "Collapse legal notice" else "Expand legal notice"
                    )
                }
                if (showLegalNotice) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = PhysicalAssetForgeEngine.LEGAL_EFFECT_DISCLAIMER,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Licensing scopes (reproduction, display/exhibition, commercial use, and intellectual property) are tracked independently from physical asset title and ERC-721 token ownership.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Search & Filter Controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search serial, ID, specimen, owner") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_portfolio_search")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedClassFilter == "ALL",
                        onClick = { selectedClassFilter = "ALL" },
                        label = { Text("All (${portfolioAssets.size})") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_portfolio_class_all")
                    )
                    PortfolioAssetClass.entries.forEach { cls ->
                        val count = portfolioAssets.count { it.assetClass == cls }
                        FilterChip(
                            selected = selectedClassFilter == cls.name,
                            onClick = { selectedClassFilter = cls.name },
                            label = { Text("${cls.label} ($count)") },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("chip_portfolio_class_${cls.code.lowercase(Locale.US)}")
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedNftFilter == "ALL",
                        onClick = { selectedNftFilter = "ALL" },
                        label = { Text("Any NFT Status") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    NftLinkStatus.entries.forEach { st ->
                        FilterChip(
                            selected = selectedNftFilter == st.name,
                            onClick = { selectedNftFilter = st.name },
                            label = { Text(st.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        // Empty State or Registered Assets List
        if (filteredAssets.isEmpty()) {
            item {
                TerminalCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (portfolioAssets.isEmpty()) {
                                "No Physical or Forged Assets Registered Yet"
                            } else {
                                "No assets match the active filters"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (portfolioAssets.isEmpty()) {
                                "Start with a documented giant-clam pearl or specimen. Each record enforces one physical asset → one digital identity → one linked ERC-721 NFT with zero placeholder data."
                            } else {
                                "Clear search or filter chips to view all registered portfolio items."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    registerInitialClass = PortfolioAssetClass.GIANT_CLAM_PEARL.name
                                    showRegisterDialog = true
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_portfolio_register_pearl_empty")
                            ) {
                                Text("Register Giant-Clam Pearl")
                            }
                            if (portfolioAssets.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedClassFilter = "ALL"
                                        selectedNftFilter = "ALL"
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Reset Filters") }
                            }
                        }
                    }
                }
            }
        } else {
            items(filteredAssets, key = { it.digitalIdentityId }) { asset ->
                PortfolioAssetCard(
                    asset = asset,
                    onInspect = { inspectingAssetId = asset.digitalIdentityId },
                    onEdit = { editingAssetId = asset.digitalIdentityId }
                )
            }
        }

        // Existing Room IP Registry read-through & promotion bridge
        if (unimportedRoomAssets.isNotEmpty()) {
            item {
                TerminalCard(
                    modifier = Modifier.clickable { showRoomBridge = !showRoomBridge }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "IP REGISTRY BRIDGE (${unimportedRoomAssets.size} UNLINKED)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Promote existing Room IP Registry records into editable 1:1:1 portfolio entries.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (showRoomBridge) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle IP registry bridge"
                        )
                    }
                    if (showRoomBridge) {
                        Spacer(Modifier.height(10.dp))
                        unimportedRoomAssets.take(12).forEach { entity ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entity.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${entity.category} · ${entity.assetId.ifBlank { "ID #${entity.id}" }} · ${if (entity.isAnchored) "Anchored" else "Local"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { actions.onImportRoomAsset(entity) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_import_room_asset_${entity.id}")
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Import")
                                }
                            }
                        }
                    }
                }
            }
        }
        } // end FORGE mode
    }

    if (showRegisterDialog) {
        val initCls = runCatching { PortfolioAssetClass.valueOf(registerInitialClass) }
            .getOrDefault(PortfolioAssetClass.GIANT_CLAM_PEARL)
        RegisterOrEditPortfolioAssetDialog(
            initialAsset = null,
            defaultClass = initCls,
            defaultOwnerWallet = defaultOwnerWallet,
            onDismiss = { showRegisterDialog = false },
            onSubmit = { form ->
                actions.onRegisterAsset(form)
                showRegisterDialog = false
            }
        )
    }

    editingAsset?.let { current ->
        RegisterOrEditPortfolioAssetDialog(
            initialAsset = current,
            defaultClass = current.assetClass,
            defaultOwnerWallet = defaultOwnerWallet,
            onDismiss = { editingAssetId = null },
            onSubmit = { form ->
                actions.onUpdateAsset(current.digitalIdentityId, form)
                editingAssetId = null
            }
        )
    }

    inspectingAsset?.let { current ->
        AssetPortfolioDetailDialog(
            asset = current,
            onDismiss = { inspectingAssetId = null },
            onRequestEdit = {
                inspectingAssetId = null
                editingAssetId = current.digitalIdentityId
            },
            actions = actions,
            onSaveMetadataToDrive = { title, json ->
                onSaveReportToDrive(title, DriveDocumentCategory.IP_DOCUMENT, json)
            }
        )
    }
}

@Composable
private fun PortfolioAssetCard(
    asset: UniversalPortfolioAsset,
    onInspect: () -> Unit,
    onEdit: () -> Unit
) {
    val chainValid = remember(asset.provenanceChain) {
        PhysicalAssetForgeEngine.verifyProvenanceChain(asset.provenanceChain)
    }
    val verTone = when (asset.verificationStatus) {
        SpecimenVerificationStatus.EXPERT_VERIFIED -> StatusTone.SUCCESS
        SpecimenVerificationStatus.LAB_EXAMINED -> StatusTone.VOLT
        SpecimenVerificationStatus.PENDING_EXAM -> StatusTone.WARNING
        SpecimenVerificationStatus.DISPUTED -> StatusTone.ERROR
        SpecimenVerificationStatus.UNVERIFIED -> StatusTone.NEUTRAL
    }
    val nftTone = when (asset.nftLink.status) {
        NftLinkStatus.MINTED_VERIFIED -> StatusTone.SUCCESS
        NftLinkStatus.TRANSFERRED -> StatusTone.VOLT
        NftLinkStatus.MINT_STAGED -> StatusTone.WARNING
        NftLinkStatus.REGISTERED_ID_ONLY -> StatusTone.NEUTRAL
    }

    TerminalCard(
        highlightBorder = asset.nftLink.status == NftLinkStatus.MINTED_VERIFIED,
        modifier = Modifier
            .clickable(onClick = onInspect)
            .testTag("card_portfolio_asset_${asset.identitySpec.serialNumber}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(label = asset.assetClass.label.uppercase(Locale.US), tone = StatusTone.VOLT)
            StatusPill(label = asset.nftLink.status.label.uppercase(Locale.US), tone = nftTone)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = asset.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Serial: ${asset.identitySpec.serialNumber} · ID: ${asset.digitalIdentityId} · Rev #${asset.revisionCount}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (asset.assetClass.isPhysical) {
            val s = asset.identitySpec
            val weightLabel = if (s.weightGrams != null) {
                "${s.weightGrams} g (${s.weightCarats ?: PhysicalAssetForgeEngine.gramsToCarats(s.weightGrams)} ct)"
            } else {
                "Weight pending"
            }
            val dimsLabel = if (s.lengthMm != null || s.widthMm != null || s.heightMm != null) {
                "${s.lengthMm ?: "—"}×${s.widthMm ?: "—"}×${s.heightMm ?: "—"} mm"
            } else {
                "Dims pending"
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${s.speciesOrMaterial.ifBlank { asset.assetClass.label }} · $weightLabel · $dimsLabel · ${s.photoRefs.size} photo(s)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Identity SHA-256: ${asset.identityHashSha256.take(20)}…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Owner: ${asset.ownerName} · Custody: ${asset.custodyLocation.ifBlank { asset.custodyStatus }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(label = asset.verificationStatus.label, tone = verTone)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Verified,
                    contentDescription = "Provenance chain status",
                    tint = if (chainValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (chainValid) "${asset.provenanceChain.size} chained" else "CHAIN CHECK",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (chainValid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Owner-Decl*: ${asset.ownerDeclaredValuationUsd?.let { formatUsd(it) } ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Appraised: ${asset.independentAppraisalUsd?.let { formatUsd(it) } ?: "Unappraised"}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Edit") }
                Button(
                    onClick = onInspect,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Inspect") }
            }
        }
    }
}
