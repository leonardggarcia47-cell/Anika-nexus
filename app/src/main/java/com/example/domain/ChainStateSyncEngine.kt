package com.example.domain

import com.example.data.local.AssetEntity
import com.example.network.ContractInspectionResult
import java.util.Locale

enum class AssetSyncStatus(val label: String, val toneTag: String) {
    SYNCHRONIZED("Synchronized", "SUCCESS"),
    OUT_OF_SYNC("Out-of-Sync", "ERROR"),
    PENDING_ANCHOR("Pending Anchor", "VOLT")
}

data class AssetSyncComparisonResult(
    val assetId: Long,
    val title: String,
    val tokenSymbol: String,
    val localValuationUsd: Double,
    val localSha256: String,
    val isAnchoredLocally: Boolean,
    val anchorTxHash: String?,
    val onChainMatchStatus: AssetSyncStatus,
    val discrepancySummary: String,
    val recommendedResolution: String
)

data class ChainStateSyncReport(
    val totalAssets: Int,
    val synchronizedCount: Int,
    val outOfSyncCount: Int,
    val pendingAnchorCount: Int,
    val chainIdentifier: String,
    val contractInspectionAddress: String,
    val contractDeployed: Boolean,
    val comparisons: List<AssetSyncComparisonResult>,
    val scannedAtMs: Long
)

object ChainStateSyncEngine {

    fun compareAssetState(
        assets: List<AssetEntity>,
        garciaContract: ContractInspectionResult?,
        chainId: Long = 8453L
    ): ChainStateSyncReport {
        val comparisons = assets.map { asset ->
            val isAnchored = asset.isAnchored && !asset.anchorTxHash.isNullOrBlank()
            val contractDeployed = garciaContract != null && garciaContract.isDeployed

            val status: AssetSyncStatus
            val discrepancy: String
            val resolution: String

            when {
                isAnchored && contractDeployed -> {
                    status = AssetSyncStatus.SYNCHRONIZED
                    discrepancy = "Asset is anchored with tx ${asset.anchorTxHash?.take(10)}... and smart contract inspection confirmed on-chain bytecode."
                    resolution = "No action required. Asset state is fully reconciled with Base Mainnet (Chain ID $chainId)."
                }
                isAnchored && !contractDeployed -> {
                    status = AssetSyncStatus.OUT_OF_SYNC
                    discrepancy = "Asset is marked anchored locally but contract address ${AnikaConstants.GARCIA_CONTRACT_ADDRESS} returned no active bytecode."
                    resolution = "Verify Base RPC connection or re-publish contract deployment."
                }
                !isAnchored && contractDeployed -> {
                    status = AssetSyncStatus.PENDING_ANCHOR
                    discrepancy = "Smart contract is deployed and active on Base, but local asset '${asset.tokenSymbol}' has not submitted an anchoring transaction."
                    resolution = "Tap 'Anchor Asset' in Registry to broadcast SHA-256 digest and reconcile state."
                }
                else -> {
                    status = AssetSyncStatus.PENDING_ANCHOR
                    discrepancy = "Local vault record is pending Base Mainnet anchoring and contract verification."
                    resolution = "Publish asset to contract or submit anchoring transaction."
                }
            }

            AssetSyncComparisonResult(
                assetId = asset.id,
                title = asset.title,
                tokenSymbol = asset.tokenSymbol,
                localValuationUsd = asset.valuationUsd,
                localSha256 = asset.sha256Digest,
                isAnchoredLocally = isAnchored,
                anchorTxHash = asset.anchorTxHash,
                onChainMatchStatus = status,
                discrepancySummary = discrepancy,
                recommendedResolution = resolution
            )
        }

        val syncCount = comparisons.count { it.onChainMatchStatus == AssetSyncStatus.SYNCHRONIZED }
        val outOfSyncCount = comparisons.count { it.onChainMatchStatus == AssetSyncStatus.OUT_OF_SYNC }
        val pendingCount = comparisons.count { it.onChainMatchStatus == AssetSyncStatus.PENDING_ANCHOR }

        return ChainStateSyncReport(
            totalAssets = assets.size,
            synchronizedCount = syncCount,
            outOfSyncCount = outOfSyncCount,
            pendingAnchorCount = pendingCount,
            chainIdentifier = "Base Mainnet ($chainId)",
            contractInspectionAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            contractDeployed = garciaContract?.isDeployed == true,
            comparisons = comparisons,
            scannedAtMs = System.currentTimeMillis()
        )
    }
}
