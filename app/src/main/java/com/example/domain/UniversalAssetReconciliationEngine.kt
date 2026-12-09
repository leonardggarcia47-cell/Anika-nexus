package com.example.domain

import com.example.data.local.AssetEntity
import java.util.Locale

// ==============================================================================
// ANIKA NEXUS — Universal Asset Portfolio Reconciliation & Multi-Source Importer
// Assigns permanent deterministic Universal Asset IDs (UAI-ANIKA-...) across:
// - Room DB Master IP & Media Catalog (AssetEntity)
// - Physical 1:1:1 Ocean Asset Forge & Portfolio Assets (UniversalPortfolioAsset)
// - Garcia Sounds / Suno Catalog (all 44 real tracks with version-preserving dedup)
// - Coinbase CDP Smart Contract Factory Deployments (CdpDeploymentRecord)
// - All 4 Google Sheets Inventory Tabs (real CSV/TSV parser; zero fake rows)
// Strictly separates owner-declared valuation, independent appraisals & market obs.
// ==============================================================================

enum class UniversalAssetSource(val code: String, val label: String) {
    ROOM_CATALOG("RM", "Master IP & Media DB"),
    PHYSICAL_PORTFOLIO("PHY", "1:1:1 Asset Portfolio"),
    SUNO_MUSIC("SUNO", "Suno & Garcia Sounds"),
    SMART_CONTRACT("SC", "Smart Contract Registry"),
    GOOGLE_SHEET_TAB_1("GS1", "Google Sheet · Tab 1 (Audio/Music)"),
    GOOGLE_SHEET_TAB_2("GS2", "Google Sheet · Tab 2 (Video/Media)"),
    GOOGLE_SHEET_TAB_3("GS3", "Google Sheet · Tab 3 (IP/Software/Docs)"),
    GOOGLE_SHEET_TAB_4("GS4", "Google Sheet · Tab 4 (Physical/Real Estate/Vehicles)")
}

enum class ReconciliationStatus(val label: String) {
    IMPORTED_VERIFIED("Imported & Verified"),
    MATCHED_NFT("Matched 1:1 NFT"),
    MATCHED_CONTRACT("Matched Smart Contract"),
    VERSION_VARIANT("Distinct Version Preserved"),
    AWAITING_RECONCILIATION("Awaiting Reconciliation")
}

data class ReconciledUniversalAsset(
    val universalAssetId: String,
    val title: String,
    val category: String,
    val source: UniversalAssetSource,
    val sourceAccountLabel: String,
    val sourceRecordRef: String,
    val physicalSerialNumber: String = "",
    val digitalIdentityId: String = "",
    val nftContractAddress: String? = null,
    val nftTokenId: String? = null,
    val smartContractAddress: String? = null,
    val chainId: Long = AnikaConstants.BASE_CHAIN_ID,
    val ownershipDocRef: String = "",
    // Strictly separated valuation fields (never commingled)
    val ownerDeclaredValuationUsd: Double? = null,
    val independentAppraisalUsd: Double? = null,
    val marketObservationUsd: Double? = null,
    val royaltyBps: Int? = null,
    val licensingSummary: String = "",
    val collateralStatus: String = "UNLOCKED · AVAILABLE",
    val versionTag: String = "v1",
    val isVersionVariant: Boolean = false,
    val duplicateGroupKey: String = "",
    val supportingDocCount: Int = 0,
    val verificationNote: String = "",
    val status: ReconciliationStatus = ReconciliationStatus.IMPORTED_VERIFIED,
    val updatedAtMillis: Long = 0L
)

data class ReconciliationSummary(
    val totalRecords: Int,
    val bySource: Map<UniversalAssetSource, Int>,
    val matchedNfts: Int,
    val matchedContracts: Int,
    val versionVariantsPreserved: Int,
    val awaitingReconciliation: Int,
    val exactDuplicatesSkipped: Int,
    val totalOwnerDeclaredUsd: Double,
    val totalIndependentAppraisalUsd: Double,
    val totalMarketObservationUsd: Double
)

object UniversalAssetReconciliationEngine {

    val GOOGLE_SHEET_TABS = listOf(
        UniversalAssetSource.GOOGLE_SHEET_TAB_1,
        UniversalAssetSource.GOOGLE_SHEET_TAB_2,
        UniversalAssetSource.GOOGLE_SHEET_TAB_3,
        UniversalAssetSource.GOOGLE_SHEET_TAB_4
    )

