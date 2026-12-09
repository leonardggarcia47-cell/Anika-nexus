package com.example

import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.CollateralHealthStatus
import com.example.domain.LoanCurrency
import com.example.domain.SunoCatalog
import com.example.domain.SunoCatalogBulkImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.web3j.crypto.Hash
import java.math.BigInteger

class AnikaIpLiquidatorAndBulkImportTest {

    private fun expectedSelector(signature: String): String =
        "0x" + Hash.sha3String(signature).removePrefix("0x").take(8)

    @Test
    fun abiCalldataMatchesSoliditySelectors() {
        val recordId = AnikaIpLiquidatorConnectorEngine.computeRecordId("suno", "suno_01", "them dirty rymes")
        assertTrue(AnikaIpLiquidatorConnectorEngine.isValidBytes32(recordId))

        val wallet = AnikaConstants.FOUNDER_WALLET_ADDRESS
        val lockData = AnikaIpLiquidatorConnectorEngine.encodeVerifyAndLockIp(recordId, BigInteger.TEN).getOrThrow()
        assertTrue(lockData.startsWith(expectedSelector("verifyAndLockIP(bytes32,uint256)")))

        val drawData = AnikaIpLiquidatorConnectorEngine.encodeDrawLoan(recordId, BigInteger.ONE).getOrThrow()
        assertTrue(drawData.startsWith(expectedSelector("drawLoan(bytes32,uint256)")))

        val repayData = AnikaIpLiquidatorConnectorEngine.encodeRepayLoan(recordId)
        assertTrue(repayData.startsWith(expectedSelector("repayLoan(bytes32)")))

        val releaseData = AnikaIpLiquidatorConnectorEngine.encodeReleaseIpCollateral(recordId)
        assertTrue(releaseData.startsWith(expectedSelector("releaseIPCollateral(bytes32)")))

        val eligData = AnikaIpLiquidatorConnectorEngine.encodeIsCollateralEligibleCall(recordId, wallet).getOrThrow()
        assertTrue(eligData.startsWith(expectedSelector("isCollateralEligible(bytes32,address)")))

        val liqCheck = AnikaIpLiquidatorConnectorEngine.encodeIsLiquidatableCall(recordId)
        assertTrue(liqCheck.startsWith(expectedSelector("isLiquidatable(bytes32)")))

        val liqExec = AnikaIpLiquidatorConnectorEngine.encodeLiquidateCollateral(recordId, wallet).getOrThrow()
        assertTrue(liqExec.startsWith(expectedSelector("liquidateCollateral(bytes32,address)")))

        val recCall = AnikaIpLiquidatorConnectorEngine.encodeCatalogRecordsCall(recordId)
        assertTrue(recCall.startsWith(expectedSelector("records(bytes32)")))
    }

