package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.HdCodecStandard
import com.example.domain.HdResolutionPreset
import com.example.domain.HdVideoToolsEngine
import com.example.domain.SunoCatalog
import com.example.domain.SunoTrack
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import java.io.File
import java.util.Locale

@Composable
fun HdVideoToolsScreen(
    uiState: AnikaUiState,
    onNavigateBack: () -> Unit,
    onSelectTrack: (SunoTrack) -> Unit,
    onRenderRealHdMp4: (track: SunoTrack, preset: HdResolutionPreset, styleLabel: String, fps: Int, durationSeconds: Int) -> Unit,
    onInspectVideoUri: (Uri) -> Unit,
    onScanDeviceCodecs: () -> Unit,
    onGenerateStoryboard: (track: SunoTrack, preset: HdResolutionPreset, styleLabel: String, customNotes: String) -> Unit,
    onAnchorVideoToBasePath: (SunoTrack, String, String) -> Unit
) {
    val context = LocalContext.current
    val vState = uiState.chain.hdVideoTools
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val tabs = listOf(
        "HD MP4 Studio",
        "Video Inspector",
        "4K Bitrate & Codecs",
        "4K AI Director"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("hd_video_tools_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.hd_video_tools_back_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.hd_video_tools_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.hd_video_tools_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(label = "4K UHD", tone = StatusTone.VOLT)
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("hd_video_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> HdMp4StudioTab(
                context = context,
                selectedTrack = vState.selectedTrack,
                isRendering = vState.isRenderingMp4,
                renderedMp4 = vState.renderedMp4,
                renderError = vState.renderError,
                onSelectTrack = onSelectTrack,
                onRenderRealHdMp4 = onRenderRealHdMp4,
                onAnchorVideoToBasePath = onAnchorVideoToBasePath
            )
            1 -> HdVideoInspectorTab(
                context = context,
                isInspecting = vState.isInspectingVideo,
                inspectedVideo = vState.inspectedVideo,
                inspectError = vState.inspectError,
                onInspectVideoUri = onInspectVideoUri
            )
            2 -> HdBitrateAndCodecsTab(
                context = context,
                selectedTrack = vState.selectedTrack,
                isScanningCodecs = vState.isScanningCodecs,
                deviceCodecs = vState.deviceCodecs,
                onScanDeviceCodecs = onScanDeviceCodecs
            )
            else -> HdAiDirectorTab(
                context = context,
                selectedTrack = vState.selectedTrack,
                isGenerating = vState.isGeneratingStoryboard,
                storyboardPlan = vState.storyboardPlan,
                storyboardError = vState.storyboardError,
                onSelectTrack = onSelectTrack,
                onGenerateStoryboard = onGenerateStoryboard
            )
        }
    }
}