    fun buildUniversalAssetId(source: UniversalAssetSource, canonicalKey: String): String {
        val digest = UniversalPlatformFoundationEngine.sha256Hex(
            "${source.code}|${canonicalKey.trim().lowercase(Locale.US)}"
        )
        return "UAI-ANIKA-${source.code}-${digest.take(8).uppercase(Locale.US)}"
    }

    fun reconcileAllSources(
        roomAssets: List<AssetEntity>,
        portfolioAssets: List<UniversalPortfolioAsset>,
        cdpDeployments: List<CdpDeploymentRecord>,
        collateralPositions: List<IpCollateralPosition> = emptyList(),
        sunoTracks: List<SunoTrack> = SunoCatalog.tracks,
        importedSheetRecords: List<ReconciledUniversalAsset> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
        songIpRecords: List<SongIpAssetRecord> = emptyList()
    ): Pair<List<ReconciledUniversalAsset>, ReconciliationSummary> {
        val out = mutableListOf<ReconciledUniversalAsset>()
        val seenIds = mutableSetOf<String>()
        val titleCounts = mutableMapOf<String, Int>()
        var skippedExact = 0

        fun addUnique(rec: ReconciledUniversalAsset) {
            if (!seenIds.add(rec.universalAssetId)) {
                skippedExact++
                return
            }
            val groupKey = normalizeTitleKey(rec.title)
            val count = (titleCounts[groupKey] ?: 0) + 1
            titleCounts[groupKey] = count
            val finalRec = if (count > 1) {
                rec.copy(
                    isVersionVariant = true,
                    versionTag = if (rec.versionTag == "v1") "v$count" else rec.versionTag,
                    duplicateGroupKey = groupKey,
                    status = if (rec.status == ReconciliationStatus.IMPORTED_VERIFIED) {
                        ReconciliationStatus.VERSION_VARIANT
                    } else rec.status
                )
            } else {
                rec.copy(duplicateGroupKey = groupKey)
            }
            out.add(finalRec)
        }

        val lockedAssetIds = collateralPositions
            .filter { it.isLocked && !it.isLiquidated }
            .mapNotNull { it.assetRowId }
            .toSet()
        val deploymentsByIdentity = cdpDeployments
            .filter { !it.linkedDigitalIdentityId.isNullOrBlank() }
            .associateBy { it.linkedDigitalIdentityId!! }

        // 1. Physical / 1:1:1 Universal Portfolio Assets (Ocean Asset Forge, Pearls, Real Estate, Vehicles, IP)
        portfolioAssets.forEach { p ->
            val linkedContract = deploymentsByIdentity[p.digitalIdentityId]
            val nftAddr = p.nftLink.contractAddress.takeIf { it.isNotBlank() } ?: linkedContract?.deployedAddress
            val nftToken = p.nftLink.tokenId.takeIf { it.isNotBlank() }
            val hasNft = !nftToken.isNullOrBlank() && !nftAddr.isNullOrBlank()
            val status = when {
                hasNft -> ReconciliationStatus.MATCHED_NFT
                linkedContract?.deployedAddress != null -> ReconciliationStatus.MATCHED_CONTRACT
                p.identitySpec.serialNumber.isBlank() -> ReconciliationStatus.AWAITING_RECONCILIATION
                else -> ReconciliationStatus.IMPORTED_VERIFIED
            }
            addUnique(
                ReconciledUniversalAsset(
                    universalAssetId = buildUniversalAssetId(UniversalAssetSource.PHYSICAL_PORTFOLIO, p.digitalIdentityId),
                    title = p.title,
                    category = p.assetClass.label,
                    source = UniversalAssetSource.PHYSICAL_PORTFOLIO,
                    sourceAccountLabel = p.ownerName,
                    sourceRecordRef = p.digitalIdentityId,
                    physicalSerialNumber = p.identitySpec.serialNumber,
                    digitalIdentityId = p.digitalIdentityId,
                    nftContractAddress = nftAddr,
                    nftTokenId = nftToken,
                    smartContractAddress = linkedContract?.deployedAddress,
                    chainId = p.nftLink.chainId,
                    ownershipDocRef = p.nftLink.legalAgreementRef.ifBlank { p.custodyStatus },
                    ownerDeclaredValuationUsd = p.ownerDeclaredValuationUsd,
                    independentAppraisalUsd = p.independentAppraisalUsd,
                    licensingSummary = "Repro=${p.licensing.reproduction.name}, Display=${p.licensing.displayExhibition.name}, Comm=${p.licensing.commercialUse.name}",
                    collateralStatus = if (p.linkedRoomAssetId != null && p.linkedRoomAssetId in lockedAssetIds) "ONCHAIN_COLLATERAL_LOCKED" else "UNLOCKED · AVAILABLE",
                    versionTag = "rev${p.revisionCount}",
                    supportingDocCount = p.identitySpec.photoRefs.size + p.gemologicalReports.size,
                    verificationNote = "${p.verificationStatus.label} · ${p.provenanceChain.size} provenance entries",
                    status = status,
                    updatedAtMillis = p.updatedAtMillis
                )
            )
        }

        // 2. Room DB Master IP & Media Catalog (AssetEntity)
        val importedRoomIds = portfolioAssets.mapNotNull { it.linkedRoomAssetId }.toSet()
        roomAssets.forEach { r ->
            val key = r.assetId.ifBlank { "room-${r.id}-${r.sha256Digest.take(12)}" }
            val anchoredTx = r.onChainTxHash?.takeIf { it.isNotBlank() } ?: r.anchorTxHash?.takeIf { it.isNotBlank() }
            val status = when {
                r.id in importedRoomIds -> ReconciliationStatus.IMPORTED_VERIFIED
                r.isAnchored && anchoredTx != null -> ReconciliationStatus.MATCHED_CONTRACT
                r.sha256Digest.isBlank() -> ReconciliationStatus.AWAITING_RECONCILIATION
                else -> ReconciliationStatus.IMPORTED_VERIFIED
            }
            addUnique(
                ReconciledUniversalAsset(
                    universalAssetId = buildUniversalAssetId(UniversalAssetSource.ROOM_CATALOG, key),
                    title = r.title,
                    category = r.category,
                    source = UniversalAssetSource.ROOM_CATALOG,
                    sourceAccountLabel = AnikaConstants.ORG_NAME,
                    sourceRecordRef = "room:${r.id}",
                    digitalIdentityId = r.assetId.ifBlank { "ROOM-IP-${r.id}" },
                    smartContractAddress = if (r.isAnchored) AnikaConstants.GARCIA_CONTRACT_ADDRESS else null,
                    chainId = AnikaConstants.BASE_CHAIN_ID,
                    ownershipDocRef = anchoredTx ?: "Unanchored Room record",
                    ownerDeclaredValuationUsd = r.valuationUsd.takeIf { it > 0.0 },
                    collateralStatus = if (r.id in lockedAssetIds) "ONCHAIN_COLLATERAL_LOCKED" else "UNLOCKED · AVAILABLE",
                    supportingDocCount = if (r.sha256Digest.isNotBlank()) 1 else 0,
                    verificationNote = if (r.isAnchored) "Anchored block #${r.receiptBlock ?: r.confirmedBlockNumber ?: "pending"}" else "SHA-256 cataloged",
                    status = status,
                    updatedAtMillis = r.createdAt
                )
            )
        }

        // 3. Suno / Garcia Sounds real catalog (all bundled + live-imported songs, linked with individual Song IP records)
        val songIpByCatalogId = songIpRecords
            .filter { !it.existingSunoCatalogId.isNullOrBlank() }
            .associateBy { it.existingSunoCatalogId!! }
        val consumedCatalogIds = mutableSetOf<String>()
        sunoTracks.forEach { t ->
            consumedCatalogIds.add(t.id)
            val ipRec = songIpByCatalogId[t.id]
            val canonical = "${t.id}|${t.artist}|${t.duration}|${t.model}"
            val techSummary = ipRec?.let { " · ${it.linkedTechIds.size} linked techs" }.orEmpty()
            addUnique(
                ReconciledUniversalAsset(
                    universalAssetId = ipRec?.universalAssetId?.ifBlank { null }
                        ?: buildUniversalAssetId(UniversalAssetSource.SUNO_MUSIC, canonical),
                    title = ipRec?.officialTitle ?: t.title,
                    category = "Audio / Music Master",
                    source = UniversalAssetSource.SUNO_MUSIC,
                    sourceAccountLabel = ipRec?.artistCreator ?: t.artist,
                    sourceRecordRef = ipRec?.sunoTrackId ?: t.id,
                    digitalIdentityId = ipRec?.ipAssetId ?: "GSOUNDS-${t.id.uppercase(Locale.US)}",
                    chainId = AnikaConstants.BASE_CHAIN_ID,
                    ownershipDocRef = ipRec?.sourceUrl ?: "ISRC ${AnikaConstants.ISRC_CODE} · ${t.artist}",
                    royaltyBps = 1000,
                    licensingSummary = "Garcia Sounds master · ${t.model} (${ipRec?.runtime?.ifBlank { t.duration } ?: t.duration})$techSummary",
                    versionTag = "${t.model} · ${ipRec?.runtime?.ifBlank { t.duration } ?: t.duration}",
                    supportingDocCount = 1 + (ipRec?.linkedTechIds?.size ?: 0),
                    verificationNote = "${ipRec?.playsCount ?: t.plays} plays · ${ipRec?.likesCount ?: t.likes} likes · ${ipRec?.artistCreator ?: t.artist}",
                    status = ReconciliationStatus.IMPORTED_VERIFIED,
                    updatedAtMillis = ipRec?.updatedAtMillis?.takeIf { it > 0L } ?: nowMillis
                )
            )
        }
        songIpRecords
            .filter { it.existingSunoCatalogId == null || it.existingSunoCatalogId !in consumedCatalogIds }
            .forEach { s ->
                addUnique(
                    ReconciledUniversalAsset(
                        universalAssetId = s.universalAssetId,
                        title = s.officialTitle,
                        category = "Audio / Music Master",
                        source = UniversalAssetSource.SUNO_MUSIC,
                        sourceAccountLabel = s.artistCreator,
                        sourceRecordRef = s.sunoTrackId,
                        digitalIdentityId = s.ipAssetId,
                        chainId = AnikaConstants.BASE_CHAIN_ID,
                        ownershipDocRef = s.sourceUrl,
                        royaltyBps = 1000,
                        licensingSummary = "Garcia Sounds master · ${s.modelVersion.ifBlank { "Suno" }} (${s.runtime.ifBlank { "Pending" }}) · ${s.linkedTechIds.size} linked techs",
                        versionTag = "v${s.versionNumber} · ${s.runtime.ifBlank { "Pending" }}",
                        supportingDocCount = 1 + s.linkedTechIds.size,
                        verificationNote = s.retrievalStatus.label,
                        status = ReconciliationStatus.IMPORTED_VERIFIED,
                        updatedAtMillis = s.updatedAtMillis
                    )
                )
            }

        // 4. Smart Contract Factory Deployments
        cdpDeployments.forEach { d ->
            addUnique(
                ReconciledUniversalAsset(
                    universalAssetId = buildUniversalAssetId(UniversalAssetSource.SMART_CONTRACT, d.deploymentId),
                    title = "${d.contractName} (${d.contractSymbol})",
                    category = "Smart Contract · ${d.contractKind.standard}",
                    source = UniversalAssetSource.SMART_CONTRACT,
                    sourceAccountLabel = d.ownerWallet,
                    sourceRecordRef = d.deploymentId,
                    physicalSerialNumber = d.linkedSerialNumber.orEmpty(),
                    digitalIdentityId = d.linkedDigitalIdentityId.orEmpty(),
                    smartContractAddress = d.deployedAddress ?: d.predictedAddress,
                    chainId = d.network.chainId,
                    ownershipDocRef = d.txHash ?: d.status.label,
                    royaltyBps = d.royaltyBps,
                    licensingSummary = d.gasMode.label,
                    versionTag = "v${d.version}",
                    supportingDocCount = if (d.baseScanVerified) 2 else 1,
                    verificationNote = if (d.baseScanVerified) "BaseScan verified (${d.baseScanGuid})" else d.status.label,
                    status = if (d.deployedAddress != null) ReconciliationStatus.MATCHED_CONTRACT else ReconciliationStatus.AWAITING_RECONCILIATION,
                    updatedAtMillis = d.updatedAtMillis
                )
            )
        }

        // 5. Previously imported Google Sheets inventory rows (4 tabs)
        importedSheetRecords.forEach { addUnique(it) }

        val summary = ReconciliationSummary(
            totalRecords = out.size,
            bySource = UniversalAssetSource.entries.associateWith { src -> out.count { it.source == src } },
            matchedNfts = out.count { it.status == ReconciliationStatus.MATCHED_NFT || !it.nftTokenId.isNullOrBlank() },
            matchedContracts = out.count { !it.smartContractAddress.isNullOrBlank() },
            versionVariantsPreserved = out.count { it.isVersionVariant },
            awaitingReconciliation = out.count { it.status == ReconciliationStatus.AWAITING_RECONCILIATION },
            exactDuplicatesSkipped = skippedExact,
            totalOwnerDeclaredUsd = out.sumOf { it.ownerDeclaredValuationUsd ?: 0.0 },
            totalIndependentAppraisalUsd = out.sumOf { it.independentAppraisalUsd ?: 0.0 },
            totalMarketObservationUsd = out.sumOf { it.marketObservationUsd ?: 0.0 }
        )
        return out to summary
    }