    @Test
    fun fullCollateralLifecyclePreventsDuplicateLockAndEnforcesLtv() {
        val t0 = 1_700_000_000_000L
        val recordId = AnikaIpLiquidatorConnectorEngine.computeRecordId("suno", "suno_01", "them dirty rymes")
        val audioHash = AnikaIpLiquidatorConnectorEngine.computeAudioHash("suno_01")
        val owner = AnikaConstants.FOUNDER_WALLET_ADDRESS

        val locked = AnikaIpLiquidatorConnectorEngine.lockPosition(
            existingPositions = emptyList(),
            recordId = recordId,
            assetTitle = "them dirty rymes",
            assetRowId = 1L,
            audioHash = audioHash,
            ownerAddress = owner,
            valuationUsd = 10_000.0,
            currency = LoanCurrency.USDC,
            nowMillis = t0
        ).getOrThrow()

        // Duplicate collateral registration must be rejected
        val dup = AnikaIpLiquidatorConnectorEngine.lockPosition(
            existingPositions = listOf(locked),
            recordId = recordId,
            assetTitle = "them dirty rymes",
            assetRowId = 1L,
            audioHash = audioHash,
            ownerAddress = owner,
            valuationUsd = 10_000.0,
            currency = LoanCurrency.USDC,
            nowMillis = t0
        )
        assertTrue(dup.isFailure)

        // Exceeds 50% MAX LTV ($5,000) -> rejected
        assertTrue(AnikaIpLiquidatorConnectorEngine.drawLoan(locked, 5_001.0, nowMillis = t0).isFailure)

        // Draw $4,000 -> accepted
        val drawn = AnikaIpLiquidatorConnectorEngine.drawLoan(locked, 4_000.0, nowMillis = t0).getOrThrow()
        assertEquals(4_000.0, drawn.loanDrawnUsd, 0.01)

        // Cannot release while active debt exists
        assertTrue(AnikaIpLiquidatorConnectorEngine.releaseCollateral(drawn).isFailure)

        // Repay $4,500 -> clears debt and calculates $500 refund
        val (repaid, refund) = AnikaIpLiquidatorConnectorEngine.repayLoan(drawn, 4_500.0).getOrThrow()
        assertEquals(0.0, repaid.loanDrawnUsd, 0.01)
        assertEquals(500.0, refund, 0.01)

        // Release now succeeds
        val released = AnikaIpLiquidatorConnectorEngine.releaseCollateral(repaid).getOrThrow()
        assertFalse(released.isLocked)
    }

    @Test
    fun gracePeriodProtectsBorrowerBeforeLiquidation() {
        val dayMs = 86_400_000L
        val t0 = 1_700_000_000_000L
        val locked = AnikaIpLiquidatorConnectorEngine.lockPosition(
            existingPositions = emptyList(),
            recordId = "suno-grace-test",
            assetTitle = "Grace Test Track",
            assetRowId = 2L,
            audioHash = "hash-grace",
            ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            valuationUsd = 8_000.0,
            currency = LoanCurrency.ETH,
            ethUsdPrice = 3_200.0,
            nowMillis = t0
        ).getOrThrow()
        val drawn = AnikaIpLiquidatorConnectorEngine.drawLoan(locked, 4_000.0, ethUsdPrice = 3_200.0, nowMillis = t0).getOrThrow()

        // Before maturity: healthy
        val healthy = AnikaIpLiquidatorConnectorEngine.evaluateLiquidationStatus(drawn, t0 + 30 * dayMs)
        assertFalse(healthy.eligible)
        assertEquals(CollateralHealthStatus.HEALTHY, healthy.status)

        // 2 days past 90-day maturity (inside 14-day grace period): protected
        val inGrace = AnikaIpLiquidatorConnectorEngine.evaluateLiquidationStatus(drawn, t0 + 92 * dayMs)
        assertFalse(inGrace.eligible)
        assertEquals(CollateralHealthStatus.IN_GRACE_PERIOD, inGrace.status)

        // 15 days past maturity (past 14-day grace period): liquidatable
        val overdue = AnikaIpLiquidatorConnectorEngine.evaluateLiquidationStatus(drawn, t0 + 105 * dayMs)
        assertTrue(overdue.eligible)
        assertEquals(CollateralHealthStatus.LIQUIDATABLE_OVERDUE, overdue.status)

        // Valuation drop causing >= 75% LTV: liquidatable
        val depressed = drawn.copy(valuationUsd = 5_000.0) // 4000 / 5000 = 80% LTV
        val highLtv = AnikaIpLiquidatorConnectorEngine.evaluateLiquidationStatus(depressed, t0 + 1 * dayMs)
        assertTrue(highLtv.eligible)
        assertEquals(CollateralHealthStatus.LIQUIDATABLE_LTV, highLtv.status)
    }

