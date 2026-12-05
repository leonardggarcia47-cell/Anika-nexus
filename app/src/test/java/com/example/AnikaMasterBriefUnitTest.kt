package com.example

import com.example.domain.AcceptanceState
import com.example.domain.AiStudioEngine
import com.example.domain.AiStudioMode
import com.example.domain.AnikaConstants
import com.example.domain.BaseDevWorkspaceEngine
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.GarciaSoundsAudioEngine
import com.example.ui.screens.GeminiFailoverHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AnikaMasterBriefUnitTest {

    @Test
    fun `garcia sounds wav header writes canonical RIFF WAVE 16-bit PCM header`() {
        val pcmBytes = 4096
        val header = GarciaSoundsAudioEngine.buildWavHeader(
            pcmDataSizeBytes = pcmBytes,
            sampleRateHz = 48_000,
            channels = 2,
            bitsPerSample = 16
        )
        assertEquals(44, header.size)
        assertEquals("RIFF", String(header.sliceArray(0..3), Charsets.US_ASCII))
        assertEquals("WAVE", String(header.sliceArray(8..11), Charsets.US_ASCII))
        assertEquals("fmt ", String(header.sliceArray(12..15), Charsets.US_ASCII))
        assertEquals("data", String(header.sliceArray(36..39), Charsets.US_ASCII))

        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + pcmBytes, buf.getInt(4))
        assertEquals(1.toShort(), buf.getShort(20)) // PCM format
        assertEquals(2.toShort(), buf.getShort(22)) // Stereo
        assertEquals(48_000, buf.getInt(24))
        assertEquals(48_000 * 2 * 2, buf.getInt(28)) // byteRate
        assertEquals(4.toShort(), buf.getShort(32)) // blockAlign
        assertEquals(16.toShort(), buf.getShort(34)) // bitsPerSample
        assertEquals(pcmBytes, buf.getInt(40))
    }

    @Test
    fun `garcia sounds convertPcm16 handles stereo-to-mono, mono-to-stereo, and 44_1kHz to 48kHz resampling`() {
        // Stereo -> Mono averages L/R
        val stereo = shortArrayOf(1000, 3000, -2000, 2000)
        val mono = GarciaSoundsAudioEngine.convertPcm16(
            samples = stereo,
            sourceSampleRate = 44_100,
            sourceChannels = 2,
            targetSampleRate = 44_100,
            targetChannels = 1
        )
        assertEquals(2, mono.size)
        assertEquals(2000.toShort(), mono[0])
        assertEquals(0.toShort(), mono[1])

        // Mono -> Stereo duplicates channel
        val expanded = GarciaSoundsAudioEngine.convertPcm16(
            samples = shortArrayOf(1234, -5678),
            sourceSampleRate = 48_000,
            sourceChannels = 1,
            targetSampleRate = 48_000,
            targetChannels = 2
        )
        assertEquals(4, expanded.size)
        assertEquals(1234.toShort(), expanded[0])
        assertEquals(1234.toShort(), expanded[1])
        assertEquals((-5678).toShort(), expanded[2])
        assertEquals((-5678).toShort(), expanded[3])

        // 44.1 kHz -> 48 kHz resamples frame count proportionally
        val src44100 = ShortArray(4410) { i -> (i % 1000).toShort() }
        val resampled48k = GarciaSoundsAudioEngine.convertPcm16(
            samples = src44100,
            sourceSampleRate = 44_100,
            sourceChannels = 1,
            targetSampleRate = 48_000,
            targetChannels = 1
        )
        assertEquals(4800, resampled48k.size)
    }

    @Test
    fun `garcia sounds filename sanitization, duration formatting, and config validation`() {
        val filename = GarciaSoundsAudioEngine.sanitizeWavFileName(
            rawSourceName = "My Track!! (Final Master).mp3",
            sampleRateHz = 48_000,
            channels = 1
        )
        assertTrue(filename.endsWith("_48k_mono.wav"))
        assertFalse(filename.contains(" "))
        assertFalse(filename.contains("!"))

        assertEquals("00:00", GarciaSoundsAudioEngine.formatDurationMs(0L))
        assertEquals("03:05", GarciaSoundsAudioEngine.formatDurationMs(185_000L))

        assertTrue(GarciaSoundsAudioEngine.validateExportConfig(44_100, 2).isSuccess)
        assertTrue(GarciaSoundsAudioEngine.validateExportConfig(48_000, 1).isSuccess)
        assertTrue(GarciaSoundsAudioEngine.validateExportConfig(22_050, 2).isFailure)
        assertTrue(GarciaSoundsAudioEngine.validateExportConfig(44_100, 6).isFailure)
    }

    @Test
    fun `ai studio engine defines 6 modes, XT2513V profile, contextual prompt, and honest acceptance matrix`() {
        assertEquals(6, AiStudioMode.entries.size)
        assertTrue(AiStudioEngine.hardwareProfile.deviceModel.contains("XT2513V"))
        assertTrue(AiStudioEngine.hardwareProfile.androidVersion.contains("Android 16"))

        val prompt = AiStudioEngine.buildContextualPrompt(
            mode = AiStudioMode.CODE_GEN,
            userPrompt = "Generate a Base Sepolia event listener",
            activeProjectName = "Garcia Audio Studio",
            activeNetworkLabel = "Sepolia 84532",
            assetCount = 3,
            wavExportCount = 2
        )
        assertTrue(prompt.contains("XT2513V"))
        assertTrue(prompt.contains("Garcia Audio Studio"))
        assertTrue(prompt.contains("Sepolia 84532"))
        assertTrue(prompt.contains("Code Gen"))
        assertTrue(prompt.contains("Generate a Base Sepolia event listener"))

        val matrix = AiStudioEngine.getAcceptanceMatrix(
            isFirebaseSignedIn = false,
            appCheckReady = true
        )
        assertTrue(matrix.any { it.id == "garcia_audio_engine" && it.state == AcceptanceState.IMPLEMENTED })
        assertTrue(matrix.any { it.id == "gemini_ai_logic" && it.state == AcceptanceState.IMPLEMENTED })
        assertTrue(matrix.any { it.id == "base_sepolia_workspace" && it.state == AcceptanceState.IMPLEMENTED })
        assertTrue(matrix.any { it.id == "cloud_storage_manual" && it.state == AcceptanceState.PENDING })
        assertTrue(matrix.any { it.id == "device_adb_verify" && it.state == AcceptanceState.PENDING })
        assertTrue(matrix.none { it.state == AcceptanceState.FAILED })
    }

    @Test
    fun `base dev workspace defaults to Base Sepolia 84532 and analyzes Solidity templates and warnings`() {
        assertEquals(84532L, BaseNetworkEnvironment.BASE_SEPOLIA.chainId)
        assertTrue(BaseNetworkEnvironment.BASE_SEPOLIA.isTestnet)
        assertEquals(8453L, BaseNetworkEnvironment.BASE_MAINNET.chainId)
        assertFalse(BaseNetworkEnvironment.BASE_MAINNET.isTestnet)
        assertEquals(3, BaseDevWorkspaceEngine.TEMPLATES.size)

        val cleanTemplate = BaseDevWorkspaceEngine.TEMPLATES.first()
        val cleanReport = BaseDevWorkspaceEngine.analyzeSoliditySource(cleanTemplate.sourceCode)
        assertTrue(cleanReport.hasSpdxIdentifier)
        assertNotNull(cleanReport.pragmaDirective)
        assertTrue(cleanReport.contractNames.contains("GarciaSoundsIpRegistry"))
        assertTrue(cleanReport.functionNames.contains("anchorMaster"))
        assertTrue(cleanReport.securityWarnings.isEmpty())
        assertTrue(cleanReport.isReadyForCompilation)

        val riskySource = """
            contract RiskyAuth {
                function kill(address target) external {
                    require(tx.origin == msg.sender);
                    target.delegatecall("");
                }
            }
        """.trimIndent()
        val riskyReport = BaseDevWorkspaceEngine.analyzeSoliditySource(riskySource)
        assertFalse(riskyReport.isReadyForCompilation) // Missing pragma
        assertTrue(riskyReport.securityWarnings.any { it.contains("tx.origin") })
        assertTrue(riskyReport.securityWarnings.any { it.contains("delegatecall") })
        assertTrue(riskyReport.securityWarnings.any { it.contains("SPDX") })
    }

    @Test
    fun `base dev workspace parses ABI selectors and enforces human approval on deployment preflight`() {
        val erc20Template = BaseDevWorkspaceEngine.TEMPLATES.first { it.id == "base_sepolia_erc20" }
        val parsed = BaseDevWorkspaceEngine.parseAbiJson(erc20Template.abiJson).getOrThrow()
        assertEquals(6, parsed.size)

        val balanceOfFn = parsed.first { it.name == "balanceOf" }
        assertEquals("balanceOf(address)", balanceOfFn.signature)
        assertEquals("0x70a08231", balanceOfFn.selectorHex)
        assertTrue(balanceOfFn.isReadOnly)

        val transferFn = parsed.first { it.name == "transfer" }
        assertEquals("transfer(address,uint256)", transferFn.signature)
        assertEquals("0xa9059cbb", transferFn.selectorHex)
        assertFalse(transferFn.isReadOnly)

        // Unapproved deployment must fail
        val unapproved = BaseDevWorkspaceEngine.validateDeploymentPreflight(
            network = BaseNetworkEnvironment.BASE_SEPOLIA,
            contractName = "BaseTestnetErc20",
            bytecodeHex = AnikaConstants.FACTORY_INITCODE_BYTECODE,
            abiJson = erc20Template.abiJson,
            estimatedGas = 250_000L,
            gasPriceGwei = "0.02",
            estimatedCostEth = "0.000005",
            humanApproved = false
        )
        assertTrue(unapproved.isFailure)
        assertTrue(unapproved.exceptionOrNull()?.message.orEmpty().contains("human approval", ignoreCase = true))

        // Invalid odd-length bytecode must fail even if approved
        val badHex = BaseDevWorkspaceEngine.validateDeploymentPreflight(
            network = BaseNetworkEnvironment.BASE_SEPOLIA,
            contractName = "BaseTestnetErc20",
            bytecodeHex = "0x123",
            abiJson = erc20Template.abiJson,
            estimatedGas = 250_000L,
            gasPriceGwei = "0.02",
            estimatedCostEth = "0.000005",
            humanApproved = true
        )
        assertTrue(badHex.isFailure)

        // Valid approved plan succeeds
        val approved = BaseDevWorkspaceEngine.validateDeploymentPreflight(
            network = BaseNetworkEnvironment.BASE_SEPOLIA,
            contractName = "BaseTestnetErc20",
            bytecodeHex = AnikaConstants.FACTORY_INITCODE_BYTECODE,
            abiJson = erc20Template.abiJson,
            estimatedGas = 250_000L,
            gasPriceGwei = "0.02",
            estimatedCostEth = "0.000005",
            humanApproved = true
        )
        assertTrue(approved.isSuccess)
        val plan = approved.getOrThrow()
        assertEquals(84532L, plan.network.chainId)
        assertTrue(plan.humanApproved)
        assertTrue(plan.bytecodeBytes > 0)
    }

    @Test
    fun `gemini failover helper distinguishes generic failures from transient patterns`() {
        assertFalse(GeminiFailoverHelper.isTransientFailure(IllegalArgumentException("bad input")))
        assertEquals("gemini-4-hydrogen", GeminiFailoverHelper.PRIMARY_MODEL)
        assertEquals("gemini-3.5-flash-lite", GeminiFailoverHelper.FALLBACK_MODEL)
    }
}
