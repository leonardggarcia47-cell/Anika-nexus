package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.AssetEntity
import com.example.data.repository.AnikaRepository
import com.example.domain.AssetPreFlightValidator
import com.example.domain.AssetSchemaStatus
import com.example.domain.AssetValidationScanner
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AssetValidationDashboardTest {

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var repo: AnikaRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = AnikaRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun sampleAsset(
        id: Long = 0L,
        title: String = "Master Audio IP",
        symbol: String = "GSMC",
        supply: Double = 10_000.0,
        unitPrice: Double = 25.0,
        isAnchored: Boolean = false
    ) = AssetEntity(
        id = id,
        title = title,
        category = "IP_AUDIO",
        valuationUsd = 250_000.0,
        tokenSymbol = symbol,
        tokenSupply = supply,
        tokenUnitPriceUsd = unitPrice,
        tokenValueUsd = supply * unitPrice,
        sha256Digest = "a1b2c3d4".repeat(8),
        isAnchored = isAnchored
    )

    @Test
    fun testScanAllIdentifiesMissingAndInvalidTokenValuationFields() {
        val valid = sampleAsset(id = 1L, title = "Valid IP", symbol = "GSMC2", supply = 5000.0, unitPrice = 12.5)
        val missingSymbol = sampleAsset(id = 2L, title = "No Symbol IP", symbol = "  ", supply = 1000.0, unitPrice = 5.0)
        val placeholderSymbol = sampleAsset(id = 3L, title = "Placeholder Symbol", symbol = "N/A", supply = 1000.0, unitPrice = 5.0)
        val zeroSupply = sampleAsset(id = 4L, title = "Zero Supply", symbol = "ZSUP", supply = 0.0, unitPrice = 10.0)
        val negPrice = sampleAsset(id = 5L, title = "Negative Price", symbol = "NPRC", supply = 100.0, unitPrice = -2.0, isAnchored = true)
        val allBad = sampleAsset(id = 6L, title = "All Broken", symbol = "", supply = Double.NaN, unitPrice = 0.0)

        val report = AssetValidationScanner.scanAll(
            listOf(valid, missingSymbol, placeholderSymbol, zeroSupply, negPrice, allBad)
        )

        assertEquals(6, report.totalAssets)
        assertEquals(1, report.validCount)
        assertEquals(5, report.invalidCount)
        assertEquals(3, report.missingTokenSymbolCount) // blank, N/A, empty
        assertEquals(2, report.missingTokenSupplyCount) // 0.0, NaN
        assertEquals(2, report.missingTokenUnitPriceUsdCount) // -2.0, 0.0
        assertEquals(1, report.anchoredInvalidCount)
        assertFalse(report.isBatchAnchoringAllowed)
        assertTrue(report.hasBlockingIssues)
        assertEquals(17, report.compliancePercent)

        // Invalid items sort first for rapid remediation
        assertFalse(report.items.first().canAnchorToBaseMainnet)
        assertEquals(AssetSchemaStatus.INVALID, report.items.first().status)
        assertTrue(report.items.last().canAnchorToBaseMainnet)
        assertEquals(AssetSchemaStatus.VALID, report.items.last().status)

        val summaryText = AssetValidationScanner.buildAuditSummaryText(report)
        assertTrue(summaryText.contains("Batch Base Mainnet Anchoring: BLOCKED"))
        assertTrue(summaryText.contains("tokenSymbol: 3"))
        assertTrue(summaryText.contains("tokenSupply: 2"))
        assertTrue(summaryText.contains("tokenUnitPriceUSD: 2"))
    }

    @Test
    fun testAllCompliantAssetsEnableBatchAnchoring() {
        val a1 = sampleAsset(id = 1L, symbol = "ANK1", supply = 1000.0, unitPrice = 10.0)
        val a2 = sampleAsset(id = 2L, symbol = "ANK2", supply = 2500.0, unitPrice = 4.0)
        val report = AssetValidationScanner.scanAll(listOf(a1, a2))

        assertEquals(2, report.validCount)
        assertEquals(0, report.invalidCount)
        assertEquals(100, report.compliancePercent)
        assertTrue(report.isBatchAnchoringAllowed)
        assertFalse(report.hasBlockingIssues)
    }

    @Test
    fun testAnchorEligibilityAndCalldataBlockIncompleteAssets() {
        val incomplete = sampleAsset(id = 9L, title = "Broken Draft", symbol = "", supply = 0.0, unitPrice = 0.0)
        val check = AssetValidationScanner.checkAnchorEligibility(incomplete)
        assertTrue(check.isFailure)
        val msg = check.exceptionOrNull()?.message.orEmpty()
        assertTrue(msg.contains("tokenSymbol"))
        assertTrue(msg.contains("tokenSupply"))
        assertTrue(msg.contains("tokenUnitPriceUSD"))

        // ABI calldata encoding must also fail before any Base Mainnet tx
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(incomplete).isFailure)
        assertTrue(AssetPreFlightValidator.buildRegisterAssetEip681Uri(incomplete).isFailure)
    }

    @Test
    fun testRepositoryBlocksInvalidAssetAnchorAndUnblocksAfterRepair() = runBlocking {
        // Insert a legacy broken asset directly via DAO (simulating pre-validation database row)
        val brokenId = db.assetDao().insert(
            sampleAsset(
                title = "Legacy Unvalued Track",
                symbol = "NULL",
                supply = 0.0,
                unitPrice = 0.0
            )
        )

        // Anchoring eligibility MUST reject it
        val blocked = repo.validateAssetForBaseAnchoring(brokenId)
        assertTrue(blocked.isFailure)
        assertTrue(blocked.exceptionOrNull()?.message?.contains("tokenSymbol") == true)

        // Invalid repair attempt rejected
        val badFix = repo.updateAssetTokenValuation(brokenId, "GSMC3", 0.0, 15.0)
        assertTrue(badFix.isFailure)
        assertTrue(repo.validateAssetForBaseAnchoring(brokenId).isFailure)

        // Valid repair updates Room values, recomputes tokenValueUsd & SHA-256, and unblocks anchoring
        val repaired = repo.updateAssetTokenValuation(brokenId, "gsmc3", 2000.0, 15.5).getOrThrow()
        assertEquals("GSMC3", repaired.tokenSymbol)
        assertEquals(2000.0, repaired.tokenSupply, 0.001)
        assertEquals(15.5, repaired.tokenUnitPriceUsd, 0.001)
        assertEquals(31_000.0, repaired.tokenValueUsd, 0.001)

        val persisted = db.assetDao().getById(brokenId)
        assertNotNull(persisted)
        assertEquals("GSMC3", persisted!!.tokenSymbol)
        assertTrue(repo.validateAssetForBaseAnchoring(brokenId).isSuccess)
        assertTrue(AssetPreFlightValidator.buildRegisterAssetCalldata(persisted).isSuccess)
    }
}