    @Test
    fun doubleEntryJournalsAreAlwaysBalancedAndScheduleMatchesPrincipal() {
        val pos = AnikaIpLiquidatorConnectorEngine.lockPosition(
            existingPositions = emptyList(),
            recordId = "ledger-test-1",
            assetTitle = "Lambo Nights",
            assetRowId = 7L,
            audioHash = "audio-7",
            ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            valuationUsd = 6_000.0,
            currency = LoanCurrency.USDC
        ).getOrThrow()

        listOf("LOCK", "DRAW", "REPAY", "RELEASE", "LIQUIDATE").forEach { action ->
            val plan = AnikaIpLiquidatorConnectorEngine.buildDoubleEntryJournal(action, pos, 1_500.0)
            assertEquals(2, plan.legs.size)
            assertTrue("$action journal must balance", plan.isBalanced)
            assertEquals(1_500.0, plan.totalDebitsUsd, 0.001)
            assertEquals(1_500.0, plan.totalCreditsUsd, 0.001)
        }

        val schedule = AnikaIpLiquidatorConnectorEngine.buildRepaymentSchedule(
            principalUsd = 3_000.0,
            annualInterestBps = 800,
            installments = 3
        )
        assertEquals(3, schedule.size)
        assertEquals(3_000.0, schedule.sumOf { it.principalUsd }, 0.02)
        assertEquals(0.0, schedule.last().remainingBalanceUsd, 0.01)
    }

    @Test
    fun bulkImporterHandles1000SongsAndDeduplicatesDuplicates() {
        val csv = buildString {
            appendLine("id,title,artist,duration,model,ipfs_uri,isrc,royalty_pct,annual_royalty_usd,licensing_rights,valuation_usd")
            for (i in 1..1000) {
                val id = "suno_${i.toString().padStart(4, '0')}"
                val isrc = "US-ANI-26-${i.toString().padStart(5, '0')}"
                appendLine("$id,Garcia Master Track $i,@anikainc,3:30,v6,ipfs://QmTrack$i,$isrc,100,45.00,MASTER_AND_PUBLISHING_100,250.00")
            }
        }

        val firstRun = SunoCatalogBulkImporter.parseAndPrepareBatch(csv, existingAssets = emptyList())
        assertEquals("CSV", firstRun.formatDetected)
        assertEquals(1000, firstRun.importedEntities.size)
        assertEquals(0, firstRun.skippedDuplicateCount)
        assertEquals(1000, firstRun.importedEntities.map { it.assetId }.toSet().size)
        assertEquals(1000, firstRun.importedEntities.map { it.sha256Digest }.toSet().size)
        assertTrue(firstRun.importedEntities.all { AnikaIpLiquidatorConnectorEngine.isValidBytes32(it.assetId) })

        // Re-importing the same 1,000 tracks must skip all 1,000 duplicates
        val secondRun = SunoCatalogBulkImporter.parseAndPrepareBatch(csv, existingAssets = firstRun.importedEntities)
        assertEquals(0, secondRun.importedEntities.size)
        assertEquals(1000, secondRun.skippedDuplicateCount)
    }

    @Test
    fun publicSunoCatalogBatchImports44UniqueTracksAndSupportsJsonImport() {
        val batch = SunoCatalogBulkImporter.preparePublicSunoBatch(existingAssets = emptyList())
        assertEquals(SunoCatalog.tracks.size, batch.importedEntities.size)
        assertEquals(44, batch.importedEntities.size)

        val repeat = SunoCatalogBulkImporter.preparePublicSunoBatch(existingAssets = batch.importedEntities)
        assertEquals(0, repeat.importedEntities.size)
        assertEquals(44, repeat.skippedDuplicateCount)

        val json = """
            [
              {"id":"json_01","title":"Vault Echo","artist":"@anikainc","valuation_usd":400},
              {"id":"json_02","title":"Base Pulse","artist":"@leonardggarcia47","valuation_usd":600}
            ]
        """.trimIndent()
        val jsonBatch = SunoCatalogBulkImporter.parseAndPrepareBatch(json, existingAssets = emptyList())
        assertEquals("JSON", jsonBatch.formatDetected)
        assertEquals(2, jsonBatch.importedEntities.size)
        assertEquals(400.0, jsonBatch.importedEntities[0].valuationUsd, 0.01)
    }

