package com.example

import com.example.domain.AudioCodecType
import com.example.domain.AudioMasteringToolsEngine
import com.example.domain.AudioTranscoderToolsEngine
import com.example.domain.BaseGasForecasterEngine
import com.example.domain.ContractDeploymentAuditEngine
import com.example.domain.LegalContractEngine
import com.example.domain.LegalContractType
import com.example.domain.MasterQcAuditEngine
import com.example.domain.StreamingLoudnessTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewToolsEnginesTest {

    @Test
    fun `audio mastering engine calculates ITU-R BS 1770 loudness and gain offset correctly`() {
        val analysis = AudioMasteringToolsEngine.computeLoudnessFromMetrics(
            peakDbfs = -0.3,
            rmsDbfs = -13.5,
            target = StreamingLoudnessTarget.SPOTIFY
        )

        assertEquals(-14.191, analysis.integratedLufs, 0.01)
        assertEquals(-0.3, analysis.peakDbfs, 0.01)
        assertEquals(0.45, analysis.truePeakDbfs, 0.01)
        assertEquals(13.2, analysis.crestFactorDb, 0.01)
        assertTrue(analysis.dynamicRangeGrade.contains("DR11-13"))
        assertEquals(0.191, analysis.gainOffsetDb, 0.05)
        assertEquals(-1.0, analysis.limiterCeilingRecommendationDb, 0.01)
    }

    @Test
    fun `audio mastering engine flags tracks that are too loud for Apple Music`() {
        val loudAnalysis = AudioMasteringToolsEngine.computeLoudnessFromMetrics(
            peakDbfs = -0.1,
            rmsDbfs = -8.0,
            target = StreamingLoudnessTarget.APPLE_MUSIC
        )

        assertTrue(loudAnalysis.gainOffsetDb < -6.0)
        assertTrue(loudAnalysis.complianceStatus.contains("TOO LOUD"))
    }

    @Test
    fun `audio mastering engine parses raw PCM bytes and computes RMS and peak`() {
        val pcm = ByteArray(400) { (it % 50).toByte() }
        val analysis = AudioMasteringToolsEngine.analyzePcmBuffer(
            pcmData = pcm,
            sampleRate = 48000,
            bitDepth = 16,
            channels = 2,
            target = StreamingLoudnessTarget.SPOTIFY
        )

        assertNotNull(analysis)
        assertTrue(analysis.rmsDbfs < 0.0)
        assertTrue(analysis.peakDbfs <= 0.0)
    }

    @Test
    fun `phase correlation calculator correctly identifies stereo width and mono risks`() {
        val mono = AudioMasteringToolsEngine.computePhaseCorrelation(1.0)
        assertEquals(100.0, mono.monoCompatibilityPct, 0.01)
        assertEquals("MONO / NARROW STEREO", mono.stereoWidthCategory)

        val wide = AudioMasteringToolsEngine.computePhaseCorrelation(0.72)
        assertEquals(86.0, wide.monoCompatibilityPct, 0.01)
        assertEquals("OPTIMAL STEREO IMAGE", wide.stereoWidthCategory)

        val inverted = AudioMasteringToolsEngine.computePhaseCorrelation(-0.8)
        assertEquals(10.0, inverted.monoCompatibilityPct, 0.01)
        assertTrue(inverted.stereoWidthCategory.contains("PHASE INVERSION RISK"))
    }

    @Test
    fun `dither calculator returns correct theoretical dynamic range and guidance`() {
        val dither16 = AudioMasteringToolsEngine.computeDither(16)
        assertEquals(96.33, dither16.theoreticalDynamicRangeDb, 0.01)
        assertTrue(dither16.ditherType.contains("TPDF"))

        val dither24 = AudioMasteringToolsEngine.computeDither(24)
        assertEquals(144.49, dither24.theoreticalDynamicRangeDb, 0.01)

        val dither32 = AudioMasteringToolsEngine.computeDither(32)
        assertEquals(1528.0, dither32.theoreticalDynamicRangeDb, 0.01)
    }

    @Test
    fun `master delivery spec card produces formatted document with MD5 audio hash`() {
        val analysis = AudioMasteringToolsEngine.computeLoudnessFromMetrics(-0.5, -14.0, StreamingLoudnessTarget.SPOTIFY)
        val phase = AudioMasteringToolsEngine.computePhaseCorrelation(0.85)

        val card = AudioMasteringToolsEngine.generateMasterDeliverySpecCard(
            trackTitle = "Pacific Horizon",
            artist = "Garcia Sounds",
            isrc = "US-AK1-26-00042",
            analysis = analysis,
            phase = phase
        )

        assertTrue(card.fullMarkdownText.contains("Pacific Horizon"))
        assertTrue(card.fullMarkdownText.contains("US-AK1-26-00042"))
        assertTrue(card.fullMarkdownText.contains("0x"))
        assertEquals(32, card.checksumMd5.length)
    }

    @Test
    fun `legal contract engine generates valid Washington State Mutual NDA`() {
        val contract = LegalContractEngine.buildContract(
            contractType = LegalContractType.MUTUAL_NDA,
            partyBName = "Sierra Media Partners",
            partyBEntity = "Sierra Group LLC",
            projectTitle = "Garcia Audio Stems",
            termYears = 3
        )

        assertTrue(contract.fullContractText.contains("MUTUAL NON-DISCLOSURE"))
        assertTrue(contract.fullContractText.contains("RCW 19.108"))
        assertTrue(contract.fullContractText.contains("Pierce County"))
        assertTrue(contract.fullContractText.contains("Sierra Media Partners"))
        assertTrue(contract.contractReferenceCode.startsWith("AGMT-ANIKA-NDA-"))
    }

    @Test
    fun `legal contract engine generates Master Sync License and Producer Work-For-Hire`() {
        val sync = LegalContractEngine.buildContract(
            contractType = LegalContractType.MASTER_SYNC_LICENSE,
            partyBName = "Warner Brothers Games",
            partyBEntity = "WB Games Inc",
            projectTitle = "Cyber Theme 2026",
            considerationUsd = 25000.0,
            territory = "Worldwide"
        )
        assertTrue(sync.fullContractText.contains("MASTER RECORDING SYNCHRONIZATION"))
        assertTrue(sync.fullContractText.contains("$25,000.00 USD"))
        assertTrue(sync.fullContractText.contains("Warner Brothers Games"))

        val prod = LegalContractEngine.buildContract(
            contractType = LegalContractType.PRODUCER_WORK_FOR_HIRE,
            partyBName = "Metro Tracks",
            partyBEntity = "Metro Prod LLC",
            projectTitle = "Neon Skyline",
            considerationUsd = 7500.0,
            royaltyPct = 3.5
        )
        assertTrue(prod.fullContractText.contains("MUSIC PRODUCER WORK-FOR-HIRE"))
        assertTrue(prod.fullContractText.contains("3.5%"))
        assertTrue(prod.fullContractText.contains("work-made-for-hire"))
    }

    @Test
    fun `legal contract engine generates Songwriter Split Sheet`() {
        val split = LegalContractEngine.buildContract(
            contractType = LegalContractType.SONGWRITER_SPLIT_SHEET,
            partyBName = "Taylor Songwriter",
            partyBEntity = "",
            projectTitle = "Rainier Sunset",
            royaltyPct = 50.0
        )
        assertTrue(split.fullContractText.contains("SONGWRITER & PUBLISHING SPLIT SHEET"))
        assertTrue(split.fullContractText.contains("50.0%"))
        assertTrue(split.fullContractText.contains("Taylor Songwriter"))
    }

    @Test
    fun `contract deployment audit engine verifies EIP-170 limit compliance`() {
        val smallResult = ContractDeploymentAuditEngine.checkEip170Compliance(1500)
        assertTrue(smallResult.isCompliant)
        assertEquals(23076, smallResult.remainingHeadroomBytes)

        val giantResult = ContractDeploymentAuditEngine.checkEip170Compliance(26000)
        assertFalse(giantResult.isCompliant)
        assertTrue(giantResult.statusLabel.contains("NON-COMPLIANT"))
    }

    @Test
    fun `contract deployment audit engine disassembles EVM bytecode and detects security flags`() {
        // Hex containing PUSH1 0x80, MSTORE, ORIGIN, and SELFDESTRUCT
        val bytecodeHex = "608060405232ff"
        val report = ContractDeploymentAuditEngine.disassembleBytecode(bytecodeHex)

        assertEquals(7, report.totalBytes)
        assertTrue(report.containsTxOrigin)
        assertTrue(report.containsSelfDestruct)
        assertTrue(report.detectedSecurityWarnings.size >= 2)
        assertTrue(report.opcodes.any { it.mnemonic == "ORIGIN" && it.isSecuritySensitive })
        assertTrue(report.opcodes.any { it.mnemonic == "SELFDESTRUCT" && it.isSecuritySensitive })
    }

    @Test
    fun `contract deployment audit engine computes deterministic CREATE2 counterfactual address`() {
        val plan = ContractDeploymentAuditEngine.calculateCreate2Address(
            deployerAddress = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16",
            saltHex = "0x0000000000000000000000000000000000000000000000000000000000000001",
            initCodeHex = "608060405234801561001057600080fd5b50",
            gasPriceGwei = 0.05
        )

        assertNotNull(plan.computedCreate2Address)
        assertTrue(plan.computedCreate2Address.startsWith("0x"))
        assertEquals(42, plan.computedCreate2Address.length)
        assertTrue(plan.executionGasEstimate > 50000L)
        assertTrue(plan.baseL2CostUsd > 0.0)
    }

    @Test
    fun `master QC audit engine verifies passing commercial master certificate`() {
        val cert = MasterQcAuditEngine.performQcAudit(
            releaseTitle = "Pacific Horizon",
            isrc = "US-AK1-26-00088",
            sampleRateHz = 48000,
            bitDepth = 24,
            peakDbfs = -0.3,
            truePeakDbfs = -1.05,
            integratedLufs = -14.0,
            rmsDbfs = -13.3,
            dcOffsetPct = 0.005,
            sub120HzPhaseScore = 0.95,
            leadInSilenceMs = 200,
            leadOutSilenceMs = 1000
        )

        assertTrue(cert.overallPassed)
        assertEquals(7, cert.passedCount)
        assertEquals(7, cert.totalCount)
        assertTrue(cert.certificationStatus.contains("CERTIFIED"))
        assertTrue(cert.verificationHash.startsWith("0x"))
        assertTrue(cert.formattedReport.contains("QUALITY AUDIT BREAKDOWN"))
    }

    @Test
    fun `master QC audit engine flags failing master with excessive DC offset and true peak clipping`() {
        val cert = MasterQcAuditEngine.performQcAudit(
            releaseTitle = "Clipped Demo",
            isrc = "US-AK1-26-00002",
            sampleRateHz = 44100,
            bitDepth = 16,
            peakDbfs = 0.0,
            truePeakDbfs = 0.85, // Inter-sample clipping
            integratedLufs = -8.5,
            rmsDbfs = -7.8,
            dcOffsetPct = 0.150, // Massive DC offset
            sub120HzPhaseScore = 0.35, // Severe sub phase issue
            leadInSilenceMs = 50, // Clipped lead-in
            leadOutSilenceMs = 200
        )

        assertFalse(cert.overallPassed)
        assertTrue(cert.certificationStatus.contains("NEEDS RE-MASTERING"))
        val dcCheck = cert.checks.first { it.title.contains("DC Offset") }
        assertFalse(dcCheck.passed)
        val peakCheck = cert.checks.first { it.title.contains("True Peak") }
        assertFalse(peakCheck.passed)
    }

    @Test
    fun `audio transcoder tools engine estimates storage and bitrate across all codecs`() {
        val estimates = AudioTranscoderToolsEngine.calculateStorageAcrossCodecs(
            durationSeconds = 200.0,
            sampleRateHz = 48000,
            bitDepth = 24
        )

        assertEquals(6, estimates.size)
        val wav = estimates.first { it.codec == AudioCodecType.WAV_PCM }
        assertEquals(2304, wav.calculatedBitrateKbps)
        assertTrue(wav.fileSizeMb > 50.0)

        val flac = estimates.first { it.codec == AudioCodecType.FLAC }
        assertTrue(flac.fileSizeMb < wav.fileSizeMb)
        assertTrue(flac.compressionRatioPct in 40.0..70.0)

        val aac = estimates.first { it.codec == AudioCodecType.AAC_LC }
        assertEquals(256, aac.calculatedBitrateKbps)
        assertTrue(aac.fileSizeMb < flac.fileSizeMb)
    }

    @Test
    fun `audio transcoder tools engine designs Nyquist anti-aliasing resampling filter`() {
        val filter = AudioTranscoderToolsEngine.designResamplingFilter(
            sourceSampleRateHz = 96000,
            targetSampleRateHz = 44100
        )

        assertEquals(22050, filter.nyquistCutoffHz)
        assertEquals(120, filter.stopbandAttenuationDb)
        assertTrue(filter.estimatedFirTaps >= 64)
        assertTrue(filter.recommendedPhaseType.contains("Minimum Phase"))
    }

    @Test
    fun `base gas forecaster simulates 10-block EIP-1559 progression and OP Stack costs`() {
        val steps = BaseGasForecasterEngine.forecastBaseFeeProgression(
            currentBaseFeeGwei = 0.015,
            blockUtilizationPct = 100.0,
            blocksAhead = 10
        )

        assertEquals(10, steps.size)
        assertTrue(steps.last().calculatedBaseFeeGwei > steps.first().calculatedBaseFeeGwei)
        assertTrue(steps.last().pctChangeFromOrigin > 0.0)

        val costs = BaseGasForecasterEngine.computeTransactionCosts(
            baseFeeGwei = 0.015,
            ethUsd = 3200.0
        )
        assertEquals(5, costs.size)
        val ethTransfer = costs.first { it.operationName.contains("ETH") }
        assertTrue(ethTransfer.totalCostUsd < 0.01) // Sub-cent on Base L2!
        assertTrue(ethTransfer.l1SavingsRatioVsMainnet > 50.0)
    }
}

