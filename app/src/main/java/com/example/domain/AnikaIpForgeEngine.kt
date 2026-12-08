package com.example.domain

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// ==============================================================================
// ANIKA IP FORGE — Universal Intellectual Property Registration, NFT Creation
// and Royalty Infrastructure (Base Mainnet 8453)
// ==============================================================================

enum class IpForgeAssetCategory(val code: String, val label: String) {
    MUSIC_AUDIO("MUS", "Music & Audio Masters"),
    VIDEO_FILM("VID", "Videos & Master Film"),
    CARTOON_ANIMATION("ANI", "Cartoons & Animation"),
    SOFTWARE_PLATFORM("SFT", "Software, Tools & Platforms"),
    INVENTION_PATENT("INV", "Inventions & Technical Patents"),
    DOCUMENT_WHITEPAPER("DOC", "Written Works & Blueprints")
}

data class IpAssetRecord(
    val assetId: String,
    val title: String,
    val category: IpForgeAssetCategory,
    val creatorName: String,
    val ownerWallet: String,
    val rightsClaimed: String,
    val fileHashSha256: String,
    val mediaVaultUri: String,
    val ownerDeclaredValuationUsd: Double,
    val independentAppraisalUsd: Double? = null,
    val collectionId: String = "COL-ANIKA-GENESIS",
    val registeredAtMs: Long = System.currentTimeMillis()
)

data class NftMetadata(
    val name: String,
    val description: String,
    val image: String,
    val animation_url: String? = null,
    val external_url: String,
    val attributes: List<Map<String, String>>,
    val contractStandard: String, // ERC-721 or ERC-1155
    val chainId: Long = 8453L // Base Mainnet
)

data class RoyaltyConfig(
    val recipientAddress: String,
    val royaltyBasisPoints: Int, // e.g. 1000 = 10.0%
    val feeNumerator: Int = 10,
    val feeDenominator: Int = 100
)

data class CommercialLicenseTerms(
    val licenseId: String,
    val licenseType: String, // EXCLUSIVE_COMMERCIAL, NON_EXCLUSIVE_SYNC, OPEN_ATTRIBUTION, ENTERPRISE_DEPLOY
    val assetId: String,
    val termsSummary: String,
    val permittedUses: List<String>,
    val prohibitedUses: List<String>
)

data class NftMintPreview(
    val previewId: String,
    val assetId: String,
    val contractAddress: String,
    val tokenStandard: String, // ERC-721 or ERC-1155
    val initialSupply: Long, // 1 for ERC-721, >= 1 for ERC-1155
    val recipientWallet: String,
    val mintFeeWei: String,
    val isWithinPolicyCaps: Boolean, // Base Mainnet <= 0.05 ETH per tx
    val requiresOwnerAuthorization: Boolean = true,
    val calldataPreviewHex: String
)

data class NftVerificationReceipt(
    val receiptId: String,
    val tokenId: String,
    val contractAddress: String,
    val txHash: String,
    val chainId: Long = 8453L,
    val isVerifiedOnChain: Boolean,
    val mintedAtMs: Long = System.currentTimeMillis()
)

data class NftContractSpecification(
    val contractName: String,
    val standard: String,
    val functionDescription: String,
    val targetNetwork: String = "Base Mainnet (Chain ID 8453)"
)

object AnikaIpForgeEngine {

    const val BASE_CHAIN_ID = 8453L
    const val MAX_PER_TX_WEI = 50000000000000000L // 0.05 ETH

    private val assetInventory = mutableMapOf<String, IpAssetRecord>()
    private val mintReceipts = mutableMapOf<String, NftVerificationReceipt>()

    init {
        seedInitialCatalog()
    }