    @Test
    fun treasuryReconciliationTracksBothUsdcAndEthDebt() {
        val p1 = AnikaIpLiquidatorConnectorEngine.lockPosition(
            existingPositions = emptyList(),
            recordId = "rec-usdc",
            assetTitle = "Track USDC",
            assetRowId = 1L,
            audioHash = "h1",
            ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            valuationUsd = 10_000.0,
            currency = LoanCurrency.USDC
        ).getOrThrow().let {
            AnikaIpLiquidatorConnectorEngine.drawLoan(it, 2_500.0).getOrThrow()
        }

        val p2 = AnikaIpLiquidatorConnectorEngine.lockPosition(
            existingPositions = listOf(p1),
            recordId = "rec-eth",
            assetTitle = "Track ETH",
            assetRowId = 2L,
            audioHash = "h2",
            ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            valuationUsd = 6_400.0,
            currency = LoanCurrency.ETH,
            ethUsdPrice = 3_200.0
        ).getOrThrow().let {
            AnikaIpLiquidatorConnectorEngine.drawLoan(it, 3_200.0, ethUsdPrice = 3_200.0).getOrThrow()
        }

        val rec = AnikaIpLiquidatorConnectorEngine.reconcileTreasury(listOf(p1, p2))
        assertEquals(2, rec.totalLockedPositions)
        assertEquals(0, rec.unlockedAvailablePositions)
        assertEquals(16_400.0, rec.totalCollateralValuationUsd, 0.01)
        assertEquals(8_200.0, rec.totalMaxBorrowCapacityUsd, 0.01)
        assertEquals(5_700.0, rec.totalOutstandingUsd, 0.01)
        assertEquals(2_500.0, rec.totalOutstandingUsdc, 0.01)
        assertEquals(1.0, rec.totalOutstandingEth.toDouble(), 0.0001)
        assertEquals(2_500.0, rec.availableCreditUsd, 0.01)
    }

    @Test
    fun unlockedIpAssetSupportsCreditEvaluationDrawRepayAndTreasuryReconciliation() {
        val recordId = AnikaIpLiquidatorConnectorEngine.computeRecordId("anika", "99", "Unlocked Master IP")
        val unlockedPos = AnikaIpLiquidatorConnectorEngine.registerUnlockedCollateral(
            existingPositions = emptyList(),
            recordId = recordId,
            assetTitle = "Unlocked Master IP",
            assetRowId = 99L,
            audioHash = "hash-99",
            ownerAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            valuationUsd = 20_000.0,
            currency = LoanCurrency.USDC
        ).getOrThrow()

        assertFalse(unlockedPos.isLocked)
        val eval = AnikaIpLiquidatorConnectorEngine.evaluateLiquidationStatus(unlockedPos)
        assertEquals(CollateralHealthStatus.UNLOCKED, eval.status)
        assertEquals("UNLOCKED · AVAILABLE", eval.status.label)

        val drawn = AnikaIpLiquidatorConnectorEngine.drawLoan(unlockedPos, 5_000.0).getOrThrow()
        assertFalse(drawn.isLocked)
        assertEquals(5_000.0, drawn.loanDrawnUsd, 0.01)

        val rec = AnikaIpLiquidatorConnectorEngine.reconcileTreasury(listOf(drawn))
        assertEquals(0, rec.totalLockedPositions)
        assertEquals(1, rec.unlockedAvailablePositions)
        assertEquals(20_000.0, rec.totalCollateralValuationUsd, 0.01)
        assertEquals(5_000.0, rec.totalOutstandingUsd, 0.01)
        assertEquals(5_000.0, rec.availableCreditUsd, 0.01)
    }
}
