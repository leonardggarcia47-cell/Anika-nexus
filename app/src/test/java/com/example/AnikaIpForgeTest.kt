package com.example

import com.example.domain.AnikaIpForgeEngine
import com.example.domain.IpForgeAssetCategory
import com.example.domain.UniversalDevToolCenterEngine
import com.example.domain.SharedBuilderIdentity
import com.example.domain.ToolCallStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Acceptance test suite for ANIKA IP FORGE — Universal Intellectual Property Registration,
 * NFT Creation and Royalty Infrastructure (Base Mainnet 8453).
 */
class AnikaIpForgeTest {

    @Test
    fun assetScannerAndIdentityEngineAssignsPermanentAssetIdAndVaultUri() {
        val asset = AnikaIpForgeEngine.scanAndIngestAsset(
            title = "100 Bars (Original Master)",
            category = IpForgeAssetCategory.MUSIC_AUDIO,
            rawContentOrPath = "master_stems_audio_raw_data_2026",
            creatorName = "Leonard G. Garcia",
            ownerWallet = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
            declaredValuationUsd = 250000.0,
            collectionId = "COL-GARCIA-SOUNDS"
        )
        assertNotNull(asset)
        assertTrue(asset.assetId.startsWith("ANIKA-IP-"))
        assertTrue(asset.assetId.contains("-MUS-"))
        assertEquals("100 Bars (Original Master)", asset.title)
        assertEquals(IpForgeAssetCategory.MUSIC_AUDIO, asset.category)
        assertEquals(64, asset.fileHashSha256.length)
        assertTrue(asset.mediaVaultUri.startsWith("vault://anika-media/mus/"))
        assertEquals(250000.0, asset.ownerDeclaredValuationUsd, 0.001)
    }

    @Test
    fun metadataBuilderGeneratesErc721And1155OpenSeaCompliantMetadata() {
        val asset = AnikaIpForgeEngine.getAsset("ANIKA-IP-2026-MUS-002")
        assertNotNull(asset)

        val meta721 = AnikaIpForgeEngine.buildIpNftMetadata(asset!!, "ERC-721")
        assertEquals(asset.title, meta721.name)
        assertEquals(8453L, meta721.chainId)
        assertEquals("ERC-721", meta721.contractStandard)
        assertTrue(meta721.attributes.any { it["trait_type"] == "Asset ID" && it["value"] == asset.assetId })
        assertTrue(meta721.attributes.any { it["trait_type"] == "Declared Valuation Basis" && it["value"] == "OWNER_DEFINED_VALUATION" })
        assertNotNull(meta721.animation_url)

        val meta1155 = AnikaIpForgeEngine.buildIpNftMetadata(asset, "ERC-1155")
        assertEquals("ERC-1155", meta1155.contractStandard)
    }

    @Test
    fun royaltyEngineEnforcesEip2981Standards() {
        val royalty = AnikaIpForgeEngine.configureRoyalty(
            recipientWallet = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
            basisPoints = 1000 // 10%
        )
        assertEquals("0x2E85106E70B556bc88dd36131A2650b1bd81dF16", royalty.recipientAddress)
        assertEquals(1000, royalty.royaltyBasisPoints)
        assertEquals(10, royalty.feeNumerator)
        assertEquals(100, royalty.feeDenominator)
    }

    @Test
    fun commercialLicenseGeneratorCreatesValidTerms() {
        val licSync = AnikaIpForgeEngine.generateCommercialLicense("ANIKA-IP-2026-MUS-002", "NON_EXCLUSIVE_SYNC")
        assertEquals("NON_EXCLUSIVE_SYNC", licSync.licenseType)
        assertTrue(licSync.permittedUses.any { it.contains("Video sync") })
        assertTrue(licSync.prohibitedUses.any { it.contains("Reselling master") })

        val licDeploy = AnikaIpForgeEngine.generateCommercialLicense("ANIKA-IP-2026-SFT-001", "ENTERPRISE_DEPLOY")
        assertEquals("ENTERPRISE_DEPLOY", licDeploy.licenseType)
        assertTrue(licDeploy.permittedUses.any { it.contains("production use") })
    }

