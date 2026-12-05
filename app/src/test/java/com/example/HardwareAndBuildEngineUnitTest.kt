package com.example

import com.example.domain.AdpfThermalBand
import com.example.domain.AudioDeviceEndpointInfo
import com.example.domain.BatteryAndPowerState
import com.example.domain.BuildProvenanceSnapshot
import com.example.domain.DisplayCapabilitySnapshot
import com.example.domain.HardwareAndBuildEngine
import com.example.domain.HardwareFeatureFlags
import com.example.domain.HardwareLabSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareAndBuildEngineUnitTest {

    @Test
    fun `adpf thermal evaluator applies Android headroom heuristics accurately`() {
        val nominal = HardwareAndBuildEngine.evaluateThermalAdvisory(
            thermalStatusCode = 0,
            thermalHeadroom30s = 0.55f
        )
        assertEquals(AdpfThermalBand.NOMINAL, nominal.band)
        assertFalse(nominal.band.isThrottleRisk)

        val light = HardwareAndBuildEngine.evaluateThermalAdvisory(
            thermalStatusCode = 0,
            thermalHeadroom30s = 0.89f
        )
        assertEquals(AdpfThermalBand.LIGHT, light.band)

        val moderate = HardwareAndBuildEngine.evaluateThermalAdvisory(
            thermalStatusCode = 0,
            thermalHeadroom30s = 0.97f
        )
        assertEquals(AdpfThermalBand.MODERATE, moderate.band)
        assertTrue(moderate.band.isThrottleRisk)

        val severe = HardwareAndBuildEngine.evaluateThermalAdvisory(
            thermalStatusCode = 0,
            thermalHeadroom30s = 1.05f
        )
        assertEquals(AdpfThermalBand.SEVERE, severe.band)
        assertTrue(severe.band.isThrottleRisk)

        val unavailable = HardwareAndBuildEngine.evaluateThermalAdvisory(
            thermalStatusCode = 0,
            thermalHeadroom30s = Float.NaN
        )
        assertEquals(AdpfThermalBand.UNAVAILABLE, unavailable.band)
        assertNull(unavailable.headroomForecast)
    }

    @Test
    fun `audio HAL analyzer computes double buffer latency and detects zero-SRC path`() {
        val optimal = HardwareAndBuildEngine.analyzeAudioHalPath(
            nativeSampleRateHz = 48_000,
            framesPerBuffer = 192,
            requestedExportSampleRateHz = 48_000
        )
        assertTrue(optimal.isSrcBypassed)
        assertEquals(384, optimal.doubleBufferFrames)
        assertEquals(4.0, optimal.singleBurstMs, 0.01)
        assertEquals(8.0, optimal.doubleBufferLatencyMs, 0.01)
        assertTrue(optimal.tuningNote.contains("ZERO-SRC OPTIMAL"))

        val resampled = HardwareAndBuildEngine.analyzeAudioHalPath(
            nativeSampleRateHz = 48_000,
            framesPerBuffer = 192,
            requestedExportSampleRateHz = 44_100
        )
        assertFalse(resampled.isSrcBypassed)
        assertTrue(resampled.tuningNote.contains("RESAMPLER"))
    }

    @Test
    fun `hardware and build json report combines thermal, audio HAL, display, and build provenance`() {
        val hw = HardwareLabSnapshot(
            thermalStatusCode = 0,
            thermalHeadroom30s = 0.62f,
            battery = BatteryAndPowerState(
                levelPct = 88,
                isCharging = true,
                plugSourceLabel = "AC TurboPower",
                temperatureCelsius = 31.5,
                voltageMv = 4210
            ),
            nativeAudioSampleRateHz = 48_000,
            nativeFramesPerBuffer = 192,
            audioDevices = listOf(
                AudioDeviceEndpointInfo(1, "Built-in Speaker", "Built-in Speaker", true, listOf(48_000), 2)
            ),
            display = DisplayCapabilitySnapshot(120f, listOf(60f, 120f), 720, 1604),
            features = HardwareFeatureFlags(true, false, true, true, true, 8),
            sensors = emptyList()
        )
        val build = BuildProvenanceSnapshot(
            applicationId = "com.aistudio.anikanexus.osckyd",
            versionName = "2.0",
            versionCode = 2L,
            compileSdk = 36,
            targetSdk = 36,
            minSdk = 24,
            buildType = "debug",
            isDebuggable = true,
            targetDeviceProfile = "Motorola moto g (2025) XT2513V",
            signingCertSha256 = "AA:BB",
            apkSizeBytes = 39_000_000L,
            apkSha256Hex = "0x4e5a74df"
        )
        val thermal = HardwareAndBuildEngine.evaluateThermalAdvisory(hw.thermalStatusCode, hw.thermalHeadroom30s)
        val hal = HardwareAndBuildEngine.analyzeAudioHalPath(hw.nativeAudioSampleRateHz, hw.nativeFramesPerBuffer, 48_000)

        val json = HardwareAndBuildEngine.exportHardwareAndBuildJson(hw, build, thermal, hal)
        assertTrue(json.contains("anika-hardware-build-report-v1"))
        assertTrue(json.contains("XT2513V"))
        assertTrue(json.contains("120"))
        assertTrue(json.contains("48000"))
    }
}
