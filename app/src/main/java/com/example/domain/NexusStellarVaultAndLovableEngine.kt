package com.example.domain

import com.example.data.local.AssetEntity
import com.example.data.local.TrackedTransactionEntity
import com.example.util.AppBuilderSecurityGuard
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.util.Locale

data class NexusVaultSessionArchive(
    val sessionNumber: Int,
    val vaultName: String = AnikaConstants.NEXUS_STELLAR_VAULT_NAME,
    val vaultDisplayId: String = AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID,
    val boundFullContractAddress: String = "",
    val archivedPositionCount: Int,
    val archivedCollateralUsd: Double,
    val archivedDebtUsd: Double,
    val archivedAtMillis: Long = System.currentTimeMillis()
)

data class VaultAndTransactionSyncPlan(
    val mergedPositions: List<IpCollateralPosition>,
    val newlyVaultedCount: Int,
    val preservedPositionCount: Int,
    val missingTransactionRows: List<TrackedTransactionEntity>,
    val skippedExistingTransactionCount: Int,
    val totalMusicAssets: Int,
    val totalPortfolioValuationUsd: Double,
    val unlockedExistingCount: Int = 0
)

data class LovableIpLiquidatorSyncResult(
    val connected: Boolean,
    val statusLabel: String,
    val discoveredContractAddress: String? = null,
    val serverName: String? = null,
    val availableTools: List<String> = emptyList(),
    val responseSummary: String? = null,
    val errorMessage: String? = null
)

/**
 * Coordinates the ANIKA Incorporated Base Network NEXUS STELLAR VAULT (`0x47d8bd…176590`),
 * Start Fresh Vault session lifecycle, full Asset/Song -> Vault + TrackedTransaction reconciliation,
 * and Lovable IP-Liquidator MCP/API synchronization.
 *
 * Global Asset Unlock Directive: never auto-locks IP assets during import, registration,
 * valuation, listing, tokenization, or ledger sync.
 */
object NexusStellarVaultAndLovableEngine {

    fun matchesStellarVaultDisplayPattern(address: String): Boolean {
        val clean = address.trim()
        if (!AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(clean)) return false
        val lower = clean.lowercase(Locale.US)
        return lower.startsWith(AnikaConstants.NEXUS_STELLAR_VAULT_PREFIX.lowercase(Locale.US)) &&
            lower.endsWith(AnikaConstants.NEXUS_STELLAR_VAULT_SUFFIX.lowercase(Locale.US))
    }

    fun resolveRecordIdForAsset(asset: AssetEntity): String {
        return if (AnikaIpLiquidatorConnectorEngine.isValidBytes32(asset.assetId)) {
            asset.assetId.trim()
        } else {
            AnikaIpLiquidatorConnectorEngine.computeRecordId("anika", asset.id.toString(), asset.title)
        }
    }

    fun isMusicOrSongAsset(asset: AssetEntity): Boolean {
        val cat = asset.category.lowercase(Locale.US)
        val title = asset.title.lowercase(Locale.US)
        return "music" in cat || "suno" in cat || "audio" in cat || "garcia sounds" in cat ||
            "master" in cat || title.contains("[suno_") || asset.tokenSymbol.startsWith("GS", ignoreCase = true)
    }

    fun buildSessionArchive(
        sessionNumber: Int,
        positions: List<IpCollateralPosition>,
        boundFullContractAddress: String,
        nowMillis: Long = System.currentTimeMillis()
    ): NexusVaultSessionArchive {
        val active = positions.filter { !it.isLiquidated }
        return NexusVaultSessionArchive(
            sessionNumber = sessionNumber,
            vaultName = AnikaConstants.NEXUS_STELLAR_VAULT_NAME,
            vaultDisplayId = AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID,
            boundFullContractAddress = boundFullContractAddress.trim(),
            archivedPositionCount = positions.size,
            archivedCollateralUsd = active.sumOf { it.valuationUsd },
            archivedDebtUsd = active.sumOf { it.loanDrawnUsd },
            archivedAtMillis = nowMillis
        )
    }

    /**
     * Reconciles every registered [AssetEntity] (founder RWA, Pearl/IP, Garcia Sounds, Suno songs)
     * into unlocked & available NEXUS STELLAR VAULT [IpCollateralPosition] records and prepares any
     * missing [TrackedTransactionEntity] ledger entries without duplicating records, forging receipts,
     * or automatically locking any IP asset.
     */
    fun planFullSyncToVaultAndTransactions(
        assets: List<AssetEntity>,
        existingPositions: List<IpCollateralPosition>,
        existingTransactions: List<TrackedTransactionEntity>,
        ownerWallet: String,
        targetContractAddress: String,
        currency: LoanCurrency = LoanCurrency.USDC,
        ethUsdPrice: Double = AnikaIpLiquidatorConnectorEngine.DEFAULT_ETH_USD_PRICE,
        nowMillis: Long = System.currentTimeMillis()
    ): VaultAndTransactionSyncPlan {
        val cleanOwner = ownerWallet.trim().ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS }
        val effectiveContract = targetContractAddress.trim()
            .takeIf { AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(it) }
            ?: AnikaIpLiquidatorConnectorEngine.IP_CATALOG_CONTRACT_ADDRESS