    /**
     * Parses pasted/exported CSV or TSV rows from any of the 4 Google Sheets inventory tabs.
     * Supports header auto-detection (title/name, category, serial, account/source, owner_valuation,
     * independent_appraisal, market_price, nft_contract, token_id, doc_ref, version).
     */
    fun importGoogleSheetsTabCsv(
        tab: UniversalAssetSource,
        rawText: String,
        accountLabel: String = "Google Drive / Sheets",
        nowMillis: Long = System.currentTimeMillis()
    ): Result<List<ReconciledUniversalAsset>> {
        if (tab !in GOOGLE_SHEET_TABS) {
            return Result.failure(IllegalArgumentException("Select one of the 4 Google Sheets inventory tabs."))
        }
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) {
            return Result.failure(IllegalArgumentException("Provide a header row plus at least one data row (CSV or TSV)."))
        }
        val delimiter = if (lines.first().contains('\t')) '\t' else ','
        val headers = splitCsvLine(lines.first(), delimiter).map { it.trim().lowercase(Locale.US) }
        val titleIdx = headers.indexOfFirst { it in setOf("title", "name", "asset", "asset_name", "song", "file_name") }
        if (titleIdx < 0) {
            return Result.failure(IllegalArgumentException("Header must contain a title/name/asset_name column."))
        }
        fun col(row: List<String>, vararg names: String, exclude: Set<String> = emptySet()): String {
            val idx = headers.indexOfFirst { h ->
                exclude.none { h.contains(it) } && names.any { h == it || h.contains(it) }
            }
            return if (idx in row.indices) row[idx].trim() else ""
        }
        fun num(row: List<String>, vararg names: String, exclude: Set<String> = emptySet()): Double? =
            col(row, *names, exclude = exclude).replace("$", "").replace(",", "").trim().toDoubleOrNull()?.takeIf { it >= 0.0 }

