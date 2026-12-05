package com.example.domain

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Locale

enum class AdpfThermalBand(val label: String, val isThrottleRisk: Boolean) {
    NOMINAL("NOMINAL", false),
    LIGHT("LIGHT WARMING", false),
    MODERATE("MODERATE THROTTLE", true),
    SEVERE("SEVERE THROTTLE", true),
    UNAVAILABLE("UNAVAILABLE (HOST/SANDBOX)", false)
}

data class AdpfThermalAssessment(
    val band: AdpfThermalBand,
    val statusCodeLabel: String,
    val headroomForecast: Float?,
    val recommendation: String
)

data class AudioDeviceEndpointInfo(
    val id: Int,
    val productName: String,
    val typeLabel: String,
    val isSink: Boolean,
    val supportedSampleRates: List<Int>,
    val maxChannels: Int
)

data class SensorInventoryItem(
    val name: String,
    val vendor: String,
    val stringType: String,
    val powerMa: Float,
    val maxRange: Float,
    val isWakeUpSensor: Boolean
)

data class BatteryAndPowerState(
    val levelPct: Int,
    val isCharging: Boolean,
    val plugSourceLabel: String,
    val temperatureCelsius: Double,
    val voltageMv: Int
)

data class DisplayCapabilitySnapshot(
    val activeRefreshHz: Float,
    val supportedRefreshHz: List<Float>,
    val widthPx: Int,
    val heightPx: Int
)

data class HardwareFeatureFlags(
    val hasLowLatencyAudio: Boolean,
    val hasProAudio: Boolean,
    val hasVulkan: Boolean,
    val hasUsbHost: Boolean,
    val hasFingerprint: Boolean,
    val cpuCores: Int
)

data class HardwareLabSnapshot(
    val thermalStatusCode: Int,
    val thermalHeadroom30s: Float?,
    val battery: BatteryAndPowerState,
    val nativeAudioSampleRateHz: Int,
    val nativeFramesPerBuffer: Int,
    val audioDevices: List<AudioDeviceEndpointInfo>,
    val display: DisplayCapabilitySnapshot,
    val features: HardwareFeatureFlags,
    val sensors: List<SensorInventoryItem>
)

data class AudioHalBufferAnalysis(
    val nativeSampleRateHz: Int,
    val framesPerBuffer: Int,
    val singleBurstMs: Double,
    val doubleBufferFrames: Int,
    val doubleBufferLatencyMs: Double,
    val requestedExportSampleRateHz: Int,
    val isSrcBypassed: Boolean,
    val tuningNote: String
)

object HardwareAndBuildEngine {

    private val moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    // Standard PowerManager THERMAL_STATUS_* constants
    private const val THERMAL_STATUS_NONE = 0
    private const val THERMAL_STATUS_LIGHT = 1
    private const val THERMAL_STATUS_MODERATE = 2
    private const val THERMAL_STATUS_SEVERE = 3
    private const val THERMAL_STATUS_CRITICAL = 4

    fun evaluateThermalAdvisory(
        thermalStatusCode: Int,
        thermalHeadroom30s: Float?
    ): AdpfThermalAssessment {
        val statusLabel = when {
            thermalStatusCode <= THERMAL_STATUS_NONE -> "NONE (0)"
            thermalStatusCode == THERMAL_STATUS_LIGHT -> "LIGHT (1)"
            thermalStatusCode == THERMAL_STATUS_MODERATE -> "MODERATE (2)"
            thermalStatusCode == THERMAL_STATUS_SEVERE -> "SEVERE (3)"
            thermalStatusCode >= THERMAL_STATUS_CRITICAL -> "CRITICAL+ ($thermalStatusCode)"
            else -> "UNKNOWN ($thermalStatusCode)"
        }

        val validHeadroom = thermalHeadroom30s?.takeIf { it.isFinite() && it > 0f }

        val band = when {
            thermalStatusCode >= THERMAL_STATUS_SEVERE -> AdpfThermalBand.SEVERE
            thermalStatusCode == THERMAL_STATUS_MODERATE -> AdpfThermalBand.MODERATE
            validHeadroom != null && validHeadroom > 1.0f -> AdpfThermalBand.SEVERE
            validHeadroom != null && validHeadroom > 0.95f -> AdpfThermalBand.MODERATE
            validHeadroom != null && validHeadroom > 0.85f -> AdpfThermalBand.LIGHT
            thermalStatusCode == THERMAL_STATUS_LIGHT -> AdpfThermalBand.LIGHT
            validHeadroom == null -> AdpfThermalBand.UNAVAILABLE
            else -> AdpfThermalBand.NOMINAL
        }

        val advice = when (band) {
            AdpfThermalBand.SEVERE ->
                "Severe throttling imminent. Pause batch WAV transcodes and defer heavy AI runs until thermal headroom drops below 0.85."
            AdpfThermalBand.MODERATE ->
                "Moderate thermal load. Prefer 44.1/48 kHz mono or single-track exports and throttle background RPC pings."
            AdpfThermalBand.LIGHT ->
                "Light thermal rise detected. Monitor battery temp while running sustained Garcia Sounds DSP or camera QR scans."
            AdpfThermalBand.NOMINAL ->
                "Optimal thermal headroom. Safe for sustained 48 kHz stereo PCM conversion and 120 Hz UI rendering."
            AdpfThermalBand.UNAVAILABLE ->
                "ADPF headroom unavailable on this host/emulator; rely on BatteryManager temp & PowerManager status=$statusLabel."
        }

        return AdpfThermalAssessment(
            band = band,
            statusCodeLabel = statusLabel,
            headroomForecast = validHeadroom,
            recommendation = advice
        )
    }