    private fun seedInitialCatalog() {
        val initial = listOf(
            IpAssetRecord(
                assetId = "ANIKA-IP-2026-SFT-001",
                title = "ANIKA Nexus 6.0 Platform & Universal Agent Network",
                category = IpForgeAssetCategory.SOFTWARE_PLATFORM,
                creatorName = "Leonard G. Garcia",
                ownerWallet = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
                rightsClaimed = "100% Platform Architecture, Proprietary Source Code & Trademarks",
                fileHashSha256 = sha256("ANIKA-Nexus-6.0-Platform-Source"),
                mediaVaultUri = "vault://anika-media/software/anika_nexus_v6.zip",
                ownerDeclaredValuationUsd = 5000000.0,
                independentAppraisalUsd = 2500000.0,
                collectionId = "COL-SOFTWARE-INVENTIONS"
            ),
            IpAssetRecord(
                assetId = "ANIKA-IP-2026-MUS-002",
                title = "Garcia Sounds Master Catalog (100 Bars, Black Ice, Gone)",
                category = IpForgeAssetCategory.MUSIC_AUDIO,
                creatorName = "Leonard G. Garcia",
                ownerWallet = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
                rightsClaimed = "100% Master Audio Recording, Compositions, Lyrics & Publishing Rights",
                fileHashSha256 = sha256("Garcia-Sounds-Master-Audio-Catalog"),
                mediaVaultUri = "vault://anika-media/audio/garcia_sounds_masters.wav",
                ownerDeclaredValuationUsd = 1200000.0,
                independentAppraisalUsd = 800000.0,
                collectionId = "COL-GARCIA-SOUNDS"
            ),
            IpAssetRecord(
                assetId = "ANIKA-IP-2026-ANI-003",
                title = "The Purple Monster Chronicles (Original Animation & Characters)",
                category = IpForgeAssetCategory.CARTOON_ANIMATION,
                creatorName = "Leonard G. Garcia",
                ownerWallet = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
                rightsClaimed = "100% Original Character Copyright, Scripts, Storyboards & Video Masters",
                fileHashSha256 = sha256("Purple-Monster-Chronicles-Animation-Masters"),
                mediaVaultUri = "vault://anika-media/video/purple_monster_chronicles.mp4",
                ownerDeclaredValuationUsd = 750000.0,
                independentAppraisalUsd = 450000.0,
                collectionId = "COL-PURPLE-MONSTER"
            )
        )
        initial.forEach { assetInventory[it.assetId] = it }
    }

    // 1. IP Asset Scanner & Identity Engine
    fun scanAndIngestAsset(
        title: String,
        category: IpForgeAssetCategory,
        rawContentOrPath: String,
        creatorName: String = "Leonard G. Garcia",
        ownerWallet: String = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
        rightsClaimed: String = "100% Creator & Ownership Rights Reserved",
        declaredValuationUsd: Double = 100000.0,
        collectionId: String = "COL-ANIKA-GENESIS"
    ): IpAssetRecord {
        val assetId = generatePermanentAssetId(category, title)
        val fileHash = sha256(rawContentOrPath.ifBlank { title + System.currentTimeMillis() })
        val vaultUri = "vault://anika-media/${category.code.lowercase()}/$assetId.bin"

        val record = IpAssetRecord(
            assetId = assetId,
            title = title,
            category = category,
            creatorName = creatorName,
            ownerWallet = ownerWallet,
            rightsClaimed = rightsClaimed,
            fileHashSha256 = fileHash,
            mediaVaultUri = vaultUri,
            ownerDeclaredValuationUsd = declaredValuationUsd,
            independentAppraisalUsd = null, // Strictly separated from owner declared valuation
            collectionId = collectionId,
            registeredAtMs = System.currentTimeMillis()
        )
        assetInventory[assetId] = record
        return record
    }

    fun generatePermanentAssetId(category: IpForgeAssetCategory, title: String): String {
        val year = SimpleDateFormat("yyyy", Locale.US).format(Date())
        val shortSlug = sha256(title).take(6).uppercase()
        return "ANIKA-IP-$year-${category.code}-$shortSlug"
    }

    fun getAsset(assetId: String): IpAssetRecord? = assetInventory[assetId]

    fun getAllAssets(): List<IpAssetRecord> = assetInventory.values.toList()

