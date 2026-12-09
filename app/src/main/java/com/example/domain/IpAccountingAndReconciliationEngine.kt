package com.example.domain

import com.example.data.local.AssetEntity
import com.example.data.local.TrackedTransactionEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

enum class IpAssetCategory(val label: String) {
    MUSIC_CATALOG("Music Catalog & Masters"),
    TECHNOLOGY_SOFTWARE("Technology & Software IP"),
    PUBLISHING_LICENSING("Publishing & Licensing"),
    PATENT_TRADEMARK("Patents & Trademarks"),
    REAL_ESTATE_TREASURY("Real Estate & Treasury"),
    LUXURY_FLEET("Luxury Fleet & RWA"),
    OTHER_IP("Other Intellectual Property")
}

enum class ValuationSource(val label: String, val isIndependent: Boolean) {
    OWNER_DEFINED("OWNER-DEFINED (SELF-REPORTED)", false),
    INDEPENDENT_APPRAISAL("INDEPENDENT APPRAISAL", true),
    CONTRACT_ORACLE("ON-CHAIN ORACLE", true)
}

enum class VaultCollateralState(val label: String) {
    UNENCUMBERED("UNLOCKED · AVAILABLE"),
    LOCKED_ZERO_DEBT("ON-CHAIN LOCKED · $0 DEBT"),
    ENCUMBERED_WITH_DEBT("CREDIT ACTIVE"),
    IN_GRACE_PERIOD("14D GRACE PERIOD"),
    LIQUIDATABLE("LIQUIDATABLE"),
    LIQUIDATED("LIQUIDATED")
}

data class AppraisalAnnotation(
    val assetId: Long,
    val source: ValuationSource,
    val independentAppraisalUsd: Double? = null,
    val appraiserName: String = "",
    val appraisalDateIso: String = "",
    val notes: String = ""
)

data class IpAccountingRecord(
    val rowId: Long,
    val recordIdHex: String,
    val title: String,
    val rawCategory: String,
    val classifiedCategory: IpAssetCategory,
    val tokenSymbol: String,
    val tokenSupply: Double,
    val tokenUnitPriceUsd: Double,
    val ownerDefinedValuationUsd: Double,
    val independentAppraisalUsd: Double?,
    val valuationSource: ValuationSource,
    val ownerWalletAddress: String,
    val provenanceDigest: String,
    val contractAddress: String,
    val isAnchoredOnChain: Boolean,
    val anchorTxHash: String?,
    val confirmedBlockNumber: Long?,
    val collateralState: VaultCollateralState,
    val collateralDebtUsd: Double,
    val vaultRecordId: String?,
    val flags: List<String>
)

data class CategoryAccountingTotal(
    val category: IpAssetCategory,
    val assetCount: Int,
    val anchoredCount: Int,
    val encumberedCount: Int,
    val ownerDefinedTotalUsd: Double,
    val independentAppraisedTotalUsd: Double,
    val independentAppraisedCount: Int,
    val totalCollateralDebtUsd: Double
)

data class DuplicateAssetGroup(
    val reason: String, // DUPLICATE_RECORD_ID, DUPLICATE_DIGEST, DUPLICATE_TITLE_SYMBOL
    val matchKey: String,
    val assetRowIds: List<Long>,
    val titles: List<String>
)

data class MusicCatalogAccountingReport(
    val bundledPublicSunoCount: Int,
    val registeredMusicAssetCount: Int,
    val sunoTaggedAssetCount: Int,
    val customOrOtherMusicCount: Int,
    val anchoredMusicCount: Int,
    val lockedCollateralMusicCount: Int,
    val totalMusicOwnerDefinedUsd: Double,
    val totalMusicIndependentAppraisedUsd: Double,
    val duplicateMusicGroupsCount: Int,
    val missingRecordIdCount: Int
)

data class ReconciliationDiscrepancy(
    val severity: String, // INFO, WARN, ERROR
    val code: String,
    val subject: String,
    val detail: String
)

data class VaultReconciliationReport(
    val generatedAtMillis: Long,
    val totalRegistryAssets: Int,
    val totalVaultPositions: Int,
    val activeLockedPositions: Int,
    val liquidatedPositions: Int,
    val unencumberedAssetsCount: Int,
    val anchoredWithReceiptCount: Int,
    val pendingOnChainTxCount: Int,
    val ownerDefinedPortfolioTotalUsd: Double,
    val independentAppraisedTotalUsd: Double,
    val lockedCollateralValuationUsd: Double,
    val totalOutstandingDebtUsd: Double,
    val orphanVaultPositions: List<IpCollateralPosition>,
    val discrepancies: List<ReconciliationDiscrepancy>
)

