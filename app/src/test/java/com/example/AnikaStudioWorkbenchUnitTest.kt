package com.example

import com.example.domain.BaseL2GasOperation
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.DeviceHardwareSnapshot
import com.example.domain.Gsmc2CalldataAction
import com.example.domain.IpLiquidatorAssetClass
import com.example.domain.LiquidatorGoal
import com.example.domain.StudioWorkbenchEngine
import com.example.domain.TokenizationMetadataRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class AnikaStudioWorkbenchUnitTest {

    @Test
    fun `ip liquidator valuation formulas compute music, software, crypto, and reject negatives`() {
        val musicRoyalties = StudioWorkbenchEngine.calculateAdvisoryValuation(
            assetClass = IpLiquidatorAssetClass.MUSIC,
            trailingRoyaltiesUsd = 10_000.0
        ).getOrThrow()
        assertEquals(80_000.0, musicRoyalties.suggestedValueUsd, 0.01)
        assertEquals(32_000.0, musicRoyalties.maxReferenceCapacityUsd, 0.01) // 40% LTV cap
        assertEquals("SELF-REPORTED · ADVISORY ONLY", musicRoyalties.provenanceLabel)

        val musicStreams = StudioWorkbenchEngine.calculateAdvisoryValuation(
            assetClass = IpLiquidatorAssetClass.MUSIC,
            streamCount = 1_000_000L
        ).getOrThrow()
        assertEquals(32_000.0, musicStreams.suggestedValueUsd, 0.01) // 1M * 0.004 * 8

        val software = StudioWorkbenchEngine.calculateAdvisoryValuation(
            assetClass = IpLiquidatorAssetClass.SOFTWARE,
            monthlySoftwareRevenueUsd = 2_000.0
        ).getOrThrow()
        assertEquals(60_000.0, software.suggestedValueUsd, 0.01) // 2000 * 12 * 2.5
        assertEquals(27_000.0, software.maxReferenceCapacityUsd, 0.01) // 45% LTV cap

        val crypto = StudioWorkbenchEngine.calculateAdvisoryValuation(
            assetClass = IpLiquidatorAssetClass.CRYPTO,
            cryptoSpotPriceUsd = 2_000.0,
            cryptoQuantity = 5.0
        ).getOrThrow()
        assertEquals(8_500.0, crypto.suggestedValueUsd, 0.01) // 10000 * 0.85 haircut
        assertEquals(5_525.0, crypto.maxReferenceCapacityUsd, 0.01) // 65% LTV cap

        val negative = StudioWorkbenchEngine.calculateAdvisoryValuation(
            assetClass = IpLiquidatorAssetClass.MUSIC,
            trailingRoyaltiesUsd = -50.0
        )
        assertTrue(negative.isFailure)
    }

    @Test
    fun `ip liquidator pledges enforce class caps cumulatively and ledger json preserves disclaimer`() {
        val goal = LiquidatorGoal(id = "goal-1", name = "Studio Expansion", targetUsd = 50_000.0)
        // Music valuation = $100,000 => 40% cap = $40,000
        val p1 = StudioWorkbenchEngine.validateAndCreatePledge(
            assetId = 7L,
            assetTitle = "Garcia Master #01",
            assetValuationUsd = 100_000.0,
            assetClass = IpLiquidatorAssetClass.MUSIC,
            goal = goal,
            amountUsd = 25_000.0,
            existingPledges = emptyList(),
            pledgeId = "pl-1"
        ).getOrThrow()

        assertEquals(
            15_000.0,
            StudioWorkbenchEngine.calculateRemainingCapacityUsd(
                assetValuationUsd = 100_000.0,
                assetClass = IpLiquidatorAssetClass.MUSIC,
                existingPledgedForAssetUsd = p1.amountUsd
            ),
            0.01
        )

        val overCap = StudioWorkbenchEngine.validateAndCreatePledge(
            assetId = 7L,
            assetTitle = "Garcia Master #01",
            assetValuationUsd = 100_000.0,
            assetClass = IpLiquidatorAssetClass.MUSIC,
            goal = goal,
            amountUsd = 16_000.0, // 25k + 16k = 41k > 40k cap
            existingPledges = listOf(p1),
            pledgeId = "pl-2"
        )
        assertTrue(overCap.isFailure)
        assertTrue(overCap.exceptionOrNull()?.message.orEmpty().contains("exceeds", ignoreCase = true))

        val tokenRecord = TokenizationMetadataRecord(
            id = "tok-1",
            assetId = 7L,
            assetTitle = "Garcia Master #01",
            networkLabel = "Base Sepolia",
            tokenId = "1",
            txHash = "0xabc123"
        )
        val json = StudioWorkbenchEngine.exportLiquidatorLedgerJson(
            goals = listOf(goal),
            pledges = listOf(p1),
            tokenizations = listOf(tokenRecord)
        )
        assertTrue(json.contains("anika-ip-liquidator-export-v1"))
        assertTrue(json.contains("not-verified-by-app"))
        assertTrue(json.contains("Studio Expansion"))
    }

    @Test
    fun `audio dsp analyzer computes peak dbfs, clipping count, envelope, and master file sizing`() {
        val samples = ShortArray(64) { idx ->
            when (idx) {
                0 -> Short.MAX_VALUE // clipped (32767)
                1 -> (-32767).toShort() // clipped
                else -> 16_384 // ~ -6.02 dBFS
            }
        }
        val report = StudioWorkbenchEngine.analyzePcmSamples(
            samples = samples,
            sampleRateHz = 48_000,
            channels = 2,
            fileName = "master_check.wav",
            fileSizeBytes = 172L,
            bitsPerSample = 16,
            sha256Hex = "0xdeadbeef"
        )
        assertEquals(48_000, report.sampleRateHz)
        assertEquals(2, report.channels)
        assertEquals(2, report.clippedSamples)
        assertEquals(32, report.waveformEnvelope.size)
        assertTrue(report.peakDbfs > -0.1 && report.peakDbfs <= 0.0)
        assertTrue(report.rmsDbfs < 0.0)

        val sizing = StudioWorkbenchEngine.calculatePcmMasterSize(
            durationSeconds = 60,
            sampleRateHz = 48_000,
            bitsPerSample = 16,
            channels = 2
        ).getOrThrow()
        assertEquals(48_000L * 4L * 60L, sizing.pcmDataBytes)
        assertEquals(sizing.pcmDataBytes + 44L, sizing.totalWavFileBytes)
        assertEquals(1536.0, sizing.bitrateKbps, 0.01)
        assertTrue(sizing.megabytesPerMinute > 10.0)
    }

    @Test
    fun `base l2 fee estimator and gsmc2 calldata encoder produce valid payloads`() {
        val fee = StudioWorkbenchEngine.estimateBaseL2Fee(
            operation = BaseL2GasOperation.GSMC2_ISSUE,
            gasPriceGwei = BigDecimal("0.02"),
            ethUsdPrice = BigDecimal("3200")
        ).getOrThrow()
        assertEquals(185_000L, fee.gasLimit)
        assertTrue(fee.totalFeeEth > BigDecimal.ZERO)
        assertTrue(fee.totalFeeUsd > BigDecimal.ZERO)

        val issueCalldata = StudioWorkbenchEngine.encodeGsmc2Calldata(
            action = Gsmc2CalldataAction.ISSUE,
            arg1 = "10000",
            arg2 = "125000",
            arg3 = "ipfs://garcia-master-proof"
        ).getOrThrow()
        assertTrue(issueCalldata.calldataHex.startsWith("0x"))
        assertEquals(10, issueCalldata.selectorHex.length)

        val allowlistCalldata = StudioWorkbenchEngine.encodeGsmc2Calldata(
            action = Gsmc2CalldataAction.SET_ALLOWLIST,
            arg1 = "0x94f1A95D6F2C29a4A1Ac98e5Fe25fFd70e8A64bF",
            arg2 = "true"
        ).getOrThrow()
        assertTrue(allowlistCalldata.calldataHex.startsWith(allowlistCalldata.selectorHex))

        val checks = StudioWorkbenchEngine.runComplianceAndDeviceAudit(
            hardware = DeviceHardwareSnapshot(
                manufacturer = "motorola",
                model = "moto g - 2025 (XT2513V)",
                deviceCode = "xt2513v",
                androidRelease = "16",
                sdkInt = 36,
                securityPatch = "2026-01-05",
                supportedAbis = listOf("arm64-v8a"),
                internalFreeGb = 24.0,
                internalTotalGb = 64.0,
                ramAvailMb = 2048L,
                ramTotalMb = 4096L,
                audioCodecs = emptyList()
            ),
            isFirebaseSignedIn = false,
            appCheckReady = true,
            activeNetwork = BaseNetworkEnvironment.BASE_SEPOLIA
        )
        assertEquals(6, checks.size)
        assertTrue(checks.first { it.id == "play_creator_perms" }.passed)
        assertTrue(checks.first { it.id == "non_custodial_base" }.passed)
        assertFalse(checks.first { it.id == "audio_codecs" }.passed) // emptyList -> no mp3 decoder reported
    }
}
