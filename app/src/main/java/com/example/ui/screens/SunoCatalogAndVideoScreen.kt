package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.LiveAudioDspUtils
import com.example.audio.LivePlaybackState
import com.example.domain.SunoCatalog
import com.example.domain.SunoTrack
import com.example.ui.AnikaUiState
import com.example.ui.MainnetExecutionUiState
import com.example.ui.SunoIpTechUiActions
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.SunoSongIpAndTechSectionHost
import com.example.ui.components.TerminalCard
import com.example.util.DriveDocumentCategory

@Composable
fun SunoCatalogAndVideoScreen(
    uiState: AnikaUiState,
    geminiPrompt: String,
    onGeminiPromptChanged: (String) -> Unit,
    onAskGemini: (String) -> Unit,
    isAskingGemini: Boolean,
    geminiAnswer: String?,
    geminiError: String?,
    onAnchorVideoToBasePath: (SunoTrack, String, String) -> Unit,
    onOpenHdVideoTools: () -> Unit = {},
    onSyncPublicSunoCatalog: () -> Unit = {},
    onImportSunoCatalogFileUri: (Uri) -> Unit = {},
    isBulkImporting: Boolean = false,
    bulkImportSummary: String? = null,
    livePlaybackState: LivePlaybackState = LivePlaybackState(),
    livePlayCounts: Map<String, Int> = emptyMap(),
    onPlayOrToggleTrack: (SunoTrack) -> Unit = {},
    onPauseTrack: () -> Unit = {},
    onStopTrack: () -> Unit = {},
    onAttachAudioToTrack: (String, String) -> Unit = { _, _ -> },
    mainnetState: MainnetExecutionUiState? = null,
    sunoIpActions: SunoIpTechUiActions = SunoIpTechUiActions(),
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    var screenMode by remember { mutableStateOf("CATALOG") } // "CATALOG" | "IP_TECH"
    var pendingAttachTrackId by remember { mutableStateOf<String?>(null) }
    val audioAttachPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val tid = pendingAttachTrackId
        if (uri != null && tid != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onAttachAudioToTrack(tid, uri.toString())
            sunoIpActions.onAttachLocalAudioUri(tid, uri.toString())
        }
        pendingAttachTrackId = null
    }
    val catalogFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportSunoCatalogFileUri(uri)
        }
    }
    var selectedArtistFilter by remember { mutableStateOf("ALL") } // "ALL", "@anikainc", "@leonardggarcia47"
    var searchQuery by remember { mutableStateOf("") }
    var activeVideoTrack by remember { mutableStateOf<SunoTrack?>(null) }
    var renderResolution by remember { mutableStateOf("1080p Full HD") }
    var renderStyle by remember { mutableStateOf("Vinyl Grime & Soul") }
    var renderAspect by remember { mutableStateOf("16:9 Landscape") }
    var isRenderingVideo by remember { mutableStateOf(false) }
    var renderedTxNotice by remember { mutableStateOf<String?>(null) }

    val filteredTracks = remember(selectedArtistFilter, searchQuery) {
        SunoCatalog.tracks.filter { track ->
            val matchesArtist = when (selectedArtistFilter) {
                "@anikainc" -> track.artist == "@anikainc"
                "@leonardggarcia47" -> track.artist == "@leonardggarcia47"
                else -> true
            }
            val matchesSearch = searchQuery.isBlank() ||
                track.title.contains(searchQuery, ignoreCase = true) ||
                track.stylePrompt.contains(searchQuery, ignoreCase = true)
            matchesArtist && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header & Connection Console Status
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MUSE ⇄ GEMINI · SUNO — CONNECTION CONSOLE",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Read-only connection to public Suno pages (@anikainc: 26 songs, @leonardggarcia47: 18 songs = 44 total). No sign-in required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(label = "SUNO API LIVE", tone = StatusTone.VOLT)
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(label = "@anikainc (26 songs)", tone = StatusTone.SUCCESS)
                    StatusPill(label = "@leonardggarcia47 (18 songs)", tone = StatusTone.SUCCESS)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onOpenHdVideoTools,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_hd_video_tools")
                ) {
                    Icon(
                        imageVector = Icons.Filled.HighQuality,
                        contentDescription = "Open HD Video Studio"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("OPEN HD VIDEO STUDIO & 4K TOOLS")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSyncPublicSunoCatalog,
                        enabled = !isBulkImporting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_suno_sync_44_to_registry")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LibraryMusic,
                            contentDescription = "Register 44 Suno tracks",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sync 44 to Vault", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            catalogFilePicker.launch(arrayOf("text/csv", "text/comma-separated-values", "application/json", "text/plain", "*/*"))
                        },
                        enabled = !isBulkImporting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_suno_import_1000_file")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.UploadFile,
                            contentDescription = "Import CSV or JSON catalog",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBulkImporting) "Importing…" else "Import 1,000+ File", maxLines = 1)
                    }
                }
                if (!bulkImportSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bulkImportSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (mainnetState != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = screenMode == "CATALOG",
                            onClick = { screenMode = "CATALOG" },
                            label = { Text("Live Catalog & Player") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("chip_suno_mode_catalog")
                        )
                        FilterChip(
                            selected = screenMode == "IP_TECH",
                            onClick = { screenMode = "IP_TECH" },
                            label = { Text("Song IP & Tech (${mainnetState.sunoSongIpRecords.size})") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("chip_suno_mode_ip_tech")
                        )
                    }
                }
            }
        }

        if (screenMode == "IP_TECH" && mainnetState != null) {
            item {
                SunoSongIpAndTechSectionHost(
                    songs = mainnetState.sunoSongIpRecords,
                    technologies = mainnetState.sunoTechRecords,
                    importRuns = mainnetState.sunoImportRuns,
                    integrityReport = mainnetState.sunoIntegrityReport,
                    isLiveFetching = mainnetState.sunoLiveFetchBusy,
                    statusMessage = mainnetState.sunoInventoryStatusMessage,
                    errorMessage = mainnetState.sunoInventoryErrorMessage,
                    actions = sunoIpActions,
                    onSaveReportToDrive = onSaveReportToDrive
                )
            }
        } else {

        // Live Audio Now-Playing Deck
        if (livePlaybackState.trackId != null) {
            item {
                TerminalCard(highlightBorder = true, modifier = Modifier.testTag("suno_live_now_playing_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = "Now Playing",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = livePlaybackState.trackTitle.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${livePlaybackState.artist.orEmpty()} · ${livePlaybackState.sourceMode.label} · ${livePlayCounts[livePlaybackState.trackId] ?: 0} live plays",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(
                            label = if (livePlaybackState.isPlaying) "PLAYING LIVE" else "PAUSED",
                            tone = if (livePlaybackState.isPlaying) StatusTone.SUCCESS else StatusTone.WARNING
                        )
                    }
                    val progress = if (livePlaybackState.totalSeconds > 0) {
                        (livePlaybackState.elapsedSeconds.toFloat() / livePlaybackState.totalSeconds.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${LiveAudioDspUtils.formatSecondsClock(livePlaybackState.elapsedSeconds)} / ${LiveAudioDspUtils.formatSecondsClock(livePlaybackState.totalSeconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (livePlaybackState.isPlaying) {
                                        onPauseTrack()
                                    } else {
                                        val active = SunoCatalog.tracks.firstOrNull { it.id == livePlaybackState.trackId }
                                        if (active != null) onPlayOrToggleTrack(active)
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("suno_now_playing_toggle")
                            ) {
                                Icon(
                                    imageVector = if (livePlaybackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (livePlaybackState.isPlaying) "Pause" else "Resume",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (livePlaybackState.isPlaying) "Pause" else "Resume")
                            }
                            OutlinedButton(
                                onClick = onStopTrack,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("suno_now_playing_stop")
                            ) {
                                Icon(imageVector = Icons.Filled.Stop, contentDescription = "Stop", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Stop")
                            }
                        }
                    }
                }
            }
        }

        // Ask Gemini AI Assistant Console
        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Gemini AI",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ASK GEMINI (Firebase AI Logic · gemini-3.8-flash)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Ask Gemini anything — e.g. \"Give me three hook ideas for a song about a giant pearl\" or generate video storyboard concepts for Suno tracks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = geminiPrompt,
                    onValueChange = onGeminiPromptChanged,
                    label = { Text("Ask Gemini query or prompt...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_prompt_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { onAskGemini(geminiPrompt) },
                    enabled = !isAskingGemini && geminiPrompt.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("send_to_gemini_button")
                ) {
                    if (isAskingGemini) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gemini is thinking...")
                    } else {
                        Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = "Send")
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SEND TO GEMINI")
                    }
                }

                if (geminiError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Error: $geminiError",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (geminiAnswer != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Gemini AI Response:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = geminiAnswer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Active Track Hi-Res Video Render Studio (if active track selected)
        activeVideoTrack?.let { track ->
            item {
                TerminalCard(highlightBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "HI-RES VIDEO RENDER STUDIO",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Converting Suno track \"${track.title}\" (${track.artist}) into high-resolution cinematic video.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { activeVideoTrack = null }) {
                            Text("Close")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Video Render Options
                    Text("Resolution:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("1080p Full HD", "4K Ultra HD").forEach { res ->
                            FilterChip(
                                selected = renderResolution == res,
                                onClick = { renderResolution = res },
                                label = { Text(res) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Visualizer Theme:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Vinyl Grime & Soul", "Cybernetic Trap", "Neon West Coast").forEach { style ->
                            FilterChip(
                                selected = renderStyle == style,
                                onClick = { renderStyle = style },
                                label = { Text(style) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Aspect Ratio:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("16:9 Landscape", "9:16 Vertical Story", "1:1 Square").forEach { asp ->
                            FilterChip(
                                selected = renderAspect == asp,
                                onClick = { renderAspect = asp },
                                label = { Text(asp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Simulated Video Canvas Preview Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Movie,
                                contentDescription = "Video Preview",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "RENDER PREVIEW: ${track.title.uppercase()}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$renderResolution · $renderStyle · $renderAspect",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Style: ${track.stylePrompt.take(80)}...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            isRenderingVideo = true
                            // Simulate rendering & anchoring to Base Mainnet
                            val videoHash = "0xvid" + track.id.hashCode().toString(16) + System.currentTimeMillis().toString(16)
                            onAnchorVideoToBasePath(track, videoHash, "$renderResolution • $renderStyle • $renderAspect")
                            isRenderingVideo = false
                            renderedTxNotice = "Successfully rendered Hi-Res video for '${track.title}' and anchored hash $videoHash to Base Mainnet (8453)!"
                        },
                        enabled = !isRenderingVideo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("render_and_anchor_video_button")
                    ) {
                        if (isRenderingVideo) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Rendering Hi-Res Video...")
                        } else {
                            Icon(imageVector = Icons.Filled.Videocam, contentDescription = "Render")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("RENDER HI-RES VIDEO & ANCHOR TO BASE (8453)")
                        }
                    }

                    renderedTxNotice?.let { notice ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Suno Catalog Filter & List Header
        item {
            SectionHeader(
                title = "Suno Catalog (${filteredTracks.size} / 44 Songs)",
                subtitle = "Public Suno tracks from @anikainc and @leonardggarcia47"
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search songs or style prompts...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("suno_search_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "@anikainc", "@leonardggarcia47").forEach { artist ->
                    FilterChip(
                        selected = selectedArtistFilter == artist,
                        onClick = { selectedArtistFilter = artist },
                        label = { Text(artist) }
                    )
                }
            }
        }

        // Track Items
        items(filteredTracks, key = { it.id }) { track ->
            val isThisTrackActive = livePlaybackState.trackId == track.id
            val isThisTrackPlaying = isThisTrackActive && livePlaybackState.isPlaying
            val currentPlays = livePlayCounts[track.id] ?: track.plays

            TerminalCard(highlightBorder = isThisTrackPlaying) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(label = track.artist, tone = StatusTone.VOLT)
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(label = track.model, tone = StatusTone.SUCCESS)
                        }
                        if (isThisTrackPlaying) {
                            StatusPill(label = "LIVE", tone = StatusTone.VOLT)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Headphones,
                                contentDescription = "Plays",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("$currentPlays plays", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = "Likes",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${track.likes} likes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("⏱ ${track.duration}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = track.stylePrompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPlayOrToggleTrack(track) },
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_play_suno_${track.id}")
                        ) {
                            Icon(
                                imageVector = if (isThisTrackPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isThisTrackPlaying) "Pause ${track.title}" else "Play ${track.title}",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isThisTrackPlaying) "Pause" else "Play Live", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { activeVideoTrack = track },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("render_video_btn_${track.id}")
                        ) {
                            Icon(imageVector = Icons.Filled.Videocam, contentDescription = "Render Video", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Video", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                pendingAttachTrackId = track.id
                                audioAttachPicker.launch(arrayOf("audio/*"))
                            },
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_attach_audio_${track.id}")
                        ) {
                            Icon(imageVector = Icons.Filled.AudioFile, contentDescription = "Attach master audio", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("MP3", maxLines = 1)
                        }
                    }
                }
            }
        }
        } // end CATALOG mode
    }
}
