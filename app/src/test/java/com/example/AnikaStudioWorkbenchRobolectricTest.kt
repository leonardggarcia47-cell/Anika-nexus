package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.GarciaSoundsAudioEngine
import com.example.domain.Gsmc2CalldataAction
import com.example.domain.IpLiquidatorAssetClass
import com.example.ui.AnikaUiState
import com.example.ui.screens.StudioWorkbenchScreen
import com.example.ui.screens.StudioWorkbenchUiState
import com.example.ui.theme.AnikaNexusTheme
import com.example.util.AndroidBuildProvenanceInspector
import com.example.util.AndroidDeviceAndAudioInspector
import com.example.util.AndroidHardwareLabInspector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnikaStudioWorkbenchRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `android device and audio inspector collects snapshot and inspects real riff wav file`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val snapshot = AndroidDeviceAndAudioInspector.collectDeviceSnapshot(context)
        assertEquals(36, snapshot.sdkInt)
        assertTrue(snapshot.manufacturer.isNotBlank())

        val tempWav = File(context.cacheDir, "dsp_inspector_probe.wav")
        try {
            val samples = ShortArray(200) { i ->
                when (i) {
                    10, 11 -> Short.MAX_VALUE
                    else -> 8192
                }
            }
            val pcmBytes = GarciaSoundsAudioEngine.shortsToLittleEndianBytes(samples)
            val header = GarciaSoundsAudioEngine.buildWavHeader(
                pcmDataSizeBytes = pcmBytes.size,
                sampleRateHz = 48_000,
                channels = 2,
                bitsPerSample = 16
            )
            tempWav.outputStream().use { out ->
                out.write(header)
                out.write(pcmBytes)
            }

            val report = AndroidDeviceAndAudioInspector.inspectLocalWavFile(tempWav.absolutePath).getOrThrow()
            assertEquals("dsp_inspector_probe.wav", report.fileName)
            assertEquals(48_000, report.sampleRateHz)
            assertEquals(2, report.channels)
            assertEquals(16, report.bitsPerSample)
            assertEquals(2, report.clippedSamples)
            assertEquals(32, report.waveformEnvelope.size)
            assertTrue(report.sha256Hex.startsWith("0x"))
        } finally {
            tempWav.delete()
        }
    }

    @Test
    fun `studio workbench screen renders all 4 tool tabs and dispatches callbacks`() {
        var selectedClass: IpLiquidatorAssetClass? = null
        var calcTriggered = false
        var gasEstimated = false
        var gsmc2Action: Gsmc2CalldataAction? = null
        var calldataEncoded = false
        var telemetryRefreshed = false

        composeTestRule.setContent {
            AnikaNexusTheme {
                StudioWorkbenchScreen(
                    uiState = AnikaUiState(),
                    workbenchState = StudioWorkbenchUiState(),
                    activeNetwork = BaseNetworkEnvironment.BASE_SEPOLIA,
                    liveGasGwei = BigDecimal("0.02"),
                    localWavExports = emptyList(),
                    onNavigateBack = {},
                    onSelectLiquidatorClass = { selectedClass = it },
                    onCalculateValuation = { _, _, _, _, _, _ -> calcTriggered = true },
                    onCreateGoal = { _, _ -> },
                    onRecordPledge = { _, _, _ -> },
                    onRecordTokenizationMetadata = { _, _, _, _ -> },
                    onResetLiquidatorSession = {},
                    onInspectLocalWav = {},
                    onInspectSafWavUri = {},
                    onEstimateBaseL2Gas = { _, _, _, _ -> gasEstimated = true },
                    onSelectGsmc2Action = { gsmc2Action = it },
                    onEncodeGsmc2Calldata = { _, _, _ -> calldataEncoded = true },
                    onRefreshDeviceTelemetry = { telemetryRefreshed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // LaunchedEffect auto-refreshes device telemetry once
        assertTrue(telemetryRefreshed)

        // Tab 0: IP-Liquidator
        composeTestRule.onNodeWithTag("studio_workbench_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workbench_ip_liquidator_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workbench_ip_liquidator_tab")
            .performScrollToNode(hasTestTag("chip_liq_class_software"))
        composeTestRule.onNodeWithTag("chip_liq_class_software").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("workbench_ip_liquidator_tab")
            .performScrollToNode(hasTestTag("btn_liq_calculate"))
        composeTestRule.onNodeWithTag("btn_liq_calculate").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(IpLiquidatorAssetClass.SOFTWARE, selectedClass)
        assertTrue(calcTriggered)

        // Tab 1: Audio DSP Lab
        composeTestRule.onNodeWithTag("workbench_subtab_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_audio_dsp_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workbench_audio_dsp_tab")
            .performScrollToNode(hasTestTag("chip_dsp_calc_rate_96000"))
        composeTestRule.onNodeWithTag("chip_dsp_calc_rate_96000").performScrollTo().assertIsDisplayed()

        // Tab 2: Base & GSMC2
        composeTestRule.onNodeWithTag("workbench_subtab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_base_gsmc2_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workbench_base_gsmc2_tab")
            .performScrollToNode(hasTestTag("btn_estimate_l2_fee"))
        composeTestRule.onNodeWithTag("btn_estimate_l2_fee").performScrollTo().performClick()
        assertTrue(gasEstimated)

        composeTestRule.onNodeWithTag("workbench_base_gsmc2_tab")
            .performScrollToNode(hasTestTag("chip_gsmc2_encumber"))
        composeTestRule.onNodeWithTag("chip_gsmc2_encumber").performScrollTo().performClick()
        assertEquals(Gsmc2CalldataAction.ENCUMBER, gsmc2Action)

        composeTestRule.onNodeWithTag("workbench_base_gsmc2_tab")
            .performScrollToNode(hasTestTag("btn_encode_gsmc2"))
        composeTestRule.onNodeWithTag("btn_encode_gsmc2").performScrollTo().performClick()
        assertTrue(calldataEncoded)

        // Tab 3: Device & Audit
        composeTestRule.onNodeWithTag("workbench_subtab_3").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_device_audit_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_refresh_device_telemetry").assertIsDisplayed()

        // Tab 4: ISRC & Release Kit
        composeTestRule.onNodeWithTag("workbench_subtab_4").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_isrc_release_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_generate_next_isrc").performScrollTo().performClick()

        // Tab 5: Sync Licensing Quote
        composeTestRule.onNodeWithTag("workbench_subtab_5").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_sync_quote_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workbench_sync_quote_tab")
            .performScrollToNode(hasTestTag("btn_copy_sync_memo"))
        composeTestRule.onNodeWithTag("btn_copy_sync_memo").performScrollTo().assertIsDisplayed()

        // Tab 6: Ops Runbook & SLA
        composeTestRule.onNodeWithTag("workbench_subtab_6").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_ops_runbook_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chip_sla_99_99").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("workbench_ops_runbook_tab")
            .performScrollToNode(hasTestTag("btn_copy_incident_report"))
        composeTestRule.onNodeWithTag("btn_copy_incident_report").performScrollTo().assertIsDisplayed()

        // Tab 7: Build Infra
        composeTestRule.onNodeWithTag("workbench_subtab_7").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_build_infra_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_refresh_build_provenance").assertIsDisplayed()

        // Tab 8: Attestor & QA
        composeTestRule.onNodeWithTag("workbench_subtab_8").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_crypto_batch_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("workbench_crypto_batch_tab")
            .performScrollToNode(hasTestTag("btn_copy_attestor_digests"))
        composeTestRule.onNodeWithTag("btn_copy_attestor_digests").performScrollTo().assertIsDisplayed()

        // Tab 9: Hardware Lab
        composeTestRule.onNodeWithTag("workbench_subtab_9").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("workbench_hardware_lab_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_refresh_hardware_lab").assertIsDisplayed()
    }

    @Test
    fun `android build provenance inspector reads applicationId and sdk targets`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val provenance = AndroidBuildProvenanceInspector.collectBuildProvenance(context)
        assertEquals("com.aistudio.anikanexus.osckyd", provenance.applicationId)
        assertEquals(36, provenance.compileSdk)
        assertEquals(36, provenance.targetSdk)
        assertEquals(24, provenance.minSdk)
        assertTrue(provenance.targetDeviceProfile.contains("XT2513V"))
    }

    @Test
    fun `android hardware lab inspector collects zero-permission runtime telemetry`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val hw = AndroidHardwareLabInspector.collectHardwareSnapshot(context)
        assertTrue(hw.nativeAudioSampleRateHz > 0)
        assertTrue(hw.nativeFramesPerBuffer > 0)
        assertTrue(hw.features.cpuCores >= 1)
        assertTrue(hw.display.activeRefreshHz > 0f)
    }
}