    fun analyzeAudioHalPath(
        nativeSampleRateHz: Int,
        framesPerBuffer: Int,
        requestedExportSampleRateHz: Int = 48_000
    ): AudioHalBufferAnalysis {
        val safeRate = nativeSampleRateHz.coerceAtLeast(8_000)
        val safeFrames = framesPerBuffer.coerceAtLeast(32)
        val singleMs = (safeFrames.toDouble() * 1000.0) / safeRate.toDouble()
        val doubleFrames = safeFrames * 2
        val doubleMs = singleMs * 2.0
        val srcBypassed = requestedExportSampleRateHz == safeRate

        val note = if (srcBypassed) {
            "ZERO-SRC OPTIMAL: $requestedExportSampleRateHz Hz matches native HAL rate (${String.format(Locale.US, "%.2f", doubleMs)} ms double-buffer)."
        } else {
            "OS RESAMPLER (SRC): Exporting at $requestedExportSampleRateHz Hz triggers sample-rate conversion from native $safeRate Hz."
        }

        return AudioHalBufferAnalysis(
            nativeSampleRateHz = safeRate,
            framesPerBuffer = safeFrames,
            singleBurstMs = singleMs,
            doubleBufferFrames = doubleFrames,
            doubleBufferLatencyMs = doubleMs,
            requestedExportSampleRateHz = requestedExportSampleRateHz,
            isSrcBypassed = srcBypassed,
            tuningNote = note
        )
    }

    fun exportHardwareAndBuildJson(
        hwSnapshot: HardwareLabSnapshot,
        buildProvenance: BuildProvenanceSnapshot?,
        thermalAssessment: AdpfThermalAssessment,
        audioHal: AudioHalBufferAnalysis
    ): String {
        val payload = mapOf(
            "schema" to "anika-hardware-build-report-v1",
            "targetProfile" to (buildProvenance?.targetDeviceProfile ?: "Motorola moto g (2025) XT2513V"),
            "sdk" to mapOf(
                "compileSdk" to (buildProvenance?.compileSdk ?: 36),
                "targetSdk" to (buildProvenance?.targetSdk ?: 36),
                "minSdk" to (buildProvenance?.minSdk ?: 24)
            ),
            "adpfThermal" to mapOf(
                "band" to thermalAssessment.band.name,
                "status" to thermalAssessment.statusCodeLabel,
                "headroom30s" to thermalAssessment.headroomForecast
            ),
            "battery" to mapOf(
                "levelPct" to hwSnapshot.battery.levelPct,
                "tempC" to hwSnapshot.battery.temperatureCelsius,
                "voltageMv" to hwSnapshot.battery.voltageMv,
                "charging" to hwSnapshot.battery.isCharging
            ),
            "audioHal" to mapOf(
                "nativeRateHz" to audioHal.nativeSampleRateHz,
                "framesPerBuffer" to audioHal.framesPerBuffer,
                "doubleBufferLatencyMs" to audioHal.doubleBufferLatencyMs,
                "connectedEndpoints" to hwSnapshot.audioDevices.size
            ),
            "displayHz" to hwSnapshot.display.activeRefreshHz,
            "cpuCores" to hwSnapshot.features.cpuCores,
            "sensorCount" to hwSnapshot.sensors.size,
            "buildProvenanceSha256" to (buildProvenance?.apkSha256Hex ?: "pending")
        )
        return moshi.adapter(Map::class.java).indent("  ").toJson(payload)
    }
}