        val existingByRecordId = existingPositions.associateBy { it.recordId.trim().lowercase(Locale.US) }
        val existingByRowId = existingPositions.filter { it.assetRowId != null }.associateBy { it.assetRowId!! }

        val mergedPositions = ArrayList<IpCollateralPosition>(assets.size.coerceAtLeast(existingPositions.size))
        val seenRecordIds = HashSet<String>(assets.size + existingPositions.size)
        var newlyVaulted = 0
        var preserved = 0
        var unlockedExisting = 0

        for (asset in assets) {
            val recId = resolveRecordIdForAsset(asset)
            val recKey = recId.lowercase(Locale.US)
            seenRecordIds.add(recKey)

            val existingPos = existingByRowId[asset.id] ?: existingByRecordId[recKey]
            if (existingPos != null) {
                preserved++
                val syncedValUsd = if (existingPos.valuationUsd > 0.0) {
                    existingPos.valuationUsd
                } else {
                    asset.valuationUsd.takeIf { it > 0.0 } ?: SunoCatalogBulkImporter.DEFAULT_TRACK_VALUATION_USD
                }
                val wasLocked = existingPos.isLocked && !existingPos.isLiquidated
                if (wasLocked) unlockedExisting++
                mergedPositions.add(
                    existingPos.copy(
                        assetTitle = asset.title.ifBlank { existingPos.assetTitle },
                        assetRowId = asset.id,
                        valuationUsd = syncedValUsd,
                        isLocked = false
                    )
                )
            } else {
                val safeValuationUsd = asset.valuationUsd.takeIf { it.isFinite() && it > 0.0 }
                    ?: SunoCatalogBulkImporter.DEFAULT_TRACK_VALUATION_USD
                val audioHash = AnikaIpLiquidatorConnectorEngine.normalizeBytes32(
                    asset.sha256Digest.ifBlank { asset.title }
                )
                val valWei = asset.ownerValuationWei.toBigIntegerOrNull()
                    ?.takeIf { it > BigInteger.ZERO }
                    ?: AnikaIpLiquidatorConnectorEngine.usdToWei(safeValuationUsd, ethUsdPrice)

                mergedPositions.add(
                    IpCollateralPosition(
                        recordId = recId,
                        assetTitle = asset.title,
                        assetRowId = asset.id,
                        audioHash = audioHash,
                        ownerAddress = asset.signerAddress?.takeIf {
                            AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(it)
                        } ?: cleanOwner,
                        valuationWei = valWei,
                        valuationUsd = safeValuationUsd,
                        currency = currency,
                        lockedAtMillis = 0L,
                        dueAtMillis = 0L,
                        graceEndsAtMillis = 0L,
                        isLocked = false,
                        isLiquidated = false,
                        onChainTxHash = asset.onChainTxHash ?: asset.anchorTxHash
                    )
                )
                newlyVaulted++
            }
        }

        // Preserve any external/orphan positions already in the vault, unlocking off-chain locks
        for (pos in existingPositions) {
            val recKey = pos.recordId.trim().lowercase(Locale.US)
            if (recKey !in seenRecordIds) {
                val wasLocked = pos.isLocked && !pos.isLiquidated
                if (wasLocked) unlockedExisting++
                mergedPositions.add(if (wasLocked) pos.copy(isLocked = false) else pos)
                seenRecordIds.add(recKey)
            }
        }

        // Build missing tracked transaction rows cleanly without duplicating existing rows or forging confirmations
        val existingAssetIds = existingTransactions.mapNotNull { it.assetId }.toMutableSet()
        val existingHashAssetKeys = existingTransactions
            .map { "${it.txHash.trim().lowercase(Locale.US)}|${it.assetId ?: -1L}" }
            .toMutableSet()

        val missingTxs = mutableListOf<TrackedTransactionEntity>()
        var skippedTx = 0