data class MasterIpAccountingReport(
    val generatedAtMillis: Long,
    val totalAssets: Int,
    val totalAnchored: Int,
    val totalOwnerDefinedUsd: Double,
    val totalIndependentAppraisedUsd: Double,
    val independentAppraisedAssetCount: Int,
    val records: List<IpAccountingRecord>,
    val categoryTotals: List<CategoryAccountingTotal>,
    val duplicates: List<DuplicateAssetGroup>,
    val musicReport: MusicCatalogAccountingReport,
    val vaultReport: VaultReconciliationReport
)

/**
 * Integrated IP Asset Accounting & Vault Reconciliation Engine for ANIKA Nexus.
 *
 * Guarantees:
 * - Every [AssetEntity] produces an identifiable [IpAccountingRecord]; records are never silently
 *   omitted, merged, or overwritten.
 * - Owner-defined valuations are strictly separated from independent appraisals.
 * - Collateral encumbrance status is tracked separately from asset ownership & provenance.
 */
object IpAccountingAndReconciliationEngine {

    fun classifyCategory(rawCategory: String, title: String = ""): IpAssetCategory {
        val text = "${rawCategory.lowercase(Locale.US)} ${title.lowercase(Locale.US)}"
        return when {
            "music" in text || "suno" in text || "audio" in text || "master" in text || "song" in text || "isrc" in text || "garcia sounds" in text ->
                IpAssetCategory.MUSIC_CATALOG
            "software" in text || "protocol" in text || "code" in text || "saas" in text || "engine" in text || "app" in text || "tech" in text || "ai" in text ->
                IpAssetCategory.TECHNOLOGY_SOFTWARE
            "publish" in text || "licens" in text || "upc" in text || "jumpstr" in text || "sync" in text || "royalt" in text ->
                IpAssetCategory.PUBLISHING_LICENSING
            "patent" in text || "trademark" in text || "copyright" in text ->
                IpAssetCategory.PATENT_TRADEMARK
            "real estate" in text || "treasury" in text || "reserve" in text || "land" in text ->
                IpAssetCategory.REAL_ESTATE_TREASURY
            "fleet" in text || "lamborghini" in text || "vehicle" in text || "auto" in text || "luxury" in text ->
                IpAssetCategory.LUXURY_FLEET
            else -> IpAssetCategory.OTHER_IP
        }
    }