        val parsed = mutableListOf<ReconciledUniversalAsset>()
        for (i in 1 until lines.size) {
            val row = splitCsvLine(lines[i], delimiter)
            val title = row.getOrNull(titleIdx)?.trim().orEmpty()
            if (title.isEmpty()) continue
            val category = col(row, "category", "type", "class").ifBlank { tab.label }
            val serial = col(row, "serial", "vin", "parcel", "isrc")
            val version = col(row, "version", "cut", "duration", "rev").ifBlank { "v1" }
            val rowAccount = col(row, "account", "email", "owner", exclude = setOf("val", "declared")).ifBlank { accountLabel.trim().ifBlank { "Google Sheets" } }
            val nftContract = col(row, "nft_contract", "contract").takeIf { CoinbaseContractFactoryEngine.isValidEvmAddress(it) }
            val tokenId = col(row, "token_id", "tokenid").takeIf { it.isNotBlank() }
            val docRef = col(row, "doc", "url", "drive", "file_id")
            val ownerVal = num(row, "owner_val", "declared", "valuation", "price", exclude = setOf("market", "appraisal", "independent"))
            val appraisalVal = num(row, "appraisal", "independent")
            val marketVal = num(row, "market")
            val canonicalKey = "${tab.code}|$title|$serial|$version|$rowAccount|$i"
            parsed.add(
                ReconciledUniversalAsset(
                    universalAssetId = buildUniversalAssetId(tab, canonicalKey),
                    title = title,
                    category = category,
                    source = tab,
                    sourceAccountLabel = rowAccount,
                    sourceRecordRef = "${tab.code}:row_${i + 1}",
                    physicalSerialNumber = serial,
                    nftContractAddress = nftContract,
                    nftTokenId = tokenId,
                    smartContractAddress = nftContract,
                    ownershipDocRef = docRef.ifBlank { "Imported from ${tab.label}" },
                    ownerDeclaredValuationUsd = ownerVal,
                    independentAppraisalUsd = appraisalVal,
                    marketObservationUsd = marketVal,
                    versionTag = version,
                    supportingDocCount = if (docRef.isNotBlank()) 1 else 0,
                    verificationNote = "Imported CSV row #${i + 1} (${tab.code})",
                    status = when {
                        nftContract != null && tokenId != null -> ReconciliationStatus.MATCHED_NFT
                        serial.isNotBlank() || docRef.isNotBlank() -> ReconciliationStatus.IMPORTED_VERIFIED
                        else -> ReconciliationStatus.AWAITING_RECONCILIATION
                    },
                    updatedAtMillis = nowMillis
                )
            )
        }
        if (parsed.isEmpty()) return Result.failure(IllegalArgumentException("No valid asset rows found."))
        return Result.success(parsed)
    }

    private fun normalizeTitleKey(title: String): String =
        title.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    result.add(cur.toString())
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
        }
        result.add(cur.toString())
        return result
    }
}
