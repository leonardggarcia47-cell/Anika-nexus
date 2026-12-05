package com.example.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AudioConversionResult
import com.example.domain.AudioExportConfig
import com.example.domain.AudioFileMetadata
import com.example.domain.AudioTargetChannels
import com.example.domain.AudioTargetSampleRate
import com.example.domain.GarciaSoundsAudioEngine
import com.example.domain.InternalStorageToolsEngine
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.util.AndroidAudioConverter

data class GarciaSoundsUiState(
    val isInspecting: Boolean = false,
    val selectedMetadata: AudioFileMetadata? = null,
    val config: AudioExportConfig = AudioExportConfig(),
    val isConverting: Boolean = false,
    val progressPercent: Int = 0,
    val progressStage: String = "",
    val lastResult: AudioConversionResult? = null,
    val localExports: List<AudioConversionResult> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@Composable
fun GarciaSoundsAudioScreen(
    state: GarciaSoundsUiState,
    onInspectAudioUri: (Uri) -> Unit,
    onSelectSampleRate: (AudioTargetSampleRate) -> Unit,
    onSelectChannels: (AudioTargetChannels) -> Unit,
    onStartConversion: () -> Unit,
    onCancelConversion: () -> Unit,
    onRefreshExports: () -> Unit,
    onExportToSafUri: (exportPath: String, targetUri: Uri) -> Unit,
    onDeleteExport: (exportPath: String) -> Unit,
    onOpenSunoCatalog: () -> Unit,
    onOpenHdVideoStudio: () -> Unit
) {
    val context = LocalContext.current
    var pendingSafExportPath by remember { mutableStateOf<String?>(null) }
    var activePlayingPath by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    LaunchedEffect(Unit) {
        onRefreshExports()
    }

    val mp3PickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectAudioUri(uri)
        }
    }

    val safSaveWavLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        val srcPath = pendingSafExportPath
        pendingSafExportPath = null
        if (uri != null && srcPath != null) {
            onExportToSafUri(srcPath, uri)
        }
    }

    fun togglePreview(item: AudioConversionResult) {
        if (activePlayingPath == item.absolutePath) {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
            activePlayingPath = null
            return
        }
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            val mp = MediaPlayer().apply {
                setDataSource(item.absolutePath)
                setOnCompletionListener {
                    activePlayingPath = null
                    runCatching { it.release() }
                    mediaPlayer = null
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            activePlayingPath = item.absolutePath
        }.onFailure { err ->
            Toast.makeText(context, "Playback error: ${err.message}", Toast.LENGTH_SHORT).show()
            activePlayingPath = null
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("garcia_sounds_audio_screen"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "GARCIA SOUNDS AUDIO ENGINE",
                subtitle = "On-device MP3 -> 16-bit PCM WAV converter (44.1 / 48 kHz · Mono / Stereo)",
                trailing = {
                    StatusPill(label = "LOCAL ONLY", tone = StatusTone.SUCCESS)
                }
            )
        }

        // Strict Local-Only & Privacy Notice + Studio Cross-links
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Local-only audio processing lock",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ZERO-UPLOAD AUDIO STUDIO GUARANTEE",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Imported MP3 streams and exported 16-bit PCM WAV masters stay strictly local in app-private storage using Android MediaExtractor + MediaCodec and zero-permission Storage Access Framework pickers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenSunoCatalog,
                        modifier = Modifier.testTag("btn_garcia_open_suno")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = "Open Suno Catalog",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Suno Catalog")
                    }
                    OutlinedButton(
                        onClick = onOpenHdVideoStudio,
                        modifier = Modifier.testTag("btn_garcia_open_hd_video")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = "Open HD Video Studio",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("HD Video Studio")
                    }
                }
            }
        }

        // Step 1: Import MP3 + Metadata Card
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "1. IMPORT AUDIO (MP3 / PCM)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        label = if (state.selectedMetadata != null) "LOADED" else "AWAITING FILE",
                        tone = if (state.selectedMetadata != null) StatusTone.VOLT else StatusTone.NEUTRAL
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        mp3PickerLauncher.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*"))
                    },
                    enabled = !state.isInspecting && !state.isConverting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_pick_mp3_document")
                ) {
                    if (state.isInspecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("INSPECTING AUDIO METADATA...")
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AudioFile,
                            contentDescription = "Import MP3 file",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SELECT MP3 VIA SYSTEM PICKER")
                    }
                }

                val meta = state.selectedMetadata
                if (meta != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = meta.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!meta.title.isNullOrBlank() || !meta.artist.isNullOrBlank()) {
                        Text(
                            text = listOfNotNull(meta.title, meta.artist, meta.album).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(
                            label = "DURATION",
                            value = GarciaSoundsAudioEngine.formatDurationMs(meta.durationMs),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "SOURCE RATE",
                            value = "${meta.sourceSampleRateHz} Hz",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "CHANNELS",
                            value = if (meta.sourceChannels == 1) "Mono" else "${meta.sourceChannels} ch",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricTile(
                            label = "BITRATE",
                            value = meta.bitrateBps?.let { "${it / 1000} kbps" } ?: "Unknown",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "SIZE",
                            value = InternalStorageToolsEngine.formatByteSize(meta.fileSizeBytes),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "MIME",
                            value = meta.mimeType.substringAfter("/").uppercase(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Step 2: Export Configuration & PCM->WAV Encoding
        item {
            TerminalCard {
                Text(
                    text = "2. WAV 16-BIT PCM EXPORT SETTINGS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Sample Rate",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AudioTargetSampleRate.entries.forEach { rate ->
                        FilterChip(
                            selected = state.config.targetSampleRate == rate,
                            onClick = { onSelectSampleRate(rate) },
                            enabled = !state.isConverting,
                            label = { Text(rate.label) },
                            modifier = Modifier.testTag("chip_rate_${rate.hz}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Channel Mixdown",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AudioTargetChannels.entries.forEach { ch ->
                        FilterChip(
                            selected = state.config.targetChannels == ch,
                            onClick = { onSelectChannels(ch) },
                            enabled = !state.isConverting,
                            label = { Text(ch.label) },
                            modifier = Modifier.testTag("chip_ch_${ch.channels}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                if (state.isConverting) {
                    Text(
                        text = "${state.progressPercent}% · ${state.progressStage}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (state.progressPercent.coerceIn(0, 100)) / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onCancelConversion,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_cancel_wav_conversion")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cancel,
                            contentDescription = "Cancel audio conversion",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CANCEL CONVERSION")
                    }
                } else {
                    Button(
                        onClick = onStartConversion,
                        enabled = state.selectedMetadata != null && !state.isInspecting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_convert_to_wav")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = "Decode MP3 and encode WAV",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("DECODE MP3 -> ENCODE 16-BIT WAV")
                    }
                }

                if (!state.statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (!state.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Step 3: Local WAV Exports Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "3. LOCAL WAV EXPORTS (${state.localExports.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = onRefreshExports,
                    modifier = Modifier.testTag("btn_refresh_wav_exports")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh local WAV exports",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh")
                }
            }
        }

        if (state.localExports.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No local WAV masters exported yet. Pick an MP3 above to decode and save a 16-bit PCM WAV master.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.localExports, key = { it.absolutePath }) { item ->
                val isPlaying = activePlayingPath == item.absolutePath
                TerminalCard(highlightBorder = isPlaying) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.outputFileName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.sampleRateHz} Hz · ${if (item.channels == 1) "Mono" else "Stereo"} · ${item.bitsPerSample}-bit PCM · ${GarciaSoundsAudioEngine.formatDurationMs(item.durationMs)} · ${InternalStorageToolsEngine.formatByteSize(item.fileSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "SHA-256: ${item.sha256Hex.take(22)}...",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { togglePreview(item) },
                            modifier = Modifier.testTag("btn_play_wav_${item.outputFileName}")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Stop playback" else "Play WAV",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPlaying) "Stop" else "Play")
                        }
                        OutlinedButton(
                            onClick = {
                                pendingSafExportPath = item.absolutePath
                                safSaveWavLauncher.launch(item.outputFileName)
                            },
                            modifier = Modifier.testTag("btn_save_as_wav_${item.outputFileName}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SaveAlt,
                                contentDescription = "Export WAV to Downloads or folder",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save As")
                        }
                        OutlinedButton(
                            onClick = {
                                AndroidAudioConverter.buildShareWavIntent(context, item.absolutePath).fold(
                                    onSuccess = { intent -> context.startActivity(intent) },
                                    onFailure = { err ->
                                        Toast.makeText(context, "Share error: ${err.message}", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            },
                            modifier = Modifier.testTag("btn_share_wav_${item.outputFileName}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share WAV file",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                        OutlinedButton(
                            onClick = {
                                if (isPlaying) togglePreview(item)
                                onDeleteExport(item.absolutePath)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.testTag("btn_delete_wav_${item.outputFileName}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete local WAV file",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}
