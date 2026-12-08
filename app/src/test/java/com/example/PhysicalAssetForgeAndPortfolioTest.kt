package com.example

import com.example.data.local.AssetEntity
import com.example.domain.AnikaConstants
import com.example.domain.AssetLicensingRights
import com.example.domain.AssetRightScope
import com.example.domain.NexusRole
import com.example.domain.NftLinkStatus
import com.example.domain.PhysicalAssetForgeEngine
import com.example.domain.PortfolioAssetClass
import com.example.domain.SharedBuilderIdentity
import com.example.domain.SpecimenVerificationStatus
import com.example.domain.ToolCallStatus
import com.example.domain.UniversalDevToolCenterEngine
import com.example.util.NexusAssetPortfolioCodec
import com.example.util.NexusAssetPortfolioSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicalAssetForgeAndPortfolioTest {

    private val founderWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS
    private val transfereeWallet = "0x1111111111111111111111111111111111112222"
    private val sampleTxHash = "0x" + "ab".repeat(32)
    private val transferTxHash = "0x" + "cd".repeat(32)

    @Test
    fun registerGiantClamPearl_enforcesOneToOneSerialAndCaratConversion() {
        val registered = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Pacific Tridacna Specimen Alpha",
            description = "Documented non-nacreous giant-clam pearl with distinct flame structure.",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "OAF-PRL-001",
            lengthMm = 34.2,
            widthMm = 28.5,
            heightMm = 24.1,
            weightGrams = 42.5,
            identifyingCharacteristics = "Porcelaneous luster, symmetrical flame pattern",
            ownerName = "Garcia Holdings LLC",
            ownerWallet = founderWallet,
            originRegion = "Western Pacific (pre-convention documentation on file)",
            custodyLocation = "Elk Plain Vault #1",
            ownerDeclaredValuationUsd = 15000.0,
            nowMillis = 1_765_000_000_000L
        ).getOrThrow()

        assertTrue(registered.digitalIdentityId.startsWith("ANIKA-OAF-"))
        assertTrue(registered.digitalIdentityId.contains("-PRL-"))
        assertEquals("Tridacna gigas", registered.identitySpec.speciesOrMaterial)
        assertEquals(212.5, registered.identitySpec.weightCarats!!, 0.001)
        assertEquals(NftLinkStatus.REGISTERED_ID_ONLY, registered.nftLink.status)
        assertEquals(SpecimenVerificationStatus.UNVERIFIED, registered.verificationStatus)
        assertEquals(15000.0, registered.ownerDeclaredValuationUsd!!, 0.001)
        assertNull(registered.independentAppraisalUsd)
        assertTrue(PhysicalAssetForgeEngine.verifyProvenanceChain(registered.provenanceChain))

        // Duplicate serial (case-insensitive) must be rejected
        val dup = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = listOf(registered),
            title = "Duplicate Attempt",
            description = "",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "oaf-prl-001",
            ownerName = "Garcia Holdings LLC",
            ownerWallet = founderWallet
        )
        assertTrue(dup.isFailure)
        assertTrue(dup.exceptionOrNull()!!.message!!.contains("already registered", ignoreCase = true))
    }

    @Test
    fun editAssetAndAttachPhoto_updatesRevisionAndIdentityHashAndProvenance() {
        val base = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Specimen Beta",
            description = "Initial draft",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "OAF-PRL-002",
            weightGrams = 10.0,
            ownerName = "Garcia Holdings LLC",
            ownerWallet = founderWallet,
            nowMillis = 1000L
        ).getOrThrow()

        val edited = PhysicalAssetForgeEngine.updateAsset(
            existingAssets = listOf(base),
            current = base,
            weightGrams = 12.0,
            custodyLocation = "Vault Drawer B",
            nowMillis = 2000L
        ).getOrThrow()
        assertEquals(2, edited.revisionCount)
        assertEquals(60.0, edited.identitySpec.weightCarats!!, 0.001)
        assertNotEquals(base.identityHashSha256, edited.identityHashSha256)

        val withPhoto = PhysicalAssetForgeEngine.attachPhoto(
            current = edited,
            uri = "content://media/picker/0/specimen_beta_macro.jpg",
            caption = "Dorsal flame macro",
            nowMillis = 3000L
        ).getOrThrow()
        assertEquals(1, withPhoto.identitySpec.photoRefs.size)
        assertEquals("content://media/picker/0/specimen_beta_macro.jpg", withPhoto.nftLink.imageUri)
        assertEquals(3, withPhoto.provenanceChain.size)
        assertTrue(PhysicalAssetForgeEngine.verifyProvenanceChain(withPhoto.provenanceChain))
    }

    @Test
    fun gemologicalReportAndIndependentAppraisal_keepValuationsStrictlySeparate() {
        val base = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Specimen Gamma",
            description = "",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "OAF-PRL-003",
            ownerName = "Garcia Holdings LLC",
            ownerWallet = founderWallet,
            ownerDeclaredValuationUsd = 50000.0,
            nowMillis = 1000L
        ).getOrThrow()

        val examined = PhysicalAssetForgeEngine.addGemologicalReport(
            current = base,
            labName = "Test Independent Gem Lab",
            reportNumber = "TEST-RPT-100",
            examinerName = "Dr. A. Researcher",
            examDateIso = "2026-12-07",
            resultSummary = "Confirmed non-nacreous calcareous concretion.",
            newStatus = SpecimenVerificationStatus.EXPERT_VERIFIED,
            nowMillis = 2000L
        ).getOrThrow()
        assertEquals(SpecimenVerificationStatus.EXPERT_VERIFIED, examined.verificationStatus)
        assertEquals(1, examined.gemologicalReports.size)

        val appraised = PhysicalAssetForgeEngine.recordIndependentAppraisal(
            current = examined,
            appraisedUsd = 38500.0,
            appraiserName = "Certified Marine Appraiser",
            appraisalDateIso = "2026-12-07",
            nowMillis = 3000L
        ).getOrThrow()
        assertEquals(50000.0, appraised.ownerDeclaredValuationUsd!!, 0.001)
        assertEquals(38500.0, appraised.independentAppraisalUsd!!, 0.001)

        val summary = PhysicalAssetForgeEngine.computePortfolioSummary(listOf(appraised))
        assertEquals(50000.0, summary.totalOwnerDeclaredUsd, 0.001)
        assertEquals(38500.0, summary.totalIndependentAppraisalUsd, 0.001)
        assertEquals(1, summary.expertVerifiedCount)
    }

    @Test
    fun provenanceChain_detectsTampering() {
        val base = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Specimen Delta",
            description = "",
            assetClass = PortfolioAssetClass.RESEARCH_SPECIMEN,
            serialNumber = "OAF-SPC-004",
            ownerName = "Garcia Holdings LLC",
            ownerWallet = founderWallet,
            nowMillis = 1000L
        ).getOrThrow()
        val withNote = PhysicalAssetForgeEngine.addProvenanceRecord(
            current = base,
            eventType = "CUSTODY_DOCUMENTED",
            custodyLocation = "Lab Storage #2",
            notes = "Logged sealed transport crate.",
            researchRecordRef = "DOI:10.0000/test-record",
            nowMillis = 2000L
        ).getOrThrow()
        assertTrue(PhysicalAssetForgeEngine.verifyProvenanceChain(withNote.provenanceChain))

        val tampered = withNote.provenanceChain.mapIndexed { idx, entry ->
            if (idx == 0) entry.copy(notes = "Altered genesis note") else entry
        }
        assertFalse(PhysicalAssetForgeEngine.verifyProvenanceChain(tampered))
    }

    @Test
    fun oneToOneNftMintLifecycle_andLegalOwnershipTransfer_andSeparateLicensing() {
        val base = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Specimen Epsilon",
            description = "Catalogued pearl",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "OAF-PRL-005",
            weightGrams = 25.0,
            ownerName = "Garcia Holdings LLC",
            ownerWallet = founderWallet,
            custodyLocation = "Vault #1",
            nowMillis = 1000L
        ).getOrThrow()

        // Update licensing independently
        val licensed = PhysicalAssetForgeEngine.updateLicensingRights(
            current = base,
            newRights = AssetLicensingRights(
                reproduction = AssetRightScope.RETAINED_BY_CREATOR,
                displayExhibition = AssetRightScope.TRANSFERRED_TO_OWNER,
                commercialUse = AssetRightScope.NON_EXCLUSIVE_LICENSE,
                intellectualProperty = AssetRightScope.RETAINED_BY_CREATOR,
                licenseAgreementRef = "LIC-2026-005"
            ),
            nowMillis = 1500L
        )
        assertTrue(licensed.nftLink.metadataJson.contains("anika-ocean-asset-forge-erc721-v1"))
        assertTrue(licensed.nftLink.metadataJson.contains("OAF-PRL-005"))
        assertTrue(licensed.nftLink.metadataJson.contains("8453"))
        assertTrue(licensed.nftLink.metadataJson.contains("executed ownership agreement"))
        assertTrue(licensed.nftLink.metadataJson.contains("NON_EXCLUSIVE_LICENSE"))

        // Reject staging without legal ack / owner auth
        val blockedAck = PhysicalAssetForgeEngine.stageOneToOneNftMint(
            current = licensed,
            legalAgreementRef = "AGR-005",
            legalAgreementAcknowledged = false,
            ownerAuthorized = true
        )
        assertTrue(blockedAck.isFailure)

        // Reject mint fee > 0.05 ETH cap
        val blockedCap = PhysicalAssetForgeEngine.stageOneToOneNftMint(
            current = licensed,
            mintFeeWei = "60000000000000000", // 0.06 ETH
            legalAgreementRef = "AGR-005",
            legalAgreementAcknowledged = true,
            ownerAuthorized = true
        )
        assertTrue(blockedCap.isFailure)

        // Stage validly
        val staged = PhysicalAssetForgeEngine.stageOneToOneNftMint(
            current = licensed,
            mintFeeWei = "10000000000000000", // 0.01 ETH
            legalAgreementRef = "AGR-005",
            legalAgreementAcknowledged = true,
            ownerAuthorized = true,
            nowMillis = 2000L
        ).getOrThrow()
        assertEquals(NftLinkStatus.MINT_STAGED, staged.nftLink.status)
        assertTrue(staged.nftLink.stagedCalldataHex.startsWith("0x40d097c3"))

        // Confirm minted receipt
        val minted = PhysicalAssetForgeEngine.confirmMintedNftReceipt(
            current = staged,
            tokenId = "1",
            txHash = sampleTxHash,
            nowMillis = 3000L
        ).getOrThrow()
        assertEquals(NftLinkStatus.MINTED_VERIFIED, minted.nftLink.status)
        assertEquals("1", minted.nftLink.tokenId)

        // Enforce 1:1 non-duplicate mint guard
        val remintAttempt = PhysicalAssetForgeEngine.stageOneToOneNftMint(
            current = minted,
            legalAgreementRef = "AGR-005-DUP",
            legalAgreementAcknowledged = true,
            ownerAuthorized = true
        )
        assertTrue(remintAttempt.isFailure)

        // Transfer blocked without agreement ref or checkboxes
        val blockedTransfer = PhysicalAssetForgeEngine.executeLegalOwnershipTransfer(
            current = minted,
            newOwnerName = "Museum Trust",
            newOwnerWallet = transfereeWallet,
            newCustodyLocation = "Museum Vault C",
            legalAgreementRef = "",
            legalAgreementAcknowledged = true,
            ownerAuthorized = true
        )
        assertTrue(blockedTransfer.isFailure)

        // Valid legal ownership transfer updates owner, wallet, custody, linked NFT holder, and provenance chain
        val transferred = PhysicalAssetForgeEngine.executeLegalOwnershipTransfer(
            current = minted,
            newOwnerName = "Museum Trust",
            newOwnerWallet = transfereeWallet,
            newCustodyLocation = "Museum Vault C",
            legalAgreementRef = "BILL-OF-SALE-2026-005",
            transferNote = "Notarized custody handoff.",
            legalAgreementAcknowledged = true,
            ownerAuthorized = true,
            onChainTransferTxHash = transferTxHash,
            nowMillis = 4000L
        ).getOrThrow()
        assertEquals("Museum Trust", transferred.ownerName)
        assertEquals(transfereeWallet, transferred.ownerWallet)
        assertEquals("Museum Vault C", transferred.custodyLocation)
        assertEquals(transfereeWallet, transferred.nftLink.linkedHolderWallet)
        assertEquals(NftLinkStatus.TRANSFERRED, transferred.nftLink.status)
        // Independent licensing remains preserved across transfer
        assertEquals(AssetRightScope.RETAINED_BY_CREATOR, transferred.licensing.intellectualProperty)
        assertTrue(PhysicalAssetForgeEngine.verifyProvenanceChain(transferred.provenanceChain))
    }

    @Test
    fun encryptedCodec_roundTripsAndDetectsTamperAndRejectsSecrets() {
        val asset = PhysicalAssetForgeEngine.registerAsset(
            existingAssets = emptyList(),
            title = "Codec Test Pearl",
            description = "Sealed check",
            assetClass = PortfolioAssetClass.GIANT_CLAM_PEARL,
            serialNumber = "OAF-PRL-006",
            weightGrams = 15.0,
            ownerName = "Garcia Holdings LLC",
            ownerWallet = founderWallet,
            ownerDeclaredValuationUsd = 10000.0,
            nowMillis = 5000L
        ).getOrThrow()

        val snap = NexusAssetPortfolioSnapshot(savedAtMillis = 6000L, assets = listOf(asset))
        val sealed = NexusAssetPortfolioCodec.encodeSealedJson(snap)
        val decoded = NexusAssetPortfolioCodec.decodeAndVerifySealedJson(sealed).getOrThrow()
        assertEquals(1, decoded.assets.size)
        assertEquals(asset.digitalIdentityId, decoded.assets.first().digitalIdentityId)
        assertEquals(asset.identitySpec.serialNumber, decoded.assets.first().identitySpec.serialNumber)

        val tampered = sealed.replace("Codec Test Pearl", "Tampered Pearl")
        assertTrue(NexusAssetPortfolioCodec.decodeAndVerifySealedJson(tampered).isFailure)

        val withSecret = sealed.replace("Sealed check", "-----BEGIN PRIVATE KEY-----")
        assertTrue(NexusAssetPortfolioCodec.decodeAndVerifySealedJson(withSecret).isFailure)
    }

    @Test
    fun roomAssetImport_promotesExistingIpRecordIntoPortfolio() {
        val entity = AssetEntity(
            id = 42L,
            title = "Garcia Sounds Master Recording",
            category = "MUSIC_MASTER",
            valuationUsd = 12000.0,
            tokenSymbol = "GARCIA",
            tokenSupply = 1.0,
            tokenUnitPriceUsd = 12000.0,
            tokenValueUsd = 12000.0,
            sha256Digest = "f".repeat(64),
            isAnchored = true,
            onChainTxHash = sampleTxHash,
            confirmedBlockNumber = 25000000L,
            assetId = "ANIKA-ROOM-042"
        )
        val imported = PhysicalAssetForgeEngine.fromRoomAssetEntity(
            entity = entity,
            existingAssets = emptyList(),
            nowMillis = 7000L
        ).getOrThrow()
        assertEquals(PortfolioAssetClass.INTELLECTUAL_PROPERTY, imported.assetClass)
        assertEquals("ANIKA-ROOM-042", imported.identitySpec.serialNumber)
        assertEquals(42L, imported.linkedRoomAssetId)
        assertEquals(sampleTxHash, imported.nftLink.txHash)
    }

    @Test
    fun sharedOceanForgeAiTools_registeredAndTransferRequiresFounderApproval() {
        val forgeTools = UniversalDevToolCenterEngine.TOOL_REGISTRY.filter { it.category == "Ocean Asset Forge" }
        assertEquals(5, forgeTools.size)

        val nonPrivNames = listOf(
            "register_physical_asset_forge",
            "add_gemological_report_forge",
            "build_physical_asset_nft_metadata",
            "stage_physical_asset_nft_mint"
        )
        nonPrivNames.forEach { name ->
            val spec = forgeTools.first { it.name == name }
            val log = UniversalDevToolCenterEngine.executeRegisteredTool(
                toolName = name,
                rawArgsJson = spec.sampleArgsJson,
                callerBuilder = SharedBuilderIdentity.GEMINI_AI_STUDIO,
                callerRole = spec.minRole,
                mfaVerified = false,
                knowledgeDocs = emptyList(),
                coordinatorTasks = emptyList(),
                nowMillis = 8000L
            )
            assertEquals("Tool $name should execute", ToolCallStatus.EXECUTED, log.status)
        }

        val transferSpec = forgeTools.first { it.name == "execute_physical_asset_transfer" }
        assertTrue(transferSpec.privileged)
        assertTrue(transferSpec.requiresFounderMfa)
        val queued = UniversalDevToolCenterEngine.executeRegisteredTool(
            toolName = transferSpec.name,
            rawArgsJson = transferSpec.sampleArgsJson,
            callerBuilder = SharedBuilderIdentity.META_MUSE,
            callerRole = NexusRole.FOUNDER_ADMIN,
            mfaVerified = true,
            knowledgeDocs = emptyList(),
            coordinatorTasks = emptyList(),
            nowMillis = 9000L
        )
        assertEquals(ToolCallStatus.PENDING_FOUNDER_APPROVAL, queued.status)
    }
}