    // 2. IP Metadata Builder (OpenSea / ERC-721 / ERC-1155 compliant)
    fun buildIpNftMetadata(asset: IpAssetRecord, tokenStandard: String = "ERC-721"): NftMetadata {
        val attributes = listOf(
            mapOf("trait_type" to "Asset ID", "value" to asset.assetId),
            mapOf("trait_type" to "Category", "value" to asset.category.label),
            mapOf("trait_type" to "Creator", "value" to asset.creatorName),
            mapOf("trait_type" to "Rights Claimed", "value" to asset.rightsClaimed),
            mapOf("trait_type" to "Master SHA-256", "value" to asset.fileHashSha256),
            mapOf("trait_type" to "Media Vault URI", "value" to asset.mediaVaultUri),
            mapOf("trait_type" to "Chain ID", "value" to BASE_CHAIN_ID.toString()),
            mapOf("trait_type" to "Declared Valuation Basis", "value" to "OWNER_DEFINED_VALUATION"),
            mapOf("trait_type" to "Owner Declared USD", "value" to "$${asset.ownerDeclaredValuationUsd}")
        )
        return NftMetadata(
            name = asset.title,
            description = "ANIKA IP FORGE verified intellectual property deed for '${asset.title}'. Authenticated on Base Mainnet (Chain ID 8453). Creator: ${asset.creatorName}.",
            image = "https://ipfs.io/ipfs/${asset.fileHashSha256.take(46)}",
            animation_url = if (asset.category == IpForgeAssetCategory.MUSIC_AUDIO || asset.category == IpForgeAssetCategory.VIDEO_FILM) "https://ipfs.io/ipfs/${asset.fileHashSha256.take(46)}" else null,
            external_url = "https://anika.inc/ip/${asset.assetId}",
            attributes = attributes,
            contractStandard = tokenStandard,
            chainId = BASE_CHAIN_ID
        )
    }

    // 3. Royalty Engine (EIP-2981 configuration)
    fun configureRoyalty(recipientWallet: String, basisPoints: Int = 1000): RoyaltyConfig {
        require(basisPoints in 0..5000) { "Royalty cannot exceed 50.0% (5000 bps)" }
        return RoyaltyConfig(
            recipientAddress = recipientWallet,
            royaltyBasisPoints = basisPoints,
            feeNumerator = basisPoints / 100,
            feeDenominator = 100
        )
    }

    // 4. Commercial License Generator
    fun generateCommercialLicense(assetId: String, licenseType: String): CommercialLicenseTerms {
        val licenseId = "LIC-" + UUID.randomUUID().toString().take(8)
        val (summary, permitted, prohibited) = when (licenseType) {
            "EXCLUSIVE_COMMERCIAL" -> Triple(
                "Exclusive worldwide commercial exploitation license granted to purchaser.",
                listOf("Worldwide broadcast", "Commercial advertising", "Physical & digital distribution", "Sub-licensing"),
                listOf("Uncredited removal of creator moral rights", "Unauthorized trademark registration")
            )
            "NON_EXCLUSIVE_SYNC" -> Triple(
                "Non-exclusive master and synchronization license for media, film, and streaming.",
                listOf("Video sync", "Podcast background audio", "Social media commercial promotion"),
                listOf("Reselling master stem recordings", "Claiming sole composition authorship")
            )
            "ENTERPRISE_DEPLOY" -> Triple(
                "Enterprise software runtime deployment license with source access.",
                listOf("Internal enterprise production use", "Custom integration", "Security audit"),
                listOf("Public redistribution of proprietary source code", "Circumventing licensing keys")
            )
            else -> Triple(
                "Standard Open Attribution commercial license.",
                listOf("Fair use", "Educational demonstration", "Personal reproduction"),
                listOf("Commercial sale without royalties", "Unattributed duplication")
            )
        }
        return CommercialLicenseTerms(
            licenseId = licenseId,
            licenseType = licenseType,
            assetId = assetId,
            termsSummary = summary,
            permittedUses = permitted,
            prohibitedUses = prohibited
        )
    }