@Composable
private fun HdMp4StudioTab(
    context: Context,
    selectedTrack: SunoTrack,
    isRendering: Boolean,
    renderedMp4: com.example.util.RenderedHdMp4Artifact?,
    renderError: String?,
    onSelectTrack: (SunoTrack) -> Unit,
    onRenderRealHdMp4: (SunoTrack, HdResolutionPreset, String, Int, Int) -> Unit,
    onAnchorVideoToBasePath: (SunoTrack, String, String) -> Unit
) {
    var selectedPreset by remember { mutableStateOf(HdResolutionPreset.FHD_1080P_16_9) }
    var selectedStyle by remember { mutableStateOf("Neon West Coast") }
    var selectedFps by remember { mutableIntStateOf(30) }
    var durationSec by remember { mutableIntStateOf(4) }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    val studioPresets = listOf(
        HdResolutionPreset.FHD_1080P_16_9,
        HdResolutionPreset.VERTICAL_1080P_9_16,
        HdResolutionPreset.SQUARE_1080P_1_1,
        HdResolutionPreset.HD_720P_16_9,
        HdResolutionPreset.UHD_4K_16_9
    )

    val saveMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { destUri ->
        if (destUri != null && renderedMp4 != null) {
            runCatching {
                val sourceFile = File(renderedMp4.outputFilePath)
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: error("Unable to open destination file stream.")
            }.fold(
                onSuccess = {
                    exportStatus = "Exported ${renderedMp4.fileName} (${renderedMp4.fileSizeBytes / 1024} KB) to device storage."
                    Toast.makeText(context, "MP4 saved to device", Toast.LENGTH_SHORT).show()
                },
                onFailure = { err ->
                    exportStatus = "Export error: ${err.localizedMessage}"
                }
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                SectionHeader(
                    title = "Hardware H.264 MP4 Visualizer Studio",
                    subtitle = "Generates a real playable .mp4 file using Android MediaCodec + Surface + MediaMuxer with cryptographic SHA-256 & Keccak-256 provenance."
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Select Suno Track (${SunoCatalog.tracks.size} catalog tracks):", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SunoCatalog.tracks.take(12).forEach { track ->
                        FilterChip(
                            selected = selectedTrack.id == track.id,
                            onClick = { onSelectTrack(track) },
                            label = { Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Active Track: ${selectedTrack.title} (${selectedTrack.artist}) · ${selectedTrack.duration}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Mastering Resolution Preset:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    studioPresets.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = { selectedPreset = preset },
                            label = { Text("${preset.tierTag} (${preset.width}x${preset.height})") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Visual Aesthetic:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Neon West Coast", "Vinyl Grime & Soul", "Cybernetic Trap", "Anika Sovereign Gold").forEach { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = { selectedStyle = style },
                            label = { Text(style) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Frame Rate:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(24, 30, 60).forEach { fps ->
                                FilterChip(
                                    selected = selectedFps == fps,
                                    onClick = { selectedFps = fps },
                                    label = { Text("${fps}fps") }
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Clip Length:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(4, 6, 8).forEach { sec ->
                                FilterChip(
                                    selected = durationSec == sec,
                                    onClick = { durationSec = sec },
                                    label = { Text("${sec}s") }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        exportStatus = null
                        onRenderRealHdMp4(selectedTrack, selectedPreset, selectedStyle, selectedFps, durationSec)
                    },
                    enabled = !isRendering,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("btn_render_real_hd_mp4")
                ) {
                    if (isRendering) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Encoding ${selectedPreset.tierTag} MP4...")
                    } else {
                        Icon(imageVector = Icons.Filled.Videocam, contentDescription = "Render Real HD MP4")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("RENDER REAL ${selectedPreset.tierTag} MP4")
                    }
                }

                if (renderError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = renderError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (renderedMp4 != null) {
            item {
                TerminalCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RENDERED HD MASTER READY",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        StatusPill(
                            label = HdVideoToolsEngine.classifyResolutionTier(renderedMp4.width, renderedMp4.height),
                            tone = StatusTone.SUCCESS
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Image(
                        bitmap = renderedMp4.previewFrame.asImageBitmap(),
                        contentDescription = "Rendered HD Video Frame Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(
                                (renderedMp4.width.toFloat() / renderedMp4.height.coerceAtLeast(1).toFloat())
                                    .coerceIn(0.56f, 1.85f)
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "RESOLUTION",
                            value = "${renderedMp4.width}x${renderedMp4.height}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "FPS / LEN",
                            value = "${renderedMp4.fps}fps · ${renderedMp4.durationSeconds}s",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "MP4 SIZE",
                            value = "${renderedMp4.fileSizeBytes / 1024} KB",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HashCopyBlock(
                        label = "SHA-256 Digest",
                        value = renderedMp4.sha256Hex,
                        onCopy = { copyTextToClipboard(context, "MP4 SHA-256", renderedMp4.sha256Hex) }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HashCopyBlock(
                        label = "Keccak-256 Digest",
                        value = renderedMp4.keccak256Hex,
                        onCopy = { copyTextToClipboard(context, "MP4 Keccak-256", renderedMp4.keccak256Hex) }
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { saveMp4Launcher.launch(renderedMp4.fileName) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_export_hd_mp4")
                        ) {
                            Icon(imageVector = Icons.Filled.Save, contentDescription = "Save MP4")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SAVE MP4 FILE")
                        }
                        Button(
                            onClick = {
                                onAnchorVideoToBasePath(
                                    selectedTrack,
                                    renderedMp4.sha256Hex,
                                    "${renderedMp4.width}x${renderedMp4.height} ${renderedMp4.fps}fps H.264 · $selectedStyle"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_anchor_hd_mp4_base")
                        ) {
                            Icon(imageVector = Icons.Filled.Link, contentDescription = "Anchor Hash")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ANCHOR BASE 8453")
                        }
                    }

                    exportStatus?.let { status ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HdVideoInspectorTab(
    context: Context,
    isInspecting: Boolean,
    inspectedVideo: com.example.util.InspectedVideoMetadata?,
    inspectError: String?,
    onInspectVideoUri: (Uri) -> Unit
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onInspectVideoUri(uri)
        }
    }

    val safDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectVideoUri(uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                SectionHeader(
                    title = "Zero-Permission HD & 4K Video Inspector",
                    subtitle = "Uses Android Photo Picker & Storage Access Framework (no storage permissions required) to analyze resolution tier, FPS, bitrate, audio track, keyframes, and SHA-256/Keccak-256 proofs."
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        enabled = !isInspecting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_pick_video_photo_picker")
                    ) {
                        Icon(imageVector = Icons.Filled.VideoLibrary, contentDescription = "Photo Picker")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PHOTO PICKER")
                    }
                    OutlinedButton(
                        onClick = { safDocumentLauncher.launch(arrayOf("video/*")) },
                        enabled = !isInspecting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_pick_video_saf")
                    ) {
                        Icon(imageVector = Icons.Filled.FolderOpen, contentDescription = "Browse Files")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("BROWSE VIDEO")
                    }
                }

                if (isInspecting) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Probing MediaMetadataRetriever & extracting 4K keyframes...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (inspectError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = inspectError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (inspectedVideo != null) {
            item {
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = inspectedVideo.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${inspectedVideo.mimeType} · Rotation ${inspectedVideo.rotationDegrees}°",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = inspectedVideo.resolutionTier,
                            tone = if (inspectedVideo.width >= 1920 || inspectedVideo.height >= 1080) StatusTone.SUCCESS else StatusTone.VOLT
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    val mbps = inspectedVideo.bitrateBps / 1_000_000.0
                    val sizeMb = inspectedVideo.fileSizeBytes / (1024.0 * 1024.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "DIMENSIONS",
                            value = "${inspectedVideo.width}x${inspectedVideo.height}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "BITRATE",
                            value = String.format(Locale.US, "%.1f Mbps", mbps),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "FPS / AUDIO",
                            value = "${inspectedVideo.frameRateFps?.let { String.format(Locale.US, "%.1f", it) } ?: "N/A"} · ${if (inspectedVideo.hasAudioTrack) "AAC" else "Mute"}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "DURATION",
                            value = String.format(Locale.US, "%.1fs", inspectedVideo.durationMs / 1000.0),
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "FILE SIZE",
                            value = String.format(Locale.US, "%.2f MB", sizeMb),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (inspectedVideo.keyframes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Extracted Keyframes (${inspectedVideo.keyframes.size}):", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(inspectedVideo.keyframes) { idx, bmp ->
                                Box(
                                    modifier = Modifier
                                        .width(160.dp)
                                        .height(96.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Keyframe ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    inspectedVideo.sha256Hex?.let { sha ->
                        Spacer(modifier = Modifier.height(12.dp))
                        HashCopyBlock(
                            label = "SHA-256 Proof",
                            value = sha,
                            onCopy = { copyTextToClipboard(context, "Video SHA-256", sha) }
                        )
                    }
                    inspectedVideo.keccak256Hex?.let { keccak ->
                        Spacer(modifier = Modifier.height(6.dp))
                        HashCopyBlock(
                            label = "Keccak-256 Proof",
                            value = keccak,
                            onCopy = { copyTextToClipboard(context, "Video Keccak-256", keccak) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HdBitrateAndCodecsTab(
    context: Context,
    selectedTrack: SunoTrack,
    isScanningCodecs: Boolean,
    deviceCodecs: List<com.example.util.DeviceVideoCodecCapability>,
    onScanDeviceCodecs: () -> Unit
) {
    var calcPreset by remember { mutableStateOf(HdResolutionPreset.UHD_4K_16_9) }
    var calcCodec by remember { mutableStateOf(HdCodecStandard.H265_HEVC) }
    var calcFps by remember { mutableIntStateOf(60) }
    var durationInput by rememberSaveable {
        mutableStateOf(HdVideoToolsEngine.parseDurationSeconds(selectedTrack.duration).toString())
    }

    val parsedDuration = durationInput.toIntOrNull()?.coerceIn(1, 14_400) ?: 180
    val specResult = remember(calcPreset, calcCodec, calcFps, parsedDuration) {
        HdVideoToolsEngine.calculateMasteringSpec(
            preset = calcPreset,
            codec = calcCodec,
            fps = calcFps,
            durationSeconds = parsedDuration
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                SectionHeader(
                    title = "4K UHD & HD Mastering Bitrate Calculator",
                    subtitle = "Computes optimal target Mbps, estimated MP4 size, and exact FFmpeg mastering flags across H.264, HEVC, and AV1."
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Target Format:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HdResolutionPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = calcPreset == preset,
                            onClick = { calcPreset = preset },
                            label = { Text(preset.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Codec Standard:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HdCodecStandard.entries.forEach { codec ->
                        FilterChip(
                            selected = calcCodec == codec,
                            onClick = { calcCodec = codec },
                            label = { Text(codec.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Frame Rate:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60, 120).forEach { fps ->
                        FilterChip(
                            selected = calcFps == fps,
                            onClick = { calcFps = fps },
                            label = { Text("${fps}fps") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = durationInput,
                        onValueChange = { durationInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Duration (sec)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_hd_duration_sec")
                    )
                    OutlinedButton(
                        onClick = {
                            durationInput = HdVideoToolsEngine.parseDurationSeconds(selectedTrack.duration).toString()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Use Track (${selectedTrack.duration})")
                    }
                }

                specResult.getOrNull()?.let { spec ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "VIDEO BITRATE",
                            value = "${spec.recommendedVideoMbps} Mbps",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "EST. MP4 SIZE",
                            value = "${spec.estimatedFileSizeMb} MB",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "QUALITY TIER",
                            value = spec.qualityTierLabel,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HashCopyBlock(
                        label = "FFmpeg Mastering Pipeline Command",
                        value = spec.ffmpegCommand,
                        onCopy = { copyTextToClipboard(context, "FFmpeg Command", spec.ffmpegCommand) }
                    )
                }
            }
        }

        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Device Hardware 4K Codec Scanner",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Queries Android MediaCodecList for H.264, HEVC, AV1, and VP9 4K UHD hardware capabilities.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Memory,
                        contentDescription = "Hardware Codecs",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onScanDeviceCodecs,
                    enabled = !isScanningCodecs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_scan_device_codecs")
                ) {
                    if (isScanningCodecs) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scanning MediaCodecList...")
                    } else {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = "Scan Codecs")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SCAN DEVICE VIDEO CODECS")
                    }
                }

                if (deviceCodecs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val hw4kCount = deviceCodecs.count { it.isHardwareAccelerated && it.supports4kUhd }
                    Text(
                        text = "Found ${deviceCodecs.size} video codecs ($hw4kCount hardware 4K UHD capable):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    deviceCodecs.take(20).forEach { codec ->
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = codec.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    StatusPill(
                                        label = if (codec.isEncoder) "ENCODER" else "DECODER",
                                        tone = if (codec.isEncoder) StatusTone.VOLT else StatusTone.NEUTRAL
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "${codec.mimeType} · Max ${codec.maxWidth}x${codec.maxHeight}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (codec.isHardwareAccelerated) {
                                        StatusPill(label = "HW", tone = StatusTone.SUCCESS)
                                    }
                                    if (codec.supports4kUhd) {
                                        StatusPill(label = "4K", tone = StatusTone.VOLT)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HdAiDirectorTab(
    context: Context,
    selectedTrack: SunoTrack,
    isGenerating: Boolean,
    storyboardPlan: com.example.domain.HdStoryboardPlan?,
    storyboardError: String?,
    onSelectTrack: (SunoTrack) -> Unit,
    onGenerateStoryboard: (SunoTrack, HdResolutionPreset, String, String) -> Unit
) {
    var targetPreset by remember { mutableStateOf(HdResolutionPreset.UHD_4K_16_9) }
    var targetStyle by remember { mutableStateOf("Anamorphic Cinema 4K") }
    var customNotes by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TerminalCard(highlightBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Gemini 4K Director",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GEMINI 4K CINEMA DIRECTOR (Firebase AI Logic)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Generates a structured 4K cinematography shotlist, camera/lens pairing, Rec.2020 LUT, and timestamped storyboard scenes for any Suno track.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SunoCatalog.tracks.take(10).forEach { track ->
                        FilterChip(
                            selected = selectedTrack.id == track.id,
                            onClick = { onSelectTrack(track) },
                            label = { Text(track.title) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        HdResolutionPreset.UHD_4K_16_9,
                        HdResolutionPreset.FHD_1080P_16_9,
                        HdResolutionPreset.VERTICAL_1080P_9_16
                    ).forEach { preset ->
                        FilterChip(
                            selected = targetPreset == preset,
                            onClick = { targetPreset = preset },
                            label = { Text(preset.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = customNotes,
                    onValueChange = { customNotes = it },
                    label = { Text("Director visual notes (optional)") },
                    placeholder = { Text("e.g. Rain-slicked Elk Plain night streets, slow-mo lowrider reflections") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_hd_director_notes")
                )

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        onGenerateStoryboard(selectedTrack, targetPreset, targetStyle, customNotes)
                    },
                    enabled = !isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("btn_generate_hd_storyboard")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating 4K Shotlist via Gemini...")
                    } else {
                        Icon(imageVector = Icons.Filled.HighQuality, contentDescription = "Generate 4K Storyboard")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("GENERATE 4K STORYBOARD")
                    }
                }

                if (storyboardError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = storyboardError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (storyboardPlan != null) {
            item {
                TerminalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "4K PRODUCTION PLAN · ${storyboardPlan.trackTitle.uppercase()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = storyboardPlan.visualTheme,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusPill(label = "${storyboardPlan.latencyMs}ms", tone = StatusTone.SUCCESS)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Camera & Lens: ${storyboardPlan.cameraLensSpec}", style = MaterialTheme.typography.bodySmall)
                    Text("Color Grade LUT: ${storyboardPlan.colorGradeLut}", style = MaterialTheme.typography.bodySmall)
                    Text("Lighting: ${storyboardPlan.lightingSetup}", style = MaterialTheme.typography.bodySmall)

                    Spacer(modifier = Modifier.height(10.dp))
                    storyboardPlan.scenes.forEachIndexed { idx, scene ->
                        OutlinedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Scene ${idx + 1} · ${scene.timestampRange}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(label = scene.shotType, tone = StatusTone.NEUTRAL)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = scene.visualDirection,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            copyTextToClipboard(context, "4K Storyboard JSON", storyboardPlan.rawJson)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_copy_hd_storyboard_json")
                    ) {
                        Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = "Copy JSON")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("COPY STORYBOARD JSON")
                    }
                }
            }
        }
    }
}

@Composable
private fun HashCopyBlock(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}