    @Test
    fun nftMintPreviewEnforcesBaseMainnetSpendingLimits() {
        val asset = AnikaIpForgeEngine.getAllAssets().first()

        // 0.01 ETH mint fee (within 0.05 ETH limit)
        val validMint = AnikaIpForgeEngine.prepareNftMint(
            asset = asset,
            tokenStandard = "ERC-721",
            mintFeeWei = "10000000000000000"
        )
        assertTrue(validMint.isWithinPolicyCaps)
        assertTrue(validMint.requiresOwnerAuthorization)
        assertTrue(validMint.calldataPreviewHex.startsWith("0x40c10f19"))

        // 0.10 ETH mint fee (exceeds 0.05 ETH limit)
        val excessiveMint = AnikaIpForgeEngine.prepareNftMint(
            asset = asset,
            tokenStandard = "ERC-721",
            mintFeeWei = "100000000000000000"
        )
        assertFalse(excessiveMint.isWithinPolicyCaps)
    }

    @Test
    fun verificationEngineVerifiesBaseReceipt() {
        val validTx = "0x" + "a".repeat(64)
        val receipt = AnikaIpForgeEngine.recordAndVerifyMintReceipt(
            tokenId = "42",
            contractAddress = "0x8453000000000000000000000000000000001001",
            txHash = validTx
        )
        assertEquals("42", receipt.tokenId)
        assertEquals(8453L, receipt.chainId)
        assertTrue(receipt.isVerifiedOnChain)
    }

    @Test
    fun valuationLedgerStrictlySeparatesOwnerDeclaredFromAppraisal() {
        val ledger = AnikaIpForgeEngine.getValuationLedger()
        assertTrue(ledger.isNotEmpty())

        val unappraised = ledger.first { it["independentAppraisalUsd"] == "PENDING_INDEPENDENT_AUDIT" }
        assertEquals("OWNER_DECLARED_ONLY", unappraised["valuationBasis"])

        val appraised = ledger.first { it["independentAppraisalUsd"] != "PENDING_INDEPENDENT_AUDIT" }
        assertEquals("INDEPENDENT_APPRAISAL_AVAILABLE", appraised["valuationBasis"])
        assertTrue((appraised["ownerDeclaredValuationUsd"] as Double) > 0.0)
    }

    @Test
    fun sevenNftContractArchitectureSpecificationsPresent() {
        val contracts = AnikaIpForgeEngine.getContractArchitecture()
        assertEquals(7, contracts.size)
        assertTrue(contracts.any { it.contractName == "AnikaIPRegistry.sol" })
        assertTrue(contracts.any { it.contractName == "AnikaIP721.sol" })
        assertTrue(contracts.any { it.contractName == "AnikaIP1155.sol" })
        assertTrue(contracts.any { it.contractName == "AnikaRoyaltyManager.sol" })
        assertTrue(contracts.any { it.contractName == "AnikaLicenseRegistry.sol" })
        assertTrue(contracts.any { it.contractName == "AnikaProvenance.sol" })
        assertTrue(contracts.any { it.contractName == "AnikaMintController.sol" })
        assertTrue(contracts.all { it.targetNetwork.contains("Base Mainnet") })
    }

    @Test
    fun allIpForgeToolsRegisteredAndExecutableInToolRegistry() {
        val docs = UniversalDevToolCenterEngine.defaultKnowledgeDocuments()
        val forgeTools = listOf(
            "scan_and_ingest_ip_asset",
            "build_ip_nft_metadata",
            "configure_ip_royalty",
            "generate_ip_commercial_license",
            "prepare_base_nft_mint",
            "verify_nft_mint_receipt",
            "query_ip_valuation_ledger"
        )

        for (name in forgeTools) {
            val spec = UniversalDevToolCenterEngine.TOOL_REGISTRY.first { it.name == name }
            val entry = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = spec.name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.FOUNDER_HUMAN,
                callerRole = spec.minRole,
                mfaVerified = true,
                knowledgeDocs = docs,
                coordinatorTasks = emptyList()
            )
            assertEquals("Tool $name should execute successfully", ToolCallStatus.EXECUTED, entry.status)
            assertTrue(entry.outputSummary.isNotBlank())
        }
    }
}
