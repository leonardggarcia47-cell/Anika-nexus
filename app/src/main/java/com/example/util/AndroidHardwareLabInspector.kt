package com.example.util

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import com.example.domain.AudioDeviceEndpointInfo
import com.example.domain.BatteryAndPowerState
import com.example.domain.DisplayCapabilitySnapshot
import com.example.domain.HardwareFeatureFlags
import com.example.domain.HardwareLabSnapshot
import com.example.domain.SensorInventoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Zero-permission runtime hardware telemetry collector for Android 16 (API 36) & XT2513V:
 * - ADPF PowerManager thermal status & headroom (throttled >= 10s per Android docs)
 * - BatteryManager sticky telemetry
 * - AudioManager native HAL sample rate, frames per buffer & AudioDeviceInfo routing
 * - DisplayManager refresh modes, PackageManager hardware features, SensorManager inventory
 */
object AndroidHardwareLabInspector {

    @Volatile
    private var lastHeadroomPollMs: Long = 0L

    @Volatile
    private var lastHeadroomValue: Float? = null

    suspend fun collectHardwareSnapshot(context: Context): HardwareLabSnapshot = withContext(Dispatchers.IO) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { pm?.currentThermalStatus ?: 0 }.getOrDefault(0)
        } else {
            0
        }
        val headroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && pm != null) {
            val now = System.currentTimeMillis()
            if (now - lastHeadroomPollMs >= 10_000L || lastHeadroomValue == null) {
                lastHeadroomPollMs = now
                lastHeadroomValue = runCatching { pm.getThermalHeadroom(30) }
                    .getOrNull()
                    ?.takeIf { it.isFinite() && it > 0f }
            }
            lastHeadroomValue
        } else {
            null
        }

        val battery = readBatteryState(context)
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val nativeRate = am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 48_000
        val nativeFrames = am?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 192
        val audioEndpoints = readAudioEndpoints(am)

        val display = readDisplayCapabilities(context)
        val features = readHardwareFeatures(context.packageManager)
        val sensors = readSensorInventory(context)

        HardwareLabSnapshot(
            thermalStatusCode = thermalStatus,
            thermalHeadroom30s = headroom,
            battery = battery,
            nativeAudioSampleRateHz = nativeRate,
            nativeFramesPerBuffer = nativeFrames,
            audioDevices = audioEndpoints,
            display = display,
            features = features,
            sensors = sensors
        )
    }

    private fun readBatteryState(context: Context): BatteryAndPowerState {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val plugLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC TurboPower"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) ?: 250
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3850) ?: 3850

        return BatteryAndPowerState(
            levelPct = pct,
            isCharging = isCharging,
            plugSourceLabel = plugLabel,
            temperatureCelsius = tempTenths / 10.0,
            voltageMv = voltageMv
        )
    }

    private fun readAudioEndpoints(am: AudioManager?): List<AudioDeviceEndpointInfo> {
        if (am == null) return emptyList()
        val devices = runCatching {
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS or AudioManager.GET_DEVICES_INPUTS)
        }.getOrNull() ?: return emptyList()

        return devices.map { dev ->
            AudioDeviceEndpointInfo(
                id = dev.id,
                productName = dev.productName?.toString().orEmpty().ifBlank { mapAudioDeviceType(dev.type) },
                typeLabel = mapAudioDeviceType(dev.type),
                isSink = dev.isSink,
                supportedSampleRates = dev.sampleRates.toList().sorted(),
                maxChannels = dev.channelCounts.maxOrNull() ?: 2
            )
        }
    }

    private fun mapAudioDeviceType(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in Speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in Mic"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "3.5mm Wired Headset"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "3.5mm Headphones"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Audio"
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE Audio"
        else -> "Audio Endpoint ($type)"
    }

    private fun readDisplayCapabilities(context: Context): DisplayCapabilitySnapshot {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val activeHz = display?.refreshRate ?: 60f
        val supportedHz = display?.supportedModes
            ?.map { it.refreshRate }
            ?.distinct()
            ?.sorted()
            ?: listOf(activeHz)
        val activeMode = display?.mode
        return DisplayCapabilitySnapshot(
            activeRefreshHz = activeHz,
            supportedRefreshHz = supportedHz,
            widthPx = activeMode?.physicalWidth ?: 0,
            heightPx = activeMode?.physicalHeight ?: 0
        )
    }

    private fun readHardwareFeatures(pm: PackageManager): HardwareFeatureFlags {
        return HardwareFeatureFlags(
            hasLowLatencyAudio = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY),
            hasProAudio = pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO),
            hasVulkan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION)
            } else {
                false
            },
            hasUsbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST),
            hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT),
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        )
    }

    private fun readSensorInventory(context: Context): List<SensorInventoryItem> {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return emptyList()
        return runCatching {
            sm.getSensorList(Sensor.TYPE_ALL).map { s ->
                SensorInventoryItem(
                    name = s.name.orEmpty().ifBlank { "Unnamed Sensor" },
                    vendor = s.vendor.orEmpty().ifBlank { "Unknown" },
                    stringType = s.stringType.orEmpty().ifBlank { "type_${s.type}" },
                    powerMa = s.power,
                    maxRange = s.maximumRange,
                    isWakeUpSensor = s.isWakeUpSensor
                )
            }
        }.getOrDefault(emptyList())
    }
}
