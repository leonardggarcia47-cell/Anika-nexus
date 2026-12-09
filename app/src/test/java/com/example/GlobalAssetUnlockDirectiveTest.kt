package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.CollateralAssignmentEntity
import com.example.data.local.FinancialInstrumentEntity
import com.example.data.local.FinancialInstrumentRepository
import com.example.data.local.SuperBuildRepository
import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.FounderSovereignPresets
import com.example.domain.InstrumentFamily
import com.example.domain.InstrumentLifecycleState
import com.example.domain.InstrumentMarketDivision
import com.example.domain.IpAccountingAndReconciliationEngine
import com.example.domain.IpCollateralPosition
import com.example.domain.LegalClassification
import com.example.domain.LoanCurrency
import com.example.domain.NexusStellarVaultAndLovableEngine
import com.example.domain.SunoCatalogBulkImporter
import com.example.domain.UniversalAssetReconciliationEngine
import com.example.domain.UniversalVaultType
import com.example.domain.VaultCollateralState
import com.example.util.AnikaEncryptedDriveManager
import com.example.util.DriveAccessLevel
import com.example.util.DriveFilenameGuard
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GlobalAssetUnlockDirectiveTest {

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var instrumentRepo: FinancialInstrumentRepository
    private lateinit var superBuildRepo: SuperBuildRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        instrumentRepo = FinancialInstrumentRepository(db)
        superBuildRepo = SuperBuildRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun syncAndUnlockPositionsClearAllVaultLocksAndPreserveEveryAssetValuationAndHistory() {
        val founderAssets = FounderSovereignPresets.buildPresetAssets().mapIndexed { idx, a ->
            a.copy(id = (idx + 1).toLong())
        }
        val sunoBatch = SunoCatalogBulkImporter.preparePublicSunoBatch(existingAssets = founderAssets)
        val sunoAssets = sunoBatch.importedEntities.mapIndexed { idx, a ->
            a.copy(id = (founderAssets.size + idx + 1).toLong())
        }
        val allAssets = founderAssets + sunoAssets

        // Seed legacy VAULT LOCK positions with existing debt & tx history
        val legacyLockedPositions = allAssets.take(5).mapIndexed { index, asset ->
            val recId = if (AnikaIpLiquidatorConnectorEngine.isValidBytes32(asset.assetId)) {
                asset.assetId
            } else {
                AnikaIpLiquidatorConnectorEngine.computeRecordId("anika", asset.id.toString(), asset.title)
            }
            IpCollateralPosition(
                recordId = recId,
                assetTitle = asset.title,
                assetRowId = asset.id,
                audioHash = AnikaIpLiquidatorConnectorEngine.normalizeBytes32(asset.sha256Digest),
                ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
                valuationWei = BigInteger.valueOf(1_000_000_000_000_000_000L),
                valuationUsd = asset.valuationUsd,
                loanDrawnWei = BigInteger.ZERO,
                loanDrawnUsd = if (index == 0) 250.0 else 0.0,
                currency = LoanCurrency.USDC,
                lockedAtMillis = 1_700_000_000_000L,
                isLocked = true,
                isLiquidated = false,
                onChainTxHash = "0x" + "ab".repeat(32)
            )
        }
        val orphanLocked = IpCollateralPosition(
            recordId = AnikaIpLiquidatorConnectorEngine.computeRecordId("legacy", "999", "Orphan Legacy Locked IP"),
            assetTitle = "Orphan Legacy Locked IP",
            assetRowId = null,
            audioHash = AnikaIpLiquidatorConnectorEngine.computeAudioHash("orphan-999"),
            ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            valuationWei = BigInteger.TEN,
            valuationUsd = 12_500.0,
            loanDrawnUsd = 0.0,
            currency = LoanCurrency.USDC,
            lockedAtMillis = 1_700_000_000_000L,
            isLocked = true,
            isLiquidated = false
        )

        val plan = NexusStellarVaultAndLovableEngine.planFullSyncToVaultAndTransactions(
            assets = allAssets,
            existingPositions = legacyLockedPositions + orphanLocked,
            existingTransactions = emptyList(),
            ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            targetContractAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            currency = LoanCurrency.USDC
        )

        // All 6 legacy VAULT LOCK positions (5 matched + 1 orphan) must unlock cleanly
        assertEquals(6, plan.unlockedExistingCount)
        assertEquals(allAssets.size + 1, plan.mergedPositions.size)
        assertTrue(plan.mergedPositions.none { it.isLocked })

        // Preserved IDs, valuations, debt, and tx hashes remain untouched
        val firstPos = plan.mergedPositions.first { it.assetRowId == allAssets[0].id }
        assertEquals(allAssets[0].title, firstPos.assetTitle)
        assertEquals(allAssets[0].valuationUsd, firstPos.valuationUsd, 0.001)
        assertEquals(250.0, firstPos.loanDrawnUsd, 0.001)
        assertEquals("0x" + "ab".repeat(32), firstPos.onChainTxHash)

        // Zero false-positive COLLATERAL_LOCKED statuses in UniversalAssetReconciliationEngine
        val (reconciled, _) = UniversalAssetReconciliationEngine.reconcileAllSources(
            roomAssets = allAssets,
            portfolioAssets = emptyList(),
            cdpDeployments = emptyList(),
            collateralPositions = plan.mergedPositions
        )
        assertTrue(reconciled.isNotEmpty())
        assertTrue(reconciled.all { it.collateralStatus == "UNLOCKED · AVAILABLE" })

        // Master IP Accounting report classifies zero-debt unlocked assets as UNENCUMBERED ("UNLOCKED · AVAILABLE")
        val accounting = IpAccountingAndReconciliationEngine.buildMasterReport(
            assets = allAssets,
            vaultPositions = plan.mergedPositions,
            trackedTransactions = emptyList()
        )
        assertEquals(0, accounting.vaultReport.activeLockedPositions)
        assertEquals(allAssets.size - 1, accounting.vaultReport.unencumberedAssetsCount)
        assertEquals(250.0, accounting.vaultReport.totalOutstandingDebtUsd, 0.01)
        val unencumberedRec = accounting.records.first { it.rowId == allAssets[1].id }
        assertEquals(VaultCollateralState.UNENCUMBERED, unencumberedRec.collateralState)
        assertEquals("UNLOCKED · AVAILABLE", unencumberedRec.collateralState.label)
        val debtRec = accounting.records.first { it.rowId == allAssets[0].id }
        assertEquals(VaultCollateralState.ENCUMBERED_WITH_DEBT, debtRec.collateralState)

        // Re-running sync / valuation updates never auto-lock
        val secondSync = NexusStellarVaultAndLovableEngine.planFullSyncToVaultAndTransactions(
            assets = allAssets,
            existingPositions = plan.mergedPositions,
            existingTransactions = plan.missingTransactionRows,
            ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            targetContractAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS
        )
        assertEquals(0, secondSync.unlockedExistingCount)
        assertTrue(secondSync.mergedPositions.none { it.isLocked })
    }

    @Test
    fun databaseCollateralLocksAndVaultBalancesUnlockWithoutDeletingHistory() = runBlocking {
        val now = 1_750_000_000_000L
        instrumentRepo.ensureDefaultVaultsInitialized()

        // Seed a COLLATERAL_VAULT balance and a pledged financial instrument
        val colVault = db.universalVaultDao().getByType(UniversalVaultType.COLLATERAL_VAULT.name)!!
        db.universalVaultDao().update(
            colVault.copy(lockedCollateralCents = 250_000L, updatedAtMs = now)
        )
        val pledgedInstrument = FinancialInstrumentEntity(
            instrumentId = "ANK-LOCK001",
            contentFingerprint = "fp-lock-001",
            marketDivision = InstrumentMarketDivision.ANIKA_PROPRIETARY.name,
            instrumentFamily = InstrumentFamily.PROMISSORY_NOTE.name,
            title = "Legacy Pledged Note",
            lifecycleState = InstrumentLifecycleState.IN_VAULT.name,
            legalClassification = LegalClassification.NON_NEGOTIABLE_CONTRACT_CLAIM.name,
            principalCents = 500_000L,
            interestRateBps = 600,
            currency = "USD",
            paymentTerms = "90 days",
            issuerName = "ANIKA INC",
            issuerVerified = true,
            payeeName = "leonardg.base.eth",
            draweeName = "",
            currentHolderName = "leonardg.base.eth",
            collateralRefId = "IP-ASSET-01",
            collateralDescription = "Suno Master Catalog",
            collateralValueCents = 250_000L,
            isCollateralPledged = true,
            documentHash = "0x" + "11".repeat(32),
            issueDateMs = now,
            maturityDateMs = now + 90L * 86_400_000L,
            createdAtMs = now,
            updatedAtMs = now
        )
        db.financialInstrumentDao().insert(pledgedInstrument)

        // Seed an ACTIVE SuperBuild collateral assignment
        val assignment = CollateralAssignmentEntity(
            assignmentId = "COL-LEGACY1",
            assetRefId = "ASSET-44",
            assetDescription = "Garcia Sounds Master #44",
            ownerName = "Leonard Garcia",
            ownershipEvidenceRef = "AnikaIPCatalog#44",
            securedPartyName = "Nexus Stellar Vault",
            linkedInstrumentId = "ANK-LOCK001",
            encumberedValueCents = 250_000L,
            priorityRank = 1,
            juniorLienDisclosed = false,
            jurisdictionState = "WA",
            status = "ACTIVE",
            auditDigest = "0x" + "22".repeat(32),
            createdAtMs = now,
            updatedAtMs = now
        )
        db.collateralAssignmentDao().insert(assignment)

        val unlockedInstruments = instrumentRepo.unlockAllOffChainCollateralLocks("leonardg.base.eth").getOrThrow()
        val unlockedAssignments = superBuildRepo.unlockAllActiveCollateralAssignments("leonardg.base.eth").getOrThrow()

        assertTrue(unlockedInstruments >= 1)
        assertEquals(1, unlockedAssignments)

        // Original records preserved with exact valuations/principal/IDs, only lock removed
        val instAfter = db.financialInstrumentDao().getById("ANK-LOCK001")
        assertNotNull(instAfter)
        assertFalse(instAfter!!.isCollateralPledged)
        assertEquals(500_000L, instAfter.principalCents)
        assertEquals(250_000L, instAfter.collateralValueCents)
        assertEquals("IP-ASSET-01", instAfter.collateralRefId)

        val colVaultAfter = db.universalVaultDao().getByType(UniversalVaultType.COLLATERAL_VAULT.name)!!
        assertEquals(0L, colVaultAfter.lockedCollateralCents)

        val postings = db.vaultLedgerPostingDao().getAllOnce()
        assertTrue(postings.any { it.postingType == "COLLATERAL_RELEASE" && it.relatedInstrumentId == "ANK-LOCK001" })

        val colAfter = db.collateralAssignmentDao().getById("COL-LEGACY1")
        assertNotNull(colAfter)
        assertEquals("RELEASED", colAfter!!.status)
        assertEquals(250_000L, colAfter.encumberedValueCents)
        assertEquals("leonardg.base.eth", colAfter.releaseApprover)

        val auths = db.authorizationRecordDao().observeRecent().first()
        assertTrue(auths.any { it.targetType == "GLOBAL_COLLATERAL_UNLOCK" && it.targetId == "COL-LEGACY1" })
    }

    @Test
    fun encryptedDriveUnlockMigratesLegacyVaultLockedDocumentsAndPreservesFiles() {
        val driveDir = File(context.filesDir, "anika_encrypted_drive").apply { mkdirs() }
        val indexFile = File(driveDir, "_drive_index.json")
        val legacyFile = File(driveDir, "legacy_doc.enc").apply { writeText("iv:ciphertext") }
        val ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS

        try {
            indexFile.writeText(
                """
                [
                  {
                    "id": "doc_legacy_1",
                    "fileName": "legacy_doc.enc",
                    "title": "Garcia Sounds Deed",
                    "category": "IP_DOCUMENT",
                    "plaintextBytes": 128,
                    "sha256Plaintext": "0xdeadbeef",
                    "encryptedWithKeystore": true,
                    "createdAtMillis": 1700000000000,
                    "ownerWalletAddress": "$ownerWallet",
                    "version": 3,
                    "documentKey": "ip_document:garcia_sounds_deed",
                    "ipRecordId": "0x${"cd".repeat(32)}",
                    "mimeType": "text/plain",
                    "folder": "IP_ASSETS",
                    "tags": ["master", "suno"],
                    "accessLevel": "VAULT_LOCKED"
                  }
                ]
                """.trimIndent()
            )

            val manager = AnikaEncryptedDriveManager(context)
            val unlockedCount = manager.unlockAllVaultLockedDocuments()
            assertEquals(1, unlockedCount)

            val docs = manager.listDocuments()
            assertEquals(1, docs.size)
            val migrated = docs.first()
            assertEquals("doc_legacy_1", migrated.id)
            assertEquals(DriveAccessLevel.OWNER_ONLY, migrated.accessLevel)
            assertEquals("0xdeadbeef", migrated.sha256Plaintext)
            assertEquals(3, migrated.version)
            assertTrue(legacyFile.exists())
            assertTrue(DriveFilenameGuard.canDeleteDocument(migrated, ownerWallet))

            // Re-running is idempotent
            assertEquals(0, manager.unlockAllVaultLockedDocuments())
        } finally {
            legacyFile.delete()
            indexFile.delete()
        }
    }
}
