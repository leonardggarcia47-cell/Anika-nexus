package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.InventoryIntegrityReport
import com.example.domain.SongIpAssetRecord
import com.example.domain.SunoCatalogImportRun
import com.example.domain.SunoIpInventoryExporters
import com.example.domain.SunoSongIpAndTechEngine
import com.example.domain.TechScope
import com.example.domain.TechnologyAssetRecord
import com.example.ui.SunoIpTechUiActions
import com.example.util.DriveDocumentCategory
import java.util.Locale

@Composable
fun SunoSongIpAndTechSectionHost(
    songs: List<SongIpAssetRecord>,
    technologies: List<TechnologyAssetRecord>,
    importRuns: List<SunoCatalogImportRun>,
    integrityReport: InventoryIntegrityReport?,
    isLiveFetching: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    actions: SunoIpTechUiActions,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit,
    initialSelectedSongIpId: String? = null
) {
    val context = LocalContext.current
    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0=Songs IP, 1=Tech Inventory, 2=Integrity & Export
    var songQuery by rememberSaveable { mutableStateOf("") }
    var songArtistFilter by rememberSaveable { mutableStateOf("ALL") }
    var onlyPendingSongs by rememberSaveable { mutableStateOf(false) }

    var techQuery by rememberSaveable { mutableStateOf("") }
    var techScopeFilter by rememberSaveable { mutableStateOf<String>("ALL") } // ALL, SONG_SPECIFIC, SHARED_ANIKA

    var inspectingSongIpId by rememberSaveable { mutableStateOf(initialSelectedSongIpId) }
    var inspectingTechId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingSongIpId by rememberSaveable { mutableStateOf<String?>(null) }
    var linkingTechSongIpId by rememberSaveable { mutableStateOf<String?>(null) }
    var showImportPayloadDialog by rememberSaveable { mutableStateOf(false) }

    val computedIntegrity = remember(songs, technologies, integrityReport) {
        integrityReport ?: SunoSongIpAndTechEngine.analyzeIntegrity(songs, technologies)
    }

    val filteredSongs = remember(songs, songQuery, songArtistFilter, onlyPendingSongs) {
        SunoSongIpAndTechEngine.filterSongs(
            songs = songs,
            query = songQuery,
            artistFilter = songArtistFilter,
            onlyWithPendingMetadata = onlyPendingSongs
        )
    }

    val filteredTechs = remember(technologies, techScopeFilter, techQuery) {
        val scope = when (techScopeFilter) {
            TechScope.SONG_SPECIFIC.name -> TechScope.SONG_SPECIFIC
            TechScope.SHARED_ANIKA.name -> TechScope.SHARED_ANIKA
            else -> null
        }
        SunoSongIpAndTechEngine.filterTechnologies(technologies, scope, techQuery)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Feedback banners
        statusMessage?.let { msg ->
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss status")
                    }
                }
            }
        }
        errorMessage?.let { err ->
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    IconButton(onClick = actions.onClearMessages, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss error")
                    }
                }
            }
        }

        // KPI Overview Card
        TerminalCard(highlightBorder = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(label = "SUNO SONG IP & TECH INVENTORY", tone = StatusTone.VOLT)
                StatusPill(
                    label = if (computedIntegrity.potentialDuplicates.isEmpty() && computedIntegrity.orphanTechLinks.isEmpty()) {
                        "INTEGRITY OK"
                    } else {
                        "REVIEW NEEDED"
                    },
                    tone = if (computedIntegrity.potentialDuplicates.isEmpty() && computedIntegrity.orphanTechLinks.isEmpty()) {
                        StatusTone.SUCCESS
                    } else {
                        StatusTone.WARNING
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("SONG IP ASSETS", songs.size.toString(), modifier = Modifier.weight(1f))
                MetricTile("SONG-SPEC TECH", computedIntegrity.songSpecificTechCount.toString(), modifier = Modifier.weight(1f))
                MetricTile("SHARED TECH", computedIntegrity.sharedAnikaTechCount.toString(), modifier = Modifier.weight(1f))
                MetricTile("PENDING FIELDS", computedIntegrity.totalPendingFieldSlots.toString(), modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Primary Source: ${SunoSongIpAndTechEngine.PRIMARY_SUNO_PROFILE_URL} · Individual 1-song = 1-IP asset model · Missing external fields stay marked Pending (never fabricated).",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { actions.onSyncLiveSunoSource(SunoSongIpAndTechEngine.PRIMARY_SUNO_PROFILE_URL) },
                    enabled = !isLiveFetching,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_suno_ip_sync_profile")
                ) {
                    if (isLiveFetching) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isLiveFetching) "Syncing…" else "Sync @anikainc", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { actions.onSyncLiveSunoSource(SunoSongIpAndTechEngine.FROST_BITE_SUNO_URL) },
                    enabled = !isLiveFetching,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_suno_ip_sync_frost_bite")
                ) {
                    Icon(Icons.Filled.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Check Frost Bite URL", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Mode Chips: Songs IP | Tech Inventory | Integrity & Export
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Song IP Catalog (${songs.size})",
                "Technology Inventory (${technologies.size})",
                "Integrity & Export"
            ).forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeSubTab == idx,
                    onClick = { activeSubTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("chip_suno_ip_subtab_$idx")
                )
            }
        }

        when (activeSubTab) {
            0 -> {
                // Song Search & Filter Controls
                OutlinedTextField(
                    value = songQuery,
                    onValueChange = { songQuery = it },
                    label = { Text("Search title, artist, genre, BPM, or Suno ID (e.g. FROST BITE, 152, Ciycro...)") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_suno_ip_song_search")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL" to "All (${songs.size})", "@anikainc" to "@anikainc / Leonard", "@leonardggarcia47" to "@leonardggarcia47").forEach { (key, lbl) ->
                        FilterChip(
                            selected = songArtistFilter == key,
                            onClick = { songArtistFilter = key },
                            label = { Text(lbl) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    FilterChip(
                        selected = onlyPendingSongs,
                        onClick = { onlyPendingSongs = !onlyPendingSongs },
                        label = { Text("Has Pending Metadata") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_suno_ip_filter_pending")
                    )
                }

                Text(
                    text = "Showing ${filteredSongs.size} of ${songs.size} individual Song IP records",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                filteredSongs.forEach { song ->
                    SongIpAssetCard(
                        song = song,
                        technologies = technologies,
                        onOpenSongDetail = { inspectingSongIpId = song.ipAssetId },
                        onOpenTechDetail = { tid -> inspectingTechId = tid }
                    )
                }
            }

            1 -> {
                OutlinedTextField(
                    value = techQuery,
                    onValueChange = { techQuery = it },
                    label = { Text("Search Tech ID (FB-TECH-001, ANIKA-TECH-...), name, classification") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_suno_tech_search")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = techScopeFilter == "ALL",
                        onClick = { techScopeFilter = "ALL" },
                        label = { Text("All Tech (${technologies.size})") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_tech_filter_all")
                    )
                    FilterChip(
                        selected = techScopeFilter == TechScope.SONG_SPECIFIC.name,
                        onClick = { techScopeFilter = TechScope.SONG_SPECIFIC.name },
                        label = { Text("Song-Specific (${computedIntegrity.songSpecificTechCount})") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_tech_filter_song_specific")
                    )
                    FilterChip(
                        selected = techScopeFilter == TechScope.SHARED_ANIKA.name,
                        onClick = { techScopeFilter = TechScope.SHARED_ANIKA.name },
                        label = { Text("Shared ANIKA (${computedIntegrity.sharedAnikaTechCount})") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_tech_filter_shared")
                    )
                }

                filteredTechs.forEach { tech ->
                    TechnologyAssetCard(
                        tech = tech,
                        onOpenTech = { inspectingTechId = tech.techId }
                    )
                }
            }

            2 -> {
                IntegrityAndExportSection(
                    songs = songs,
                    technologies = technologies,
                    integrity = computedIntegrity,
                    importRuns = importRuns,
                    onRunAudit = actions.onRunIntegrityCheck,
                    onOpenPasteImport = { showImportPayloadDialog = true },
                    onCopyText = { label, text ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(label, text))
                        Toast.makeText(context, "$label copied (${text.length} chars)", Toast.LENGTH_SHORT).show()
                    },
                    onSaveReportToDrive = onSaveReportToDrive
                )
            }
        }
    }

    val inspectingSong = remember(songs, inspectingSongIpId) {
        songs.firstOrNull { it.ipAssetId == inspectingSongIpId }
    }
    val inspectingTech = remember(technologies, inspectingTechId) {
        technologies.firstOrNull { it.techId == inspectingTechId }
    }
    val editingSong = remember(songs, editingSongIpId) {
        songs.firstOrNull { it.ipAssetId == editingSongIpId }
    }
    val linkingTechSong = remember(songs, linkingTechSongIpId) {
        songs.firstOrNull { it.ipAssetId == linkingTechSongIpId }
    }

    inspectingSong?.let { song ->
        SongIpDetailDialog(
            song = song,
            allTechnologies = technologies,
            onDismiss = { inspectingSongIpId = null },
            onOpenTech = { tid ->
                inspectingSongIpId = null
                inspectingTechId = tid
            },
            onOpenEditMetadata = {
                inspectingSongIpId = null
                editingSongIpId = song.ipAssetId
            },
            onOpenLinkTech = {
                inspectingSongIpId = null
                linkingTechSongIpId = song.ipAssetId
            }
        )
    }

    inspectingTech?.let { tech ->
        TechnologyDetailDialog(
            tech = tech,
            allSongs = songs,
            onDismiss = { inspectingTechId = null },
            onOpenConnectedSong = { songIpId ->
                inspectingTechId = null
                inspectingSongIpId = songIpId
            }
        )
    }

    editingSong?.let { song ->
        EditSongIpMetadataDialog(
            song = song,
            onDismiss = { editingSongIpId = null },
            onSave = { lyrics, bpm, genre, runtime, prod, created, pub, releases ->
                actions.onUpdateSongMetadata(
                    song.ipAssetId,
                    lyrics,
                    bpm,
                    genre,
                    runtime,
                    prod,
                    created,
                    pub,
                    releases
                )
                editingSongIpId = null
                inspectingSongIpId = song.ipAssetId
            }
        )
    }

    linkingTechSong?.let { song ->
        LinkTechnologyToSongDialog(
            song = song,
            existingSharedTechs = technologies.filter { it.scope == TechScope.SHARED_ANIKA },
            onDismiss = { linkingTechSongIpId = null },
            onSubmit = { techId, name, desc, classification, scope, evidence ->
                actions.onAddOrLinkTechnology(
                    song.ipAssetId,
                    techId,
                    name,
                    desc,
                    classification,
                    scope,
                    evidence
                )
                linkingTechSongIpId = null
                inspectingSongIpId = song.ipAssetId
            }
        )
    }

    if (showImportPayloadDialog) {
        PasteSunoMetadataImportDialog(
            onDismiss = { showImportPayloadDialog = false },
            onImport = { payload ->
                actions.onImportExternalPayload(payload)
                showImportPayloadDialog = false
            }
        )
    }
}

@Composable
private fun SongIpAssetCard(
    song: SongIpAssetRecord,
    technologies: List<TechnologyAssetRecord>,
    onOpenSongDetail: () -> Unit,
    onOpenTechDetail: (String) -> Unit
) {
    val isFrostBite = song.ipAssetId == SunoSongIpAndTechEngine.FROST_BITE_IP_ID
    val missing = remember(song) { song.missingFieldsList() }
    val techById = remember(technologies) { technologies.associateBy { it.techId } }

    TerminalCard(
        highlightBorder = isFrostBite,
        modifier = Modifier
            .clickable(onClick = onOpenSongDetail)
            .testTag("card_song_ip_${song.ipAssetId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(label = song.artistCreator, tone = StatusTone.VOLT)
                StatusPill(
                    label = song.genre.ifBlank { "Genre Pending" },
                    tone = if (song.genre.isNotBlank()) StatusTone.SUCCESS else StatusTone.WARNING
                )
            }
            StatusPill(
                label = "v${song.versionNumber} · ${missing.size} Pending",
                tone = if (missing.isEmpty()) StatusTone.SUCCESS else StatusTone.WARNING
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = song.officialTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "IP ID: ${song.ipAssetId} · Suno ID: ${song.sunoTrackId} · ${song.bpm?.let { "$it BPM" } ?: "BPM Pending"} · ${song.runtime.ifBlank { "Runtime Pending" }}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Source: ${song.sourceUrl}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (song.productionDetails.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Production: ${song.productionDetails}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            song.linkedTechIds.forEach { tid ->
                val tech = techById[tid]
                FilterChip(
                    selected = tech?.scope == TechScope.SONG_SPECIFIC,
                    onClick = { onOpenTechDetail(tid) },
                    label = {
                        Text(
                            text = if (tech != null) "$tid · ${tech.name.take(22)}" else tid,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Lyrics: ${if (song.lyrics.isBlank()) "Pending" else "Supplied"} · UAI: ${song.universalAssetId}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onOpenSongDetail,
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_song_ip_${song.ipAssetId}")
            ) {
                Text("Open IP Record")
            }
        }
    }
}

@Composable
private fun TechnologyAssetCard(
    tech: TechnologyAssetRecord,
    onOpenTech: () -> Unit
) {
    val isSongSpecific = tech.scope == TechScope.SONG_SPECIFIC
    TerminalCard(
        highlightBorder = isSongSpecific,
        modifier = Modifier
            .clickable(onClick = onOpenTech)
            .testTag("card_tech_${tech.techId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = tech.scope.label.uppercase(Locale.US),
                tone = if (isSongSpecific) StatusTone.VOLT else StatusTone.SUCCESS
            )
            StatusPill(
                label = "${tech.linkedSongIds.size} CONNECTED SONG(S)",
                tone = StatusTone.NEUTRAL
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${tech.techId} — ${tech.name}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Classification: ${tech.classification} · Reusable: ${if (tech.reusable) "Yes (Master Record)" else "Song-Specific"}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = tech.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Attribution: ${tech.creatorAttribution}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedButton(
                onClick = onOpenTech,
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_open_tech_${tech.techId}")
            ) {
                Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Inspect (${tech.linkedSongIds.size})")
            }
        }
    }
}

@Composable
private fun IntegrityAndExportSection(
    songs: List<SongIpAssetRecord>,
    technologies: List<TechnologyAssetRecord>,
    integrity: InventoryIntegrityReport,
    importRuns: List<SunoCatalogImportRun>,
    onRunAudit: () -> Unit,
    onOpenPasteImport: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onSaveReportToDrive: (String, DriveDocumentCategory, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TerminalCard(highlightBorder = integrity.potentialDuplicates.isEmpty() && integrity.orphanTechLinks.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (integrity.potentialDuplicates.isEmpty() && integrity.orphanTechLinks.isEmpty()) Icons.Filled.Verified else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (integrity.potentialDuplicates.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("DATA INTEGRITY & DUPLICATE AUDIT", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onRunAudit,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_run_suno_integrity_audit")
                ) { Text("Run Audit") }
            }
            Spacer(Modifier.height(8.dp))
            Text("Total Song IP Records: ${integrity.totalSongs} (1 song = 1 individual IP record)", style = MaterialTheme.typography.bodySmall)
            Text("Total Technology Records: ${integrity.totalTechnologies} (${integrity.songSpecificTechCount} song-specific, ${integrity.sharedAnikaTechCount} shared master)", style = MaterialTheme.typography.bodySmall)
            Text("Songs with Pending Metadata: ${integrity.songsWithPendingFields} (${integrity.totalPendingFieldSlots} unretrieved fields preserved as Pending)", style = MaterialTheme.typography.bodySmall)
            Text("Duplicate Findings: ${integrity.potentialDuplicates.size} · Orphan Tech Links: ${integrity.orphanTechLinks.size} · Unlinked Songs: ${integrity.unlinkedSongs.size}", style = MaterialTheme.typography.bodySmall)
        }

        TerminalCard {
            Text("EXPORT SONG & TECHNOLOGY INVENTORIES", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onCopyText("Song IP Inventory JSON", SunoIpInventoryExporters.exportSongInventoryJson(songs)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_songs_json")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Songs JSON", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onCopyText("Tech Inventory JSON", SunoIpInventoryExporters.exportTechnologyInventoryJson(technologies)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_tech_json")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tech JSON", maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val combined = SunoIpInventoryExporters.exportSongInventoryCsv(songs) + "\n\n" +
                            SunoIpInventoryExporters.exportTechnologyInventoryCsv(technologies)
                        onCopyText("Song + Tech Inventory CSV", combined)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_export_inventory_csv")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy CSV", maxLines = 1)
                }
                Button(
                    onClick = {
                        val md = SunoIpInventoryExporters.exportCombinedMarkdownReport(songs, technologies, integrity)
                        onSaveReportToDrive("anika_suno_ip_tech_inventory.md", DriveDocumentCategory.IP_DOCUMENT, md)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_save_inventory_drive")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save to Drive", maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenPasteImport,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_open_paste_suno_metadata")
            ) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Merge Pasted Suno JSON / CSV Metadata")
            }
        }

        if (importRuns.isNotEmpty()) {
            TerminalCard {
                Text("IMPORT & LIVE RETRIEVAL LOG (${importRuns.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                importRuns.take(6).forEach { run ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Spacer(Modifier.height(6.dp))
                    Text("${run.runId} · ${run.statusLabel}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    Text("Source: ${run.sourceUrl} · ${formatTimestamp(run.timestampMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(run.blockedOrPendingDetail, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}