        for ((index, asset) in assets.withIndex()) {
            val candidateHash = asset.onChainTxHash?.trim()?.takeIf { TxHashValidator.isValidBaseTxHash(it) }
                ?: asset.anchorTxHash?.trim()?.takeIf { TxHashValidator.isValidBaseTxHash(it) }
            val confirmedBlock = (asset.confirmedBlockNumber ?: asset.receiptBlock)?.takeIf { it > 0L }

            val storedHash = candidateHash ?: AnikaConstants.HASH_MISSING_SENTINEL
            val dedupKey = "${storedHash.lowercase(Locale.US)}|${asset.id}"

            if (asset.id in existingAssetIds || dedupKey in existingHashAssetKeys) {
                skippedTx++
                continue
            }
            existingAssetIds.add(asset.id)
            existingHashAssetKeys.add(dedupKey)

            val recId = resolveRecordIdForAsset(asset)
            val status = when {
                candidateHash != null && asset.isAnchored && confirmedBlock != null -> "CONFIRMED"
                candidateHash != null -> "PENDING"
                else -> "HASH_MISSING"
            }
            val symbol = asset.tokenSymbol.ifBlank { if (isMusicOrSongAsset(asset)) "SONG" else "IP" }
            missingTxs.add(
                TrackedTransactionEntity(
                    txHash = storedHash,
                    coinbaseTxId = null,
                    chainId = AnikaConstants.BASE_CHAIN_ID,
                    targetAddress = effectiveContract,
                    assetId = asset.id,
                    note = "${AnikaConstants.NEXUS_STELLAR_VAULT_NAME} (${AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID}) · $symbol · ${asset.title.take(56)} [${recId.take(10)}]",
                    status = status,
                    receiptBlock = if (status == "CONFIRMED") confirmedBlock else null,
                    createdAt = nowMillis + index
                )
            )
        }

        return VaultAndTransactionSyncPlan(
            mergedPositions = mergedPositions,
            newlyVaultedCount = newlyVaulted,
            preservedPositionCount = preserved,
            missingTransactionRows = missingTxs,
            skippedExistingTransactionCount = skippedTx,
            totalMusicAssets = assets.count { isMusicOrSongAsset(it) },
            totalPortfolioValuationUsd = assets.sumOf { it.valuationUsd.coerceAtLeast(0.0) },
            unlockedExistingCount = unlockedExisting
        )
    }

    /**
     * Builds a secret-free JSON payload for Lovable (`lovable.platform.adapter`) MCP tool calls
     * and Lovable IP-Liquidator handoff synchronization.
     */
    fun buildLovableSyncArgumentsJson(
        vaultSessionNumber: Int,
        boundVaultContractAddress: String,
        activeWalletAddress: String,
        assets: List<AssetEntity>,
        positions: List<IpCollateralPosition>,
        trackedTransactions: List<TrackedTransactionEntity>,
        livePlayCounts: Map<String, Int>
    ): String {
        val summary = AnikaIpLiquidatorConnectorEngine.reconcileTreasury(positions)
        val root = JSONObject().apply {
            put("organization", "Anika Incorporated")
            put("network", "Base Mainnet")
            put("chainId", AnikaConstants.BASE_CHAIN_ID)
            put("module", "IP-LIQUIDATOR")
            put("vaultName", AnikaConstants.NEXUS_STELLAR_VAULT_NAME)
            put("vaultDisplayId", AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID)
            put("boundVaultContractAddress", boundVaultContractAddress.trim())
            put("vaultSessionNumber", vaultSessionNumber)
            put("walletAddress", activeWalletAddress.ifBlank { AnikaConstants.FOUNDER_WALLET_ADDRESS })
            put("globalAssetUnlockActive", true)
            put("autoLockDisabled", true)
            put("totalAssets", assets.size)
            put("totalVaultPositions", positions.size)
            put("unlockedAvailablePositions", summary.unlockedAvailablePositions)
            put("unlockedAvailableValuationUsd", summary.totalCollateralValuationUsd)
            put("lockedCollateralValuationUsd", summary.totalCollateralValuationUsd)
            put("outstandingDebtUsd", summary.totalOutstandingUsd)
            put("trackedTransactionsCount", trackedTransactions.size)
            put("totalLiveSongPlays", livePlayCounts.values.sum())
            put("tracksPreview", JSONArray().apply {
                SunoCatalog.tracks.take(44).forEach { track ->
                    put(JSONObject().apply {
                        put("id", track.id)
                        put("title", track.title)
                        put("artist", track.artist)
                        put("plays", livePlayCounts[track.id] ?: track.plays)
                        put("duration", track.duration)
                    })
                }
            })
        }
        return AppBuilderSecurityGuard.redactSecrets(root.toString())
    }

    /**
     * Parses a Lovable IP-Liquidator MCP response JSON for any verified full 42-char vault contract address
     * or status summary without hallucinating missing middle bytes.
     */
    fun parseLovableSyncResponse(rawResponse: String): LovableIpLiquidatorSyncResult {
        val redacted = AppBuilderSecurityGuard.redactSecrets(rawResponse)
        val json = runCatching { JSONObject(redacted) }.getOrNull()
        val contractCandidate = listOfNotNull(
            json?.optString("vaultContractAddress")?.takeIf { it.isNotBlank() },
            json?.optString("contractAddress")?.takeIf { it.isNotBlank() },
            json?.optString("vaultAddress")?.takeIf { it.isNotBlank() }
        ).firstOrNull { AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(it) }

        return LovableIpLiquidatorSyncResult(
            connected = true,
            statusLabel = "LOVABLE SYNCED",
            discoveredContractAddress = contractCandidate,
            responseSummary = redacted.take(320)
        )
    }
}
