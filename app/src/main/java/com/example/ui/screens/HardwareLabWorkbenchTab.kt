package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AdpfThermalBand
import com.example.domain.BuildProvenanceSnapshot
import com.example.domain.HardwareAndBuildEngine
import com.example.domain.HardwareLabSnapshot
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import java.util.Locale

@Composable
fun HardwareLabTab(
    snapshot: HardwareLabSnapshot?,
    buildProvenance: BuildProvenanceSnapshot?,
    isScanning: Boolean,
    onRefreshHardwareLab: () -> Unit
) {
    val context = LocalContext.current
    var targetExportRateHz by rememberSaveable { mutableIntStateOf(48_000) }

    LaunchedEffect(Unit) {
        if (snapshot == null && !isScanning) {
            onRefreshHardwareLab()
        }
    }

    val thermal = remember(snapshot) {
        snapshot?.let {
            HardwareAndBuildEngine.evaluateThermalAdvisory(it.thermalStatusCode, it.thermalHeadroom30s)
        }
    }
    val audioHal = remember(snapshot, targetExportRateHz) {
        HardwareAndBuildEngine.analyzeAudioHalPath(
            nativeSampleRateHz = snapshot?.nativeAudioSampleRateHz ?: 48_000,
            framesPerBuffer = snapshot?.nativeFramesPerBuffer ?: 192,
            requestedExportSampleRateHz = targetExportRateHz
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workbench_hardware_lab_tab"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "XT2513V & ANDROID 16 HARDWARE LAB",
                subtitle = "Zero-permission ADPF thermals, Audio HAL routing, Display Hz & Sensor array",
                trailing = {
                    val tone = when (thermal?.band) {
                        AdpfThermalBand.NOMINAL -> StatusTone.SUCCESS
                        AdpfThermalBand.LIGHT -> StatusTone.VOLT
                        AdpfThermalBand.MODERATE, AdpfThermalBand.SEVERE -> StatusTone.WARNING
                        else -> StatusTone.NEUTRAL
                    }
                    StatusPill(label = thermal?.band?.label ?: "SCANNING", tone = tone)
                }
            )
        }

        // 1. ADPF Thermal & Battery Monitor
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.BatteryChargingFull, contentDescription = "Power and thermal", tint = MaterialTheme.colorScheme.primary)
                        Text("1. ADPF THERMALS & POWER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onRefreshHardwareLab,
                        enabled = !isScanning,
                        modifier = Modifier.testTag("btn_refresh_hardware_lab")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh hardware telemetry", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Probe")
                    }
                }
                if (snapshot != null && thermal != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(label = "THERMAL", value = thermal.statusCodeLabel, modifier = Modifier.weight(1f))
                        MetricTile(label = "BATTERY", value = "${snapshot.battery.levelPct}% (${snapshot.battery.plugSourceLabel})", modifier = Modifier.weight(1f))
                        MetricTile(label = "TEMP", value = String.format(Locale.US, "%.1f °C", snapshot.battery.temperatureCelsius), modifier = Modifier.weight(1f))
                    }
                    thermal.headroomForecast?.let { hr ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "ADPF 30s Thermal Headroom Index: ${String.format(Locale.US, "%.2f", hr)} / 1.00",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { hr.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(thermal.recommendation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // 2. Audio HAL & Double-Buffer Latency Analyzer
        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = "Audio HAL", tint = MaterialTheme.colorScheme.primary)
                    Text("2. AUDIO HAL & OBOE BUFFER TUNER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(44_100, 48_000).forEach { rate ->
                        FilterChip(
                            selected = targetExportRateHz == rate,
                            onClick = { targetExportRateHz = rate },
                            label = { Text("Export ${rate / 1000.0} kHz") },
                            modifier = Modifier.testTag("chip_hal_rate_$rate")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile(label = "NATIVE HAL", value = "${audioHal.nativeSampleRateHz} Hz", modifier = Modifier.weight(1f))
                    MetricTile(label = "2x BURST", value = "${audioHal.doubleBufferFrames} fr", modifier = Modifier.weight(1f))
                    MetricTile(label = "LATENCY", value = String.format(Locale.US, "%.1f ms", audioHal.doubleBufferLatencyMs), modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = audioHal.tuningNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (audioHal.isSrcBypassed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                if (snapshot != null && snapshot.audioDevices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Audio Endpoints (${snapshot.audioDevices.size}):", style = MaterialTheme.typography.labelMedium)
                    snapshot.audioDevices.take(8).forEach { dev ->
                        val dir = if (dev.isSink) "OUT" else "IN"
                        val rates = if (dev.supportedSampleRates.isEmpty()) "auto" else dev.supportedSampleRates.joinToString("/")
                        Text(
                            text = "$dir · ${dev.typeLabel} (${dev.maxChannels}ch · $rates Hz)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. SoC, Display, Feature Flags & Export
        if (snapshot != null) {
            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Memory, contentDescription = "SoC and display", tint = MaterialTheme.colorScheme.primary)
                        Text("3. DISPLAY, CPU & SYSTEM FEATURES", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricTile(label = "DISPLAY", value = "${snapshot.display.activeRefreshHz.toInt()} Hz", modifier = Modifier.weight(1f))
                        MetricTile(label = "CPU CORES", value = "${snapshot.features.cpuCores}", modifier = Modifier.weight(1f))
                        MetricTile(label = "SENSORS", value = "${snapshot.sensors.size}", modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Flags: LowLatencyAudio=${snapshot.features.hasLowLatencyAudio} · ProAudio=${snapshot.features.hasProAudio} · Vulkan=${snapshot.features.hasVulkan} · USBHost=${snapshot.features.hasUsbHost} · Fingerprint=${snapshot.features.hasFingerprint}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val t = thermal ?: return@Button
                                val json = HardwareAndBuildEngine.exportHardwareAndBuildJson(snapshot, buildProvenance, t, audioHal)
                                copyHardwareText(context, "ANIKA Hardware & Build Report", json)
                            },
                            modifier = Modifier.weight(1f).testTag("btn_copy_hardware_report")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy hardware report", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                val t = thermal ?: return@OutlinedButton
                                val json = HardwareAndBuildEngine.exportHardwareAndBuildJson(snapshot, buildProvenance, t, audioHal)
                                shareHardwareText(context, "ANIKA XT2513V Hardware & Build Report", json)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share hardware report", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }

            item {
                TerminalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Sensors, contentDescription = "Sensor array", tint = MaterialTheme.colorScheme.primary)
                        Text("4. ON-DEVICE SENSOR ARRAY (${snapshot.sensors.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (snapshot.sensors.isEmpty()) {
                        Text(
                            text = "No hardware sensors reported in this test environment. On Motorola XT2513V this lists lsm6dso_acc, lsm6dso_gyro, qmc6308, stk3a5x, and icp201xx.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.sensors.take(14).forEach { sensor ->
                            Text(
                                text = "${sensor.name} (${sensor.vendor}) · ${String.format(Locale.US, "%.2f", sensor.powerMa)} mA",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun copyHardwareText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

private fun shareHardwareText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}