    fun buildMasterReport(
        assets: List<AssetEntity>,
        vaultPositions: List<IpCollateralPosition>,
        trackedTransactions: List<TrackedTransactionEntity>,
        appraisals: Map<Long, AppraisalAnnotation> = emptyMap(),
        expectedOwnerWallet: String = AnikaConstants.FOUNDER_WALLET_ADDRESS,
        catalogContractAddress: String = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
        nowMillis: Long = System.currentTimeMillis()
    ): MasterIpAccountingReport {
        val duplicates = detectDuplicates(assets)
        val duplicateRowIds = duplicates.flatMap { it.assetRowIds }.toSet()

        val txByAssetId = trackedTransactions.filter { it.assetId != null }.groupBy { it.assetId!! }
        val positionByRowId = vaultPositions.filter { it.assetRowId != null }.associateBy { it.assetRowId!! }
        val positionByRecordId = vaultPositions.associateBy { it.recordId.trim().lowercase(Locale.US) }

        val matchedPositionRecordIds = mutableSetOf<String>()
        val discrepancies = mutableListOf<ReconciliationDiscrepancy>()

        val records = assets.map { asset ->
            val resolvedRecordId = if (AnikaIpLiquidatorConnectorEngine.isValidBytes32(asset.assetId)) {
                asset.assetId.trim().lowercase(Locale.US)
            } else {
                AnikaIpLiquidatorConnectorEngine.computeRecordId("anika", asset.id.toString(), asset.title)
            }
            val pos = positionByRowId[asset.id] ?: positionByRecordId[resolvedRecordId]
            if (pos != null) {
                matchedPositionRecordIds.add(pos.recordId.trim().lowercase(Locale.US))
            }

            val annotation = appraisals[asset.id]
            val valSource = annotation?.source ?: ValuationSource.OWNER_DEFINED
            val independentUsd = annotation?.independentAppraisalUsd?.takeIf { it.isFinite() && it >= 0.0 }
            val ownerDefinedUsd = if (asset.valuationUsd.isFinite() && asset.valuationUsd >= 0.0) asset.valuationUsd else 0.0
            val ownerWallet = asset.signerAddress?.takeIf { it.isNotBlank() } ?: expectedOwnerWallet
            val txHash = asset.onChainTxHash?.takeIf { it.isNotBlank() } ?: asset.anchorTxHash?.takeIf { it.isNotBlank() }
            val blockNum = asset.confirmedBlockNumber ?: asset.receiptBlock
            val assetTxs = txByAssetId[asset.id].orEmpty()
            val hasConfirmedTx = blockNum != null && blockNum > 0L && TxHashValidator.isValidBaseTxHash(txHash.orEmpty())

            val collateralState = when {
                pos == null -> VaultCollateralState.UNENCUMBERED
                pos.isLiquidated -> VaultCollateralState.LIQUIDATED
                pos.loanDrawnUsd > 0.004 -> {
                    val eval = AnikaIpLiquidatorConnectorEngine.evaluateLiquidationStatus(pos, nowMillis)
                    when {
                        eval.eligible -> VaultCollateralState.LIQUIDATABLE
                        eval.status == CollateralHealthStatus.IN_GRACE_PERIOD -> VaultCollateralState.IN_GRACE_PERIOD
                        else -> VaultCollateralState.ENCUMBERED_WITH_DEBT
                    }
                }
                pos.isLocked -> VaultCollateralState.LOCKED_ZERO_DEBT
                else -> VaultCollateralState.UNENCUMBERED
            }

            val flags = mutableListOf<String>()
            if (!AnikaIpLiquidatorConnectorEngine.isValidBytes32(asset.assetId)) {
                flags.add("DERIVED_RECORD_ID")
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        severity = "INFO",
                        code = "MISSING_RECORD_ID",
                        subject = "#${asset.id} ${asset.title}",
                        detail = "Using deterministic keccak256 recordId ($resolvedRecordId); anchor to AnikaIPCatalog for immutable on-chain registration."
                    )
                )
            }
            if (asset.isAnchored && !hasConfirmedTx) {
                flags.add("ANCHOR_MISSING_RECEIPT")
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        severity = "ERROR",
                        code = "ANCHORED_MISSING_TX_HASH",
                        subject = "#${asset.id} ${asset.title}",
                        detail = "Asset is flagged anchored locally without a valid 66-char Base Mainnet tx hash and confirmed block number."
                    )
                )
            } else if (!asset.isAnchored) {
                flags.add("UNANCHORED")
            }
            if (assetTxs.any { it.status.equals("PENDING", ignoreCase = true) }) {
                flags.add("PENDING_RECEIPT")
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        severity = "WARN",
                        code = "UNCONFIRMED_PENDING_TX",
                        subject = "#${asset.id} ${asset.title}",
                        detail = "Has pending Base Mainnet transaction awaiting eth_getTransactionReceipt confirmation."
                    )
                )
            }
            if (asset.id in duplicateRowIds) {
                flags.add("DUPLICATE_MATCH")
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        severity = "WARN",
                        code = "DUPLICATE_ASSET_CANDIDATE",
                        subject = "#${asset.id} ${asset.title}",
                        detail = "Shares a recordId, digest, or title+symbol with another registry entry. Preserved without merging; review manually."
                    )
                )
            }
            if (!ownerWallet.equals(expectedOwnerWallet, ignoreCase = true)) {
                flags.add("OWNER_WALLET_DIFFERS")
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        severity = "WARN",
                        code = "OWNER_MISMATCH_VS_WALLET",
                        subject = "#${asset.id} ${asset.title}",
                        detail = "Recorded owner $ownerWallet differs from active wallet $expectedOwnerWallet."
                    )
                )
            }
            if (pos != null && !pos.isLiquidated && kotlin.math.abs(pos.valuationUsd - ownerDefinedUsd) > 1.0) {
                flags.add("VALUATION_MISMATCH_VS_VAULT")
                discrepancies.add(
                    ReconciliationDiscrepancy(
                        severity = "WARN",
                        code = "VALUATION_MISMATCH_VS_VAULT",
                        subject = "#${asset.id} ${asset.title}",
                        detail = "Registry owner valuation $${fmt(ownerDefinedUsd)} differs from vault valuation $${fmt(pos.valuationUsd)}."
                    )
                )
            }
            if (independentUsd == null && ownerDefinedUsd > 0.0) {
                flags.add("NO_INDEPENDENT_APPRAISAL")
            }

            IpAccountingRecord(
                rowId = asset.id,
                recordIdHex = resolvedRecordId,
                title = asset.title,
                rawCategory = asset.category,
                classifiedCategory = classifyCategory(asset.category, asset.title),
                tokenSymbol = asset.tokenSymbol,
                tokenSupply = asset.tokenSupply,
                tokenUnitPriceUsd = asset.tokenUnitPriceUsd,
                ownerDefinedValuationUsd = roundCents(ownerDefinedUsd),
                independentAppraisalUsd = independentUsd?.let { roundCents(it) },
                valuationSource = valSource,
                ownerWalletAddress = ownerWallet,
                provenanceDigest = asset.sha256Digest,
                contractAddress = catalogContractAddress,
                isAnchoredOnChain = asset.isAnchored && hasConfirmedTx,
                anchorTxHash = txHash,
                confirmedBlockNumber = blockNum,
                collateralState = collateralState,
                collateralDebtUsd = roundCents(pos?.loanDrawnUsd ?: 0.0),
                vaultRecordId = pos?.recordId,
                flags = flags
            )
        }

        // Flag orphan vault positions with no corresponding IP Registry row
        val orphanPositions = vaultPositions.filter {
            it.recordId.trim().lowercase(Locale.US) !in matchedPositionRecordIds
        }
        orphanPositions.forEach { orphan ->
            discrepancies.add(
                ReconciliationDiscrepancy(
                    severity = "ERROR",
                    code = "ORPHAN_VAULT_POSITION",
                    subject = orphan.assetTitle.ifBlank { orphan.recordId.take(14) },
                    detail = "Vault collateral position ${orphan.recordId.take(14)}… has no matching asset row in the Master IP Registry."
                )
            )
        }

        val categoryTotals = IpAssetCategory.entries.map { cat ->
            val group = records.filter { it.classifiedCategory == cat }
            CategoryAccountingTotal(
                category = cat,
                assetCount = group.size,
                anchoredCount = group.count { it.isAnchoredOnChain },
                encumberedCount = group.count { it.collateralState != VaultCollateralState.UNENCUMBERED && it.collateralState != VaultCollateralState.LIQUIDATED },
                ownerDefinedTotalUsd = roundCents(group.sumOf { it.ownerDefinedValuationUsd }),
                independentAppraisedTotalUsd = roundCents(group.sumOf { it.independentAppraisalUsd ?: 0.0 }),
                independentAppraisedCount = group.count { it.independentAppraisalUsd != null },
                totalCollateralDebtUsd = roundCents(group.sumOf { it.collateralDebtUsd })
            )
        }.filter { it.assetCount > 0 }

        val musicRecords = records.filter { it.classifiedCategory == IpAssetCategory.MUSIC_CATALOG }
        val sunoTagged = musicRecords.count {
            it.rawCategory.contains("suno", ignoreCase = true) || it.title.contains("suno_", ignoreCase = true)
        }
        val musicRowIds = musicRecords.map { it.rowId }.toSet()
        val musicReport = MusicCatalogAccountingReport(
            bundledPublicSunoCount = SunoCatalog.tracks.size,
            registeredMusicAssetCount = musicRecords.size,
            sunoTaggedAssetCount = sunoTagged,
            customOrOtherMusicCount = (musicRecords.size - sunoTagged).coerceAtLeast(0),
            anchoredMusicCount = musicRecords.count { it.isAnchoredOnChain },
            lockedCollateralMusicCount = musicRecords.count {
                it.collateralState != VaultCollateralState.UNENCUMBERED && it.collateralState != VaultCollateralState.LIQUIDATED
            },
            totalMusicOwnerDefinedUsd = roundCents(musicRecords.sumOf { it.ownerDefinedValuationUsd }),
            totalMusicIndependentAppraisedUsd = roundCents(musicRecords.sumOf { it.independentAppraisalUsd ?: 0.0 }),
            duplicateMusicGroupsCount = duplicates.count { grp -> grp.assetRowIds.any { it in musicRowIds } },
            missingRecordIdCount = musicRecords.count { "DERIVED_RECORD_ID" in it.flags }
        )

        val activeLocked = vaultPositions.filter { it.isLocked && !it.isLiquidated }
        val activeNonLiquidated = vaultPositions.filter { !it.isLiquidated }
        val vaultReport = VaultReconciliationReport(
            generatedAtMillis = nowMillis,
            totalRegistryAssets = records.size,
            totalVaultPositions = vaultPositions.size,
            activeLockedPositions = activeLocked.size,
            liquidatedPositions = vaultPositions.count { it.isLiquidated },
            unencumberedAssetsCount = records.count { it.collateralState == VaultCollateralState.UNENCUMBERED },
            anchoredWithReceiptCount = records.count { it.isAnchoredOnChain },
            pendingOnChainTxCount = trackedTransactions.count { it.status.equals("PENDING", ignoreCase = true) },
            ownerDefinedPortfolioTotalUsd = roundCents(records.sumOf { it.ownerDefinedValuationUsd }),
            independentAppraisedTotalUsd = roundCents(records.sumOf { it.independentAppraisalUsd ?: 0.0 }),
            lockedCollateralValuationUsd = roundCents(activeLocked.sumOf { it.valuationUsd }),
            totalOutstandingDebtUsd = roundCents(activeNonLiquidated.sumOf { it.loanDrawnUsd }),
            orphanVaultPositions = orphanPositions,
            discrepancies = discrepancies
        )

        return MasterIpAccountingReport(
            generatedAtMillis = nowMillis,
            totalAssets = records.size,
            totalAnchored = records.count { it.isAnchoredOnChain },
            totalOwnerDefinedUsd = vaultReport.ownerDefinedPortfolioTotalUsd,
            totalIndependentAppraisedUsd = vaultReport.independentAppraisedTotalUsd,
            independentAppraisedAssetCount = records.count { it.independentAppraisalUsd != null },
            records = records,
            categoryTotals = categoryTotals,
            duplicates = duplicates,
            musicReport = musicReport,
            vaultReport = vaultReport
        )
    }

    /**
     * Non-destructive duplicate detector. Flags duplicates by bytes32 assetId, sha256Digest,
     * and normalized (title, tokenSymbol) without ever omitting or merging any record.
     */
    fun detectDuplicates(assets: List<AssetEntity>): List<DuplicateAssetGroup> {
        val groups = mutableListOf<DuplicateAssetGroup>()

        assets.filter { it.assetId.isNotBlank() }
            .groupBy { it.assetId.trim().lowercase(Locale.US) }
            .filterValues { it.size > 1 }
            .forEach { (key, list) ->
                groups.add(DuplicateAssetGroup("DUPLICATE_RECORD_ID", key, list.map { it.id }, list.map { it.title }))
            }

        assets.filter { it.sha256Digest.isNotBlank() }
            .groupBy { it.sha256Digest.trim().lowercase(Locale.US) }
            .filterValues { it.size > 1 }
            .forEach { (key, list) ->
                groups.add(DuplicateAssetGroup("DUPLICATE_DIGEST", key, list.map { it.id }, list.map { it.title }))
            }

        assets.groupBy { "${it.title.trim().lowercase(Locale.US)}|${it.tokenSymbol.trim().lowercase(Locale.US)}" }
            .filterValues { it.size > 1 }
            .forEach { (key, list) ->
                groups.add(DuplicateAssetGroup("DUPLICATE_TITLE_SYMBOL", key, list.map { it.id }, list.map { it.title }))
            }

        return groups
    }

    fun exportMarkdownReport(report: MasterIpAccountingReport): String = buildString {
        appendLine("# ANIKA NEXUS — IP ACCOUNTING & VAULT RECONCILIATION REPORT")
        appendLine("Generated (epoch ms): ${report.generatedAtMillis}")
        appendLine("Network: Base Mainnet (Chain ID ${AnikaConstants.BASE_CHAIN_ID})")
        appendLine("Catalog Contract: `${AnikaConstants.GARCIA_CONTRACT_ADDRESS}`")
        appendLine()
        appendLine("## Portfolio Summary")
        appendLine("- Total Registered IP Assets: ${report.totalAssets} (0 omitted / 0 merged)")
        appendLine("- Receipt-Verified On-Chain Anchored: ${report.totalAnchored}")
        appendLine("- Owner-Defined (Self-Reported) Total: $${fmt(report.totalOwnerDefinedUsd)}")
        appendLine("- Independent Appraised Total (${report.independentAppraisedAssetCount} assets): $${fmt(report.totalIndependentAppraisedUsd)}")
        appendLine("- Duplicate Candidate Groups Flagged: ${report.duplicates.size}")
        appendLine()
        appendLine("## Category Totals")
        report.categoryTotals.forEach { c ->
            appendLine("- **${c.category.label}**: ${c.assetCount} assets (${c.anchoredCount} anchored, ${c.encumberedCount} encumbered) · Owner-Defined $${fmt(c.ownerDefinedTotalUsd)} · Independent $${fmt(c.independentAppraisedTotalUsd)} · Debt $${fmt(c.totalCollateralDebtUsd)}")
        }
        appendLine()
        appendLine("## Music Catalog Accounting")
        val m = report.musicReport
        appendLine("- Bundled Public Suno Tracks: ${m.bundledPublicSunoCount}")
        appendLine("- Registered Music Assets in Vault DB: ${m.registeredMusicAssetCount} (${m.sunoTaggedAssetCount} Suno-tagged, ${m.customOrOtherMusicCount} other)")
        appendLine("- Anchored on Base 8453: ${m.anchoredMusicCount} · Locked as Collateral: ${m.lockedCollateralMusicCount}")
        appendLine("- Owner-Defined Total: $${fmt(m.totalMusicOwnerDefinedUsd)} · Independent Appraised: $${fmt(m.totalMusicIndependentAppraisedUsd)}")
        appendLine()
        appendLine("## Vault Reconciliation")
        val v = report.vaultReport
        appendLine("- Active Locked Vault Positions: ${v.activeLockedPositions} (Total Locked Val: $${fmt(v.lockedCollateralValuationUsd)} · Debt: $${fmt(v.totalOutstandingDebtUsd)})")
        appendLine("- Unencumbered Registry Assets: ${v.unencumberedAssetsCount} · Liquidated: ${v.liquidatedPositions}")
        appendLine("- Orphan Vault Positions: ${v.orphanVaultPositions.size}")
        appendLine("- Flagged Discrepancies: ${v.discrepancies.size}")
        v.discrepancies.take(25).forEach { d ->
            appendLine("  - [${d.severity}] `${d.code}` · ${d.subject}: ${d.detail}")
        }
    }

    fun exportJsonReport(report: MasterIpAccountingReport): String = buildString {
        append("{")
        append("\"generatedAtMillis\":${report.generatedAtMillis},")
        append("\"chainId\":${AnikaConstants.BASE_CHAIN_ID},")
        append("\"catalogContract\":\"${AnikaConstants.GARCIA_CONTRACT_ADDRESS}\",")
        append("\"totalAssets\":${report.totalAssets},")
        append("\"totalAnchoredWithReceipt\":${report.totalAnchored},")
        append("\"ownerDefinedTotalUsd\":${fmt(report.totalOwnerDefinedUsd)},")
        append("\"independentAppraisedTotalUsd\":${fmt(report.totalIndependentAppraisedUsd)},")
        append("\"independentAppraisedCount\":${report.independentAppraisedAssetCount},")
        append("\"duplicateGroupsCount\":${report.duplicates.size},")
        append("\"vaultLockedPositions\":${report.vaultReport.activeLockedPositions},")
        append("\"vaultLockedValuationUsd\":${fmt(report.vaultReport.lockedCollateralValuationUsd)},")
        append("\"vaultOutstandingDebtUsd\":${fmt(report.vaultReport.totalOutstandingDebtUsd)},")
        append("\"orphanVaultPositions\":${report.vaultReport.orphanVaultPositions.size},")
        append("\"discrepanciesCount\":${report.vaultReport.discrepancies.size},")
        append("\"musicCatalog\":{\"bundledPublicSuno\":${report.musicReport.bundledPublicSunoCount},\"registered\":${report.musicReport.registeredMusicAssetCount},\"anchored\":${report.musicReport.anchoredMusicCount},\"ownerDefinedUsd\":${fmt(report.musicReport.totalMusicOwnerDefinedUsd)}},")
        append("\"records\":[")
        report.records.forEachIndexed { idx, r ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":${r.rowId},")
            append("\"recordId\":\"${esc(r.recordIdHex)}\",")
            append("\"title\":\"${esc(r.title)}\",")
            append("\"category\":\"${r.classifiedCategory.name}\",")
            append("\"symbol\":\"${esc(r.tokenSymbol)}\",")
            append("\"ownerDefinedUsd\":${fmt(r.ownerDefinedValuationUsd)},")
            append("\"independentAppraisalUsd\":${r.independentAppraisalUsd?.let { fmt(it) } ?: "null"},")
            append("\"valuationSource\":\"${r.valuationSource.name}\",")
            append("\"ownerWallet\":\"${esc(r.ownerWalletAddress)}\",")
            append("\"anchored\":${r.isAnchoredOnChain},")
            append("\"txHash\":${r.anchorTxHash?.let { "\"${esc(it)}\"" } ?: "null"},")
            append("\"confirmedBlock\":${r.confirmedBlockNumber ?: "null"},")
            append("\"collateralState\":\"${r.collateralState.name}\",")
            append("\"collateralDebtUsd\":${fmt(r.collateralDebtUsd)}")
            append("}")
        }
        append("]}")
    }

    // ==================== VALUATION HISTORY & TOKENIZATION GATE ====================

    data class ValuationHistoryEntry(
        val assetId: Long,
        val source: ValuationSource,
        val valuationUsd: Double,
        val originalOwnerRecordedUsd: Double,
        val recordedBy: String,
        val recordedAtIso: String,
        val notes: String = ""
    )

    data class TokenizationEligibilityVerdict(
        val assetRowId: Long,
        val recordIdHex: String,
        val eligible: Boolean,
        val hasIndependentAppraisal: Boolean,
        val linkedDocumentCount: Int,
        val blockers: List<String>
    )

    /**
     * Enforces the critical dependency: every IP asset must be individually identified,
     * hashed, owned, free of unresolved duplicate conflicts, and backed by at least one
     * ownership document in Nexus Drive before entering production tokenization or financing.
     */
    fun evaluateTokenizationEligibility(
        record: IpAccountingRecord,
        duplicateRowIds: Set<Long>,
        linkedDriveDocCount: Int
    ): TokenizationEligibilityVerdict {
        val blockers = mutableListOf<String>()
        if (!AnikaIpLiquidatorConnectorEngine.isValidBytes32(record.recordIdHex)) {
            blockers.add("Missing valid bytes32 permanent asset ID.")
        }
        if (record.provenanceDigest.isBlank()) {
            blockers.add("Missing SHA-256 content provenance hash.")
        }
        if (!AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(record.ownerWalletAddress)) {
            blockers.add("Missing valid recorded owner EVM address.")
        }
        if (record.rowId in duplicateRowIds) {
            blockers.add("Unresolved duplicate asset conflict detected.")
        }
        if (record.ownerDefinedValuationUsd <= 0.0 && (record.independentAppraisalUsd ?: 0.0) <= 0.0) {
            blockers.add("Asset has zero recorded valuation.")
        }
        if (linkedDriveDocCount <= 0) {
            blockers.add("No supporting ownership document linked in Nexus Drive.")
        }
        return TokenizationEligibilityVerdict(
            assetRowId = record.rowId,
            recordIdHex = record.recordIdHex,
            eligible = blockers.isEmpty(),
            hasIndependentAppraisal = record.independentAppraisalUsd != null,
            linkedDocumentCount = linkedDriveDocCount,
            blockers = blockers
        )
    }

    fun findAssetsMissingOwnershipDocs(
        report: MasterIpAccountingReport,
        linkedDocsByRecordId: Map<String, Int>
    ): List<IpAccountingRecord> = report.records.filter { r ->
        (linkedDocsByRecordId[r.recordIdHex.lowercase(Locale.US)] ?: 0) == 0
    }

    private fun esc(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")

    private fun fmt(v: Double): String = String.format(Locale.US, "%.2f", if (v.isFinite()) v else 0.0)

    private fun roundCents(v: Double): Double =
        BigDecimal.valueOf(if (v.isFinite()) v else 0.0).setScale(2, RoundingMode.HALF_UP).toDouble()
}