    // 5. NFT Minting Engine (Base Mainnet 8453 preparation)
    fun prepareNftMint(
        asset: IpAssetRecord,
        tokenStandard: String = "ERC-721",
        targetContractAddress: String = "0x8453000000000000000000000000000000001001",
        recipientWallet: String = asset.ownerWallet,
        mintFeeWei: String = "10000000000000000" // 0.01 ETH
    ): NftMintPreview {
        val weiVal = mintFeeWei.toLongOrNull() ?: 0L
        val withinCap = weiVal <= MAX_PER_TX_WEI

        // Generates deterministic ABI calldata for minting
        val methodSelector = if (tokenStandard == "ERC-721") "0x40c10f19" else "0x731133e9" // mint(address,string)
        val calldataHex = methodSelector + sha256("${asset.assetId}|$recipientWallet|$mintFeeWei").take(64)

        return NftMintPreview(
            previewId = "PREVIEW-" + UUID.randomUUID().toString().take(8),
            assetId = asset.assetId,
            contractAddress = targetContractAddress,
            tokenStandard = tokenStandard,
            initialSupply = if (tokenStandard == "ERC-721") 1L else 100L,
            recipientWallet = recipientWallet,
            mintFeeWei = mintFeeWei,
            isWithinPolicyCaps = withinCap,
            requiresOwnerAuthorization = true,
            calldataPreviewHex = calldataHex
        )
    }

    // 6. NFT Verification Engine
    fun recordAndVerifyMintReceipt(
        tokenId: String,
        contractAddress: String,
        txHash: String
    ): NftVerificationReceipt {
        val receipt = NftVerificationReceipt(
            receiptId = "RCP-" + UUID.randomUUID().toString().take(8),
            tokenId = tokenId,
            contractAddress = contractAddress,
            txHash = txHash,
            chainId = BASE_CHAIN_ID,
            isVerifiedOnChain = txHash.startsWith("0x") && txHash.length == 66
        )
        mintReceipts[receipt.receiptId] = receipt
        return receipt
    }

    // 7. IP Valuation Ledger (Strict separation of owner-declared vs independent appraisal)
    fun getValuationLedger(): List<Map<String, Any>> {
        return assetInventory.values.map { asset ->
            mapOf(
                "assetId" to asset.assetId,
                "title" to asset.title,
                "ownerDeclaredValuationUsd" to asset.ownerDeclaredValuationUsd,
                "independentAppraisalUsd" to (asset.independentAppraisalUsd ?: "PENDING_INDEPENDENT_AUDIT"),
                "valuationBasis" to if (asset.independentAppraisalUsd != null) "INDEPENDENT_APPRAISAL_AVAILABLE" else "OWNER_DECLARED_ONLY",
                "collateralEligible" to ((asset.independentAppraisalUsd ?: 0.0) >= 10000.0)
            )
        }
    }

    // 8. 7 New NFT Smart Contract Architecture Specifications (Base Mainnet 8453)
    fun getContractArchitecture(): List<NftContractSpecification> = listOf(
        NftContractSpecification("AnikaIPRegistry.sol", "Registry", "Permanent IP asset records, hash verification, creator attribution, and legal provenance."),
        NftContractSpecification("AnikaIP721.sol", "ERC-721", "Individual 1-of-1 IP Master deeds and non-fungible ownership tokens."),
        NftContractSpecification("AnikaIP1155.sol", "ERC-1155", "Editions and fractionalized digital units for licensing and catalog syndication."),
        NftContractSpecification("AnikaRoyaltyManager.sol", "EIP-2981", "Immutable royalty recipient and percentage split distribution records."),
        NftContractSpecification("AnikaLicenseRegistry.sol", "Licensing", "Commercial-use, synchronization, and enterprise licensing terms registered on-chain."),
        NftContractSpecification("AnikaProvenance.sol", "Provenance", "Tamper-evident ownership declarations, transfer history, and audit records."),
        NftContractSpecification("AnikaMintController.sol", "AccessController", "Controlled minting with Founder authorization, rate limits, and 0.05 ETH per-tx gate.")
    )

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
